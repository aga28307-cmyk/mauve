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
        limit: Int = 8
    ): List<RecommendedMovie> {
        val watchedIds = watchedItems.map { it.movie.kpId }.toSet()
        val movieById = buildMap {
            allMovies.forEach { put(it.kpId, it) }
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

        val baseSeeds: List<CatalogMovie> = when (basis) {
            RecommendationBasis.WATCHED -> watchedItems.map { it.movie }
            RecommendationBasis.LIKED -> {
                val combined = LinkedHashMap<String, CatalogMovie>()
                likedMovies.forEach { combined[it.kpId] = it }
                favoriteMovies.forEach { combined.putIfAbsent(it.kpId, it) }
                combined.values.toList()
            }
        }

        val combinedSeeds = LinkedHashMap<String, CatalogMovie>()
        highRatedSeeds.forEach { combinedSeeds[it.kpId] = it }
        baseSeeds.forEach { combinedSeeds.putIfAbsent(it.kpId, it) }
        val seeds = combinedSeeds.values.toList()

        val seedIds = seeds.map { it.kpId }.toSet()
        val lowRatedIds = lowRatedMovies.map { it.kpId }.toSet()
        val candidates = allMovies.filter {
            it.kpId !in watchedIds && it.kpId !in seedIds && it.kpId !in lowRatedIds
        }
            .ifEmpty { allMovies.filter { it.kpId !in seedIds } }
            .ifEmpty { allMovies }

        if (seeds.isEmpty()) {
            return candidates
                .sortedByDescending { it.ratingKp }
                .take(limit)
                .map { movie ->
                    val pct = (78 + ((movie.ratingKp - 7.5).coerceAtLeast(0.0) * 10)).roundToInt().coerceIn(76, 95)
                    RecommendedMovie(
                        movie = movie,
                        matchPercent = pct,
                        reason = if (basis == RecommendationBasis.LIKED) {
                            "Поставьте лайк или оценку фильмам для точного подбора • Топ КП"
                        } else {
                            "Отметьте просмотренные фильмы или оцените их для точного подбора"
                        }
                    )
                }
        }

        // Compute weighted genre & media-type taste profile
        val genreWeights = mutableMapOf<String, Double>()
        val dislikedGenrePenalties = mutableMapOf<String, Double>()
        var filmCount = 0
        var seriesCount = 0
        var yearSum = 0
        var yearCount = 0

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
                val primaryBoost = if (gIdx == 0) 1.35 else 1.0
                val key = genre.lowercase()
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
                dislikedGenrePenalties[key] = (dislikedGenrePenalties[key] ?: 0.0) + penaltyStrength
            }
        }

        val maxGenreWeight = genreWeights.values.maxOrNull()?.coerceAtLeast(1.0) ?: 1.0
        val avgYear = if (yearCount > 0) yearSum / yearCount else 2015
        val preferredType = when {
            seriesCount > filmCount -> MediaType.SERIES
            filmCount > seriesCount -> MediaType.FILM
            else -> null
        }

        return candidates.map { candidate ->
            var score = 0.0

            // 1. Genre affinity (up to 60 pts) minus penalties from low-rated genres
            val matchedGenres = mutableListOf<String>()
            candidate.genres.forEach { genre ->
                val key = genre.lowercase()
                val weight = genreWeights[key]
                if (weight != null) {
                    score += (weight / maxGenreWeight) * 24.0
                    matchedGenres.add(genre)
                }
                val penalty = dislikedGenrePenalties[key]
                if (penalty != null && weight == null) {
                    score -= penalty.coerceAtMost(18.0)
                }
            }
            score = score.coerceIn(-12.0, 60.0)

            // 2. Media type affinity (up to 12 pts)
            if (preferredType == null || candidate.mediaType == preferredType) {
                score += 12.0
            }

            // 3. Era similarity (up to 10 pts)
            if (candidate.year > 1900) {
                val yearDiff = abs(candidate.year - avgYear)
                score += (10.0 - (yearDiff * 0.35)).coerceIn(0.0, 10.0)
            }

            // 4. Quality / Kinopoisk rating boost (up to 16 pts)
            score += ((candidate.ratingKp - 6.5).coerceAtLeast(0.0) * 6.0).coerceAtMost(16.0)

            // Find best anchor seed (favoring highly user-rated seeds when genres match)
            val bestAnchor = seeds.maxByOrNull { seed ->
                var overlap = seed.genres.count { g ->
                    candidate.genres.any { it.equals(g, ignoreCase = true) }
                } * 3
                if (seed.mediaType == candidate.mediaType) overlap += 1
                val anchorRating = userRatings[seed.kpId]
                if (anchorRating != null && anchorRating >= 8 && overlap > 0) {
                    overlap += (anchorRating - 6)
                }
                overlap
            }

            val matchPercent = (64 + score * 0.35).roundToInt().coerceIn(66, 98)
            val reason = buildReason(
                basis = basis,
                anchor = bestAnchor,
                anchorUserRating = bestAnchor?.let { userRatings[it.kpId] },
                matchedGenres = matchedGenres,
                candidate = candidate
            )

            Triple(candidate, score, RecommendedMovie(candidate, matchPercent, reason))
        }
            .sortedByDescending { it.second }
            .take(limit)
            .map { it.third }
    }

    private fun buildReason(
        basis: RecommendationBasis,
        anchor: CatalogMovie?,
        anchorUserRating: Int?,
        matchedGenres: List<String>,
        candidate: CatalogMovie
    ): String {
        val genreSuffix = matchedGenres.take(2).joinToString(", ")
        return when {
            anchor != null && anchorUserRating != null && anchorUserRating >= 8 && genreSuffix.isNotBlank() -> {
                "Вы оценили «${anchor.title}» на $anchorUserRating/10 • $genreSuffix"
            }
            anchor != null && genreSuffix.isNotBlank() -> {
                "Похоже на «${anchor.title}» • $genreSuffix"
            }
            anchor != null -> {
                if (basis == RecommendationBasis.LIKED) {
                    "Понравится фанатам «${anchor.title}»"
                } else {
                    "После «${anchor.title}» • ${candidate.mediaTypeLabel}"
                }
            }
            genreSuffix.isNotBlank() -> "В вашем вкусе • $genreSuffix"
            else -> "Высокий рейтинг ${candidate.formattedRating}"
        }
    }
}
