package com.example.kinopoisk.domain

import com.example.kinopoisk.data.CuratedKinopoiskCatalog
import com.example.kinopoisk.data.CuratedMovieCastByKpId
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SmartSearchEngineTest {

    @Test
    fun `swaps QWERTY mistyped Russian into Cyrillic and finds Interstellar`() {
        val parsed = SmartSearchEngine.parseQuery("bynthcntkkfh")
        assertEquals("интерстеллар", parsed.swappedLayoutText)
        assertEquals("интерстеллар", SmartSearchEngine.effectiveOnlineQuery(parsed))

        val matches = SmartSearchEngine.filterAndRank(
            movies = CuratedKinopoiskCatalog,
            parsed = parsed,
            castLookup = { CuratedMovieCastByKpId[it].orEmpty() }
        )
        assertTrue(matches.any { it.kpId == "258687" })
    }

    @Test
    fun `parses inline filters for year range, rating, genre and media type`() {
        val parsed = SmartSearchEngine.parseQuery("год:2010-2025 рейтинг:8.4+ тип:фильм")
        assertEquals(2010, parsed.yearMin)
        assertEquals(2025, parsed.yearMax)
        assertEquals(8.4, parsed.minRating ?: 0.0, 0.001)
        assertEquals(MediaType.FILM, parsed.mediaType)
        assertTrue(parsed.freeText.isEmpty())

        val matches = SmartSearchEngine.filterAndRank(CuratedKinopoiskCatalog, parsed)
        assertTrue(matches.isNotEmpty())
        assertTrue(matches.all { it.year in 2010..2025 && it.ratingKp >= 8.4 && it.mediaType == MediaType.FILM })
    }

    @Test
    fun `fuzzy matches minor typos and searches by curated cast name`() {
        val typoParsed = SmartSearchEngine.parseQuery("интерстелар")
        val typoHits = SmartSearchEngine.filterAndRank(CuratedKinopoiskCatalog, typoParsed)
        assertTrue(typoHits.any { it.kpId == "258687" })

        val actorParsed = SmartSearchEngine.parseQuery("Макконахи")
        val actorHits = SmartSearchEngine.filterAndRank(
            movies = CuratedKinopoiskCatalog,
            parsed = actorParsed,
            castLookup = { CuratedMovieCastByKpId[it].orEmpty() }
        )
        assertTrue(actorHits.any { it.kpId == "258687" })
    }
}
