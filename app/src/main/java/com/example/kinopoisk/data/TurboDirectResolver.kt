package com.example.kinopoisk.data

import android.util.Base64
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.util.concurrent.TimeUnit

data class ResolvedDirectMp4(
    val mp4Url: String,
    val quality: Int,
    val audioName: String,
    val availableQualities: Map<Int, String>
)

/**
 * Resolves direct, ad-free MP4 stream URLs from Turbo via Kinobox mirrors
 * using an iPad Safari User-Agent (avoids HTTP 403 returned to desktop Chrome UA without Sec-CH-UA).
 * Used for offline downloads and direct MP4 playback.
 */
object TurboDirectResolver {

    const val IPAD_SAFARI_UA =
        "Mozilla/5.0 (iPad; CPU OS 9_3_5 like Mac OS X) AppleWebKit/601.1.46 (KHTML, like Gecko) Version/9.0 Mobile/13G36 Safari/601.1"

    private val client: OkHttpClient by lazy {
        OkHttpClient.Builder()
            .connectTimeout(10, TimeUnit.SECONDS)
            .readTimeout(15, TimeUnit.SECONDS)
            .followRedirects(true)
            .build()
    }

    private val mirrorOrigins = listOf(
        "https://brogiro.lat",
        "https://gimobrimo.lat"
    )

    suspend fun resolveDirectMp4(kpId: String, preferredQuality: Int = 720): ResolvedDirectMp4? =
        withContext(Dispatchers.IO) {
            val cleanId = kpId.trim()
            if (!cleanId.matches(Regex("^\\d+$"))) return@withContext null

            val resolvedOrigins = buildList {
                listOf("https://kinokino.red/film/$cleanId/", "https://www.sspoisk.ru/film/$cleanId/").forEach { entry ->
                    runCatching {
                        val req = Request.Builder()
                            .url(entry)
                            .header("User-Agent", IPAD_SAFARI_UA)
                            .build()
                        client.newCall(req).execute().use { resp ->
                            val finalUrl = resp.request.url
                            val origin = "${finalUrl.scheme}://${finalUrl.host}"
                            if (origin.startsWith("https://")) add(origin)
                        }
                    }
                }
                addAll(mirrorOrigins)
            }.distinct()

            for (origin in resolvedOrigins) {
                val turboUrl = fetchTurboIframeUrl(origin, cleanId) ?: continue
                val html = fetchText(turboUrl, "$origin/") ?: continue
                val parsed = parseTurboMp4FromHtml(html, preferredQuality)
                if (parsed != null) return@withContext parsed
            }
            null
        }

    suspend fun probeMirrorLatency(mirror: PlayerMirror): Long? = withContext(Dispatchers.IO) {
        val started = System.currentTimeMillis()
        runCatching {
            val req = Request.Builder()
                .url("https://${mirror.host}/film/258687/")
                .header("User-Agent", IPAD_SAFARI_UA)
                .build()
            client.newCall(req).execute().use { resp ->
                if (resp.code in 200..399) {
                    (System.currentTimeMillis() - started).coerceAtLeast(15L)
                } else null
            }
        }.getOrNull()
    }

    private fun fetchTurboIframeUrl(origin: String, kpId: String): String? {
        val apiUrl = "$origin/kinobox/index.php?kinopoisk=$kpId"
        val body = fetchText(apiUrl, "$origin/watch?id=$kpId", accept = "application/json") ?: return null
        val json = runCatching { JSONObject(body) }.getOrNull() ?: return null
        val arr = json.optJSONArray("data") ?: return null
        for (i in 0 until arr.length()) {
            val item = arr.optJSONObject(i) ?: continue
            val type = item.optString("type").uppercase()
            if (type == "TURBO") {
                val raw = item.optString("iframeUrl").trim()
                if (raw.isNotEmpty()) {
                    return if (raw.startsWith("//")) "https:$raw" else raw
                }
            }
        }
        return null
    }

