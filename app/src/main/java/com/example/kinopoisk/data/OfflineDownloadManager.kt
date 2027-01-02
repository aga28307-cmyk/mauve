package com.example.kinopoisk.data

import android.content.Context
import android.os.Environment
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.TimeUnit

/**
 * Manages streaming offline MP4 downloads to app-private movie storage with persistent JSON index,
 * live progress updates, cancellation, and full offline file lookup.
 */
class OfflineDownloadManager(private val appContext: Context) {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val activeJobs = ConcurrentHashMap<String, Job>()

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val downloadsDir: File by lazy {
        val base = appContext.getExternalFilesDir(Environment.DIRECTORY_MOVIES) ?: appContext.filesDir
        File(base, "mauve_downloads").apply { mkdirs() }
    }

    private val indexFile: File by lazy { File(downloadsDir, "downloads_index.json") }

    private val _downloads = MutableStateFlow<List<OfflineDownloadItem>>(emptyList())
    val downloads: StateFlow<List<OfflineDownloadItem>> = _downloads.asStateFlow()

    init {
        loadIndexFromDisk()
    }

    fun completedFileFor(kpId: String): OfflineDownloadItem? {
        return _downloads.value.firstOrNull {
            it.kpId == kpId && it.status == OfflineDownloadStatus.COMPLETED && File(it.filePath).exists()
        }
    }

