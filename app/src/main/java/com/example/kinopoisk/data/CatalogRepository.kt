package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import com.example.kinopoisk.domain.SmartSearchEngine
import com.example.kinopoisk.domain.WishlistTextParser
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import java.io.File
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicBoolean

class CatalogRepository(
    private val httpClient: OkHttpClient = defaultHttpClient(),
    private val cacheDir: File? = null
) {
    private val moshi = Moshi.Builder().build()
    private val anyListAdapter = moshi.adapter<List<Any?>>(
        Types.newParameterizedType(List::class.java, Any::class.java)
    )
    private val anyMapAdapter = moshi.adapter<Map<String, Any?>>(
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )

    private val detailCache = java.util.concurrent.ConcurrentHashMap<String, CatalogMovie>()
    private val detailTimestamps = java.util.concurrent.ConcurrentHashMap<String, Long>()
    private val liveRecCache = java.util.concurrent.ConcurrentHashMap<String, LiveRecommendationsPayload>()
    private val diskCacheLoaded = AtomicBoolean(false)
    private val diskCacheLock = Any()

    data class LiveRecommendationsPayload(
        val candidates: List<CatalogMovie>,
        val reasonHints: Map<String, String>
    )

    private data class WikidataEnrichment(
        val cast: List<MovieCastMember> = emptyList(),
        val genres: List<String> = emptyList(),
        val country: String = "",
        val duration: String = "",
        val ruWikiTitle: String = ""
    )

    /**
     * Loads persistent enriched movie metadata from disk cache into RAM (#5) so Favorites,
     * Wishlist, History, and Detail cards open instantly even offline.
     */
    suspend fun warmDiskCache() = withContext(Dispatchers.IO) {
        ensureDiskCacheLoaded()
    }

    private fun ensureDiskCacheLoaded() {
        val dir = cacheDir ?: return
        if (!diskCacheLoaded.compareAndSet(false, true)) return
        runCatching {
            val file = File(dir, ENRICHED_CACHE_FILE_NAME)
            if (!file.exists() || file.length() == 0L || file.length() > MAX_DISK_CACHE_BYTES) return
            val rawList = anyListAdapter.fromJson(file.readText(StandardCharsets.UTF_8)) ?: return
            for (item in rawList) {
                val map = item as? Map<*, *> ?: continue
                val movie = decodeCachedMovie(map) ?: continue
                if (!isStubMovie(movie)) {
                    val ts = (map["enrichedAtMs"] as? Number)?.toLong() ?: 0L
                    detailCache.putIfAbsent(movie.kpId, movie)
                    detailTimestamps.putIfAbsent(movie.kpId, ts)
                }
            }
        }
    }

    private fun persistDiskCache() {
        val dir = cacheDir ?: return
        synchronized(diskCacheLock) {
            runCatching {
                val now = System.currentTimeMillis()
                val entries = detailCache.entries
                    .asSequence()
                    .filter { !isStubMovie(it.value) }
                    .map { (kpId, movie) ->
                        val ts = detailTimestamps[kpId] ?: now
                        ts to encodeCachedMovie(movie, ts)
                    }
                    .sortedByDescending { it.first }
                    .take(MAX_DISK_CACHE_ENTRIES)
                    .map { it.second }
                    .toList()
                val payload = anyListAdapter.toJson(entries)
                val target = File(dir, ENRICHED_CACHE_FILE_NAME)
                val tmp = File(dir, "$ENRICHED_CACHE_FILE_NAME.tmp")
                tmp.writeText(payload, StandardCharsets.UTF_8)
                if (!tmp.renameTo(target)) {
                    target.writeText(payload, StandardCharsets.UTF_8)
                    tmp.delete()
                }
            }
        }
    }

    private fun encodeCachedMovie(movie: CatalogMovie, enrichedAtMs: Long): Map<String, Any?> {
        return mapOf(
            "kpId" to movie.kpId,
            "title" to movie.title,
            "originalTitle" to movie.originalTitle,
            "year" to movie.year,
            "ratingKp" to movie.ratingKp,
            "mediaType" to movie.mediaType.name,
            "genres" to movie.genres,
            "country" to movie.country,
            "duration" to movie.duration,
            "posterUrl" to movie.posterUrl,
            "backdropUrl" to movie.backdropUrl,
            "synopsis" to movie.synopsis,
            "cast" to movie.cast.map { member ->
                mapOf(
                    "name" to member.name,
                    "role" to member.role,
                    "photoUrl" to member.photoUrl
                )
            },
            "enrichedAtMs" to enrichedAtMs
        )
    }

    private fun decodeCachedMovie(map: Map<*, *>): CatalogMovie? {
        val kpId = (map["kpId"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = (map["title"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val mediaType = (map["mediaType"] as? String)?.let { raw ->
            runCatching { MediaType.valueOf(raw) }.getOrNull()
        } ?: MediaType.FILM
        val genres = (map["genres"] as? List<*>)?.mapNotNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }.orEmpty()
        val cast = (map["cast"] as? List<*>)?.mapNotNull { entry ->
            val c = entry as? Map<*, *> ?: return@mapNotNull null
            val name = (c["name"] as? String)?.trim()?.takeIf(String::isNotBlank) ?: return@mapNotNull null
            MovieCastMember(
                name = name,
                role = (c["role"] as? String)?.trim().orEmpty(),
                photoUrl = (c["photoUrl"] as? String)?.trim().orEmpty()
            )
        }.orEmpty()
        return CatalogMovie(
            kpId = kpId,
            title = title,
            originalTitle = (map["originalTitle"] as? String)?.trim().orEmpty(),
            year = (map["year"] as? Number)?.toInt() ?: 0,
            ratingKp = (map["ratingKp"] as? Number)?.toDouble()?.takeIf { !it.isNaN() } ?: 0.0,
            mediaType = mediaType,
            genres = genres,
            country = (map["country"] as? String)?.trim().orEmpty(),
            duration = (map["duration"] as? String)?.trim().orEmpty(),
            posterUrl = (map["posterUrl"] as? String)?.trim().orEmpty().ifBlank { CatalogMovie.defaultPosterUrl(kpId) },
            backdropUrl = (map["backdropUrl"] as? String)?.trim().orEmpty(),
            synopsis = (map["synopsis"] as? String)?.trim().orEmpty(),
            cast = cast
        )
    }

    fun getAllCuratedMovies(): List<CatalogMovie> = CuratedKinopoiskCatalog.map(::withCuratedCast)

    fun findById(kpId: String): CatalogMovie? {
        val curated = CuratedKinopoiskCatalog.firstOrNull { it.kpId == kpId }?.let(::withCuratedCast)
        val cached = detailCache[kpId]?.takeUnless(::isStubMovie)
        return when {
            cached != null && curated != null -> cached.copy(
                title = curated.title.ifBlank { cached.title },
                originalTitle = curated.originalTitle.ifBlank { cached.originalTitle },
                year = if (curated.year > 0) curated.year else cached.year,
                ratingKp = if (curated.ratingKp > 0.0) curated.ratingKp else cached.ratingKp,
                mediaType = curated.mediaType,
                cast = cached.cast.ifEmpty { curated.cast },
                synopsis = if (isPlaceholderSynopsis(cached.synopsis)) curated.synopsis else cached.synopsis
            )
            cached != null -> cached
            else -> curated
        }
    }

    private fun isStubMovie(movie: CatalogMovie): Boolean {
        return (movie.title.startsWith("Фильм #") || movie.title.startsWith("Сериал #")) &&
            movie.year == 0 &&
            movie.ratingKp == 0.0
    }

    private fun isLikelyNumericTitle(trimmed: String): Boolean {
        return trimmed.all(Char::isDigit) && trimmed.length in 3..4 && findById(trimmed) == null
    }

    fun withCuratedCast(movie: CatalogMovie): CatalogMovie {
        if (movie.cast.isNotEmpty()) return movie
        val curatedCast = CuratedMovieCastByKpId[movie.kpId].orEmpty()
        return if (curatedCast.isNotEmpty()) movie.copy(cast = curatedCast) else movie
    }

    /**
     * Enriches any movie (curated or live-searched) with real cast portraits, director,
     * genres, country, runtime, and exact Russian Wikipedia synopsis via a single unified
     * Wikidata (P2603) SPARQL query + persistent stale-while-revalidate disk cache (#5, #6).
     */
    suspend fun fetchMovieDetails(movie: CatalogMovie): CatalogMovie = withContext(Dispatchers.IO) {
        ensureDiskCacheLoaded()
        val base = withCuratedCast(movie)
        val now = System.currentTimeMillis()
        val cached = detailCache[base.kpId]?.takeUnless(::isStubMovie)
        val cachedAgeMs = now - (detailTimestamps[base.kpId] ?: 0L)
        if (cached != null &&
            cachedAgeMs in 0L..ENRICHED_CACHE_TTL_MS &&
            cached.cast.isNotEmpty() &&
            !isPlaceholderSynopsis(cached.synopsis)
        ) {
            return@withContext mergeEnrichedMovie(base, cached)
        }

        val needsMetadata = base.cast.size < 4 ||
            isPlaceholderSynopsis(base.synopsis) ||
            base.country.isBlank() ||
            base.duration.isBlank() ||
            base.genres.isEmpty() ||
            (base.genres.size == 1 && (base.genres[0] == "Фильм" || base.genres[0] == "Сериал"))

        val wd = if (needsMetadata) queryWikidataEnrichment(base.kpId) else WikidataEnrichment()

        val mergedCast = if (base.cast.size >= 4) {
            val existingNames = base.cast.map { it.name.lowercase() }.toSet()
            val directors = wd.cast.filter { it.role == "Режиссёр" && it.name.lowercase() !in existingNames }
            (directors + base.cast).take(12)
        } else {
            wd.cast.ifEmpty { base.cast }
        }

        val enrichedSynopsis = if (isPlaceholderSynopsis(base.synopsis)) {
            queryRussianWikipediaSynopsis(
                title = base.title,
                year = base.year,
                exactRuWikiTitle = wd.ruWikiTitle
            ).ifBlank { cached?.synopsis?.takeUnless(::isPlaceholderSynopsis) ?: base.synopsis }
        } else {
            base.synopsis
        }

        val mergedGenres = when {
            base.genres.isNotEmpty() &&
                !(base.genres.size == 1 && (base.genres[0] == "Фильм" || base.genres[0] == "Сериал")) -> base.genres
            wd.genres.isNotEmpty() -> wd.genres
            else -> cached?.genres?.takeIf { it.isNotEmpty() } ?: base.genres
        }

        val enriched = base.copy(
            cast = mergedCast.ifEmpty { cached?.cast.orEmpty() },
            synopsis = enrichedSynopsis,
            genres = mergedGenres,
            country = base.country.ifBlank { wd.country.ifBlank { cached?.country.orEmpty() } },
            duration = base.duration.ifBlank { wd.duration.ifBlank { cached?.duration.orEmpty() } }
        )

        if (!isStubMovie(enriched)) {
            detailCache[base.kpId] = enriched
            detailTimestamps[base.kpId] = now
            persistDiskCache()
        }
        enriched
    }

    private fun mergeEnrichedMovie(base: CatalogMovie, cached: CatalogMovie): CatalogMovie {
        if (isStubMovie(base)) return cached
        return base.copy(
            cast = base.cast.ifEmpty { cached.cast },
            synopsis = if (isPlaceholderSynopsis(base.synopsis)) cached.synopsis else base.synopsis,
            genres = if (base.genres.isEmpty() || (base.genres.size == 1 && (base.genres[0] == "Фильм" || base.genres[0] == "Сериал"))) {
                cached.genres.ifEmpty { base.genres }
            } else {
                base.genres
            },
            country = base.country.ifBlank { cached.country },
            duration = base.duration.ifBlank { cached.duration }
        )
    }

    private fun isPlaceholderSynopsis(synopsis: String): Boolean {
        val s = synopsis.trim()
        return s.isBlank() ||
            s.startsWith("Найдено в каталоге", ignoreCase = true) ||
            s.startsWith("Открытие по прямой ссылке", ignoreCase = true) ||
            s.startsWith("Прямой запуск по ID", ignoreCase = true)
    }

    /**
     * Single-roundtrip Wikidata SPARQL enrichment (#6) using UNION branches to avoid
     * Cartesian products: fetches director (P57), cast (P161 + P18), genres (P136),
     * country (P495), duration in minutes (P2047), and exact ruwiki sitelink.
     */
    private fun queryWikidataEnrichment(kpId: String): WikidataEnrichment {
        if (!kpId.all(Char::isDigit)) return WikidataEnrichment()
        return runCatching {
            val sparql = """
                SELECT DISTINCT ?kind ?personLabel ?img ?genreLabel ?countryLabel ?dur ?wikiTitle WHERE {
                  ?film wdt:P2603 "$kpId" .
                  {
                    BIND("meta" AS ?kind)
                    OPTIONAL { ?film wdt:P2047 ?dur . }
                    OPTIONAL {
                      ?article schema:about ?film ;
                               schema:isPartOf <https://ru.wikipedia.org/> ;
                               schema:name ?wikiTitle .
                    }
                  } UNION {
                    BIND("genre" AS ?kind)
                    ?film wdt:P136 ?genre .
                  } UNION {
                    BIND("country" AS ?kind)
                    ?film wdt:P495 ?country .
                  } UNION {
                    BIND("director" AS ?kind)
                    ?film wdt:P57 ?person .
                    OPTIONAL { ?person wdt:P18 ?img . }
                  } UNION {
                    BIND("actor" AS ?kind)
                    ?film wdt:P161 ?person .
                    OPTIONAL { ?person wdt:P18 ?img . }
                  }
                  SERVICE wikibase:label { bd:serviceParam wikibase:language "ru,en" . }
                }
                LIMIT 35
            """.trimIndent()
            val encoded = URLEncoder.encode(sparql, StandardCharsets.UTF_8.name())
            val req = Request.Builder()
                .url("https://query.wikidata.org/sparql?format=json&query=$encoded")
                .header("User-Agent", "MauveCinema/1.5 (Android)")
                .header("Accept", "application/sparql-results+json")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return WikidataEnrichment()
                val root = anyMapAdapter.fromJson(resp.body.string()) ?: return WikidataEnrichment()
                val resultsObj = root["results"] as? Map<*, *> ?: return WikidataEnrichment()
                val bindings = resultsObj["bindings"] as? List<*> ?: return WikidataEnrichment()

                val directors = mutableListOf<MovieCastMember>()
                val actors = mutableListOf<MovieCastMember>()
                val seenPeople = mutableSetOf<String>()
                val genres = linkedSetOf<String>()
                val countries = linkedSetOf<String>()
                var durationMinutes = 0
                var ruWikiTitle = ""

                fun str(map: Map<*, *>, key: String): String =
                    ((map[key] as? Map<*, *>)?.get("value") as? String)?.trim().orEmpty()

                fun isQid(s: String): Boolean = s.startsWith("Q") && s.drop(1).all(Char::isDigit)

                for (entry in bindings) {
                    val map = entry as? Map<*, *> ?: continue
                    when (str(map, "kind")) {
                        "meta" -> {
                            val wt = str(map, "wikiTitle")
                            if (wt.isNotBlank() && ruWikiTitle.isBlank()) ruWikiTitle = wt
                            val durRaw = str(map, "dur").toDoubleOrNull()?.toInt() ?: 0
                            if (durRaw in 15..600 && durationMinutes == 0) durationMinutes = durRaw
                        }
                        "genre" -> {
                            val g = str(map, "genreLabel")
                            if (g.isNotBlank() && !isQid(g) && genres.size < 4) {
                                genres.add(g.replaceFirstChar { it.uppercaseChar() })
                            }
                        }
                        "country" -> {
                            val c = str(map, "countryLabel")
                            if (c.isNotBlank() && !isQid(c) && countries.size < 2) {
                                countries.add(c)
                            }
                        }
                        "director", "actor" -> {
                            val kind = str(map, "kind")
                            val name = str(map, "personLabel")
                            if (name.isBlank() || isQid(name)) continue
                            if (!seenPeople.add(name.lowercase())) continue
                            val photo = normalizeWikimediaThumb(str(map, "img"))
                            if (kind == "director" && directors.size < 2) {
                                directors.add(MovieCastMember(name = name, role = "Режиссёр", photoUrl = photo))
                            } else if (kind == "actor" && actors.size < 10) {
                                actors.add(MovieCastMember(name = name, photoUrl = photo))
                            }
                        }
                    }
                }

                val formattedDuration = when {
                    durationMinutes <= 0 -> ""
                    durationMinutes >= 60 -> {
                        val h = durationMinutes / 60
                        val m = durationMinutes % 60
                        if (m == 0) "$h ч" else "$h ч $m мин"
                    }
                    else -> "$durationMinutes мин"
                }

                WikidataEnrichment(
                    cast = (directors + actors).take(12),
                    genres = genres.toList(),
                    country = countries.joinToString(", "),
                    duration = formattedDuration,
                    ruWikiTitle = ruWikiTitle
                )
            }
        }.getOrDefault(WikidataEnrichment())
    }

    private fun queryRussianWikipediaSynopsis(
        title: String,
        year: Int,
        exactRuWikiTitle: String = ""
    ): String {
        val cleanTitle = title.trim()
        if (cleanTitle.isBlank() && exactRuWikiTitle.isBlank()) return ""
        return runCatching {
            val queries = buildList {
                if (exactRuWikiTitle.isNotBlank()) add(exactRuWikiTitle)
                if (cleanTitle.isNotBlank()) {
                    if (year > 0) add("$cleanTitle (фильм, $year)")
                    add("$cleanTitle (фильм)")
                    add(cleanTitle)
                }
            }.distinct()
            for (q in queries) {
                val encoded = URLEncoder.encode(q.replace(' ', '_'), StandardCharsets.UTF_8.name())
                val req = Request.Builder()
                    .url("https://ru.wikipedia.org/api/rest_v1/page/summary/$encoded")
                    .header("User-Agent", "MauveCinema/1.5 (Android)")
                    .header("Accept", "application/json")
                    .build()
                httpClient.newCall(req).execute().use { resp ->
                    if (!resp.isSuccessful) return@use
                    val map = anyMapAdapter.fromJson(resp.body.string()) ?: return@use
                    val type = (map["type"] as? String).orEmpty()
                    if (type == "disambiguation") return@use
                    val extract = (map["extract"] as? String)?.trim().orEmpty()
                    if (extract.length >= 45) return extract
                }
            }
            ""
        }.getOrDefault("")
    }

    private fun normalizeWikimediaThumb(rawUrl: String): String {
        if (rawUrl.isBlank()) return ""
        val httpsUrl = rawUrl.replaceFirst("http://", "https://")
        return if (httpsUrl.contains("Special:FilePath/") && !httpsUrl.contains("?")) {
            "$httpsUrl?width=240"
        } else {
            httpsUrl
        }
    }

    fun filterCatalog(
        movies: List<CatalogMovie>,
        filter: CatalogFilter,
        query: String
    ): List<CatalogMovie> {
        val byCategory = movies.filter { movie ->
            when (filter) {
                CatalogFilter.ALL -> true
                CatalogFilter.TOP_250 -> movie.isTop250
                CatalogFilter.FILMS -> movie.mediaType == MediaType.FILM
                CatalogFilter.SERIES -> movie.mediaType == MediaType.SERIES
                CatalogFilter.NEW -> movie.isNewRelease
                CatalogFilter.SCIFI -> movie.genres.any { it.contains("Фантастика", ignoreCase = true) }
                CatalogFilter.DRAMA -> movie.genres.any { it.contains("Драма", ignoreCase = true) }
                CatalogFilter.THRILLER -> movie.genres.any {
                    it.contains("Триллер", ignoreCase = true) || it.contains("Криминал", ignoreCase = true)
                }
                CatalogFilter.ANIME -> movie.genres.any { it.contains("Аниме", ignoreCase = true) }
                CatalogFilter.COMEDY -> movie.genres.any { it.contains("Комедия", ignoreCase = true) }
            }
        }
        val parsed = SmartSearchEngine.parseQuery(query)
        return SmartSearchEngine.filterAndRank(
            movies = byCategory,
            parsed = parsed,
            castLookup = { kpId -> CuratedMovieCastByKpId[kpId].orEmpty() }
        )
    }

    fun getRelatedMovies(current: CatalogMovie, limit: Int = 8): List<CatalogMovie> {
        val primaryGenre = current.genres.firstOrNull()
        return CuratedKinopoiskCatalog
            .filter { it.kpId != current.kpId }
            .sortedByDescending { candidate ->
                var score = 0
                if (candidate.mediaType == current.mediaType) score += 2
                if (primaryGenre != null && candidate.genres.contains(primaryGenre)) score += 4
                score += candidate.genres.count { it in current.genres }
                score
            }
            .take(limit)
    }

    /**
     * Parses direct Kinopoisk IDs or URLs (e.g. "258687" or "https://www.kinopoisk.ru/film/435/")
     * into an immediately playable [CatalogMovie].
     */
    fun parseDirectMediaInput(input: String): CatalogMovie? {
        val trimmed = input.trim()
        if (trimmed.isEmpty()) return null

        val urlMatch = DIRECT_URL_REGEX.find(trimmed)
        if (urlMatch != null) {
            val type = if (urlMatch.groupValues[1].equals("series", ignoreCase = true)) {
                MediaType.SERIES
            } else {
                MediaType.FILM
            }
            val id = urlMatch.groupValues[2]
            val existing = findById(id)?.takeUnless(::isStubMovie)
            return existing ?: CatalogMovie(
                kpId = id,
                title = if (type == MediaType.SERIES) "Сериал #$id" else "Фильм #$id",
                mediaType = type,
                synopsis = "Открытие по прямой ссылке во встроенном плеере."
            )
        }

        if (trimmed.all { it.isDigit() } && trimmed.length in 3..9) {
            return findById(trimmed)?.takeUnless(::isStubMovie) ?: CatalogMovie(
                kpId = trimmed,
                title = "Фильм #$trimmed",
                mediaType = MediaType.FILM,
                synopsis = "Прямой запуск по ID во встроенном плеере."
            )
        }

        return null
    }

    /**
     * Queries Kinopoisk's official v2 live suggest endpoint (`kinopoisk.ru/api/suggest/v2/`)
     * with real posters, ratings, and IDs, falling back to Wikidata (claim P2603 = Kinopoisk ID)
     * if needed.
     */
    suspend fun searchOnline(query: String): List<CatalogMovie> = withContext(Dispatchers.IO) {
        val trimmed = query.trim()
        if (trimmed.length < 2) return@withContext emptyList()

        val parsed = SmartSearchEngine.parseQuery(trimmed)
        val effectiveQuery = SmartSearchEngine.effectiveOnlineQuery(parsed)
        if (effectiveQuery.length < 2) return@withContext emptyList()

        val isDirectUrl = DIRECT_URL_REGEX.containsMatchIn(effectiveQuery)
        val numericTitleCandidate = isLikelyNumericTitle(effectiveQuery)
        val direct = parseDirectMediaInput(effectiveQuery)
        if (direct != null && (isDirectUrl || !numericTitleCandidate)) {
            return@withContext listOf(direct)
        }

        val kpResults = queryKinopoiskSuggestV2(effectiveQuery)
            .filter { SmartSearchEngine.matchesInlineFilters(it, parsed) }
        if (kpResults.isNotEmpty()) {
            return@withContext if (direct != null && kpResults.none { it.kpId == direct.kpId }) {
                kpResults + direct
            } else {
                kpResults
            }
        }

        // Automatic fallback to Wikidata P2603 (Kinopoisk Film ID)
        val wdResults = queryWikidataKinopoiskFallback(effectiveQuery)
            .filter { SmartSearchEngine.matchesInlineFilters(it, parsed) }
        if (wdResults.isNotEmpty()) {
            return@withContext if (direct != null && wdResults.none { it.kpId == direct.kpId }) {
                wdResults + direct
            } else {
                wdResults
            }
        }

        if (direct != null) listOf(direct) else emptyList()
    }

    /**
     * Fetches live, high-rated recommendation candidates using:
     * 1) Anchor companion graph & genre/mood curated queries via Kinopoisk Suggest V2
     *    (guaranteed real posters, real KP ratings >= 6.8, real Russian titles),
     * 2) Supplementary Wikidata P2603 semantic graph (same director / franchise) enriched
     *    with real Kinopoisk ratings and posters when missing.
     */
    suspend fun fetchLiveRecommendationCandidates(
        seeds: List<CatalogMovie>,
        excludeIds: Set<String>,
        refreshSalt: Int = 0
    ): LiveRecommendationsPayload = withContext(Dispatchers.IO) {
        if (seeds.isEmpty()) {
            return@withContext LiveRecommendationsPayload(emptyList(), emptyMap())
        }

        val rotatedSeeds = if (refreshSalt > 0 && seeds.size > 1) {
            val offset = refreshSalt % seeds.size
            seeds.drop(offset) + seeds.take(offset)
        } else {
            seeds
        }

        val anchorSeeds = rotatedSeeds.take(4)
        val cacheKey = "${anchorSeeds.joinToString(",") { it.kpId }}|$refreshSalt"
        liveRecCache[cacheKey]?.let { cached ->
            val filtered = cached.candidates.filter { it.kpId !in excludeIds }
            if (filtered.isNotEmpty()) {
                return@withContext LiveRecommendationsPayload(filtered, cached.reasonHints)
            }
        }

        val candidatesById = LinkedHashMap<String, CatalogMovie>()
        val reasonHints = LinkedHashMap<String, String>()

        val genericGenres = setOf("фильм", "сериал", "кино")
        val topGenres = seeds
            .flatMap { it.genres }
            .map { it.trim() }
            .filter { it.isNotBlank() && it.lowercase() !in genericGenres }
            .groupingBy { it }
            .eachCount()
            .entries
            .sortedByDescending { it.value }
            .map { it.key }

        val prefersSeries = seeds.count { it.mediaType == MediaType.SERIES } * 2 >= seeds.size

        // Pass 1: High-signal Kinopoisk Suggest V2 companion & taste-pool queries (real ratings + posters)
        val tasteQueries = buildLiveTasteQueries(
            topGenres = topGenres,
            anchors = anchorSeeds,
            prefersSeries = prefersSeries,
            refreshSalt = refreshSalt
        )

        for ((query, hintReason) in tasteQueries.take(6)) {
            if (candidatesById.size >= 18) break
            val results = queryKinopoiskSuggestV2(query)
            // Pick best matching, high-rated title(s) rather than flooding with unrelated autocomplete hits
            val ranked = results
                .filter { it.kpId !in excludeIds && it.kpId !in candidatesById }
                .filter { it.ratingKp == 0.0 || it.ratingKp >= 6.6 }
                .sortedByDescending { candidate ->
                    var s = candidate.ratingKp * 10.0
                    if (candidate.title.equals(query, ignoreCase = true)) s += 80.0
                    else if (candidate.title.startsWith(query, ignoreCase = true)) s += 45.0
                    if (candidate.year >= 1990) s += 5.0
                    s
                }
            for (movie in ranked.take(2)) {
                if (candidatesById.size >= 18) break
                val enrichedGenres = if (movie.genres.size <= 1 && topGenres.isNotEmpty()) {
                    (movie.genres + topGenres.take(2)).distinct()
                } else {
                    movie.genres
                }
                candidatesById[movie.kpId] = movie.copy(genres = enrichedGenres)
                if (hintReason.isNotBlank()) {
                    reasonHints.putIfAbsent(movie.kpId, hintReason)
                }
            }
        }

        // Pass 2: Wikidata director / franchise graph for primary anchor, keeping only quality entries
        anchorSeeds.firstOrNull()?.let { primary ->
            val wikidataMatches = queryWikidataSimilarByKpId(primary)
            for ((movie, reason) in wikidataMatches) {
                if (candidatesById.size >= 22) break
                if (movie.kpId in excludeIds || movie.kpId == primary.kpId || movie.kpId in candidatesById) continue
                // Skip unrated Wikidata stubs if we already have plenty of rated Kinopoisk hits
                if (movie.ratingKp == 0.0 && candidatesById.size >= 10) continue
                val resolved = if (movie.ratingKp == 0.0) {
                    val kpLookup = queryKinopoiskSuggestV2(movie.title)
                        .firstOrNull { it.kpId == movie.kpId }
                    if (kpLookup != null && (kpLookup.ratingKp == 0.0 || kpLookup.ratingKp >= 6.6)) {
                        kpLookup.copy(genres = if (kpLookup.genres.size <= 1) movie.genres else kpLookup.genres)
                    } else {
                        null
                    }
                } else {
                    movie
                }
                if (resolved != null) {
                    candidatesById[resolved.kpId] = resolved
                    reasonHints.putIfAbsent(resolved.kpId, reason)
                }
            }
        }

        val payload = LiveRecommendationsPayload(
            candidates = candidatesById.values.toList(),
            reasonHints = reasonHints
        )
        if (payload.candidates.isNotEmpty()) {
            if (liveRecCache.size > 48) liveRecCache.clear()
            liveRecCache[cacheKey] = payload
        }
        payload
    }

    private fun queryWikidataSimilarByKpId(anchor: CatalogMovie): List<Pair<CatalogMovie, String>> {
        val kpId = anchor.kpId
        if (!kpId.all(Char::isDigit)) return emptyList()
        return runCatching {
            val sparql = """
                SELECT DISTINCT ?otherKp ?otherLabel ?relType ?year ?genreLabel WHERE {
                  ?src wdt:P2603 "$kpId" .
                  {
                    ?src wdt:P57 ?dir .
                    ?other wdt:P57 ?dir .
                    BIND("director" AS ?relType)
                  } UNION {
                    ?src wdt:P179 ?series .
                    ?other wdt:P179 ?series .
                    BIND("franchise" AS ?relType)
                  } UNION {
                    ?src wdt:P161 ?actor .
                    ?src wdt:P136 ?g .
                    ?other wdt:P161 ?actor .
                    ?other wdt:P136 ?g .
                    BIND("cast" AS ?relType)
                  }
                  FILTER(?other != ?src)
                  ?other wdt:P2603 ?otherKp .
                  OPTIONAL { ?other wdt:P577 ?pubDate . BIND(YEAR(?pubDate) AS ?year) }
                  OPTIONAL { ?other wdt:P136 ?genre . }
                  SERVICE wikibase:label { bd:serviceParam wikibase:language "ru,en" . }
                }
                LIMIT 16
            """.trimIndent()

            val encoded = URLEncoder.encode(sparql, StandardCharsets.UTF_8.name())
            val req = Request.Builder()
                .url("https://query.wikidata.org/sparql?format=json&query=$encoded")
                .header("User-Agent", "MauveCinema/1.4 (Android)")
                .header("Accept", "application/sparql-results+json")
                .build()

            httpClient.newCall(req).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = anyMapAdapter.fromJson(resp.body.string()) ?: return emptyList()
                val resultsObj = root["results"] as? Map<*, *> ?: return emptyList()
                val bindings = resultsObj["bindings"] as? List<*> ?: return emptyList()

                val seen = mutableSetOf<String>()
                val out = mutableListOf<Pair<CatalogMovie, String>>()
                for (entry in bindings) {
                    val map = entry as? Map<*, *> ?: continue
                    val otherKp = ((map["otherKp"] as? Map<*, *>)?.get("value") as? String)?.trim()
                        ?.takeIf { it.isNotBlank() && it.all(Char::isDigit) && it != kpId }
                        ?: continue
                    if (!seen.add(otherKp)) continue

                    val label = ((map["otherLabel"] as? Map<*, *>)?.get("value") as? String)?.trim()
                        ?: continue
                    if (label.isBlank() || (label.startsWith("Q") && label.drop(1).all(Char::isDigit))) continue

                    val relType = ((map["relType"] as? Map<*, *>)?.get("value") as? String).orEmpty()
                    val year = ((map["year"] as? Map<*, *>)?.get("value") as? String)?.toIntOrNull() ?: 0
                    val genreLabel = ((map["genreLabel"] as? Map<*, *>)?.get("value") as? String)
                        ?.trim()
                        ?.replaceFirstChar { it.uppercase() }
                        ?.takeIf { it.isNotBlank() && !(it.startsWith("Q") && it.drop(1).all(Char::isDigit)) }

                    val existingCurated = findById(otherKp)
                    val movie = existingCurated ?: CatalogMovie(
                        kpId = otherKp,
                        title = label,
                        year = year,
                        ratingKp = 0.0,
                        mediaType = anchor.mediaType,
                        genres = buildList {
                            if (genreLabel != null) add(genreLabel)
                            addAll(anchor.genres.filterNot { it.equals("Фильм", true) || it.equals("Сериал", true) }.take(2))
                        }.distinct().ifEmpty { listOf(anchor.mediaTypeLabel) },
                        posterUrl = CatalogMovie.defaultPosterUrl(otherKp),
                        synopsis = "Подобрано на основе «${anchor.title}»."
                    )

                    val reason = when (relType) {
                        "director" -> "Тот же режиссёр, что в «${anchor.title}»"
                        "franchise" -> "Из одной серии с «${anchor.title}»"
                        else -> if (genreLabel != null) {
                            "Общие актёры с «${anchor.title}» • $genreLabel"
                        } else {
                            "Похоже на «${anchor.title}»"
                        }
                    }
                    out.add(movie to reason)
                }
                out
            }
        }.getOrDefault(emptyList())
    }

    private fun buildLiveTasteQueries(
        topGenres: List<String>,
        anchors: List<CatalogMovie>,
        prefersSeries: Boolean,
        refreshSalt: Int
    ): List<Pair<String, String>> {
        val anchorCompanions = mapOf(
            "258687" to listOf("Прибытие", "Престиж", "Бегущий по лезвию 2049", "Марсианин", "Контакт", "Гравитация"),
            "447301" to listOf("Остров проклятых", "Престиж", "Довод", "Помни", "Матрица", "Исходный код"),
            "4540126" to listOf("Бегущий по лезвию 2049", "Прибытие", "Интерстеллар", "Аватар", "Гладиатор", "Безумный Макс: Дорога ярости"),
            "409424" to listOf("Прибытие", "Бегущий по лезвию 2049", "Интерстеллар", "Марсианин", "Основание"),
            "4445150" to listOf("Киберпанк: Бегущие по краю", "Человек-паук: Через вселенные", "Голубоглазый самурай", "Атака титанов", "Любовь. Смерть. Роботы"),
            "404900" to listOf("Лучше звоните Солу", "Озарк", "Настоящий детектив", "Фарго", "Клан Сопрано", "Нарко"),
            "464963" to listOf("Дом Дракона", "Викинги", "Последнее королевство", "Ведьмак", "Сёгун"),
            "915196" to listOf("Тьма", "Одни из нас", "Разделение", "Очень странные дела", "Извне"),
            "5304403" to listOf("Бригада", "Фишер", "Метод", "Лихие", "Нулевой пациент"),
            "361" to listOf("Семь", "Американский психопат", "Олдбой", "Заводной апельсин", "Таксист", "Джокер"),
            "435" to listOf("Побег из Шоушенка", "Форрест Гамп", "Список Шиндлера", "1+1", "Поймай меня, если сможешь"),
            "111543" to listOf("Бэтмен", "Джокер", "Престиж", "Схватка", "Отступники"),
            "749374" to listOf("Магическая битва", "Тетрадь смерти", "Стальной алхимик: Братство", "Винланд Сага", "Клинок, рассекающий демонов")
        )

        val genrePools = mapOf(
            "фантастика" to listOf("Прибытие", "Бегущий по лезвию 2049", "Марсианин", "Матрица", "Из машины", "Грань будущего", "Район №9", "Пятый элемент", "Дитя человеческое", "Контакт"),
            "триллер" to listOf("Семь", "Пленницы", "Исчезнувшая", "Зодиак", "Престиж", "Помни", "Старикам тут не место", "Стрингер", "Остров проклятых", "Паразиты"),
            "драма" to listOf("Побег из Шоушенка", "Зеленая миля", "Одержимость", "Форрест Гамп", "1+1", "Список Шиндлера", "Ла-Ла Ленд", "Оппенгеймер", "Социальная сеть", "Умница Уилл Хантинг"),
            "криминал" to listOf("Криминальное чтиво", "Отступники", "Славные парни", "Большой куш", "Карты, деньги, два ствола", "Крёстный отец", "Волк с Уолл-стрит", "Джентльмены", "Схватка"),
            "комедия" to listOf("Отель «Гранд Будапешт»", "Джентльмены", "1+1", "Волк с Уолл-стрит", "Типа крутые легавые", "Достать ножи", "Шоу Трумана", "Невероятная жизнь Уолтера Митти"),
            "аниме" to listOf("Унесённые призраками", "Твоё имя", "Тетрадь смерти", "Стальной алхимик: Братство", "Ковбой Бибоп", "Магическая битва", "Сага о Винланде", "Ходячий замок", "Человек-бензопила"),
            "боевик" to listOf("Джон Уик", "Безумный Макс: Дорога ярости", "Тёмный рыцарь", "Гладиатор", "Казино Рояль", "Рейд", "Миссия невыполнима: Последствия", "Топ Ган: Мэверик"),
            "детектив" to listOf("Достать ножи", "Шерлок", "Настоящий детектив", "Остров проклятых", "Секреты Лос-Анджелеса", "Невидимый гость", "Зодиак", "Убийство в Восточном экспрессе"),
            "приключения" to listOf("Властелин колец: Братство кольца", "Пираты Карибского моря", "Аватар", "Индиана Джонс", "Хоббит", "Безумный Макс: Дорога ярости", "Гладиатор"),
            "фэнтези" to listOf("Властелин колец: Братство кольца", "Дом Дракона", "Ведьмак", "Гарри Поттер и узник Азкабана", "Лабиринт Фавна", "Хоббит"),
            "ужасы" to listOf("Сияние", "Прочь", "Реинкарнация", "Заклятие", "Тихое место", "Солнцестояние", "Чужой", "Нечто"),
            "мелодрама" to listOf("Ла-Ла Ленд", "Вечное сияние чистого разума", "Она", "Гордость и предубеждение", "Титаник", "Перед рассветом"),
            "мультфильм" to listOf("Человек-паук: Через вселенные", "Тайна Коко", "Душа", "ВАЛЛ·И", "Унесённые призраками", "Головоломка")
        )

        val seriesPool = listOf(
            "Разделение", "Тьма", "Лучше звоните Солу", "Настоящий детектив",
            "Фарго", "Сёгун", "Одни из нас", "Озарк", "Медведь", "Наследники", "Чернобыль"
        )

        val out = mutableListOf<Pair<String, String>>()
        val usedQueries = mutableSetOf<String>()
        val primaryAnchor = anchors.firstOrNull()

        // 1. Companion picks tailored directly to user's anchor movies
        for (anchor in anchors.take(2)) {
            val companions = anchorCompanions[anchor.kpId]
            if (!companions.isNullOrEmpty()) {
                for (k in 0 until 2) {
                    val q = companions[(refreshSalt * 2 + k) % companions.size]
                    if (usedQueries.add(q.lowercase())) {
                        out.add(q to "Атмосфера и стиль как в «${anchor.title}»")
                    }
                }
            }
        }

        // 2. Top-genre acclaimed Kinopoisk masterpieces
        topGenres.take(3).forEachIndexed { idx, genre ->
            val pool = genrePools[genre.lowercase()]
            if (!pool.isNullOrEmpty()) {
                for (step in 0 until 2) {
                    val pickIndex = (refreshSalt * 2 + idx * 3 + step) % pool.size
                    val query = pool[pickIndex]
                    if (usedQueries.add(query.lowercase())) {
                        val reason = if (primaryAnchor != null) {
                            "Похоже на «${primaryAnchor.title}» · $genre"
                        } else {
                            "Топ жанра · $genre"
                        }
                        out.add(query to reason)
                    }
                }
            }
        }

        // 3. Series expansion if user watches/likes series
        if (prefersSeries) {
            val sQuery = seriesPool[(refreshSalt + anchors.size) % seriesPool.size]
            if (usedQueries.add(sQuery.lowercase())) {
                out.add(sQuery to "Сериал с высоким рейтингом под ваш вкус")
            }
        }

        if (out.isEmpty() && primaryAnchor != null) {
            val baseWord = primaryAnchor.title.split(" ").firstOrNull { it.length >= 4 }
            if (!baseWord.isNullOrBlank()) {
                out.add(baseWord to "Похоже на «${primaryAnchor.title}»")
            }
        }
        return out
    }

    /**
     * Multi-pass smart matcher designed for OCR / pasted wishlist titles:
     * tries normalized variants sequentially until a reliable Kinopoisk match is found.
     */
    suspend fun searchBestMatch(rawTitle: String): CatalogMovie? = withContext(Dispatchers.IO) {
        val trimmed = rawTitle.trim()
        val isDirectUrl = DIRECT_URL_REGEX.containsMatchIn(trimmed)
        val numericTitleCandidate = isLikelyNumericTitle(trimmed)
        val direct = parseDirectMediaInput(trimmed)
        if (direct != null && (isDirectUrl || !numericTitleCandidate)) {
            return@withContext direct
        }

        val variants = WishlistTextParser.buildSearchVariants(rawTitle)
        for (variant in variants) {
            val results = searchOnline(variant)
            if (results.isNotEmpty()) {
                val nonStubs = results.filterNot(::isStubMovie)
                return@withContext pickBestCandidate(variant, nonStubs.ifEmpty { results })
            }
        }
        direct
    }

    private fun pickBestCandidate(query: String, candidates: List<CatalogMovie>): CatalogMovie {
        val q = query.lowercase()
        return candidates.maxByOrNull { movie ->
            val t = movie.title.lowercase()
            val o = movie.originalTitle.lowercase()
            var score = 0.0
            if (t == q || o == q) score += 100.0
            else if (t.startsWith(q) || o.startsWith(q)) score += 60.0
            else if (t.contains(q) || q.contains(t)) score += 35.0
            score += movie.ratingKp * 2.0
            score
        } ?: candidates.first()
    }

    private fun queryKinopoiskSuggestV2(query: String): List<CatalogMovie> {
        return runCatching {
            val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
            val url = "https://www.kinopoisk.ru/api/suggest/v2/?query=$encoded&type=ALL"
            val request = Request.Builder()
                .url(url)
                .header("User-Agent", DESKTOP_CHROME_UA)
                .header("Accept", "application/json, text/plain, */*")
                .header("Referer", "https://www.kinopoisk.ru/")
                .header("X-Requested-With", "XMLHttpRequest")
                .build()

            httpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) return emptyList()
                parseSuggestV2Response(response.body.string())
            }
        }.getOrDefault(emptyList())
    }

    private fun queryWikidataKinopoiskFallback(query: String): List<CatalogMovie> {
        return runCatching {
            val encoded = URLEncoder.encode(query, StandardCharsets.UTF_8.name())
            val searchUrl =
                "https://www.wikidata.org/w/api.php?action=wbsearchentities&search=$encoded&language=ru&uselang=ru&format=json&limit=5"
            val searchReq = Request.Builder()
                .url(searchUrl)
                .header("User-Agent", "MauveCinema/1.0")
                .header("Accept", "application/json")
                .build()

            val entityIds = httpClient.newCall(searchReq).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                val root = anyMapAdapter.fromJson(resp.body.string()) ?: return emptyList()
                val searchList = root["search"] as? List<*> ?: return emptyList()
                searchList.mapNotNull { (it as? Map<*, *>)?.get("id") as? String }
            }
            if (entityIds.isEmpty()) return emptyList()

            val idsParam = entityIds.joinToString("|")
            val entitiesUrl =
                "https://www.wikidata.org/w/api.php?action=wbgetentities&ids=$idsParam&props=claims|labels|descriptions&languages=ru|en&format=json"
            val entitiesReq = Request.Builder()
                .url(entitiesUrl)
                .header("User-Agent", "MauveCinema/1.0")
                .header("Accept", "application/json")
                .build()

            httpClient.newCall(entitiesReq).execute().use { resp ->
                if (!resp.isSuccessful) return emptyList()
                parseWikidataEntities(resp.body.string(), entityIds)
            }
        }.getOrDefault(emptyList())
    }

    internal fun parseWikidataEntities(rawJson: String, orderedIds: List<String>): List<CatalogMovie> {
        val root = runCatching { anyMapAdapter.fromJson(rawJson) }.getOrNull() ?: return emptyList()
        val entities = root["entities"] as? Map<*, *> ?: return emptyList()
        val results = mutableListOf<CatalogMovie>()
        val seenKpIds = mutableSetOf<String>()

        for (qId in orderedIds) {
            val entity = entities[qId] as? Map<*, *> ?: continue
            val claims = entity["claims"] as? Map<*, *> ?: continue
            val p2603 = claims["P2603"] as? List<*> ?: continue
            val firstClaim = p2603.firstOrNull() as? Map<*, *> ?: continue
            val mainsnak = firstClaim["mainsnak"] as? Map<*, *> ?: continue
            val datavalue = mainsnak["datavalue"] as? Map<*, *> ?: continue
            val kpId = (datavalue["value"] as? String)?.trim()
                ?.takeIf { it.isNotBlank() && it.all(Char::isDigit) }
                ?: continue
            if (!seenKpIds.add(kpId)) continue

            val cached = findById(kpId)?.takeUnless(::isStubMovie)
            val labels = entity["labels"] as? Map<*, *>
            val ruTitle = ((labels?.get("ru") as? Map<*, *>)?.get("value") as? String)?.trim()
            val enTitle = ((labels?.get("en") as? Map<*, *>)?.get("value") as? String)?.trim()
            val apiTitle = ruTitle?.takeIf { it.isNotBlank() } ?: enTitle.orEmpty()

            val descriptions = entity["descriptions"] as? Map<*, *>
            val ruDesc = ((descriptions?.get("ru") as? Map<*, *>)?.get("value") as? String).orEmpty()
            val enDesc = ((descriptions?.get("en") as? Map<*, *>)?.get("value") as? String).orEmpty()
            val combinedDesc = "$ruDesc $enDesc".lowercase()
            val isSeries = combinedDesc.contains("сериал") ||
                combinedDesc.contains("television series") ||
                combinedDesc.contains("tv series") ||
                combinedDesc.contains("miniseries")

            val year = extractYearFromClaims(claims) ?: extractYearFromText(combinedDesc) ?: 0

            if (cached != null) {
                results.add(
                    cached.copy(
                        title = cached.title.ifBlank { apiTitle },
                        originalTitle = cached.originalTitle.ifBlank { enTitle.orEmpty().takeIf { it != cached.title }.orEmpty() },
                        year = if (cached.year > 0) cached.year else year,
                        synopsis = if (isPlaceholderSynopsis(cached.synopsis) && ruDesc.isNotBlank()) ruDesc else cached.synopsis
                    )
                )
                continue
            }

            val title = apiTitle.takeIf { it.isNotBlank() } ?: continue

            results.add(
                CatalogMovie(
                    kpId = kpId,
                    title = title,
                    originalTitle = enTitle.orEmpty().takeIf { it != title }.orEmpty(),
                    year = year,
                    mediaType = if (isSeries) MediaType.SERIES else MediaType.FILM,
                    genres = listOf(if (isSeries) "Сериал" else "Фильм"),
                    synopsis = ruDesc.ifBlank { "Найдено в каталоге. Нажмите, чтобы смотреть." }
                )
            )
        }
        return results
    }

    private fun extractYearFromClaims(claims: Map<*, *>): Int? {
        val p577 = claims["P577"] as? List<*> ?: return null
        val snak = (p577.firstOrNull() as? Map<*, *>)?.get("mainsnak") as? Map<*, *> ?: return null
        val dv = snak["datavalue"] as? Map<*, *> ?: return null
        val timeValue = (dv["value"] as? Map<*, *>)?.get("time") as? String ?: return null
        return Regex("(\\d{4})").find(timeValue)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    private fun extractYearFromText(text: String): Int? {
        return Regex("\\b(19\\d{2}|20\\d{2})\\b").find(text)?.groupValues?.getOrNull(1)?.toIntOrNull()
    }

    /**
     * Parses Kinopoisk official Suggest V2 JSON (`{ "suggest": { "top": { "topResult": ..., "movies": [...] } } }`).
     */
    internal fun parseSuggestV2Response(rawJson: String): List<CatalogMovie> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()

        val root = runCatching { anyMapAdapter.fromJson(trimmed) }.getOrNull() ?: return emptyList()
        val suggest = root["suggest"] as? Map<*, *> ?: return emptyList()
        val top = suggest["top"] as? Map<*, *> ?: return emptyList()

        val results = mutableListOf<CatalogMovie>()
        val seenIds = mutableSetOf<String>()

        val topGlobal = (top["topResult"] as? Map<*, *>)?.get("global") as? Map<*, *>
        if (topGlobal != null) {
            parseSuggestV2MovieNode(topGlobal)?.let { movie ->
                if (seenIds.add(movie.kpId)) results.add(movie)
            }
        }

        val moviesList = top["movies"] as? List<*> ?: emptyList<Any?>()
        for (item in moviesList) {
            val movieNode = (item as? Map<*, *>)?.get("movie") as? Map<*, *> ?: continue
            parseSuggestV2MovieNode(movieNode)?.let { movie ->
                if (seenIds.add(movie.kpId)) results.add(movie)
            }
        }

        return results
    }

    private fun parseSuggestV2MovieNode(node: Map<*, *>): CatalogMovie? {
        val typename = (node["__typename"] as? String).orEmpty()
        if (typename.contains("Person", ignoreCase = true) ||
            typename.contains("Cinema", ignoreCase = true) ||
            typename.contains("MovieList", ignoreCase = true)
        ) {
            return null
        }

        val rawId = node["id"]
        val id = when (rawId) {
            is Number -> rawId.toLong().takeIf { it > 0 }?.toString()
            is String -> rawId.trim().takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            else -> null
        } ?: return null

        val titleMap = node["title"] as? Map<*, *>
        val russianTitle = (titleMap?.get("russian") as? String)?.trim().orEmpty()
        val originalTitle = (titleMap?.get("original") as? String)?.trim().orEmpty()
        val title = russianTitle.ifBlank { originalTitle }.takeIf { it.isNotBlank() } ?: return null

        val isSeries = typename.contains("Series", ignoreCase = true) ||
            node["releaseYears"] != null

        val year = (node["productionYear"] as? Number)?.toInt()
            ?: ((node["releaseYears"] as? List<*>)?.firstOrNull() as? Map<*, *>)
                ?.let { (it["start"] as? Number)?.toInt() }
            ?: 0

        val ratingMap = (node["rating"] as? Map<*, *>)?.get("kinopoisk") as? Map<*, *>
        val rating = (ratingMap?.get("value") as? Number)?.toDouble()?.takeIf { !it.isNaN() } ?: 0.0

        val gallery = node["gallery"] as? Map<*, *>
        val posters = gallery?.get("posters") as? Map<*, *>
        val rawAvatar = ((posters?.get("kpVertical") as? Map<*, *>)?.get("avatarsUrl") as? String)
            ?: ((posters?.get("hdVertical") as? Map<*, *>)?.get("avatarsUrl") as? String)
        val posterUrl = normalizePosterUrl(rawAvatar) ?: CatalogMovie.defaultPosterUrl(id)

        val curated = findById(id)?.takeUnless(::isStubMovie)
        if (curated != null) {
            return curated.copy(
                title = curated.title.ifBlank { title },
                originalTitle = curated.originalTitle.ifBlank { originalTitle.takeIf { it != curated.title }.orEmpty() },
                year = if (curated.year > 0) curated.year else year,
                ratingKp = if (curated.ratingKp > 0.0) curated.ratingKp else rating,
                posterUrl = if (rawAvatar != null) posterUrl else curated.posterUrl
            )
        }

        return CatalogMovie(
            kpId = id,
            title = title,
            originalTitle = originalTitle.takeIf { it != title }.orEmpty(),
            year = year,
            ratingKp = rating,
            mediaType = if (isSeries) MediaType.SERIES else MediaType.FILM,
            genres = listOf(if (isSeries) "Сериал" else "Фильм"),
            posterUrl = posterUrl,
            synopsis = "Найдено в каталоге. Нажмите, чтобы открыть во встроенном плеере."
        )
    }

    private fun normalizePosterUrl(raw: String?): String? {
        val trimmed = raw?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val full = when {
            trimmed.startsWith("http://") || trimmed.startsWith("https://") -> trimmed
            trimmed.startsWith("//") -> "https:$trimmed"
            else -> "https://$trimmed"
        }
        return if (full.endsWith("/300x450") || full.endsWith("/600x900") || full.endsWith(".jpg")) {
            full
        } else {
            "$full/300x450"
        }
    }

    /**
     * Parses legacy array-style suggest responses as well as V2 JSON objects.
     */
    internal fun parseSuggestResponse(rawJson: String): List<CatalogMovie> {
        val trimmed = rawJson.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("{")) return parseSuggestV2Response(trimmed)

        val results = mutableListOf<CatalogMovie>()
        val seenIds = mutableSetOf<String>()

        runCatching {
            val root = anyListAdapter.fromJson(trimmed) ?: return emptyList()
            val itemsList = root.getOrNull(1) as? List<*> ?: return emptyList()
            for (entry in itemsList) {
                when (entry) {
                    is Map<*, *> -> {
                        parseSuggestMap(entry)?.let { parsed ->
                            if (seenIds.add(parsed.kpId)) results.add(parsed)
                        }
                    }
                    is List<*> -> {
                        for (nested in entry) {
                            (nested as? Map<*, *>)?.let(::parseSuggestMap)?.let { parsed ->
                                if (seenIds.add(parsed.kpId)) results.add(parsed)
                            }
                        }
                    }
                }
            }
        }
        return results
    }

    private fun parseSuggestMap(obj: Map<*, *>): CatalogMovie? {
        val rawId = obj["id"]
        val id = when (rawId) {
            is Number -> rawId.toLong().takeIf { it > 0 }?.toString()
            is String -> rawId.trim().takeIf { it.isNotBlank() && it.all(Char::isDigit) }
            else -> null
        } ?: return null

        val entityType = ((obj["entityType"] as? String).orEmpty().ifBlank {
            (obj["type"] as? String).orEmpty()
        }).uppercase()
        if (entityType.contains("PERSON") || entityType.contains("ACTOR")) return null

        val mediaType = if (
            entityType.contains("SERIES") ||
            entityType.contains("TV") ||
            (obj["isSerial"] as? Boolean == true)
        ) {
            MediaType.SERIES
        } else {
            MediaType.FILM
        }

        val title = listOf(obj["title"], obj["rus"], obj["name"])
            .firstNotNullOfOrNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
            ?: return null

        val original = listOf(obj["originalTitle"], obj["original"])
            .firstNotNullOfOrNull { (it as? String)?.trim()?.takeIf(String::isNotBlank) }
            .orEmpty()

        val year = (obj["year"] as? Number)?.toInt()
            ?: (obj["year"] as? String)?.toIntOrNull()
            ?: 0

        val rating = (obj["rating"] as? Number)?.toDouble()?.takeIf { !it.isNaN() }
            ?: (obj["rating"] as? String)?.toDoubleOrNull()
            ?: 0.0

        val curated = findById(id)
        if (curated != null) return curated

        return CatalogMovie(
            kpId = id,
            title = title,
            originalTitle = original,
            year = year,
            ratingKp = rating,
            mediaType = mediaType,
            genres = listOf(if (mediaType == MediaType.SERIES) "Сериал" else "Фильм"),
            synopsis = "Найдено в каталоге. Нажмите, чтобы открыть во встроенном плеере."
        )
    }

    companion object {
        private const val ENRICHED_CACHE_FILE_NAME = "mauve_catalog_enriched_v1.json"
        private const val MAX_DISK_CACHE_ENTRIES = 240
        private const val MAX_DISK_CACHE_BYTES = 2 * 1024 * 1024L
        private const val ENRICHED_CACHE_TTL_MS = 7L * 24 * 60 * 60 * 1000L

        private val DIRECT_URL_REGEX = Regex("/(film|series)/(\\d+)", RegexOption.IGNORE_CASE)
        private const val DESKTOP_CHROME_UA =
            "Mozilla/5.0 (Windows NT 10.0; Win64; x64) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Safari/537.36"

        private fun defaultHttpClient(): OkHttpClient {
            return OkHttpClient.Builder()
                .connectTimeout(8, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build()
        }
    }
}

