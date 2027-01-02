package com.example.kinopoisk.data.update

import androidx.compose.runtime.Immutable
import com.example.kinopoisk.BuildConfig

enum class UpdateSourceType(val title: String, val subtitle: String) {
    AUTO("Авто", "GitHub Releases → Firebase → JSON"),
    GITHUB("GitHub Releases", "Релизы aga28307-cmyk/mauve"),
    FIREBASE("Firebase Firestore", "Документ app_config/updates"),
    CUSTOM_JSON("Свой URL", "Прямая ссылка на update.json")
}

enum class AppUpdateStatus {
    IDLE,
    CHECKING,
    UP_TO_DATE,
    AVAILABLE,
    DOWNLOADING,
    READY_TO_INSTALL,
    NEEDS_PERMISSION,
    ERROR
}

@Immutable
data class AppUpdateRelease(
    val versionName: String,
    val versionCode: Int = 0,
    val downloadUrl: String = "",
    val releaseNotes: String = "",
    val publishedAt: String = "",
    val isMandatory: Boolean = false,
    val fileSizeBytes: Long = 0L,
    val sha256: String = "",
    val sourceLabel: String = ""
) {
    val isDirectApk: Boolean
        get() = downloadUrl.contains(".apk", ignoreCase = true) ||
            downloadUrl.contains("/releases/download/", ignoreCase = true)
}

@Immutable
data class AppUpdateState(
    val currentVersionName: String = BuildConfig.VERSION_NAME,
    val currentVersionCode: Int = BuildConfig.VERSION_CODE,
    val status: AppUpdateStatus = AppUpdateStatus.IDLE,
    val availableRelease: AppUpdateRelease? = null,
    val downloadProgress: Float = 0f,
    val downloadedBytes: Long = 0L,
    val totalBytes: Long = 0L,
    val downloadedFilePath: String? = null,
    val errorMessage: String? = null,
    val statusHint: String? = null,
    val lastCheckedAtMs: Long = 0L,
    val sourceType: UpdateSourceType = UpdateSourceType.AUTO,
    val githubRepo: String = DEFAULT_GITHUB_REPO,
    val customManifestUrl: String = "",
    val autoCheckOnLaunch: Boolean = true,
    val dismissedVersionName: String = "",
    val isUpdateSheetOpen: Boolean = false,
    val isUpdatePromptVisible: Boolean = false
) {
    companion object {
        const val DEFAULT_GITHUB_REPO = "aga28307-cmyk/mauve"
    }
    val hasUpdateBanner: Boolean
        get() = availableRelease != null &&
            (status == AppUpdateStatus.AVAILABLE || status == AppUpdateStatus.READY_TO_INSTALL) &&
            (availableRelease.isMandatory || dismissedVersionName != availableRelease.versionName)
}

object SemanticVersionComparator {
    /**
     * Compares two semantic version strings (e.g. "1.4.0", "v1.3.4", "1.10.2-beta").
     * Returns > 0 if [remote] is newer than [current], 0 if equal, < 0 if older.
     */
    fun compare(remote: String, current: String): Int {
        val rParts = parseParts(remote)
        val cParts = parseParts(current)
        val maxLen = maxOf(rParts.size, cParts.size)
        for (i in 0 until maxLen) {
            val r = rParts.getOrElse(i) { 0 }
            val c = cParts.getOrElse(i) { 0 }
            if (r != c) return r.compareTo(c)
        }
        return 0
    }

    fun isNewer(
        remoteVersionName: String,
        remoteVersionCode: Int,
        currentVersionName: String,
        currentVersionCode: Int
    ): Boolean {
        val semverDiff = compare(remoteVersionName, currentVersionName)
        if (semverDiff > 0) return true
        if (semverDiff < 0) return false
        return remoteVersionCode > 0 && currentVersionCode > 0 && remoteVersionCode > currentVersionCode
    }

    fun normalize(raw: String): String {
        return raw.trim()
            .removePrefix("v")
            .removePrefix("V")
            .substringBefore("+")
            .substringBefore("-")
            .trim()
    }

    private fun parseParts(raw: String): List<Int> {
        val cleaned = normalize(raw)
        if (cleaned.isBlank()) return listOf(0)
        return cleaned.split(".")
            .map { segment ->
                segment.takeWhile { it.isDigit() }.toIntOrNull() ?: 0
            }
    }
}
