package com.example.kinopoisk.data.update

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.core.content.FileProvider
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.isActive
import kotlinx.coroutines.job
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.io.FileOutputStream
import java.security.MessageDigest
import java.util.concurrent.TimeUnit

sealed interface UpdateCheckResult {
    data class UpdateAvailable(val release: AppUpdateRelease) : UpdateCheckResult
    data class UpToDate(val checkedSource: String) : UpdateCheckResult
    data class NotConfigured(val hint: String) : UpdateCheckResult
    data class Failed(val message: String) : UpdateCheckResult
}

sealed interface ApkInstallResult {
    data object InstallerLaunched : ApkInstallResult
    data object NeedsInstallPermission : ApkInstallResult
    data class Failed(val reason: String) : ApkInstallResult
}

/**
 * Multi-source in-app update service for Android:
 * 1) Firebase Firestore public config document (`app_config/updates`) via REST (Spark free tier, works for guests too)
 * 2) GitHub Releases API (`https://api.github.com/repos/{owner}/{repo}/releases/latest`)
 * 3) Custom JSON manifest URL (`https://.../update.json`)
 */
class AppUpdateService(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val firebaseProjectId: String = DEFAULT_FIREBASE_PROJECT_ID
) {
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    suspend fun checkForUpdates(
        currentVersionName: String,
        currentVersionCode: Int,
        sourceType: UpdateSourceType,
        githubRepo: String,
        customManifestUrl: String
    ): UpdateCheckResult = withContext(Dispatchers.IO) {
        val cleanRepo = normalizeGithubRepo(githubRepo)
        val cleanUrl = customManifestUrl.trim()

        val candidates = when (sourceType) {
            UpdateSourceType.FIREBASE -> listOf(UpdateSourceType.FIREBASE)
            UpdateSourceType.GITHUB -> listOf(UpdateSourceType.GITHUB)
            UpdateSourceType.CUSTOM_JSON -> listOf(UpdateSourceType.CUSTOM_JSON)
            UpdateSourceType.AUTO -> buildList {
                if (cleanRepo.isNotBlank()) add(UpdateSourceType.GITHUB)
                add(UpdateSourceType.FIREBASE)
                if (cleanUrl.isNotBlank()) add(UpdateSourceType.CUSTOM_JSON)
            }
        }

        var lastError: String? = null
        var anySourceConfigured = false
        var lastUpToDateSource: String? = null

        for (source in candidates) {
            when (source) {
                UpdateSourceType.FIREBASE -> {
                    val outcome = fetchFromFirebaseFirestore()
                    when (outcome) {
                        is SourceOutcome.Found -> {
                            anySourceConfigured = true
                            if (SemanticVersionComparator.isNewer(
                                    remoteVersionName = outcome.release.versionName,
                                    remoteVersionCode = outcome.release.versionCode,
                                    currentVersionName = currentVersionName,
                                    currentVersionCode = currentVersionCode
                                )
                            ) {
                                return@withContext UpdateCheckResult.UpdateAvailable(outcome.release)
                            }
                            lastUpToDateSource = "Firebase"
                        }
                        is SourceOutcome.NotPresent -> {
                            // Document app_config/updates not created yet — continue to next source in AUTO mode
                        }
                        is SourceOutcome.Error -> {
                            lastError = outcome.message
                        }
                    }
                }

                UpdateSourceType.GITHUB -> {
                    if (cleanRepo.isBlank()) {
                        if (sourceType == UpdateSourceType.GITHUB) {
                            return@withContext UpdateCheckResult.NotConfigured(
                                "Укажите GitHub-репозиторий в формате owner/repo"
                            )
                        }
                        continue
                    }
                    anySourceConfigured = true
                    val outcome = fetchFromGithubReleases(cleanRepo)
                    when (outcome) {
                        is SourceOutcome.Found -> {
                            if (SemanticVersionComparator.isNewer(
                                    remoteVersionName = outcome.release.versionName,
                                    remoteVersionCode = outcome.release.versionCode,
                                    currentVersionName = currentVersionName,
                                    currentVersionCode = currentVersionCode
                                )
                            ) {
                                return@withContext UpdateCheckResult.UpdateAvailable(outcome.release)
                            }
                            lastUpToDateSource = "GitHub ($cleanRepo)"
                        }
                        is SourceOutcome.NotPresent -> {
                            lastUpToDateSource = "GitHub ($cleanRepo)"
                        }
                        is SourceOutcome.Error -> {
                            lastError = outcome.message
                        }
                    }
                }

                UpdateSourceType.CUSTOM_JSON -> {
                    if (cleanUrl.isBlank()) {
                        if (sourceType == UpdateSourceType.CUSTOM_JSON) {
                            return@withContext UpdateCheckResult.NotConfigured(
                                "Укажите прямую HTTPS-ссылку на update.json"
                            )
                        }
                        continue
                    }
                    anySourceConfigured = true
                    val outcome = fetchFromCustomJson(cleanUrl)
                    when (outcome) {
                        is SourceOutcome.Found -> {
                            if (SemanticVersionComparator.isNewer(
                                    remoteVersionName = outcome.release.versionName,
                                    remoteVersionCode = outcome.release.versionCode,
                                    currentVersionName = currentVersionName,
                                    currentVersionCode = currentVersionCode
                                )
                            ) {
                                return@withContext UpdateCheckResult.UpdateAvailable(outcome.release)
                            }
                            lastUpToDateSource = "update.json"
                        }
                        is SourceOutcome.NotPresent -> {
                            lastError = "Манифест update.json не содержит данных о версии"
                        }
                        is SourceOutcome.Error -> {
                            lastError = outcome.message
                        }
                    }
                }

                UpdateSourceType.AUTO -> Unit
            }
        }

        if (lastUpToDateSource != null) {
            return@withContext UpdateCheckResult.UpToDate(lastUpToDateSource)
        }
        if (!anySourceConfigured && lastError == null) {
            return@withContext UpdateCheckResult.NotConfigured(
                "Источник обновлений ещё не настроен: создайте документ app_config/updates в Firebase или укажите GitHub-репозиторий."
            )
        }
        UpdateCheckResult.Failed(lastError ?: "Не удалось проверить обновления")
    }

    suspend fun downloadApk(
        context: Context,
        release: AppUpdateRelease,
        onProgress: (downloadedBytes: Long, totalBytes: Long, progress: Float) -> Unit
    ): Result<File> = withContext(Dispatchers.IO) {
        val url = release.downloadUrl.trim()
        if (!url.startsWith("https://")) {
            return@withContext Result.failure(IllegalArgumentException("Скачивание APK разрешено только по HTTPS"))
        }

        val updatesDir = File(context.cacheDir, "updates").apply { mkdirs() }
        // Remove stale previous APKs to keep cache clean
        updatesDir.listFiles()?.forEach { old ->
            if (old.isFile && (old.name.endsWith(".apk") || old.name.endsWith(".tmp"))) {
                old.delete()
            }
        }

        val safeVer = SemanticVersionComparator.normalize(release.versionName)
            .replace(Regex("[^0-9A-Za-z._-]"), "_")
            .ifBlank { "latest" }
        val tempFile = File(updatesDir, "mauve-$safeVer.apk.tmp")
        val finalFile = File(updatesDir, "mauve-$safeVer.apk")

        val req = Request.Builder()
            .url(url)
            .header("User-Agent", "MauveAndroid/${release.versionName}")
            .build()

        val call = httpClient.newCall(req)
        val cancelHandle = currentCoroutineContext().job.invokeOnCompletion { cause ->
            if (cause is CancellationException) {
                call.cancel()
            }
        }

        try {
            val resultFile = call.execute().use { response ->
                if (!response.isSuccessful) {
                    error("Ошибка загрузки APK (HTTP ${response.code})")
                }
                val body = response.body
                val contentType = response.header("Content-Type").orEmpty()
                if (contentType.contains("text/html", ignoreCase = true)) {
                    error("Ссылка ведёт на веб-страницу, а не напрямую на APK-файл")
                }

                val expectedContentLength = body.contentLength().takeIf { it > 0L }
                val totalBytes = expectedContentLength ?: release.fileSizeBytes
                var downloaded = 0L
                var lastReportMs = 0L
                val digest = MessageDigest.getInstance("SHA-256")

                body.byteStream().use { input ->
                    FileOutputStream(tempFile).use { output ->
                        val buffer = ByteArray(16 * 1024)
                        while (true) {
                            if (!isActive) {
                                throw CancellationException("Загрузка отменена")
                            }
                            val read = input.read(buffer)
                            if (read == -1) break
                            output.write(buffer, 0, read)
                            digest.update(buffer, 0, read)
                            downloaded += read

                            val now = System.currentTimeMillis()
                            if (now - lastReportMs >= 100L) {
                                lastReportMs = now
                                val progress = if (totalBytes > 0L) {
                                    (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 1f)
                                } else {
                                    0f
                                }
                                onProgress(downloaded, totalBytes, progress)
                            }
                        }
                        output.flush()
                    }
                }

                if (downloaded < 10_000L) {
                    tempFile.delete()
                    error("Скачанный файл повреждён или слишком мал")
                }

                if (expectedContentLength != null && downloaded != expectedContentLength) {
                    tempFile.delete()
                    error("Файл скачан не полностью ($downloaded из $expectedContentLength байт)")
                }

                val expectedSha = release.sha256.trim().lowercase()
                if (expectedSha.length == 64) {
                    val actualSha = digest.digest().joinToString("") { "%02x".format(it) }
                    if (!actualSha.equals(expectedSha, ignoreCase = true)) {
                        tempFile.delete()
                        error("Ошибка проверки целостности APK (не совпадает SHA-256)")
                    }
                }

                if (finalFile.exists()) finalFile.delete()
                if (!tempFile.renameTo(finalFile)) {
                    tempFile.copyTo(finalFile, overwrite = true)
                    tempFile.delete()
                }
                onProgress(downloaded, totalBytes.coerceAtLeast(downloaded), 1f)
                finalFile
            }
            Result.success(resultFile)
        } catch (e: CancellationException) {
            tempFile.delete()
            throw e
        } catch (e: Throwable) {
            tempFile.delete()
            Result.failure(e)
        } finally {
            cancelHandle.dispose()
        }
    }

    fun installDownloadedApk(context: Context, apkFile: File): ApkInstallResult {
        if (!apkFile.exists() || apkFile.length() < 10_000L) {
            return ApkInstallResult.Failed("Файл обновления не найден")
        }
        if (!context.packageManager.canRequestPackageInstalls()) {
            val permIntent = Intent(
                Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES,
                Uri.parse("package:${context.packageName}")
            ).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            runCatching { context.startActivity(permIntent) }
            return ApkInstallResult.NeedsInstallPermission
        }

        return runCatching {
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )
            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(uri, "application/vnd.android.package-archive")
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            context.startActivity(intent)
            ApkInstallResult.InstallerLaunched
        }.getOrElse { err ->
            ApkInstallResult.Failed(err.message ?: "Не удалось открыть установщик Android")
        }
    }

    fun openReleasePageInBrowser(context: Context, url: String): Boolean {
        val clean = url.trim()
        if (!clean.startsWith("https://")) return false
        return runCatching {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean)).apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            }
            context.startActivity(intent)
            true
        }.getOrDefault(false)
    }

    // ========================
    // Parsers (internal for unit tests)
    // ========================

    internal fun parseGithubReleaseJson(rawJson: String, repo: String): AppUpdateRelease? {
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return null
        val tagName = (root["tag_name"] as? String)?.trim().orEmpty()
        val version = SemanticVersionComparator.normalize(tagName.ifBlank { (root["name"] as? String).orEmpty() })
        if (version.isBlank()) return null

        val notes = (root["body"] as? String)?.trim().orEmpty()
        val publishedAt = (root["published_at"] as? String)?.trim().orEmpty()
        val htmlUrl = (root["html_url"] as? String)?.trim().orEmpty()
        val assets = root["assets"] as? List<*> ?: emptyList<Any?>()

        var apkUrl = ""
        var apkSize = 0L
        for (item in assets) {
            val asset = item as? Map<*, *> ?: continue
            val name = (asset["name"] as? String).orEmpty()
            val dl = (asset["browser_download_url"] as? String).orEmpty()
            if (name.endsWith(".apk", ignoreCase = true) && dl.isNotBlank()) {
                apkUrl = dl
                apkSize = (asset["size"] as? Number)?.toLong() ?: 0L
                break
            }
        }

        return AppUpdateRelease(
            versionName = version,
            versionCode = 0,
            downloadUrl = apkUrl.ifBlank { htmlUrl },
            releaseNotes = notes,
            publishedAt = publishedAt.take(10),
            isMandatory = notes.contains("[mandatory]", ignoreCase = true),
            fileSizeBytes = apkSize,
            sourceLabel = "GitHub ($repo)"
        )
    }

    internal fun parseManifestJson(rawJson: String, sourceLabel: String = "update.json"): AppUpdateRelease? {
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return null
        val androidNode = root["android"] as? Map<*, *> ?: root

        val versionName = SemanticVersionComparator.normalize(
            (androidNode["versionName"] as? String)
                ?: (androidNode["version"] as? String)
                ?: (root["versionName"] as? String)
                ?: (root["version"] as? String)
                ?: ""
        )
        if (versionName.isBlank()) return null

        val versionCode = (androidNode["versionCode"] as? Number)?.toInt()
            ?: (androidNode["versionCode"] as? String)?.toIntOrNull()
            ?: 0
        val downloadUrl = ((androidNode["downloadUrl"] as? String)
            ?: (androidNode["apkUrl"] as? String)
            ?: (androidNode["url"] as? String)
            ?: "").trim()
        val releaseNotes = ((androidNode["releaseNotes"] as? String)
            ?: (root["releaseNotes"] as? String)
            ?: "").trim()
        val publishedAt = ((androidNode["publishedAt"] as? String)
            ?: (root["publishedAt"] as? String)
            ?: "").trim()
        val isMandatory = (androidNode["mandatory"] as? Boolean)
            ?: (androidNode["isMandatory"] as? Boolean)
            ?: (root["mandatory"] as? Boolean)
            ?: false
        val fileSizeBytes = (androidNode["fileSizeBytes"] as? Number)?.toLong() ?: 0L
        val sha256 = ((androidNode["sha256"] as? String) ?: "")
            .trim()
            .lowercase()
            .takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
            .orEmpty()

        return AppUpdateRelease(
            versionName = versionName,
            versionCode = versionCode,
            downloadUrl = downloadUrl,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt.take(10),
            isMandatory = isMandatory,
            fileSizeBytes = fileSizeBytes,
            sha256 = sha256,
            sourceLabel = sourceLabel
        )
    }

    internal fun parseFirestoreUpdateDocument(rawJson: String): AppUpdateRelease? {
        val root = runCatching { mapAdapter.fromJson(rawJson) }.getOrNull() ?: return null
        val fields = root["fields"] as? Map<*, *> ?: return null
        val plain = decodeFirestoreMap(fields)

        val androidMap = (plain["android"] as? Map<*, *>) ?: plain
        val versionName = SemanticVersionComparator.normalize(
            (androidMap["versionName"] as? String)
                ?: (androidMap["version"] as? String)
                ?: (plain["androidVersionName"] as? String)
                ?: (plain["versionName"] as? String)
                ?: ""
        )
        if (versionName.isBlank()) return null

        val versionCode = (androidMap["versionCode"] as? Number)?.toInt()
            ?: (plain["androidVersionCode"] as? Number)?.toInt()
            ?: 0
        val downloadUrl = ((androidMap["downloadUrl"] as? String)
            ?: (androidMap["apkUrl"] as? String)
            ?: (plain["androidDownloadUrl"] as? String)
            ?: "").trim()
        val releaseNotes = ((androidMap["releaseNotes"] as? String)
            ?: (plain["releaseNotes"] as? String)
            ?: "").trim()
        val publishedAt = ((androidMap["publishedAt"] as? String)
            ?: (plain["publishedAt"] as? String)
            ?: "").trim()
        val mandatory = (androidMap["mandatory"] as? Boolean)
            ?: (plain["mandatory"] as? Boolean)
            ?: false
        val size = (androidMap["fileSizeBytes"] as? Number)?.toLong() ?: 0L
        val sha256 = ((androidMap["sha256"] as? String) ?: "")
            .trim()
            .lowercase()
            .takeIf { it.length == 64 && it.all { ch -> ch in '0'..'9' || ch in 'a'..'f' } }
            .orEmpty()

        return AppUpdateRelease(
            versionName = versionName,
            versionCode = versionCode,
            downloadUrl = downloadUrl,
            releaseNotes = releaseNotes,
            publishedAt = publishedAt.take(10),
            isMandatory = mandatory,
            fileSizeBytes = size,
            sha256 = sha256,
            sourceLabel = "Firebase"
        )
    }

    private fun decodeFirestoreMap(fields: Map<*, *>): Map<String, Any?> {
        val out = LinkedHashMap<String, Any?>()
        for ((k, v) in fields) {
            val key = k as? String ?: continue
            val valMap = v as? Map<*, *> ?: continue
            out[key] = decodeFirestoreValue(valMap)
        }
        return out
    }

    private fun decodeFirestoreValue(valMap: Map<*, *>): Any? {
        if ("stringValue" in valMap) return valMap["stringValue"] as? String
        if ("integerValue" in valMap) return (valMap["integerValue"] as? String)?.toLongOrNull()
            ?: (valMap["integerValue"] as? Number)?.toLong()
        if ("doubleValue" in valMap) return (valMap["doubleValue"] as? Number)?.toDouble()
        if ("booleanValue" in valMap) return valMap["booleanValue"] as? Boolean
        if ("mapValue" in valMap) {
            val innerFields = (valMap["mapValue"] as? Map<*, *>)?.get("fields") as? Map<*, *>
            return innerFields?.let(::decodeFirestoreMap) ?: emptyMap<String, Any?>()
        }
        return null
    }

    private sealed interface SourceOutcome {
        data class Found(val release: AppUpdateRelease) : SourceOutcome
        data object NotPresent : SourceOutcome
        data class Error(val message: String) : SourceOutcome
    }

    private fun fetchFromFirebaseFirestore(): SourceOutcome {
        val url = "https://firestore.googleapis.com/v1/projects/$firebaseProjectId/databases/(default)/documents/app_config/updates"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    200 -> {
                        val parsed = parseFirestoreUpdateDocument(resp.body.string())
                        if (parsed != null) SourceOutcome.Found(parsed) else SourceOutcome.NotPresent
                    }
                    404, 403 -> SourceOutcome.NotPresent
                    else -> SourceOutcome.Error("Firebase вернул HTTP ${resp.code}")
                }
            }
        }.getOrElse { err ->
            SourceOutcome.Error("Нет связи с Firebase: ${err.message ?: "проверьте интернет"}")
        }
    }

    private fun fetchFromGithubReleases(repo: String): SourceOutcome {
        val url = "https://api.github.com/repos/$repo/releases/latest"
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/vnd.github+json")
                .header("User-Agent", "MauveCinema-Updater")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                when (resp.code) {
                    200 -> {
                        val parsed = parseGithubReleaseJson(resp.body.string(), repo)
                        if (parsed != null) SourceOutcome.Found(parsed) else SourceOutcome.NotPresent
                    }
                    404 -> SourceOutcome.NotPresent
                    403 -> SourceOutcome.Error("Лимит запросов GitHub API, попробуйте позже")
                    else -> SourceOutcome.Error("GitHub вернул HTTP ${resp.code}")
                }
            }
        }.getOrElse { err ->
            SourceOutcome.Error("Ошибка GitHub: ${err.message ?: "проверьте интернет"}")
        }
    }

    private fun fetchFromCustomJson(url: String): SourceOutcome {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("Accept", "application/json")
                .header("User-Agent", "MauveCinema-Updater")
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) {
                    return@use SourceOutcome.Error("Сервер обновлений вернул HTTP ${resp.code}")
                }
                val parsed = parseManifestJson(resp.body.string(), "update.json")
                if (parsed != null) SourceOutcome.Found(parsed) else SourceOutcome.NotPresent
            }
        }.getOrElse { err ->
            SourceOutcome.Error("Ошибка загрузки манифеста: ${err.message ?: "проверьте ссылку"}")
        }
    }

    companion object {
        const val DEFAULT_FIREBASE_PROJECT_ID = "mauve-2facb"

        fun normalizeGithubRepo(raw: String): String {
            val trimmed = raw.trim()
                .removePrefix("https://github.com/")
                .removePrefix("http://github.com/")
                .removePrefix("github.com/")
                .removeSuffix(".git")
                .trim('/')
            val parts = trimmed.split("/").filter { it.isNotBlank() }
            return if (parts.size >= 2) "${parts[0]}/${parts[1]}" else ""
        }

        private fun defaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(12, TimeUnit.SECONDS)
                .readTimeout(45, TimeUnit.SECONDS)
                .followRedirects(true)
                .followSslRedirects(true)
                .build()
        }
    }
}
