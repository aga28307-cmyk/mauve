package com.example.kinopoisk.data.update

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class AppUpdateServiceTest {

    private val service = AppUpdateService()

    @Test
    fun semverComparatorHandlesPrefixesAndNumericOrdering() {
        assertTrue(SemanticVersionComparator.compare("1.4.0", "1.3.4") > 0)
        assertTrue(SemanticVersionComparator.compare("v1.10.0", "1.9.9") > 0)
        assertEquals(0, SemanticVersionComparator.compare("v1.3.4", "1.3.4"))
        assertTrue(SemanticVersionComparator.compare("1.3.3", "1.3.4") < 0)

        assertTrue(
            SemanticVersionComparator.isNewer(
                remoteVersionName = "1.3.4",
                remoteVersionCode = 11,
                currentVersionName = "1.3.4",
                currentVersionCode = 10
            )
        )
        assertFalse(
            SemanticVersionComparator.isNewer(
                remoteVersionName = "1.3.4",
                remoteVersionCode = 10,
                currentVersionName = "1.3.4",
                currentVersionCode = 10
            )
        )
    }

    @Test
    fun parsesGithubLatestReleaseWithApkAsset() {
        val raw = """
            {
              "tag_name": "v1.4.0",
              "name": "Mauve 1.4.0",
              "body": "Добавлена новая тема и ускорен плеер.",
              "published_at": "2026-12-30T12:00:00Z",
              "html_url": "https://github.com/alex/mauve/releases/tag/v1.4.0",
              "assets": [
                {
                  "name": "Mauve-Setup-1.4.0.exe",
                  "size": 30000000,
                  "browser_download_url": "https://github.com/alex/mauve/releases/download/v1.4.0/Mauve-Setup-1.4.0.exe"
                },
                {
                  "name": "mauve-1.4.0-release.apk",
                  "size": 14500000,
                  "browser_download_url": "https://github.com/alex/mauve/releases/download/v1.4.0/mauve-1.4.0-release.apk"
                }
              ]
            }
        """.trimIndent()

        val release = service.parseGithubReleaseJson(raw, "alex/mauve")
        assertNotNull(release)
        assertEquals("1.4.0", release!!.versionName)
        assertEquals("https://github.com/alex/mauve/releases/download/v1.4.0/mauve-1.4.0-release.apk", release.downloadUrl)
        assertEquals(14500000L, release.fileSizeBytes)
        assertTrue(release.isDirectApk)
        assertEquals("2026-12-30", release.publishedAt)
    }

    @Test
    fun parsesCustomManifestJsonForAndroid() {
        val raw = """
            {
              "publishedAt": "2026-12-30",
              "android": {
                "versionName": "1.5.0",
                "versionCode": 12,
                "downloadUrl": "https://cdn.example.com/mauve-1.5.0.apk",
                "releaseNotes": "Большое обновление",
                "mandatory": true,
                "fileSizeBytes": 16000000,
                "sha256": "ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789ABCDEF0123456789"
              },
              "windows": {
                "versionName": "1.5.0",
                "downloadUrl": "https://cdn.example.com/Mauve-Setup-1.5.0.exe"
              }
            }
        """.trimIndent()

        val release = service.parseManifestJson(raw)
        assertNotNull(release)
        assertEquals("1.5.0", release!!.versionName)
        assertEquals(12, release.versionCode)
        assertTrue(release.isMandatory)
        assertTrue(release.isDirectApk)
        assertEquals("Большое обновление", release.releaseNotes)
        assertEquals(
            "abcdef0123456789abcdef0123456789abcdef0123456789abcdef0123456789",
            release.sha256
        )
    }

    @Test
    fun parsesFirestoreUpdateDocument() {
        val raw = """
            {
              "name": "projects/mauve-2facb/databases/(default)/documents/app_config/updates",
              "fields": {
                "publishedAt": { "stringValue": "2026-12-30" },
                "android": {
                  "mapValue": {
                    "fields": {
                      "versionName": { "stringValue": "1.6.0" },
                      "versionCode": { "integerValue": "15" },
                      "downloadUrl": { "stringValue": "https://example.com/mauve-1.6.0.apk" },
                      "releaseNotes": { "stringValue": "Исправлены ошибки и улучшен плеер" },
                      "mandatory": { "booleanValue": false }
                    }
                  }
                }
              }
            }
        """.trimIndent()

        val release = service.parseFirestoreUpdateDocument(raw)
        assertNotNull(release)
        assertEquals("1.6.0", release!!.versionName)
        assertEquals(15, release.versionCode)
        assertEquals("Firebase", release.sourceLabel)
        assertEquals("https://example.com/mauve-1.6.0.apk", release.downloadUrl)
    }

    @Test
    fun normalizesGithubRepoInputs() {
        assertEquals("alex/mauve", AppUpdateService.normalizeGithubRepo("https://github.com/alex/mauve.git"))
        assertEquals("alex/mauve", AppUpdateService.normalizeGithubRepo("github.com/alex/mauve/"))
        assertEquals("alex/mauve", AppUpdateService.normalizeGithubRepo("alex/mauve"))
        assertEquals("", AppUpdateService.normalizeGithubRepo("invalid-single-token"))
    }
}
