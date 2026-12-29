package com.example.kinopoisk.domain

import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.net.URI
import java.net.URLEncoder
import java.nio.charset.StandardCharsets

enum class MediaType {
    FILM,
    SERIES,
}

sealed interface UrlInterceptionResult {
    data object Allow : UrlInterceptionResult

    data class RedirectToPlayer(
        val watchUrl: String,
        val originalUrl: String,
        val mediaType: MediaType,
        val mediaId: String?,
    ) : UrlInterceptionResult

    data class ExternalScheme(val url: String) : UrlInterceptionResult
}

/**
 * Inspects URLs loaded in the integrated browser and rewrites Kinopoisk movie/series
 * pages to [KINOKINO_HOST] for direct playback.
 */
class KinopoiskUrlInterceptor(
    private val dispatcher: CoroutineDispatcher = Dispatchers.Default,
) {

    /**
     * Asynchronously parses and classifies [rawUrl] on [dispatcher].
     */
    suspend fun inspectUrl(rawUrl: String): UrlInterceptionResult = withContext(dispatcher) {
        evaluateUrl(rawUrl)
    }

    /**
     * Synchronously parses and classifies [rawUrl] for immediate WebView interception decisions.
     */
    fun evaluateUrl(rawUrl: String): UrlInterceptionResult {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return UrlInterceptionResult.Allow

        val uri = runCatching { URI(trimmed) }.getOrNull() ?: return UrlInterceptionResult.Allow
        val scheme = uri.scheme?.lowercase()

        if (scheme != null && scheme !in ALLOWED_SCHEMES) {
            return UrlInterceptionResult.ExternalScheme(trimmed)
        }

        val host = uri.host?.lowercase() ?: return UrlInterceptionResult.Allow
        if (!isKinopoiskHost(host)) {
            return UrlInterceptionResult.Allow
        }

        val rawPath = uri.rawPath ?: return UrlInterceptionResult.Allow
        val mediaMatch = MEDIA_PATH_REGEX.find(rawPath) ?: return UrlInterceptionResult.Allow

        val mediaType = when (mediaMatch.groupValues[1].lowercase()) {
            "series" -> MediaType.SERIES
            else -> MediaType.FILM
        }
        val mediaId = mediaMatch.groupValues.getOrNull(2)?.takeIf { it.isNotBlank() }

        val watchUrl = buildRewrittenUrl(uri)
        return UrlInterceptionResult.RedirectToPlayer(
            watchUrl = watchUrl,
            originalUrl = trimmed,
            mediaType = mediaType,
            mediaId = mediaId,
        )
    }

    /**
     * Converts user input from the search bar into either a normalized URL or a Kinopoisk search URL.
     */
    fun buildSearchOrDirectUrl(input: String): String {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return KINOPOISK_HOME_URL

        if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            return trimmed
        }

        val looksLikeDomain = !trimmed.contains(' ') &&
            (trimmed.contains("kinopoisk.ru", ignoreCase = true) ||
                trimmed.contains("kinokino.red", ignoreCase = true))

        if (looksLikeDomain) {
            return "https://$trimmed"
        }

        val encoded = URLEncoder.encode(trimmed, StandardCharsets.UTF_8.name())
        return "$KINOPOISK_SEARCH_BASE_URL$encoded"
    }

    fun isKinokinoHost(url: String): Boolean {
        val host = runCatching { URI(url).host?.lowercase() }.getOrNull() ?: return false
        return host == KINOKINO_HOST || host.endsWith(".$KINOKINO_HOST")
    }

    private fun isKinopoiskHost(host: String): Boolean {
        return host == KINOPOISK_HOST || host.endsWith(".$KINOPOISK_HOST")
    }

    private fun buildRewrittenUrl(original: URI): String {
        val path = original.rawPath.orEmpty().ifEmpty { "/" }
        val query = original.rawQuery?.let { "?$it" }.orEmpty()
        val fragment = original.rawFragment?.let { "#$it" }.orEmpty()
        return "https://$KINOKINO_HOST$path$query$fragment"
    }

    companion object {
        const val KINOPOISK_HOME_URL = "https://www.kinopoisk.ru/"
        const val KINOPOISK_SEARCH_BASE_URL = "https://www.kinopoisk.ru/index.php?kp_query="
        const val KINOPOISK_HOST = "kinopoisk.ru"
        const val KINOKINO_HOST = "kinokino.red"

        private val ALLOWED_SCHEMES = setOf("http", "https", "about", "blob", "data")
        private val MEDIA_PATH_REGEX = Regex(
            pattern = "/(film|series)(?:/(\\d+))?(?:/|$)",
            option = RegexOption.IGNORE_CASE,
        )
    }
}
