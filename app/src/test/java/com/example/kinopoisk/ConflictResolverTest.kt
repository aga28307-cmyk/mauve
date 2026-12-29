package com.example.kinopoisk

import com.example.kinopoisk.data.local.PlaybackProgressEntity
import com.example.kinopoisk.data.local.UserMovieRecordEntity
import com.example.kinopoisk.data.local.UserProfileEntity
import com.example.kinopoisk.data.local.WishlistRecordEntity
import com.example.kinopoisk.data.sync.ConflictResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ConflictResolverTest {

    @Test
    fun movieRecord_newerLocalWinsAndMarksPushNeeded() {
        val local = UserMovieRecordEntity(
            ownerUid = "u1",
            kpId = "258687",
            title = "Интерстеллар",
            isFavorite = true,
            userRating = 10,
            updatedAtEpochMs = 20_000L
        )
        val remote = UserMovieRecordEntity(
            ownerUid = "u1",
            kpId = "258687",
            title = "Интерстеллар",
            isFavorite = false,
            userRating = 8,
            updatedAtEpochMs = 10_000L
        )

        val res = ConflictResolver.resolveMovieRecord(local, remote)
        assertTrue(res.needsPushToCloud)
        assertTrue(res.merged!!.isFavorite)
        assertEquals(10, res.merged!!.userRating)
    }

    @Test
    fun movieRecord_equalTimestampUnionsPositiveSignalsDeterministically() {
        val local = UserMovieRecordEntity(
            ownerUid = "u1",
            kpId = "258687",
            title = "Интерстеллар",
            isFavorite = true,
            isWatched = false,
            userRating = 9,
            updatedAtEpochMs = 50_000L
        )
        val remote = UserMovieRecordEntity(
            ownerUid = "u1",
            kpId = "258687",
            title = "Интерстеллар",
            isFavorite = false,
            isWatched = true,
            userRating = 8,
            updatedAtEpochMs = 50_000L
        )

        val res = ConflictResolver.resolveMovieRecord(local, remote)
        assertTrue(res.merged!!.isFavorite)
        assertTrue(res.merged!!.isWatched)
        assertEquals(9, res.merged!!.userRating)
        assertTrue(res.needsPushToCloud)
    }

    @Test
    fun wishlist_newerTombstonePreventsZombieResurrection() {
        val localActive = WishlistRecordEntity(
            ownerUid = "u1",
            itemId = "wl_1",
            rawTitle = "Начало",
            isDeleted = false,
            updatedAtEpochMs = 10_000L
        )
        val remoteDeleted = WishlistRecordEntity(
            ownerUid = "u1",
            itemId = "wl_1",
            rawTitle = "Начало",
            isDeleted = true,
            updatedAtEpochMs = 25_000L
        )

        val res = ConflictResolver.resolveWishlistRecord(localActive, remoteDeleted)
        assertTrue(res.merged!!.isDeleted)
        assertFalse(res.needsPushToCloud)
    }

    @Test
    fun playbackProgress_withinClockSkewWindowKeepsFurtherPosition() {
        val local = PlaybackProgressEntity(
            ownerUid = "u1",
            kpId = "258687",
            positionSeconds = 1800L,
            durationSeconds = 10000L,
            updatedAtEpochMs = 100_000L
        )
        val remote = PlaybackProgressEntity(
            ownerUid = "u1",
            kpId = "258687",
            positionSeconds = 1400L,
            durationSeconds = 10000L,
            updatedAtEpochMs = 105_000L // 5s newer, within 15s skew window
        )

        val res = ConflictResolver.resolvePlaybackProgress(local, remote)
        assertEquals(1800L, res.merged!!.positionSeconds)
        assertTrue(res.needsPushToCloud)
    }

    @Test
    fun playbackProgress_explicitClearTombstoneWinsWhenNewer() {
        val localPlaying = PlaybackProgressEntity(
            ownerUid = "u1",
            kpId = "258687",
            positionSeconds = 2400L,
            durationSeconds = 10000L,
            updatedAtEpochMs = 100_000L,
            isDeleted = false
        )
        val remoteCleared = PlaybackProgressEntity(
            ownerUid = "u1",
            kpId = "258687",
            positionSeconds = 0L,
            durationSeconds = 10000L,
            updatedAtEpochMs = 102_000L,
            isDeleted = true
        )

        val res = ConflictResolver.resolvePlaybackProgress(localPlaying, remoteCleared)
        assertTrue(res.merged!!.isDeleted)
        assertFalse(res.needsPushToCloud)
    }

    @Test
    fun profile_preservesEarliestCreatedAtAndNewestDisplayName() {
        val local = UserProfileEntity(
            uid = "u1",
            email = "alex@mauve.app",
            displayName = "Алексей М.",
            createdAtEpochMs = 5_000L,
            updatedAtEpochMs = 40_000L
        )
        val remote = UserProfileEntity(
            uid = "u1",
            email = "alex@mauve.app",
            displayName = "Алексей",
            createdAtEpochMs = 3_000L,
            updatedAtEpochMs = 20_000L
        )

        val res = ConflictResolver.resolveProfile(local, remote)
        assertEquals("Алексей М.", res.merged!!.displayName)
        assertEquals(3_000L, res.merged!!.createdAtEpochMs)
        assertTrue(res.needsPushToCloud)
    }
}
