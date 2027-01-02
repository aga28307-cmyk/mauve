package com.example.kinopoisk.data

import android.content.Context
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

/**
 * Persistent lightweight local store for v1.8.0 features:
 * - Per-episode series tracker (`SxxExx`, #23)
 * - Personal timecode notes with spoiler shields (#24)
 * - LAN Handoff PC pairing config (#14 / #84)
 */
class SeriesAndNotesStore(context: Context) {
    private val prefs = context.applicationContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )
    private val listAdapter = moshi.adapter<List<Map<String, Any?>>>(
        Types.newParameterizedType(
            List::class.java,
            Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
        )
    )

    fun loadSeriesProgress(): Map<String, SeriesProgressState> {
        val raw = prefs.getString(KEY_SERIES_PROGRESS, null) ?: return emptyMap()
        return runCatching {
            val map = mapAdapter.fromJson(raw) ?: return emptyMap()
            val out = LinkedHashMap<String, SeriesProgressState>()
            for ((kpId, value) in map) {
                val entry = value as? Map<*, *> ?: continue
                val seasonCount = ((entry["seasonCount"] as? Number)?.toInt() ?: 1).coerceIn(1, 30)
                val episodesPerSeason = ((entry["episodesPerSeason"] as? Number)?.toInt() ?: 10).coerceIn(1, 60)
                val currentSeason = ((entry["currentSeason"] as? Number)?.toInt() ?: 1).coerceIn(1, seasonCount)
                val watched = (entry["watchedEpisodes"] as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                    ?.toSet()
                    .orEmpty()
                out[kpId] = SeriesProgressState(
                    kpId = kpId,
                    seasonCount = seasonCount,
                    episodesPerSeason = episodesPerSeason,
                    watchedEpisodes = watched,
                    currentSeason = currentSeason
                )
            }
            out
        }.getOrDefault(emptyMap())
    }

    fun saveSeriesProgress(progressMap: Map<String, SeriesProgressState>) {
        val serialized = LinkedHashMap<String, Any?>()
        progressMap.forEach { (kpId, state) ->
            serialized[kpId] = mapOf(
                "seasonCount" to state.seasonCount,
                "episodesPerSeason" to state.episodesPerSeason,
                "currentSeason" to state.currentSeason,
                "watchedEpisodes" to state.watchedEpisodes.sorted()
            )
        }
        prefs.edit().putString(KEY_SERIES_PROGRESS, mapAdapter.toJson(serialized)).apply()
    }

    fun loadTimecodeNotes(): Map<String, List<MovieTimecodeNote>> {
        val raw = prefs.getString(KEY_TIMECODE_NOTES, null) ?: return emptyMap()
        return runCatching {
            val list = listAdapter.fromJson(raw) ?: return emptyMap()
            val grouped = LinkedHashMap<String, MutableList<MovieTimecodeNote>>()
            for (entry in list) {
                val id = (entry["id"] as? String)?.takeIf(String::isNotBlank) ?: continue
                val kpId = (entry["kpId"] as? String)?.takeIf(String::isNotBlank) ?: continue
                val text = (entry["text"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: continue
                val pos = ((entry["positionSeconds"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
                val isSpoiler = entry["isSpoiler"] as? Boolean ?: false
                val createdAt = (entry["createdAtEpochMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
                grouped.getOrPut(kpId) { mutableListOf() }.add(
                    MovieTimecodeNote(
                        id = id,
                        kpId = kpId,
                        positionSeconds = pos,
                        text = text,
                        isSpoiler = isSpoiler,
                        createdAtEpochMs = createdAt
                    )
                )
            }
            grouped.mapValues { (_, notes) -> notes.sortedBy { it.positionSeconds } }
        }.getOrDefault(emptyMap())
    }

    fun saveTimecodeNotes(notesByMovie: Map<String, List<MovieTimecodeNote>>) {
        val flat = notesByMovie.values.flatten().map { note ->
            mapOf<String, Any?>(
                "id" to note.id,
                "kpId" to note.kpId,
                "positionSeconds" to note.positionSeconds,
                "text" to note.text,
                "isSpoiler" to note.isSpoiler,
                "createdAtEpochMs" to note.createdAtEpochMs
            )
        }
        prefs.edit().putString(KEY_TIMECODE_NOTES, listAdapter.toJson(flat)).apply()
    }

    fun loadHandoffConfig(): HandoffConfig {
        return HandoffConfig(
            host = prefs.getString(KEY_HANDOFF_HOST, "").orEmpty(),
            pin = prefs.getString(KEY_HANDOFF_PIN, "").orEmpty()
        )
    }

    fun saveHandoffConfig(config: HandoffConfig) {
        prefs.edit()
            .putString(KEY_HANDOFF_HOST, config.host.trim())
            .putString(KEY_HANDOFF_PIN, config.pin.trim())
            .apply()
    }

    fun loadCollections(): List<MovieCollection> {
        val raw = prefs.getString(KEY_COLLECTIONS, null) ?: return emptyList()
        return runCatching {
            val list = listAdapter.fromJson(raw) ?: return emptyList()
            list.mapNotNull { entry ->
                val id = (entry["id"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                val name = (entry["name"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
                val emoji = (entry["emoji"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: "🎬"
                val kpIds = (entry["kpIds"] as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                    ?.distinct()
                    .orEmpty()
                val createdAt = (entry["createdAtEpochMs"] as? Number)?.toLong() ?: System.currentTimeMillis()
                MovieCollection(
                    id = id,
                    name = name,
                    emoji = emoji,
                    kpIds = kpIds,
                    createdAtEpochMs = createdAt
                )
            }
        }.getOrDefault(emptyList())
    }

    fun saveCollections(collections: List<MovieCollection>) {
        val serialized = collections.map { col ->
            mapOf<String, Any?>(
                "id" to col.id,
                "name" to col.name,
                "emoji" to col.emoji,
                "kpIds" to col.kpIds.distinct(),
                "createdAtEpochMs" to col.createdAtEpochMs
            )
        }
        prefs.edit().putString(KEY_COLLECTIONS, listAdapter.toJson(serialized)).apply()
    }

    companion object {
        private const val PREFS_NAME = "mauve_series_notes_v1"
        private const val KEY_SERIES_PROGRESS = "series_progress_json"
        private const val KEY_TIMECODE_NOTES = "timecode_notes_json"
        private const val KEY_COLLECTIONS = "collections_json"
        private const val KEY_HANDOFF_HOST = "handoff_pc_host"
        private const val KEY_HANDOFF_PIN = "handoff_pc_pin"
    }
}
