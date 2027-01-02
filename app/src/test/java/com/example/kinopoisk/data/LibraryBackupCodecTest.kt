package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryBackupCodecTest {

    private val sampleMovie = CatalogMovie(
        kpId = "258687",
        title = "Интерстеллар",
        originalTitle = "Interstellar",
        year = 2014,
        ratingKp = 8.6,
        mediaType = MediaType.FILM,
        genres = listOf("Фантастика", "Драма"),
        country = "США",
        duration = "2 ч 49 мин"
    )

    @Test
    fun `json roundtrip preserves favorites, watched, ratings, wishlist and progress`() {
        val json = LibraryBackupCodec.encodeJson(
            favorites = listOf(sampleMovie),
            liked = listOf(sampleMovie),
            watched = listOf(WatchedItem(sampleMovie, "2 янв")),
            userRatings = mapOf("258687" to 10),
            wishlist = listOf(WishlistItem(id = "1", rawTitle = "Начало", matchedMovie = null, isCompleted = false)),
            progressMap = mapOf("258687" to PlaybackProgress("258687", 1420L, 10140L, 1700000000000L)),
            exportedAtEpochMs = 1700000000000L
        )

        val parsed = LibraryBackupCodec.decodeJson(json).getOrThrow()
        assertEquals(2, parsed.schemaVersion)
        assertEquals(1, parsed.favorites.size)
        assertEquals("258687", parsed.favorites.first().kpId)
        assertEquals(10, parsed.userRatings["258687"])
        assertEquals(1, parsed.wishlistTitles.size)
        assertEquals("Начало", parsed.wishlistTitles.first().first)
        assertEquals(1420L, parsed.progressMap["258687"]?.positionSeconds)
    }

    @Test
    fun `csv export contains UTF-8 BOM and properly quotes commas and quotes`() {
        val tricky = sampleMovie.copy(title = "Один, два \"три\"")
        val csv = LibraryBackupCodec.encodeCsv(
            favorites = listOf(tricky),
            liked = emptyList(),
            watched = emptyList(),
            userRatings = mapOf("258687" to 9),
            wishlist = emptyList()
        )
        assertTrue(csv.startsWith("\uFEFF"))
        assertTrue(csv.contains("\"Один, два \"\"три\"\"\""))
    }
}
