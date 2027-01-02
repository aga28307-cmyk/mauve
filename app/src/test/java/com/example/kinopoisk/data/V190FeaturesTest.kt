package com.example.kinopoisk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class V190FeaturesTest {

    @Test
    fun mirrorHealthRanker_prefersFasterHealthyMirrorAndPenalizesFailures() {
        val ranker = MirrorHealthRanker()
        ranker.recordSuccess(PlayerMirror.KINOKINO_RED, latencyMs = 1400L)
        ranker.recordSuccess(PlayerMirror.SSPOISK, latencyMs = 180L)

        val ranked = ranker.rankedMirrors()
        assertEquals(PlayerMirror.SSPOISK, ranked.first())
        assertEquals(PlayerMirror.SSPOISK, ranker.nextBestMirror(PlayerMirror.KINOKINO_RED))

        // Now fail SSPOISK -> KINOKINO_RED should jump back to #1
        ranker.recordFailure(PlayerMirror.SSPOISK, nowEpochMs = 10_000L)
        val afterFail = ranker.rankedMirrors(nowEpochMs = 20_000L)
        assertEquals(PlayerMirror.KINOKINO_RED, afterFail.first())
    }

    @Test
    fun libraryBackupCodec_roundTripsCustomCollections() {
        val cols = listOf(
            MovieCollection(
                id = "col_1",
                name = "Космос на выходные",
                emoji = "🚀",
                kpIds = listOf("258687", "4540126"),
                createdAtEpochMs = 1700000000000L
            )
        )
        val json = LibraryBackupCodec.encodeJson(
            favorites = emptyList(),
            liked = emptyList(),
            watched = emptyList(),
            userRatings = emptyMap(),
            wishlist = emptyList(),
            progressMap = emptyMap(),
            collections = cols
        )
        val decoded = LibraryBackupCodec.decodeJson(json).getOrThrow()
        assertEquals(1, decoded.collections.size)
        assertEquals("Космос на выходные", decoded.collections.first().name)
        assertEquals("🚀", decoded.collections.first().emoji)
        assertTrue(decoded.collections.first().kpIds.containsAll(listOf("258687", "4540126")))
    }
}
