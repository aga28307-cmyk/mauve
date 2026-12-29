package com.example.kinopoisk.domain

import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

sealed interface InterceptionResult {
    data class Redirect(
        val originalUrl: String,
        val targetUrl: String,
        val mediaKey: String
    ) : InterceptionResult

    data object Allow : InterceptionResult
}

object UrlInterceptor {

    const val KINOPOISK_HOME_URL = "https://www.kinopoisk.ru/"
    const val KINOPOISK_HOST = "kinopoisk.ru"
    const val KINOKINO_HOST = "kinokino.red"

    private val MEDIA_PATH_REGEX = Regex("/(film|series)/(\\d+)", RegexOption.IGNORE_CASE)

    fun interceptUrl(
        rawUrl: String,
        autoRedirectEnabled: Boolean,
        bypassedMediaKey: String? = null
    ): InterceptionResult {
        if (!autoRedirectEnabled) return InterceptionResult.Allow

        val uri = parseUri(rawUrl) ?: return InterceptionResult.Allow
        val host = uri.host?.lowercase() ?: return InterceptionResult.Allow
        if (!isKinopoiskHost(host)) return InterceptionResult.Allow

        val path = uri.rawPath.orEmpty()
        if (!isMediaPath(path)) return InterceptionResult.Allow

        val mediaKey = extractMediaKey(path) ?: path
        if (bypassedMediaKey != null && bypassedMediaKey == mediaKey) {
            return InterceptionResult.Allow
        }

        val targetUrl = rebuildWithHost(uri, KINOKINO_HOST)
        return InterceptionResult.Redirect(
            originalUrl = rawUrl,
            targetUrl = targetUrl,
            mediaKey = mediaKey
        )
    }

    fun isKinopoiskHost(host: String?): Boolean {
        val normalized = host?.lowercase() ?: return false
        return normalized == KINOPOISK_HOST || normalized.endsWith(".$KINOPOISK_HOST")
    }

    fun isKinokinoHost(host: String?): Boolean {
        val normalized = host?.lowercase() ?: return false
        return normalized == KINOKINO_HOST || normalized.endsWith(".$KINOKINO_HOST")
    }

    fun isKinokinoUrl(rawUrl: String): Boolean {
        val uri = parseUri(rawUrl) ?: return false
        return isKinokinoHost(uri.host)
    }

    fun isMediaUrl(rawUrl: String): Boolean {
        val uri = parseUri(rawUrl) ?: return false
        return isMediaPath(uri.rawPath.orEmpty())
    }

    fun isMediaPath(path: String): Boolean {
        val lower = path.lowercase()
        return lower.contains("/film/") || lower.contains("/series/")
    }

    fun extractMediaKey(rawUrlOrPath: String): String? {
        val path = parseUri(rawUrlOrPath)?.rawPath ?: rawUrlOrPath
        val match = MEDIA_PATH_REGEX.find(path) ?: return null
        return "${match.groupValues[1].lowercase()}/${match.groupValues[2]}"
    }

    fun toKinopoiskUrl(rawUrl: String): String? {
        val uri = parseUri(rawUrl) ?: return null
        if (!isKinokinoHost(uri.host)) return null
        return rebuildWithHost(uri, "www.$KINOPOISK_HOST")
    }

    fun toKinokinoUrl(rawUrl: String): String? {
        val uri = parseUri(rawUrl) ?: return null
        if (!isKinopoiskHost(uri.host) || !isMediaPath(uri.rawPath.orEmpty())) return null
        return rebuildWithHost(uri, KINOKINO_HOST)
    }

    fun buildSearchUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return KINOPOISK_HOME_URL

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }

        if (trimmed.contains("kinopoisk.ru", ignoreCase = true) ||
            trimmed.contains("kinokino.red", ignoreCase = true)
        ) {
            return "https://$trimmed"
        }

        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return "https://www.kinopoisk.ru/index.php?kp_query=$encoded"
    }

    fun extractDisplayDomain(rawUrl: String): String {
        val host = parseUri(rawUrl)?.host?.removePrefix("www.") ?: return KINOPOISK_HOST
        return host
    }

    private fun parseUri(rawUrl: String): URI? = runCatching {
        URI(rawUrl.trim())
    }.getOrNull()

    private fun rebuildWithHost(uri: URI, targetHost: String): String {
        val path = uri.rawPath.orEmpty().ifEmpty { "/" }
        val query = uri.rawQuery?.let { "?$it" }.orEmpty()
        val fragment = uri.rawFragment?.let { "#$it" }.orEmpty()
        return "https://$targetHost$path$query$fragment"
    }
}
