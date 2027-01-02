package com.example.kinopoisk.domain

import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.RecommendedMovie
import com.example.kinopoisk.data.WatchedItem
import kotlin.math.abs
import kotlin.math.roundToInt

object RecommendationEngine {

    /**
     * Builds personalized movie recommendations based on the user's chosen [basis]
     * and incorporates explicit 1..10 [userRatings]:
     * - High ratings (8..10) strongly reinforce matching genres and act as top taste anchors.
     * - Low ratings (1..4) gently down-weight disliked genres so recommendations adapt to taste.
     */
    fun generateRecommendations(
        basis: RecommendationBasis,
        allMovies: List<CatalogMovie>,
        watchedItems: List<WatchedItem>,
        likedMovies: List<CatalogMovie>,
        favoriteMovies: List<CatalogMovie>,
        userRatings: Map<String, Int> = emptyMap(),
        limit: Int = 8,
        liveCandidates: List<CatalogMovie> = emptyList(),
        liveReasonHints: Map<String, String> = emptyMap(),
        refreshSeed: Int = 0
    ): List<RecommendedMovie> {
        val watchedIds = watchedItems.map { it.movie.kpId }.toSet()
        val mergedPoolMap = LinkedHashMap<String, CatalogMovie>()
        // Prefer richer curated metadata first, then append all live-discovered online candidates
        allMovies.forEach { mergedPoolMap[it.kpId] = it }
        liveCandidates.forEach { live ->
            val existing = mergedPoolMap[live.kpId]
            if (existing == null) {
                mergedPoolMap[live.kpId] = live
            } else if (existing.genres.size <= 1 && live.genres.size > 1) {
                mergedPoolMap[live.kpId] = existing.copy(genres = live.genres)
            }
        }
        val candidatePool = mergedPoolMap.values.toList()

        val movieById = buildMap {
            candidatePool.forEach { put(it.kpId, it) }
            watchedItems.forEach { put(it.movie.kpId, it.movie) }
            likedMovies.forEach { put(it.kpId, it) }
            favoriteMovies.forEach { put(it.kpId, it) }
        }

        val highRatedSeeds = userRatings
            .filterValues { it >= 8 }
            .entries
            .sortedByDescending { it.value }
            .mapNotNull { movieById[it.key] }

        val lowRatedMovies = userRatings
            .filterValues { it in 1..4 }
            .keys
            .mapNotNull { movieById[it] }

        val likedAndFavCombined: List<CatalogMovie> = buildList {
            val map = LinkedHashMap<String, CatalogMovie>()
            likedMovies.forEach { map[it.kpId] = it }
            favoriteMovies.forEach { map.putIfAbsent(it.kpId, it) }
            addAll(map.values)
        }

        val baseSeeds: List<CatalogMovie> = when (basis) {
            RecommendationBasis.WATCHED -> watchedItems.map { it.movie }.ifEmpty { likedAndFavCombined }
            RecommendationBasis.LIKED -> likedAndFavCombined.ifEmpty { watchedItems.map { it.movie } }
        }

        val combinedSeeds = LinkedHashMap<String, CatalogMovie>()
        highRatedSeeds.forEach { combinedSeeds[it.kpId] = it }
        baseSeeds.forEach { combinedSeeds.putIfAbsent(it.kpId, it) }
        val seeds = combinedSeeds.values.toList()

        val seedIds = seeds.map { it.kpId }.toSet()
        val lowRatedIds = lowRatedMovies.map { it.kpId }.toSet()
        val candidates = candidatePool.filter {
            it.kpId !in watchedIds && it.kpId !in seedIds && it.kpId !in lowRatedIds
        }
            .ifEmpty { candidatePool.filter { it.kpId !in seedIds && it.kpId !in lowRatedIds } }
            .ifEmpty { candidatePool.filter { it.kpId !in lowRatedIds } }

        if (seeds.isEmpty()) {
            return emptyList()
        }

        // Compute weighted genre & media-type taste profile
        val genreWeights = mutableMapOf<String, Double>()
        val dislikedGenrePenalties = mutableMapOf<String, Double>()
        var filmCount = 0
        var seriesCount = 0
        var yearSum = 0
        var yearCount = 0

        val genericGenreLabels = setOf("фильм", "сериал", "кино")

        seeds.forEachIndexed { idx, seed ->
            val recencyBoost = 1.0 + ((seeds.size - idx).toDouble() / seeds.size.coerceAtLeast(1) * 0.35)
            val userScore = userRatings[seed.kpId]
            val ratingMultiplier = when {
                userScore == null -> 1.0
                userScore >= 9 -> 1.85
                userScore == 8 -> 1.45
                userScore in 6..7 -> 1.05
                userScore == 5 -> 0.7
                else -> 0.25
            }
            seed.genres.forEachIndexed { gIdx, genre ->
                val key = genre.lowercase()
                if (key in genericGenreLabels) return@forEachIndexed
                val primaryBoost = if (gIdx == 0) 1.35 else 1.0
                genreWeights[key] = (genreWeights[key] ?: 0.0) + recencyBoost * primaryBoost * ratingMultiplier
            }
            if (seed.mediaType == MediaType.SERIES) seriesCount++ else filmCount++
            if (seed.year > 1900) {
                yearSum += seed.year
                yearCount++
            }
        }

        lowRatedMovies.forEach { disliked ->
            val penaltyStrength = (5 - (userRatings[disliked.kpId] ?: 4)).coerceIn(1, 4) * 5.0
            disliked.genres.forEach { genre ->
                val key = genre.lowercase()
                if (key !in genericGenreLabels) {
                    dislikedGenrePenalties[key] = (dislikedGenrePenalties[key] ?: 0.0) + penaltyStrength
                }
            }
        }

        val maxGenreWeight = genreWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val avgYear = if (yearCount > 0) yearSum / yearCount else 2015
        val preferredType = when {
            seriesCount > filmCount -> MediaType.SERIES
            filmCount > seriesCount -> MediaType.FILM
            else -> null
        }

        val liveIds = liveCandidates.map { it.kpId }.toSet()

        return candidates.map { candidate ->
            var score = 0.0

            // 1. Genre affinity (up to 60 pts), normalized by genre count, minus penalties from low-rated genres
            val matchedGenres = mutableListOf<String>()
            val effectiveGenreCount = candidate.genres
                .count { it.lowercase() !in genericGenreLabels }
                .coerceAtLeast(1)
            val genreNormFactor = kotlin.math.sqrt(effectiveGenreCount.toDouble())
            var positiveGenreScore = 0.0
            var penaltyGenreScore = 0.0
            candidate.genres.forEach { genre ->
                val key = genre.lowercase()
                if (key in genericGenreLabels) return@forEach
                val weight = genreWeights[key]
                if (weight != null) {
                    positiveGenreScore += (weight / maxGenreWeight) * 28.0
                    matchedGenres.add(genre)
                }
                val penalty = dislikedGenrePenalties[key]
                if (penalty != null) {
                    val effectivePenalty = if (weight == null) penalty else penalty * 0.45
                    penaltyGenreScore += effectivePenalty
                }
            }
            score += (positiveGenreScore / genreNormFactor) - penaltyGenreScore.coerceAtMost(24.0)
            score = score.coerceIn(-12.0, 60.0)

            // 2. Live online semantic relevance boost — quality-gated so unrated stubs never beat 8.0+ hits
            val liveHint = liveReasonHints[candidate.kpId].orEmpty()
            if (candidate.kpId in liveIds) {
                val qualityScale = when {
                    candidate.ratingKp >= 7.4 -> 1.0
                    candidate.ratingKp >= 6.8 -> 0.82
                    candidate.ratingKp == 0.0 -> 0.55
                    else -> 0.25
                }
                val baseBoost = when {
                    liveHint.contains("режиссёр", ignoreCase = true) ||
                        liveHint.contains("вселенн", ignoreCase = true) ||
                        liveHint.contains("франшиз", ignoreCase = true) ||
                        liveHint.contains("стиль", ignoreCase = true) -> 24.0
                    liveHint.isNotBlank() -> 17.0
                    else -> 11.0
                }
                score += baseBoost * qualityScale
            }

            // 3. Media type affinity (up to 12 pts)
            if (preferredType == null || candidate.mediaType == preferredType) {
                score += 12.0
            }

            // 4. Era similarity (up to 10 pts)
            if (candidate.year > 1900) {
                val yearDiff = abs(candidate.year - avgYear)
                score += (10.0 - (yearDiff * 0.35)).coerceIn(0.0, 10.0)
            }

            // 5. Quality / Kinopoisk rating curve (up to 20 pts; penalize low-rated noise)
            score += when {
                candidate.ratingKp >= 6.5 -> ((candidate.ratingKp - 6.5) * 8.0).coerceAtMost(20.0)
                candidate.ratingKp > 0.0 -> -10.0
                else -> 3.0
            }

            // 6. Controlled diversity jitter when user clicks "Обновить" (refreshSeed > 0)
            val rotationJitter = if (refreshSeed > 0) {
                val h = ((candidate.kpId.hashCode() * 31) xor (refreshSeed * 7919)) and 0x7FFFFFFF
                (h % 21).toDouble() - 7.0
            } else {
                0.0
            }

            // Find best anchor seed (favoring highly user-rated seeds when genres match)
            val bestAnchor = seeds.maxByOrNull { seed ->
                var overlap = seed.genres.count { g ->
                    g.lowercase() !in genericGenreLabels &&
                        candidate.genres.any { it.equals(g, ignoreCase = true) }
                } * 3
                if (seed.mediaType == candidate.mediaType) overlap += 1
                val anchorRating = userRatings[seed.kpId]
                if (anchorRating != null && anchorRating >= 8 && overlap > 0) {
                    overlap += (anchorRating - 6)
                }
                overlap
            }

            val matchPercent = (66 + score * 0.34).roundToInt().coerceIn(72, 98)
            val reason = buildReason(
                basis = basis,
                anchor = bestAnchor,
                anchorUserRating = bestAnchor?.let { userRatings[it.kpId] },
                matchedGenres = matchedGenres,
                candidate = candidate,
                liveHint = liveHint
            )

            Triple(candidate, score + rotationJitter, RecommendedMovie(candidate, matchPercent, reason))
        }.let { scored ->
            // MMR-style diversity re-ranking: avoid stacking identical genres or franchises consecutively
            val remaining = scored.sortedByDescending { it.second }.toMutableList()
            val picked = mutableListOf<RecommendedMovie>()
            val primaryGenreCounts = mutableMapOf<String, Int>()
            val usedTitleStems = mutableSetOf<String>()

            while (picked.size < limit && remaining.isNotEmpty()) {
                var bestIdx = 0
                var bestAdjusted = Double.NEGATIVE_INFINITY
                for (i in remaining.indices) {
                    val (movie, rawScore, _) = remaining[i]
                    val pGenre = movie.genres.firstOrNull { it.lowercase() !in genericGenreLabels }?.lowercase().orEmpty()
                    val stem = movie.title.lowercase().substringBefore(":").substringBefore(" ").take(8)
                    val genreCount = primaryGenreCounts[pGenre] ?: 0
                    var adjusted = rawScore
                    if (pGenre.isNotEmpty() && genreCount >= 2) {
                        adjusted -= (genreCount - 1) * 7.5
                    }
                    if (stem.length >= 4 && stem in usedTitleStems) {
                        adjusted -= 14.0
                    }
                    if (adjusted > bestAdjusted) {
                        bestAdjusted = adjusted
                        bestIdx = i
                    }
                }
                val chosen = remaining.removeAt(bestIdx)
                val pGenre = chosen.first.genres.firstOrNull { it.lowercase() !in genericGenreLabels }?.lowercase().orEmpty()
                val stem = chosen.first.title.lowercase().substringBefore(":").substringBefore(" ").take(8)
                if (pGenre.isNotEmpty()) primaryGenreCounts[pGenre] = (primaryGenreCounts[pGenre] ?: 0) + 1
                if (stem.length >= 4) usedTitleStems.add(stem)
                picked.add(chosen.third)
            }
            picked
        }
    }

    private fun buildReason(
        basis: RecommendationBasis,
        anchor: CatalogMovie?,
        anchorUserRating: Int?,
        matchedGenres: List<String>,
        candidate: CatalogMovie,
        liveHint: String = ""
    ): String {
        val genreSuffix = matchedGenres.take(2).joinToString(", ")
        return when {
            liveHint.isNotBlank() -> liveHint
            anchor != null && anchorUserRating != null && anchorUserRating >= 8 && genreSuffix.isNotBlank() -> {
                "Вы оценили «${anchor.title}» на $anchorUserRating/10 · $genreSuffix"
            }
            anchor != null && genreSuffix.isNotBlank() -> {
                "Похоже на «${anchor.title}» · $genreSuffix"
            }
            anchor != null -> {
                if (basis == RecommendationBasis.LIKED) {
                    "В духе «${anchor.title}»"
                } else {
                    "После «${anchor.title}» · ${candidate.mediaTypeLabel}"
                }
            }
            genreSuffix.isNotBlank() -> "Под ваш вкус · $genreSuffix"
            candidate.ratingKp > 0.0 -> "Высокий рейтинг ${candidate.formattedRating}"
            else -> candidate.mediaTypeLabel
        }
    }
}
