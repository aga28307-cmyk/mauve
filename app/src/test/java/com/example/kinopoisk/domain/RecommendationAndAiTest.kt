package com.example.kinopoisk.domain

import com.example.kinopoisk.data.AiMovieAdvisorService
import com.example.kinopoisk.data.CuratedKinopoiskCatalog
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.WatchedItem
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class RecommendationAndAiTest {

    @Test
    fun generatesRecommendationsBasedOnWatchedMovies() {
        val sciFiWatched = listOf(
            WatchedItem(CuratedKinopoiskCatalog.first { it.kpId == "258687" }) // Интерстеллар
        )
        val recs = RecommendationEngine.generateRecommendations(
            basis = RecommendationBasis.WATCHED,
            allMovies = CuratedKinopoiskCatalog,
            watchedItems = sciFiWatched,
            likedMovies = emptyList(),
            favoriteMovies = emptyList(),
            limit = 5
        )
        assertEquals(5, recs.size)
        assertTrue(recs.none { it.movie.kpId == "258687" })
        assertTrue(recs.first().movie.genres.any { it == "Фантастика" || it == "Драма" })
        assertTrue(recs.first().matchPercent in 70..99)
    }

    @Test
    fun generatesRecommendationsBasedOnLikedMovies() {
        val animeLiked = listOf(
            CuratedKinopoiskCatalog.first { it.kpId == "4445150" } // Аркейн
        )
        val recs = RecommendationEngine.generateRecommendations(
            basis = RecommendationBasis.LIKED,
            allMovies = CuratedKinopoiskCatalog,
            watchedItems = emptyList(),
            likedMovies = animeLiked,
            favoriteMovies = emptyList(),
            limit = 5
        )
        assertEquals(5, recs.size)
        assertTrue(recs.none { it.movie.kpId == "4445150" })
        assertTrue(recs.any { it.movie.genres.contains("Аниме") })
    }

    @Test
    fun parsesGeminiAdvisorJsonPayload() {
        val service = AiMovieAdvisorService()
        val rawMarkdownJson = """
            ```json
            {
              "summary": "Подобрал атмосферную фантастику.",
              "movies": [
                {"title": "Начало", "year": 2010, "matchPercent": 96, "reason": "Головоломка от Кристофера Нолана"},
                {"title": "Дюна", "year": 2021, "matchPercent": 92, "reason": "Масштабный космос"}
              ]
            }
            ```
        """.trimIndent()

        val parsed = service.parseAdvisorJsonPayload(rawMarkdownJson)
        assertNotNull(parsed)
        assertEquals("Подобрал атмосферную фантастику.", parsed!!.summary)
        assertEquals(2, parsed.items.size)
        assertEquals("Начало", parsed.items[0].title)
        assertEquals(96, parsed.items[0].matchPercent)
    }

    @Test
    fun semanticAiRecommendsSciFiForSpacePrompt() = runTest {
        val service = AiMovieAdvisorService()
        val result = service.recommendWithSemanticEngine(
            prompt = "Хочу красивую фантастику про космос и время как у Нолана",
            watchedMovies = emptyList(),
            likedMovies = emptyList()
        )
        assertTrue(result.recommendations.isNotEmpty())
        assertTrue(
            result.recommendations.take(3).any {
                it.movie.kpId == "258687" || it.movie.kpId == "447301" || it.movie.kpId == "4540126"
            }
        )
    }

    @Test
    fun highUserRatingsBoostMatchingGenresAndExplainInReason() {
        val recs = RecommendationEngine.generateRecommendations(
            basis = RecommendationBasis.WATCHED,
            allMovies = CuratedKinopoiskCatalog,
            watchedItems = emptyList(),
            likedMovies = emptyList(),
            favoriteMovies = emptyList(),
            userRatings = mapOf("258687" to 10), // Интерстеллар rated 10/10
            limit = 5
        )
        assertEquals(5, recs.size)
        assertTrue(recs.none { it.movie.kpId == "258687" })
        assertTrue(recs.first().movie.genres.any { it == "Фантастика" || it == "Драма" })
        assertTrue(recs.any { it.reason.contains("10/10") })
    }

    @Test
    fun returnsNoRecommendationsWhenUserHasNoSeeds() {
        val recs = RecommendationEngine.generateRecommendations(
            basis = RecommendationBasis.WATCHED,
            allMovies = CuratedKinopoiskCatalog,
            watchedItems = emptyList(),
            likedMovies = emptyList(),
            favoriteMovies = emptyList(),
            userRatings = emptyMap(),
            limit = 5
        )
        assertTrue(recs.isEmpty())
    }

    @Test
    fun lowUserRatingsExcludeDislikedMovieAndDeprioritizeItsGenres() {
        val recs = RecommendationEngine.generateRecommendations(
            basis = RecommendationBasis.LIKED,
            allMovies = CuratedKinopoiskCatalog,
            watchedItems = emptyList(),
            likedMovies = listOf(CuratedKinopoiskCatalog.first { it.kpId == "258687" }),
            favoriteMovies = emptyList(),
            userRatings = mapOf("4445150" to 2), // Аркейн rated 2/10
            limit = 5
        )
        assertTrue(recs.none { it.movie.kpId == "4445150" })
        assertTrue(recs.first().movie.genres.contains("Фантастика"))
    }

    @Test
    fun integratesLiveCandidatesAndUsesLiveDirectorReason() {
        val liveCandidate = com.example.kinopoisk.data.CatalogMovie(
            kpId = "999001",
            title = "Престиж",
            year = 2006,
            ratingKp = 8.5,
            genres = listOf("Фантастика", "Триллер", "Драма")
        )
        val recs = RecommendationEngine.generateRecommendations(
            basis = RecommendationBasis.WATCHED,
            allMovies = CuratedKinopoiskCatalog,
            watchedItems = listOf(WatchedItem(CuratedKinopoiskCatalog.first { it.kpId == "258687" })),
            likedMovies = emptyList(),
            favoriteMovies = emptyList(),
            limit = 8,
            liveCandidates = listOf(liveCandidate),
            liveReasonHints = mapOf("999001" to "Тот же режиссёр, что в «Интерстеллар»")
        )
        val found = recs.firstOrNull { it.movie.kpId == "999001" }
        assertNotNull(found)
        assertTrue(found!!.reason.contains("режиссёр"))
    }
}