    private fun fetchText(url: String, referer: String, accept: String = "text/html,*/*"): String? {
        return runCatching {
            val req = Request.Builder()
                .url(url)
                .header("User-Agent", IPAD_SAFARI_UA)
                .header("Accept", accept)
                .header("Referer", referer)
                .build()
            client.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return@use null
                resp.body.string()
            }
        }.getOrNull()
    }

    internal fun parseTurboMp4FromHtml(html: String, preferredQuality: Int = 720): ResolvedDirectMp4? {
        val match = Regex("""new\s+Player\s*\(\s*["']([^"']+)["']""").find(html) ?: return null
        val raw = match.groupValues[1]
        val eyjIdx = raw.indexOf("eyJ")
        if (eyjIdx < 0) return null

        val cleaned = raw.substring(eyjIdx)
            .replace(Regex("//[A-Za-z0-9+/]{4,24}=+"), "")
            .replace(Regex("\\s+"), "")
        val decodedBytes = runCatching { Base64.decode(cleaned, Base64.DEFAULT) }.getOrNull() ?: return null
        val root = runCatching { JSONObject(String(decodedBytes, Charsets.UTF_8)) }.getOrNull() ?: return null
        val fileVal = root.opt("file") ?: return null

        val dubs = mutableListOf<Pair<String, Map<Int, String>>>()
        when (fileVal) {
            is String -> {
                val mp4s = extractMp4Map(fileVal)
                if (mp4s.isNotEmpty()) dubs.add("Основная" to mp4s)
            }
            is JSONArray -> {
                val first = fileVal.optJSONObject(0)
                if (first != null && first.optJSONArray("folder") != null) {
                    // Series: pick Season 1 Episode 1 dubs
                    val ep0 = first.optJSONArray("folder")?.optJSONObject(0)
                    val epDubs = ep0?.optJSONArray("folder")
                    if (epDubs != null) {
                        for (i in 0 until epDubs.length()) {
                            val d = epDubs.optJSONObject(i) ?: continue
                            val mp4s = extractMp4Map(d.optString("file"))
                            if (mp4s.isNotEmpty()) dubs.add(d.optString("title", "Основная") to mp4s)
                        }
                    } else if (ep0 != null) {
                        val mp4s = extractMp4Map(ep0.optString("file"))
                        if (mp4s.isNotEmpty()) dubs.add("Основная" to mp4s)
                    }
                } else {
                    for (i in 0 until fileVal.length()) {
                        val d = fileVal.optJSONObject(i) ?: continue
                        val mp4s = extractMp4Map(d.optString("file"))
                        if (mp4s.isNotEmpty()) dubs.add(d.optString("title", "Основная") to mp4s)
                    }
                }
            }
        }

        val (audioName, mp4Map) = dubs.firstOrNull() ?: return null
        val sortedKeys = mp4Map.keys.sorted()
        val chosenQuality = when {
            mp4Map.containsKey(preferredQuality) -> preferredQuality
            else -> sortedKeys.lastOrNull { it <= preferredQuality } ?: sortedKeys.first()
        }
        val mp4Url = mp4Map[chosenQuality] ?: return null
        return ResolvedDirectMp4(
            mp4Url = mp4Url,
            quality = chosenQuality,
            audioName = audioName,
            availableQualities = mp4Map
        )
    }

    internal fun extractMp4Map(fileStr: String): Map<Int, String> {
        if (fileStr.isBlank()) return emptyMap()
        val unescaped = fileStr.replace("\\/", "/")
        val result = linkedMapOf<Int, String>()
        Regex("""\[(\d{3,4})p]((?:https?:)?//[^\s,"'<>\]]+\.mp4[^\s,"'<>\]]*)""", RegexOption.IGNORE_CASE)
            .findAll(unescaped)
            .forEach { m ->
                val q = m.groupValues[1].toIntOrNull() ?: return@forEach
                val rawUrl = m.groupValues[2]
                val url = if (rawUrl.startsWith("//")) "https:$rawUrl" else rawUrl
                result[q] = url
            }
        return result
    }
}