    fun startDownload(movie: CatalogMovie, preferredQuality: Int = 720) {
        val cleanId = movie.kpId.trim()
        if (cleanId.isBlank()) return
        val id = "${cleanId}_q$preferredQuality"
        cancelDownload(id)

        val fileName = "$id.mp4"
        val destFile = File(downloadsDir, fileName)
        val partFile = File(downloadsDir, "$fileName.part")

        val initial = OfflineDownloadItem(
            id = id,
            kpId = cleanId,
            title = movie.title,
            posterUrl = movie.posterUrl,
            quality = preferredQuality,
            fileName = fileName,
            filePath = destFile.absolutePath,
            status = OfflineDownloadStatus.DOWNLOADING,
            progress = 0f,
            createdAtEpochMs = System.currentTimeMillis()
        )
        upsertItem(initial)

        val job = scope.launch {
            try {
                val resolved = TurboDirectResolver.resolveDirectMp4(cleanId, preferredQuality)
                    ?: throw IllegalStateException("Прямой MP4 поток не найден для этого фильма")

                upsertItem(
                    initial.copy(
                        quality = resolved.quality,
                        audioName = resolved.audioName
                    )
                )

                val req = Request.Builder()
                    .url(resolved.mp4Url)
                    .header("User-Agent", TurboDirectResolver.IPAD_SAFARI_UA)
                    .header("Referer", "https://obrut.show/")
                    .build()

                client.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) {
                        throw IllegalStateException("Ошибка сервера: HTTP ${resp.code}")
                    }
                    val body = resp.body
                    val totalBytes = body.contentLength().coerceAtLeast(0L)
                    var downloaded = 0L
                    var lastEmit = 0L

                    body.byteStream().use { input ->
                        FileOutputStream(partFile).use { output ->
                            val buf = ByteArray(64 * 1024)
                            while (isActive) {
                                val read = input.read(buf)
                                if (read < 0) break
                                if (read == 0) continue
                                output.write(buf, 0, read)
                                downloaded += read

                                val now = System.currentTimeMillis()
                                if (now - lastEmit >= 450L) {
                                    lastEmit = now
                                    val prog = if (totalBytes > 0L) {
                                        (downloaded.toFloat() / totalBytes.toFloat()).coerceIn(0f, 0.99f)
                                    } else 0f
                                    upsertItem(
                                        initial.copy(
                                            quality = resolved.quality,
                                            audioName = resolved.audioName,
                                            status = OfflineDownloadStatus.DOWNLOADING,
                                            progress = prog,
                                            downloadedBytes = downloaded,
                                            totalBytes = totalBytes
                                        ),
                                        persist = false
                                    )
                                }
                            }
                        }
                    }

                    if (!isActive) throw CancellationException("Cancelled")
                    if (downloaded < 100_000L) {
                        throw IllegalStateException("Файл слишком мал или повреждён")
                    }
                    if (destFile.exists()) destFile.delete()
                    if (!partFile.renameTo(destFile)) {
                        partFile.copyTo(destFile, overwrite = true)
                        partFile.delete()
                    }
                    upsertItem(
                        initial.copy(
                            quality = resolved.quality,
                            audioName = resolved.audioName,
                            status = OfflineDownloadStatus.COMPLETED,
                            progress = 1f,
                            downloadedBytes = downloaded,
                            totalBytes = downloaded,
                            errorMessage = ""
                        )
                    )
                }
            } catch (ce: CancellationException) {
                runCatching { partFile.delete() }
                removeItem(id)
                throw ce
            } catch (e: Throwable) {
                runCatching { partFile.delete() }
                upsertItem(
                    initial.copy(
                        status = OfflineDownloadStatus.FAILED,
                        errorMessage = e.message ?: "Ошибка скачивания"
                    )
                )
            } finally {
                activeJobs.remove(id)
            }
        }
        activeJobs[id] = job
    }

    fun cancelDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        val existing = _downloads.value.firstOrNull { it.id == id }
        if (existing != null && existing.status == OfflineDownloadStatus.DOWNLOADING) {
            runCatching { File(downloadsDir, "${existing.fileName}.part").delete() }
            removeItem(id)
        }
    }

    fun deleteDownload(id: String) {
        activeJobs.remove(id)?.cancel()
        val existing = _downloads.value.firstOrNull { it.id == id }
        if (existing != null) {
            runCatching { File(existing.filePath).delete() }
            runCatching { File(downloadsDir, "${existing.fileName}.part").delete() }
        }
        removeItem(id)
    }

    @Synchronized
    private fun upsertItem(item: OfflineDownloadItem, persist: Boolean = true) {
        val current = _downloads.value.toMutableList()
        val idx = current.indexOfFirst { it.id == item.id }
        if (idx >= 0) current[idx] = item else current.add(0, item)
        _downloads.value = current.sortedByDescending { it.createdAtEpochMs }
        if (persist) saveIndexToDisk(_downloads.value)
    }

    @Synchronized
    private fun removeItem(id: String) {
        val updated = _downloads.value.filterNot { it.id == id }
        _downloads.value = updated
        saveIndexToDisk(updated)
    }

    private fun loadIndexFromDisk() {
        runCatching {
            if (!indexFile.exists()) return
            val arr = JSONArray(indexFile.readText(Charsets.UTF_8))
            val loaded = mutableListOf<OfflineDownloadItem>()
            for (i in 0 until arr.length()) {
                val o = arr.optJSONObject(i) ?: continue
                val id = o.optString("id")
                val kpId = o.optString("kpId")
                val filePath = o.optString("filePath")
                if (id.isBlank() || kpId.isBlank()) continue
                val rawStatus = runCatching {
                    OfflineDownloadStatus.valueOf(o.optString("status", "FAILED"))
                }.getOrDefault(OfflineDownloadStatus.FAILED)
                val status = when {
                    rawStatus == OfflineDownloadStatus.COMPLETED && !File(filePath).exists() -> continue
                    rawStatus == OfflineDownloadStatus.DOWNLOADING -> OfflineDownloadStatus.FAILED
                    else -> rawStatus
                }
                loaded.add(
                    OfflineDownloadItem(
                        id = id,
                        kpId = kpId,
                        title = o.optString("title", "Фильм #$kpId"),
                        posterUrl = o.optString("posterUrl"),
                        quality = o.optInt("quality", 720),
                        audioName = o.optString("audioName"),
                        fileName = o.optString("fileName"),
                        filePath = filePath,
                        status = status,
                        progress = o.optDouble("progress", 0.0).toFloat(),
                        downloadedBytes = o.optLong("downloadedBytes", 0L),
                        totalBytes = o.optLong("totalBytes", 0L),
                        createdAtEpochMs = o.optLong("createdAtEpochMs", System.currentTimeMillis()),
                        errorMessage = if (rawStatus == OfflineDownloadStatus.DOWNLOADING) {
                            "Загрузка прервана"
                        } else o.optString("errorMessage")
                    )
                )
            }
            _downloads.value = loaded.sortedByDescending { it.createdAtEpochMs }
        }
    }

    private fun saveIndexToDisk(items: List<OfflineDownloadItem>) {
        runCatching {
            val arr = JSONArray()
            items.forEach { item ->
                arr.put(
                    JSONObject().apply {
                        put("id", item.id)
                        put("kpId", item.kpId)
                        put("title", item.title)
                        put("posterUrl", item.posterUrl)
                        put("quality", item.quality)
                        put("audioName", item.audioName)
                        put("fileName", item.fileName)
                        put("filePath", item.filePath)
                        put("status", item.status.name)
                        put("progress", item.progress.toDouble())
                        put("downloadedBytes", item.downloadedBytes)
                        put("totalBytes", item.totalBytes)
                        put("createdAtEpochMs", item.createdAtEpochMs)
                        put("errorMessage", item.errorMessage)
                    }
                )
            }
            indexFile.writeText(arr.toString(), Charsets.UTF_8)
        }
    }

    companion object {
        fun formatBytes(bytes: Long): String {
            if (bytes <= 0L) return "0 МБ"
            val mb = bytes.toDouble() / (1024.0 * 1024.0)
            return if (mb >= 1024.0) {
                String.format(java.util.Locale.US, "%.2f ГБ", mb / 1024.0)
            } else {
                "${mb.toLong().coerceAtLeast(1L)} МБ"
            }
        }
    }
}