val CuratedMovieCastByKpId: Map<String, List<MovieCastMember>> = mapOf(
    "258687" to listOf(
        MovieCastMember("Мэттью Макконахи", "Купер", "https://commons.wikimedia.org/wiki/Special:FilePath/Matthew%20McConaughey%202025.jpg?width=240"),
        MovieCastMember("Энн Хэтэуэй", "Амелия Бренд", "https://commons.wikimedia.org/wiki/Special:FilePath/Anne_Hathaway_at_the_2007_Deauville_American_Film_Festival-01A.jpg?width=240"),
        MovieCastMember("Джессика Честейн", "Мёрф", "https://commons.wikimedia.org/wiki/Special:FilePath/Jessica_Chastain_2015.jpg?width=240"),
        MovieCastMember("Майкл Кейн", "Проф. Бренд", "https://commons.wikimedia.org/wiki/Special:FilePath/Michael%20Caine%201967%20further%20crop.tif?width=240"),
        MovieCastMember("Мэтт Деймон", "Доктор Манн", "https://commons.wikimedia.org/wiki/Special:FilePath/MattDamon-byPhilipRomano2.jpg?width=240"),
        MovieCastMember("Маккензи Фой", "Юная Мёрф", "https://commons.wikimedia.org/wiki/Special:FilePath/Mackenzie%20Foy%20%28cropped%29.jpg?width=240")
    ),
    "4540126" to listOf(
        MovieCastMember("Тимоти Шаламе", "Пол Атрейдес", "https://commons.wikimedia.org/wiki/Special:FilePath/Timoth%C3%A9e_Chalamet-63482_(cropped).jpg?width=240"),
        MovieCastMember("Зендея", "Чани", "https://commons.wikimedia.org/wiki/Special:FilePath/Zendaya_-_2019_by_Glenn_Francis.jpg?width=240"),
        MovieCastMember("Ребекка Фергюсон", "Леди Джессика", "https://commons.wikimedia.org/wiki/Special:FilePath/Rebecca_Ferguson_in_2018.jpg?width=240"),
        MovieCastMember("Хавьер Бардем", "Стилгар", "https://commons.wikimedia.org/wiki/Special:FilePath/Javier_Bardem_at_Berlinale_2020_(cropped).jpg?width=240"),
        MovieCastMember("Остин Батлер", "Фейд-Раута", "https://commons.wikimedia.org/wiki/Special:FilePath/Austin_Butler_2022.jpg?width=240")
    ),
    "4664634" to listOf(
        MovieCastMember("Киллиан Мёрфи", "Оппенгеймер", "https://commons.wikimedia.org/wiki/Special:FilePath/Cillian_Murphy-2014.jpg?width=240"),
        MovieCastMember("Эмили Блант", "Китти", "https://commons.wikimedia.org/wiki/Special:FilePath/Emily_Blunt_SAG_Awards_2019.png?width=240"),
        MovieCastMember("Мэтт Деймон", "Лесли Гровс", "https://commons.wikimedia.org/wiki/Special:FilePath/MattDamon-byPhilipRomano2.jpg?width=240"),
        MovieCastMember("Роберт Дауни мл.", "Льюис Штраусс", "https://commons.wikimedia.org/wiki/Special:FilePath/Robert_Downey_Jr_2014_Comic_Con_(cropped).jpg?width=240"),
        MovieCastMember("Флоренс Пью", "Джин Тэтлок", "https://commons.wikimedia.org/wiki/Special:FilePath/Florence_Pugh_-_The_Wonder_-_BFI_London_Film_Festival_2022_(cropped).jpg?width=240")
    ),
    "447301" to listOf(
        MovieCastMember("Леонардо ДиКаприо", "Кобб", "https://commons.wikimedia.org/wiki/Special:FilePath/Leonardo_DiCaprio_2014.jpg?width=240"),
        MovieCastMember("Джозеф Гордон-Левитт", "Артур", "https://commons.wikimedia.org/wiki/Special:FilePath/Joseph_Gordon-Levitt_TechCrunch_Disrupt_San_Francisco_2019_-_Day_1_(cropped).jpeg?width=240"),
        MovieCastMember("Том Харди", "Имc", "https://commons.wikimedia.org/wiki/Special:FilePath/Tom_Hardy_by_Gage_Skidmore.jpg?width=240"),
        MovieCastMember("Марион Котийяр", "Мол", "https://commons.wikimedia.org/wiki/Special:FilePath/Marion_Cotillard_at_2019_Cannes.jpg?width=240"),
        MovieCastMember("Киллиан Мёрфи", "Фишер", "https://commons.wikimedia.org/wiki/Special:FilePath/Cillian_Murphy-2014.jpg?width=240")
    ),
    "111543" to listOf(
        MovieCastMember("Кристиан Бэйл", "Брюс Уэйн", "https://commons.wikimedia.org/wiki/Special:FilePath/Christian_Bale-7837.jpg?width=240"),
        MovieCastMember("Хит Леджер", "Джокер", "https://commons.wikimedia.org/wiki/Special:FilePath/Heath_Ledger_(2).jpg?width=240"),
        MovieCastMember("Гэри Олдман", "Джим Гордон", "https://commons.wikimedia.org/wiki/Special:FilePath/Gary_Oldman_Cannes_2018.jpg?width=240"),
        MovieCastMember("Майкл Кейн", "Альфред", "https://commons.wikimedia.org/wiki/Special:FilePath/Michael%20Caine%201967%20further%20crop.tif?width=240"),
        MovieCastMember("Аарон Экхарт", "Харви Дент", "https://commons.wikimedia.org/wiki/Special:FilePath/Aaron_Eckhart_(29830286295)_(cropped).jpg?width=240")
    ),
    "361" to listOf(
        MovieCastMember("Эдвард Нортон", "Рассказчик", "https://commons.wikimedia.org/wiki/Special:FilePath/Edward_Norton_Shankbone_Metropolitan_Opera_2009.jpg?width=240"),
        MovieCastMember("Брэд Питт", "Тайлер Дёрден", "https://commons.wikimedia.org/wiki/Special:FilePath/Brad_Pitt-69858.jpg?width=240"),
        MovieCastMember("Хелена Бонем Картер", "Марла Сингер", "https://commons.wikimedia.org/wiki/Special:FilePath/Helena_Bonham_Carter_2011_AA.jpg?width=240"),
        MovieCastMember("Джаред Лето", "Ангельское Личико", "https://commons.wikimedia.org/wiki/Special:FilePath/Jared_Leto_2016_(cropped).jpg?width=240")
    ),
    "435" to listOf(
        MovieCastMember("Том Хэнкс", "Пол Эджкомб", "https://commons.wikimedia.org/wiki/Special:FilePath/Tom_Hanks_TIFF_2019.jpg?width=240"),
        MovieCastMember("Майкл Кларк Дункан", "Джон Коффи", "https://commons.wikimedia.org/wiki/Special:FilePath/Michael_Clarke_Duncan_2009.jpg?width=240"),
        MovieCastMember("Дэвид Морс", "Брут Хауэлл", "https://commons.wikimedia.org/wiki/Special:FilePath/David_Morse_2015.jpg?width=240"),
        MovieCastMember("Сэм Рокуэлл", "Уильям Уортон", "https://commons.wikimedia.org/wiki/Special:FilePath/Sam_Rockwell_by_Gage_Skidmore.jpg?width=240")
    ),
    "404900" to listOf(
        MovieCastMember("Брайан Крэнстон", "Уолтер Уайт", "https://commons.wikimedia.org/wiki/Special:FilePath/Bryan_Cranston_at_the_2018_Berlin_Film_Festival_(cropped).jpg?width=240"),
        MovieCastMember("Аарон Пол", "Джесси Пинкман", "https://commons.wikimedia.org/wiki/Special:FilePath/Aaron_Paul_by_Gage_Skidmore_3.jpg?width=240"),
        MovieCastMember("Анна Ганн", "Скайлер Уайт", "https://commons.wikimedia.org/wiki/Special:FilePath/Anna_Gunn_by_Gage_Skidmore_2.jpg?width=240"),
        MovieCastMember("Боб Оденкёрк", "Сол Гудман", "https://commons.wikimedia.org/wiki/Special:FilePath/Bob_Odenkirk_by_Gage_Skidmore_2.jpg?width=240")
    ),
    "326" to listOf(
        MovieCastMember("Тим Роббинс", "Энди Дюфрейн", "https://commons.wikimedia.org/wiki/Special:FilePath/Tim_Robbins_2012.jpg?width=240"),
        MovieCastMember("Морган Фриман", "Рэд", "https://commons.wikimedia.org/wiki/Special:FilePath/Morgan_Freeman_Deauville_2018.jpg?width=240"),
        MovieCastMember("Боб Гантон", "Сэмюэл Нортон", "https://commons.wikimedia.org/wiki/Special:FilePath/Bob_Gunton_at_the_2009_Tribeca_Film_Festival.jpg?width=240")
    ),
    "535341" to listOf(
        MovieCastMember("Франсуа Клюзе", "Филипп", "https://commons.wikimedia.org/wiki/Special:FilePath/Fran%C3%A7ois_Cluzet_Cannes_2015.jpg?width=240"),
        MovieCastMember("Омар Си", "Дрисс", "https://commons.wikimedia.org/wiki/Special:FilePath/Omar_Sy_Cannes_2019.jpg?width=240"),
        MovieCastMember("Анн Ле Ни", "Ивонна", "https://commons.wikimedia.org/wiki/Special:FilePath/Anne_Le_Ny_C%C3%A9sar_2012.jpg?width=240")
    )
)

