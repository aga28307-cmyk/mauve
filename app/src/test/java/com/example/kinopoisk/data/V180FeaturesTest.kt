package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class V180FeaturesTest {

    @Test
    fun seriesProgressState_tracksNextUnwatchedAndFractions() {
        val initial = SeriesProgressState(
            kpId = "404900",
            seasonCount = 2,
            episodesPerSeason = 4,
            watchedEpisodes = setOf("S01E01", "S01E02")
        )
        assertEquals(2, initial.watchedCount)
        assertEquals(8, initial.totalEpisodes)
        assertEquals(0.25f, initial.progressFraction, 0.001f)
        assertEquals("S01E03", initial.nextUnwatchedLabel)
        assertEquals(2, initial.watchedCountInSeason(1))
        assertEquals(0, initial.watchedCountInSeason(2))
    }

    @Test
    fun libraryBackupCodec_roundTripsSeriesProgressAndTimecodeNotes() {
        val movie = CatalogMovie(
            kpId = "258687",
            title = "Интерстеллар",
            year = 2014,
            ratingKp = 8.6,
            mediaType = MediaType.FILM
        )
        val series = mapOf(
            "404900" to SeriesProgressState(
                kpId = "404900",
                seasonCount = 3,
                episodesPerSeason = 10,
                watchedEpisodes = setOf("S01E01", "S01E02", "S02E01"),
                currentSeason = 2
            )
        )
        val notes = mapOf(
            "258687" to listOf(
                MovieTimecodeNote(
                    id = "n1",
                    kpId = "258687",
                    positionSeconds = 3725L,
                    text = "Сцена стыковки — легендарный саундтрек",
                    isSpoiler = false,
                    createdAtEpochMs = 1700000000000L
                ),
                MovieTimecodeNote(
                    id = "n2",
                    kpId = "258687",
                    positionSeconds = 8100L,
                    text = "Тайна тессеракта за книжным шкафом",
                    isSpoiler = true,
                    createdAtEpochMs = 1700000005000L
                )
            )
        )

        val json = LibraryBackupCodec.encodeJson(
            favorites = listOf(movie),
            liked = emptyList(),
            watched = emptyList(),
            userRatings = mapOf("258687" to 10),
            wishlist = emptyList(),
            progressMap = emptyMap(),
            seriesProgress = series,
            timecodeNotes = notes
        )

        val decoded = LibraryBackupCodec.decodeJson(json).getOrThrow()
        assertEquals(2, decoded.schemaVersion)
        assertEquals(3, decoded.seriesProgress["404900"]?.watchedCount)
        assertEquals(2, decoded.seriesProgress["404900"]?.currentSeason)
        val decodedNotes = decoded.timecodeNotes["258687"]
        assertNotNull(decodedNotes)
        assertEquals(2, decodedNotes?.size)
        assertFalse(decodedNotes!![0].isSpoiler)
        assertTrue(decodedNotes[1].isSpoiler)
        assertEquals("1:02:05", decodedNotes[0].formattedTimecode)
    }

    @Test
    fun handoffClient_allowsPrivateLanAndBlocksExternalHosts() {
        val client = HandoffClient()
        assertEquals("http://192.168.1.42:4177", client.normalizeBaseUrl("192.168.1.42"))
        assertEquals("http://10.0.0.5:4177", client.normalizeBaseUrl("http://10.0.0.5:4177/"))
        assertEquals("http://172.16.5.9:5000", client.normalizeBaseUrl("172.16.5.9:5000"))
        assertNull(client.normalizeBaseUrl("8.8.8.8:4177"))
        assertNull(client.normalizeBaseUrl("https://evil.example.com"))
    }

    @Test
    fun aiAdvisor_movieForTwoAndExclusionsWorkOffline() = runBlocking {
        val service = AiMovieAdvisorService(CatalogRepository())
        val twoRes = service.recommendMovieForTwo(
            prompt = "космос фантастика + драма",
            excludedIds = setOf("258687")
        )
        assertTrue(twoRes.recommendations.isNotEmpty())
        assertTrue(twoRes.recommendations.none { it.movie.kpId == "258687" })
        assertTrue(twoRes.summary.contains("Кино на двоих"))

        val plotRes = service.recommendByForgottenPlot(
            prompt = "засуха червоточина космос планета человечество"
        )
        assertTrue(plotRes.recommendations.isNotEmpty())
        assertTrue(plotRes.usedModelLabel.contains("По сюжету"))
    }
}
