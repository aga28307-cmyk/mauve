package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types

/**
 * Cross-platform portable library backup codec (#11):
 * - Schema v1 JSON is shared between Android and Windows PC (`pc-mauve`), enabling
 *   full offline migration of favorites, watched, liked, user ratings, wishlist, and playback progress.
 * - UTF-8 BOM CSV export opens cleanly in Microsoft Excel and Google Sheets.
 */
data class ParsedLibraryBackup(
    val schemaVersion: Int,
    val exportedAtEpochMs: Long,
    val favorites: List<CatalogMovie>,
    val liked: List<CatalogMovie>,
    val watched: List<CatalogMovie>,
    val userRatings: Map<String, Int>,
    val wishlistTitles: List<Pair<String, Boolean>>,
    val progressMap: Map<String, PlaybackProgress>,
    val seriesProgress: Map<String, SeriesProgressState> = emptyMap(),
    val timecodeNotes: Map<String, List<MovieTimecodeNote>> = emptyMap(),
    val collections: List<MovieCollection> = emptyList()
)

object LibraryBackupCodec {
    private const val SCHEMA_VERSION = 2

    private val moshi = Moshi.Builder().build()
    private val mapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    ).indent("  ")

    fun encodeJson(
        favorites: List<CatalogMovie>,
        liked: List<CatalogMovie>,
        watched: List<WatchedItem>,
        userRatings: Map<String, Int>,
        wishlist: List<WishlistItem>,
        progressMap: Map<String, PlaybackProgress>,
        seriesProgress: Map<String, SeriesProgressState> = emptyMap(),
        timecodeNotes: Map<String, List<MovieTimecodeNote>> = emptyMap(),
        collections: List<MovieCollection> = emptyList(),
        exportedAtEpochMs: Long = System.currentTimeMillis()
    ): String {
        val payload = linkedMapOf<String, Any?>(
            "app" to "Mauve",
            "schemaVersion" to SCHEMA_VERSION,
            "exportedAtEpochMs" to exportedAtEpochMs,
            "favorites" to favorites.map(::encodeMovie),
            "liked" to liked.map(::encodeMovie),
            "watched" to watched.map { encodeMovie(it.movie) },
            "userRatings" to userRatings,
            "wishlist" to wishlist.map { item ->
                mapOf(
                    "rawTitle" to item.rawTitle,
                    "completed" to item.isCompleted,
                    "kpId" to item.matchedMovie?.kpId.orEmpty()
                )
            },
            "progressMap" to progressMap.mapValues { (_, p) ->
                mapOf(
                    "kpId" to p.kpId,
                    "positionSeconds" to p.positionSeconds,
                    "durationSeconds" to p.durationSeconds,
                    "updatedAtEpochMs" to p.updatedAtEpochMs
                )
            },
            "seriesProgress" to seriesProgress.mapValues { (_, sp) ->
                mapOf(
                    "seasonCount" to sp.seasonCount,
                    "episodesPerSeason" to sp.episodesPerSeason,
                    "currentSeason" to sp.currentSeason,
                    "watchedEpisodes" to sp.watchedEpisodes.sorted()
                )
            },
            "timecodeNotes" to timecodeNotes.values.flatten().map { note ->
                mapOf(
                    "id" to note.id,
                    "kpId" to note.kpId,
                    "positionSeconds" to note.positionSeconds,
                    "text" to note.text,
                    "isSpoiler" to note.isSpoiler,
                    "createdAtEpochMs" to note.createdAtEpochMs
                )
            },
            "collections" to collections.map { col ->
                mapOf(
                    "id" to col.id,
                    "name" to col.name,
                    "emoji" to col.emoji,
                    "kpIds" to col.kpIds.distinct(),
                    "createdAtEpochMs" to col.createdAtEpochMs
                )
            }
        )
        return mapAdapter.toJson(payload)
    }

    fun decodeJson(rawJson: String): Result<ParsedLibraryBackup> = runCatching {
        val root = mapAdapter.fromJson(rawJson.trim())
            ?: error("Пустой или повреждённый файл резервной копии.")
        val version = (root["schemaVersion"] as? Number)?.toInt() ?: 1
        val exportedAt = (root["exportedAtEpochMs"] as? Number)?.toLong() ?: 0L

        val favorites = decodeMovieList(root["favorites"])
        val liked = decodeMovieList(root["liked"])
        val watched = decodeMovieList(root["watched"])

        val ratingsRaw = root["userRatings"] as? Map<*, *>
        val ratings = LinkedHashMap<String, Int>()
        ratingsRaw?.forEach { (k, v) ->
            val id = (k as? String)?.trim().orEmpty()
            val score = (v as? Number)?.toInt()
            if (id.isNotEmpty() && score != null && score in 1..10) {
                ratings[id] = score
            }
        }

        val wishlistRaw = root["wishlist"] as? List<*>
        val wishlist = wishlistRaw?.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            val rawTitle = (m["rawTitle"] as? String)?.trim()?.takeIf(String::isNotBlank)
                ?: return@mapNotNull null
            val completed = m["completed"] as? Boolean ?: false
            rawTitle to completed
        }.orEmpty()

        val progressRaw = root["progressMap"] as? Map<*, *>
        val progress = LinkedHashMap<String, PlaybackProgress>()
        progressRaw?.forEach { (k, v) ->
            val id = (k as? String)?.trim().orEmpty()
            val pm = v as? Map<*, *> ?: return@forEach
            val pos = (pm["positionSeconds"] as? Number)?.toLong() ?: 0L
            val dur = (pm["durationSeconds"] as? Number)?.toLong() ?: 0L
            val upd = (pm["updatedAtEpochMs"] as? Number)?.toLong() ?: exportedAt
            if (id.isNotEmpty() && pos > 0L) {
                progress[id] = PlaybackProgress(
                    kpId = id,
                    positionSeconds = pos,
                    durationSeconds = dur,
                    updatedAtEpochMs = upd
                )
            }
        }

        val seriesRaw = root["seriesProgress"] as? Map<*, *>
        val seriesProgress = LinkedHashMap<String, SeriesProgressState>()
        seriesRaw?.forEach { (k, v) ->
            val id = (k as? String)?.trim().orEmpty()
            val sm = v as? Map<*, *> ?: return@forEach
            if (id.isNotEmpty()) {
                val seasonCount = ((sm["seasonCount"] as? Number)?.toInt() ?: 1).coerceIn(1, 30)
                val eps = ((sm["episodesPerSeason"] as? Number)?.toInt() ?: 10).coerceIn(1, 60)
                val curSeason = ((sm["currentSeason"] as? Number)?.toInt() ?: 1).coerceIn(1, seasonCount)
                val watchedEps = (sm["watchedEpisodes"] as? List<*>)
                    ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                    ?.toSet()
                    .orEmpty()
                seriesProgress[id] = SeriesProgressState(
                    kpId = id,
                    seasonCount = seasonCount,
                    episodesPerSeason = eps,
                    watchedEpisodes = watchedEps,
                    currentSeason = curSeason
                )
            }
        }

        val notesRaw = root["timecodeNotes"] as? List<*>
        val timecodeNotes = LinkedHashMap<String, MutableList<MovieTimecodeNote>>()
        notesRaw?.forEach { entry ->
            val nm = entry as? Map<*, *> ?: return@forEach
            val id = (nm["id"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@forEach
            val kpId = (nm["kpId"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@forEach
            val text = (nm["text"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@forEach
            val pos = ((nm["positionSeconds"] as? Number)?.toLong() ?: 0L).coerceAtLeast(0L)
            val spoiler = nm["isSpoiler"] as? Boolean ?: false
            val createdAt = (nm["createdAtEpochMs"] as? Number)?.toLong() ?: exportedAt
            timecodeNotes.getOrPut(kpId) { mutableListOf() }.add(
                MovieTimecodeNote(
                    id = id,
                    kpId = kpId,
                    positionSeconds = pos,
                    text = text,
                    isSpoiler = spoiler,
                    createdAtEpochMs = createdAt
                )
            )
        }

        val collectionsRaw = root["collections"] as? List<*>
        val collections = collectionsRaw?.mapNotNull { entry ->
            val cm = entry as? Map<*, *> ?: return@mapNotNull null
            val id = (cm["id"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val name = (cm["name"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val emoji = (cm["emoji"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: "🎬"
            val kpIds = (cm["kpIds"] as? List<*>)
                ?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
                ?.distinct()
                .orEmpty()
            val createdAt = (cm["createdAtEpochMs"] as? Number)?.toLong() ?: exportedAt
            MovieCollection(id = id, name = name, emoji = emoji, kpIds = kpIds, createdAtEpochMs = createdAt)
        }.orEmpty()

        ParsedLibraryBackup(
            schemaVersion = version,
            exportedAtEpochMs = exportedAt,
            favorites = favorites,
            liked = liked,
            watched = watched,
            userRatings = ratings,
            wishlistTitles = wishlist,
            progressMap = progress,
            seriesProgress = seriesProgress,
            timecodeNotes = timecodeNotes.mapValues { (_, list) -> list.sortedBy { it.positionSeconds } },
            collections = collections
        )
    }

    fun encodeCsv(
        favorites: List<CatalogMovie>,
        liked: List<CatalogMovie>,
        watched: List<WatchedItem>,
        userRatings: Map<String, Int>,
        wishlist: List<WishlistItem>
    ): String {
        val sb = StringBuilder()
        // UTF-8 BOM for Microsoft Excel compatibility with Cyrillic
        sb.append('\uFEFF')
        sb.append("Категория,kpId,Название,Оригинал,Год,Тип,Рейтинг КП,Личная оценка,Жанры,Статус\r\n")

        val favIds = favorites.mapTo(HashSet()) { it.kpId }
        val likedIds = liked.mapTo(HashSet()) { it.kpId }
        val watchedIds = watched.mapTo(HashSet()) { it.movie.kpId }
        val combined = LinkedHashMap<String, CatalogMovie>()
        watched.forEach { combined[it.movie.kpId] = it.movie }
        favorites.forEach { combined.putIfAbsent(it.kpId, it) }
        liked.forEach { combined.putIfAbsent(it.kpId, it) }

        for (movie in combined.values) {
            val statusParts = buildList {
                if (movie.kpId in watchedIds) add("Просмотрено")
                if (movie.kpId in favIds) add("Избранное")
                if (movie.kpId in likedIds) add("Нравится")
            }
            sb.append(
                listOf(
                    "Библиотека",
                    movie.kpId,
                    movie.title,
                    movie.originalTitle,
                    if (movie.year > 0) movie.year.toString() else "",
                    if (movie.mediaType == MediaType.SERIES) "Сериал" else "Фильм",
                    movie.formattedRating,
                    userRatings[movie.kpId]?.toString().orEmpty(),
                    movie.genres.joinToString("; "),
                    statusParts.joinToString(" · ")
                ).joinToString(",") { csvCell(it) }
            ).append("\r\n")
        }

        for (item in wishlist) {
            val m = item.matchedMovie
            sb.append(
                listOf(
                    "Список желаний",
                    m?.kpId.orEmpty(),
                    m?.title ?: item.rawTitle,
                    m?.originalTitle.orEmpty(),
                    m?.year?.takeIf { it > 0 }?.toString().orEmpty(),
                    if (m?.mediaType == MediaType.SERIES) "Сериал" else "Фильм",
                    m?.formattedRating.orEmpty(),
                    m?.kpId?.let { userRatings[it]?.toString() }.orEmpty(),
                    m?.genres?.joinToString("; ").orEmpty(),
                    if (item.isCompleted) "Выполнено" else "В планах"
                ).joinToString(",") { csvCell(it) }
            ).append("\r\n")
        }
        return sb.toString()
    }

    private fun csvCell(raw: String): String {
        val clean = raw.replace("\r\n", " ").replace("\n", " ")
        return if (clean.contains(',') || clean.contains('"') || clean.contains(';')) {
            "\"${clean.replace("\"", "\"\"")}\""
        } else {
            clean
        }
    }

    private fun encodeMovie(m: CatalogMovie): Map<String, Any?> = mapOf(
        "kpId" to m.kpId,
        "title" to m.title,
        "originalTitle" to m.originalTitle,
        "year" to m.year,
        "ratingKp" to m.ratingKp,
        "mediaType" to m.mediaType.name,
        "genres" to m.genres,
        "country" to m.country,
        "duration" to m.duration,
        "posterUrl" to m.posterUrl
    )

    private fun decodeMovieList(raw: Any?): List<CatalogMovie> {
        val list = raw as? List<*> ?: return emptyList()
        return list.mapNotNull { entry ->
            val m = entry as? Map<*, *> ?: return@mapNotNull null
            val kpId = (m["kpId"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val title = (m["title"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            val mt = (m["mediaType"] as? String)?.let {
                runCatching { MediaType.valueOf(it) }.getOrNull()
            } ?: MediaType.FILM
            val genres = (m["genres"] as? List<*>)?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }.orEmpty()
            CatalogMovie(
                kpId = kpId,
                title = title,
                originalTitle = (m["originalTitle"] as? String)?.trim().orEmpty(),
                year = (m["year"] as? Number)?.toInt() ?: 0,
                ratingKp = (m["ratingKp"] as? Number)?.toDouble()?.takeIf { !it.isNaN() } ?: 0.0,
                mediaType = mt,
                genres = genres,
                country = (m["country"] as? String)?.trim().orEmpty(),
                duration = (m["duration"] as? String)?.trim().orEmpty(),
                posterUrl = (m["posterUrl"] as? String)?.trim().orEmpty().ifBlank { CatalogMovie.defaultPosterUrl(kpId) }
            )
        }
    }
}