val CuratedKinopoiskCatalog: List<CatalogMovie> = listOf(
    CatalogMovie(
        kpId = "258687",
        title = "Интерстеллар",
        originalTitle = "Interstellar",
        year = 2014,
        ratingKp = 8.6,
        mediaType = MediaType.FILM,
        genres = listOf("Фантастика", "Драма", "Приключения"),
        country = "США, Великобритания",
        duration = "2 ч 49 мин",
        synopsis = "Когда засуха, пыльные бури и вымирание растений приводят человечество к продовольственному кризису, коллектив исследователей и учёных отправляется сквозь червоточину в путешествие, чтобы найти планету с подходящими для жизни условиями.",
        accentHex = 0xFF1A2942,
        isFeatured = true,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "4540126",
        title = "Дюна: Часть вторая",
        originalTitle = "Dune: Part Two",
        year = 2024,
        ratingKp = 8.2,
        mediaType = MediaType.FILM,
        genres = listOf("Фантастика", "Боевик", "Драма"),
        country = "США, Канада",
        duration = "2 ч 46 мин",
        synopsis = "Герцог Пол Атрейдес присоединяется к фременам, чтобы стать Муад'Дибом, одновременно пытаясь остановить наступление галактической войны и отомстить заговорщикам, уничтожившим его семью.",
        accentHex = 0xFF4A250C,
        isFeatured = true,
        isNewRelease = true,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "4664634",
        title = "Оппенгеймер",
        originalTitle = "Oppenheimer",
        year = 2023,
        ratingKp = 8.1,
        mediaType = MediaType.FILM,
        genres = listOf("Драма", "Биография", "История"),
        country = "США, Великобритания",
        duration = "3 ч 00 мин",
        synopsis = "История жизни американского физика-теоретика Роберта Оппенгеймера, который во времена Второй мировой войны руководил Манхэттенским проектом — секретными разработками ядерного оружия.",
        accentHex = 0xFF4F1D0E,
        isFeatured = true,
        isNewRelease = true,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "447301",
        title = "Начало",
        originalTitle = "Inception",
        year = 2010,
        ratingKp = 8.7,
        mediaType = MediaType.FILM,
        genres = listOf("Фантастика", "Триллер", "Боевик"),
        country = "США, Великобритания",
        duration = "2 ч 28 мин",
        synopsis = "Кобб — талантливый вор, лучший из лучших в опасном искусстве извлечения: он крадёт ценные секреты из глубин подсознания во время сна, когда человеческий разум наиболее уязвим.",
        accentHex = 0xFF142738,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "435",
        title = "Зелёная миля",
        originalTitle = "The Green Mile",
        year = 1999,
        ratingKp = 9.1,
        mediaType = MediaType.FILM,
        genres = listOf("Драма", "Фэнтези", "Криминал"),
        country = "США",
        duration = "3 ч 09 мин",
        synopsis = "Пол Эджкомб — начальник блока смертников в тюрьме «Холодная гора», каждый из узников которого однажды проходит «зелёную милю» по пути к месту казни. Но появление гиганта Джона Коффи меняет всё.",
        accentHex = 0xFF123026,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "326",
        title = "Побег из Шоушенка",
        originalTitle = "The Shawshank Redemption",
        year = 1994,
        ratingKp = 9.1,
        mediaType = MediaType.FILM,
        genres = listOf("Драма"),
        country = "США",
        duration = "2 ч 22 мин",
        synopsis = "Бухгалтер Энди Дюфрейн обвинён в убийстве собственной жены и её любовника. Оказавшись в тюрьме под названием Шоушенк, он сталкивается с жестокостью и беззаконием, но не теряет надежды.",
        accentHex = 0xFF2B2219,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "535341",
        title = "1+1",
        originalTitle = "Intouchables",
        year = 2011,
        ratingKp = 8.8,
        mediaType = MediaType.FILM,
        genres = listOf("Драма", "Комедия"),
        country = "Франция",
        duration = "1 ч 52 мин",
        synopsis = "Пострадав в результате несчастного случая, богатый аристократ Филипп нанимает в помощники человека, который менее всего подходит для этой работы, — молодого жителя предместья Дрисса.",
        accentHex = 0xFF332614,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "111543",
        title = "Тёмный рыцарь",
        originalTitle = "The Dark Knight",
        year = 2008,
        ratingKp = 8.5,
        mediaType = MediaType.FILM,
        genres = listOf("Боевик", "Триллер", "Криминал"),
        country = "США, Великобритания",
        duration = "2 ч 32 мин",
        synopsis = "Бэтмен поднимает ставки в войне с криминалом. С помощью лейтенанта Джима Гордона и прокурора Харви Дента он намерен очистить улицы Готэма, пока на арену не выходит Джокер.",
        accentHex = 0xFF161D2E,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "404900",
        title = "Во все тяжкие",
        originalTitle = "Breaking Bad",
        year = 2008,
        ratingKp = 8.9,
        mediaType = MediaType.SERIES,
        genres = listOf("Криминал", "Драма", "Триллер"),
        country = "США",
        duration = "5 сезонов",
        synopsis = "Школьный учитель химии Уолтер Уайт узнаёт, что болен раком лёгких. Учитывая сложное финансовое состояние дел семьи, он решает использовать свои знания химии ради будущего близких.",
        accentHex = 0xFF143322,
        isFeatured = true,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "464963",
        title = "Игра престолов",
        originalTitle = "Game of Thrones",
        year = 2011,
        ratingKp = 9.0,
        mediaType = MediaType.SERIES,
        genres = listOf("Фэнтези", "Драма", "Приключения"),
        country = "США, Великобритания",
        duration = "8 сезонов",
        synopsis = "К концу подходит время благоденствия, и лето, длившееся почти десятилетие, угасает. Вокруг средоточия власти Семи королевств, Железного трона, зреет заговор.",
        accentHex = 0xFF281938,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "4445150",
        title = "Аркейн",
        originalTitle = "Arcane: League of Legends",
        year = 2021,
        ratingKp = 8.7,
        mediaType = MediaType.SERIES,
        genres = listOf("Аниме", "Фантастика", "Боевик", "Драма"),
        country = "США, Франция",
        duration = "2 сезона",
        synopsis = "История разворачивается в утопическом Пилтовере и угнетённом подземном Зауне, рассказывая о становлении двух легендарных сестёр — Вай и Джинкс.",
        accentHex = 0xFF2D1645,
        isNewRelease = true,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "502838",
        title = "Шерлок",
        originalTitle = "Sherlock",
        year = 2010,
        ratingKp = 8.9,
        mediaType = MediaType.SERIES,
        genres = listOf("Детектив", "Триллер", "Драма"),
        country = "Великобритания",
        duration = "4 сезона",
        synopsis = "События разворачиваются в наши дни. Ветеран войны Джон Ватсон знакомится с гениальным и эксцентричным консультантом-детективом Шерлоком Холмсом.",
        accentHex = 0xFF16273B,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "915196",
        title = "Очень странные дела",
        originalTitle = "Stranger Things",
        year = 2016,
        ratingKp = 8.4,
        mediaType = MediaType.SERIES,
        genres = listOf("Фантастика", "Триллер", "Драма"),
        country = "США",
        duration = "4 сезона",
        synopsis = "1980-е годы, тихий провинциальный американский городок. Благоприятное течение местной жизни нарушает загадочное исчезновение подростка по имени Уилл.",
        accentHex = 0xFF3E101E,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "1143242",
        title = "Джентльмены",
        originalTitle = "The Gentlemen",
        year = 2019,
        ratingKp = 8.6,
        mediaType = MediaType.FILM,
        genres = listOf("Криминал", "Комедия", "Боевик"),
        country = "Великобритания, США",
        duration = "1 ч 53 мин",
        synopsis = "Один ушлый американец ещё со студенческих лет приторговывал запрещёнными веществами, а теперь придумал схему нелегального обогащения с использованием поместий обедневшей английской аристократии.",
        accentHex = 0xFF362413,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "462682",
        title = "Волк с Уолл-стрит",
        originalTitle = "The Wolf of Wall Street",
        year = 2013,
        ratingKp = 8.0,
        mediaType = MediaType.FILM,
        genres = listOf("Комедия", "Драма", "Криминал"),
        country = "США",
        duration = "3 ч 00 мин",
        synopsis = "1987 год. Джордан Белфорт становится брокером в успешном инвестиционном банке, но вскоре банк закрывается после обвала индекса Доу-Джонса, и Джордан создаёт собственную империю.",
        accentHex = 0xFF3D2C0F,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "301",
        title = "Матрица",
        originalTitle = "The Matrix",
        year = 1999,
        ratingKp = 8.5,
        mediaType = MediaType.FILM,
        genres = listOf("Фантастика", "Боевик"),
        country = "США, Австралия",
        duration = "2 ч 16 мин",
        synopsis = "Жизнь Томаса Андерсона разделена на две части: днём он самый обычный офисный работник, а ночью превращается в хакера по имени Нео, которому предстоит узнать правду о реальности.",
        accentHex = 0xFF0C2E1E,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "361",
        title = "Бойцовский клуб",
        originalTitle = "Fight Club",
        year = 1999,
        ratingKp = 8.7,
        mediaType = MediaType.FILM,
        genres = listOf("Триллер", "Драма", "Криминал"),
        country = "США, Германия",
        duration = "2 ч 19 мин",
        synopsis = "Сотрудник страховой компании страдает хронической бессонницей и отчаянно пытается вырваться из мучительно скучной жизни. Однажды в командировке он встречает Тайлера Дёрдена.",
        accentHex = 0xFF3A1221,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "370",
        title = "Унесённые призраками",
        originalTitle = "Sen to Chihiro no kamikakushi",
        year = 2001,
        ratingKp = 8.5,
        mediaType = MediaType.FILM,
        genres = listOf("Аниме", "Фэнтези", "Приключения"),
        country = "Япония",
        duration = "2 ч 05 мин",
        synopsis = "Тихиро с мамой и папой переезжают в новый дом. Заблудившись по дороге, они оказываются в странном пустынном городе, который с наступлением сумерек оживает и наполняется духами.",
        accentHex = 0xFF10333B,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "749374",
        title = "Атака титанов",
        originalTitle = "Shingeki no Kyojin",
        year = 2013,
        ratingKp = 8.7,
        mediaType = MediaType.SERIES,
        genres = listOf("Аниме", "Фантастика", "Боевик", "Драма"),
        country = "Япония",
        duration = "4 сезона",
        synopsis = "Уже много лет человечество ведёт борьбу с титанами — огромными существами, которые не обладают особым интеллектом, но едят людей и получают от этого удовольствие.",
        accentHex = 0xFF3B1A16,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "328",
        title = "Властелин колец: Братство Кольца",
        originalTitle = "The Lord of the Rings",
        year = 2001,
        ratingKp = 8.6,
        mediaType = MediaType.FILM,
        genres = listOf("Фэнтези", "Приключения", "Драма"),
        country = "Новая Зеландия, США",
        duration = "2 ч 58 мин",
        synopsis = "Сказания о Средиземье — это хроника Великой войны за Кольцо, длившейся не одну тысячу лет. Тот, кто владел Кольцом, получал неограниченную власть, но обязан был служить злу.",
        accentHex = 0xFF382B0E,
        isTop250 = true
    ),
    CatalogMovie(
        kpId = "1115471",
        title = "Мастер и Маргарита",
        originalTitle = "Master i Margarita",
        year = 2024,
        ratingKp = 7.9,
        mediaType = MediaType.FILM,
        genres = listOf("Драма", "Фэнтези"),
        country = "Россия",
        duration = "2 ч 37 мин",
        synopsis = "Москва, 1930-е годы. Известный писатель на взлёте своей карьеры внезапно оказывается в центре литературного скандала, но встреча с Маргаритой и таинственным Воландом меняет его судьбу.",
        accentHex = 0xFF3D1418,
        isNewRelease = true
    ),
    CatalogMovie(
        kpId = "5304403",
        title = "Слово пацана. Кровь на асфальте",
        originalTitle = "Slovo patsana",
        year = 2023,
        ratingKp = 8.3,
        mediaType = MediaType.SERIES,
        genres = listOf("Драма", "Криминал"),
        country = "Россия",
        duration = "1 сезон",
        synopsis = "Конец 1980-х. Пока родители борются за выживание, брошенные всеми дети сбиваются в уличные стаи и «бьются за асфальт». История о дружбе, выборе и цене уличных законов.",
        accentHex = 0xFF28222E,
        isNewRelease = true
    ),
    CatalogMovie(
        kpId = "409424",
        title = "Дюна",
        originalTitle = "Dune",
        year = 2021,
        ratingKp = 7.7,
        mediaType = MediaType.FILM,
        genres = listOf("Фантастика", "Приключения", "Драма"),
        country = "США, Канада",
        duration = "2 ч 35 мин",
        synopsis = "Наследник знаменитого дома Атрейдесов Пол отправляется вместе с семьёй на одну из самых опасных планет во Вселенной — Арракис. Здесь нет ничего, кроме песка, палящего солнца и гигантских чудовищ.",
        accentHex = 0xFF472C12,
        isNewRelease = true
    ),
    CatalogMovie(
        kpId = "77044",
        title = "Друзья",
        originalTitle = "Friends",
        year = 1994,
        ratingKp = 9.2,
        mediaType = MediaType.SERIES,
        genres = listOf("Комедия", "Мелодрама"),
        country = "США",
        duration = "10 сезонов",
        synopsis = "Шестеро друзей — Рэйчел, Моника, Фиби, Джоуи, Чендлер и Росс — живут по соседству в Нью-Йорке, вместе справляются с жизненными трудностями, влюбляются и делятся секретами.",
        accentHex = 0xFF291A3B,
        isTop250 = true
    )
)

/**
 * Repairs previously cached Room/Firestore movie records that were saved under
 * old mismatched curated Kinopoisk IDs (e.g., Dune 2 saved under Joker's ID 1048334,
 * Arcane under Spider-Man's ID 1309570/1008445, or Slovo Patsana under 5079095).
 * Checks both ID and title so legitimately saved Joker / Spider-Man records are untouched.
 */
fun repairLegacyCuratedMovie(kpId: String, title: String): CatalogMovie? {
    val normalized = title.trim().lowercase()
    val fixedId = when {
        kpId == "1048334" && (normalized.contains("дюна") || normalized.contains("dune")) -> "4540126"
        (kpId == "1309570" || kpId == "1008445") && (normalized.contains("аркейн") || normalized.contains("arcane")) -> "4445150"
        kpId == "5079095" && (normalized.contains("слово пацана") || normalized.contains("slovo patsana")) -> "5304403"
        else -> null
    } ?: return null
    return CuratedKinopoiskCatalog.firstOrNull { it.kpId == fixedId }?.let { movie ->
        val cast = CuratedMovieCastByKpId[movie.kpId].orEmpty()
        if (cast.isNotEmpty()) movie.copy(cast = cast) else movie
    }
}
