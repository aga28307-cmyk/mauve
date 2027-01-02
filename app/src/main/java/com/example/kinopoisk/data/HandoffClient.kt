package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.net.URI
import java.util.concurrent.TimeUnit

/**
 * Seamless LAN Handoff client (#14 / #84) communicating with Mauve Windows PC
 * over local Wi-Fi using a 6-digit pairing PIN (`X-Mauve-Pin`).
 */
class HandoffClient(
    private val httpClient: OkHttpClient = OkHttpClient.Builder()
        .connectTimeout(4, TimeUnit.SECONDS)
        .readTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(6, TimeUnit.SECONDS)
        .callTimeout(8, TimeUnit.SECONDS)
        .build()
) {
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    fun normalizeBaseUrl(rawHost: String): String? {
        val trimmed = rawHost.trim().trimEnd('/')
        if (trimmed.isEmpty()) return null
        val withScheme = if (trimmed.startsWith("http://", ignoreCase = true) ||
            trimmed.startsWith("https://", ignoreCase = true)
        ) {
            trimmed
        } else {
            val hostWithPort = if (trimmed.contains(':')) trimmed else "$trimmed:4177"
            "http://$hostWithPort"
        }
        val uri = runCatching { URI(withScheme) }.getOrNull() ?: return null
        val host = uri.host?.lowercase().orEmpty()
        if (host.isBlank()) return null
        if (!isPrivateLanHost(host)) return null
        val port = if (uri.port > 0) ":${uri.port}" else ":4177"
        return "${uri.scheme.lowercase()}://$host$port"
    }

    suspend fun ping(config: HandoffConfig): Result<String> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = normalizeBaseUrl(config.host)
                ?: error("Укажите локальный IP компьютера (например, 192.168.1.15:4177)")
            val req = Request.Builder()
                .url("$baseUrl/api/handoff/ping")
                .header("X-Mauve-Pin", config.pin.trim())
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) error("Неверный PIN-код сопряжения")
                if (!resp.isSuccessful) error("Сервер ПК не отвечает (HTTP ${resp.code})")
                val json = mapAdapter.fromJson(resp.body.string())
                val device = (json?.get("deviceName") as? String)?.takeIf(String::isNotBlank) ?: "Mauve PC"
                val version = (json?.get("version") as? String)?.takeIf(String::isNotBlank) ?: ""
                if (version.isNotBlank()) "$device · v$version" else device
            }
        }
    }

    suspend fun pushToPc(config: HandoffConfig, payload: HandoffPayload): Result<Unit> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = normalizeBaseUrl(config.host)
                ?: error("Сначала укажите IP и PIN компьютера в боковом меню (Handoff)")
            val pin = config.pin.trim()
            if (pin.isBlank()) error("Укажите 6-значный PIN с экрана Mauve PC")

            val bodyJson = mapAdapter.toJson(
                mapOf(
                    "kpId" to payload.kpId,
                    "title" to payload.title,
                    "mediaType" to payload.mediaType.name,
                    "positionSeconds" to payload.positionSeconds,
                    "season" to payload.season,
                    "episode" to payload.episode,
                    "posterUrl" to payload.posterUrl,
                    "fromDevice" to payload.fromDevice,
                    "updatedAtEpochMs" to payload.updatedAtEpochMs
                )
            )
            val req = Request.Builder()
                .url("$baseUrl/api/handoff/push")
                .header("X-Mauve-Pin", pin)
                .post(bodyJson.toRequestBody("application/json; charset=utf-8".toMediaType()))
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) error("Неверный PIN-код Handoff")
                if (!resp.isSuccessful) error("Не удалось отправить на ПК (HTTP ${resp.code})")
            }
        }
    }

    suspend fun pullLatestFromPc(config: HandoffConfig): Result<HandoffPayload?> = withContext(Dispatchers.IO) {
        runCatching {
            val baseUrl = normalizeBaseUrl(config.host)
                ?: error("Сначала укажите IP и PIN компьютера в боковом меню (Handoff)")
            val pin = config.pin.trim()
            if (pin.isBlank()) error("Укажите 6-значный PIN с экрана Mauve PC")

            val req = Request.Builder()
                .url("$baseUrl/api/handoff/latest")
                .header("X-Mauve-Pin", pin)
                .get()
                .build()
            httpClient.newCall(req).execute().use { resp ->
                if (resp.code == 401 || resp.code == 403) error("Неверный PIN-код Handoff")
                if (!resp.isSuccessful) error("Не удалось получить состояние ПК (HTTP ${resp.code})")
                val root = mapAdapter.fromJson(resp.body.string()) ?: return@use null
                val item = root["handoff"] as? Map<*, *> ?: return@use null
                val kpId = (item["kpId"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@use null
                val title = (item["title"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: "Фильм #$kpId"
                val mt = if ((item["mediaType"] as? String).equals("SERIES", ignoreCase = true)) {
                    MediaType.SERIES
                } else {
                    MediaType.FILM
                }
                HandoffPayload(
                    kpId = kpId,
                    title = title,
                    mediaType = mt,
                    positionSeconds = ((item["positionSeconds"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L),
                    season = ((item["season"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    episode = ((item["episode"] as? Number)?.toInt() ?: 0).coerceAtLeast(0),
                    posterUrl = (item["posterUrl"] as? String).orEmpty(),
                    fromDevice = (item["fromDevice"] as? String)?.takeIf(String::isNotBlank) ?: "Mauve PC",
                    updatedAtEpochMs = (item["updatedAtEpochMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
                )
            }
        }
    }

    internal fun isPrivateLanHost(host: String): Boolean {
        if (host == "localhost" || host == "127.0.0.1" || host == "10.0.2.2" || host.endsWith(".local")) {
            return true
        }
        val parts = host.split('.')
        if (parts.size != 4) return false
        val nums = parts.map { it.toIntOrNull() ?: return false }
        if (nums.any { it !in 0..255 }) return false
        return when {
            nums[0] == 10 -> true
            nums[0] == 192 && nums[1] == 168 -> true
            nums[0] == 172 && nums[1] in 16..31 -> true
            nums[0] == 127 -> true
            else -> false
        }
    }
}
