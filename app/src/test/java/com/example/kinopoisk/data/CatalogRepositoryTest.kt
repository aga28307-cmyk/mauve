package com.example.kinopoisk.data

import com.example.kinopoisk.domain.MediaType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogRepositoryTest {

    private val repository = CatalogRepository()

    @Test
    fun filtersBySeriesAndQuery() {
        val all = repository.getAllCuratedMovies()
        val series = repository.filterCatalog(all, CatalogFilter.SERIES, "")
        assertTrue(series.isNotEmpty())
        assertTrue(series.all { it.mediaType == MediaType.SERIES })

        val dune = repository.filterCatalog(all, CatalogFilter.ALL, "Дюна")
        assertTrue(dune.any { it.kpId == "4540126" })

        // Verify legacy mismatched IDs auto-repair without breaking real Joker / Spider-Man records
        val repairedDune = repairLegacyCuratedMovie("1048334", "Дюна: Часть вторая")
        assertEquals("4540126", repairedDune?.kpId)
        val repairedArcane = repairLegacyCuratedMovie("1309570", "Аркейн")
        assertEquals("4445150", repairedArcane?.kpId)
        val repairedSlovo = repairLegacyCuratedMovie("5079095", "Слово пацана. Кровь на асфальте")
        assertEquals("5304403", repairedSlovo?.kpId)
        assertEquals(null, repairLegacyCuratedMovie("1048334", "Джокер"))
        assertEquals(null, repairLegacyCuratedMovie("1309570", "Человек-паук: Нет пути домой"))
    }

    @Test
    fun parsesDirectUrlAndNumericId() {
        val fromUrl = repository.parseDirectMediaInput("https://www.kinopoisk.ru/series/464963/")
        assertNotNull(fromUrl)
        assertEquals("464963", fromUrl!!.kpId)
        assertEquals(MediaType.SERIES, fromUrl.mediaType)
        assertEquals("https://kinokino.red/series/464963/", fromUrl.watchUrl())

        val fromId = repository.parseDirectMediaInput("258687")
        assertNotNull(fromId)
        assertEquals("Интерстеллар", fromId!!.title)
        assertEquals("https://kinokino.red/film/258687/", fromId.watchUrl())
    }

    @Test
    fun parsesOnlineSuggestJsonPayload() {
        val sampleJson = """
            [
              "матрица",
              [
                {"id": 301, "title": "Матрица", "originalTitle": "The Matrix", "year": 1999, "rating": 8.5, "entityType": "MOVIE"},
                {"id": 999999, "title": "Тестовый сериал", "originalTitle": "Test Show", "year": 2025, "rating": 7.9, "entityType": "TV_SERIES"},
                {"id": 12345, "title": "Киану Ривз", "entityType": "PERSON"}
              ]
            ]
        """.trimIndent()

        val results = repository.parseSuggestResponse(sampleJson)
        assertEquals(2, results.size)
        assertEquals("301", results[0].kpId)
        assertEquals("999999", results[1].kpId)
        assertEquals(MediaType.SERIES, results[1].mediaType)
        assertEquals("https://kinokino.red/series/999999/", results[1].watchUrl())
    }

    @Test
    fun returnsRelatedMoviesExcludingCurrent() {
        val interstellar = repository.findById("258687")!!
        val related = repository.getRelatedMovies(interstellar, limit = 6)
        assertEquals(6, related.size)
        assertTrue(related.none { it.kpId == interstellar.kpId })
    }

    @Test
    fun parsesKinopoiskSuggestV2JsonWithRealPosterAndSeriesYears() {
        val v2Json = """
            {
              "suggest": {
                "top": {
                  "topResult": {
                    "global": {
                      "__typename": "Film",
                      "id": 361,
                      "title": {"russian": "Бойцовский клуб", "original": "Fight Club"},
                      "rating": {"kinopoisk": {"value": 8.682}},
                      "productionYear": 1999,
                      "gallery": {
                        "posters": {
                          "kpVertical": {"avatarsUrl": "//cdn.yandex.net/get-kinopoisk-image/16490236/abc"}
                        }
                      }
                    }
                  },
                  "movies": [
                    {
                      "movie": {
                        "__typename": "TvSeries",
                        "id": 404900,
                        "title": {"russian": "Во все тяжкие", "original": "Breaking Bad"},
                        "rating": {"kinopoisk": {"value": 8.911}},
                        "releaseYears": [{"start": 2008, "end": 2013}],
                        "gallery": {
                          "posters": {
                            "kpVertical": {"avatarsUrl": "//cdn.yandex.net/get-kinopoisk-image/1900788/xyz"}
                          }
                        }
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val results = repository.parseSuggestV2Response(v2Json)
        assertEquals(2, results.size)
        assertEquals("361", results[0].kpId)
        assertEquals("Бойцовский клуб", results[0].title)
        assertEquals(1999, results[0].year)
        assertEquals("https://cdn.yandex.net/get-kinopoisk-image/16490236/abc/300x450", results[0].posterUrl)
        assertEquals("404900", results[1].kpId)
        assertEquals(MediaType.SERIES, results[1].mediaType)
        assertEquals(2008, results[1].year)
    }

    @Test
    fun parsesWikidataP2603FallbackEntities() {
        val wdJson = """
            {
              "entities": {
                "Q190050": {
                  "labels": {"ru": {"value": "Бойцовский клуб"}, "en": {"value": "Fight Club"}},
                  "descriptions": {"ru": {"value": "фильм Дэвида Финчера, 1999 год"}},
                  "claims": {
                    "P2603": [{"mainsnak": {"datavalue": {"value": "361"}}}],
                    "P577": [{"mainsnak": {"datavalue": {"value": {"time": "+1999-10-15T00:00:00Z"}}}}]
                  }
                }
              }
            }
        """.trimIndent()

        val results = repository.parseWikidataEntities(wdJson, listOf("Q190050"))
        assertEquals(1, results.size)
        assertEquals("361", results[0].kpId)
        assertEquals("Бойцовский клуб", results[0].title)
        assertEquals(1999, results[0].year)
    }

    @Test
    fun sanitizesOcrDemoBannerAndBuildsCleanSearchVariants() {
        val ocr = ScreenshotOcrService()
        val raw = "[Note: the 'helloworld' demo key is for testing only. Get your own free key at https://ocr.space/ocrapi/freekey]\r\n\r\n1. Бойцовский клуб (1999)\r\n2. Дюна: Часть вторая - фильм"
        val sanitized = ocr.sanitizeOcrText(raw)
        assertNotNull(sanitized)
        assertTrue(!sanitized!!.contains("helloworld"))
        assertTrue(sanitized.contains("Бойцовский клуб"))

        val variants = com.example.kinopoisk.domain.WishlistTextParser.buildSearchVariants("Интерстеллар / Interstellar (2014)")
        assertTrue(variants.contains("Интерстеллар"))
        assertTrue(variants.contains("Interstellar"))
    }

    @Test
    fun parsesAllItemsFromNestedSuggestLists() {
        val nestedJson = """
            [
              "дюна",
              [
                [
                  {"id": 1001, "title": "Фильм Первый", "year": 2021, "rating": 8.1, "entityType": "MOVIE"},
                  {"id": 1002, "title": "Фильм Второй", "year": 2024, "rating": 8.6, "entityType": "MOVIE"}
                ]
              ]
            ]
        """.trimIndent()

        val results = repository.parseSuggestResponse(nestedJson)
        assertEquals(2, results.size)
        assertEquals("1001", results[0].kpId)
        assertEquals("1002", results[1].kpId)
    }

    @Test
    fun directStubDoesNotPoisonRealSuggestMetadata() {
        val stub = repository.parseDirectMediaInput("https://www.kinopoisk.ru/series/777888/")
        assertNotNull(stub)
        assertEquals(MediaType.SERIES, stub!!.mediaType)

        val v2Json = """
            {
              "suggest": {
                "top": {
                  "movies": [
                    {
                      "movie": {
                        "__typename": "TvSeries",
                        "id": 777888,
                        "title": {"russian": "Настоящее Название", "original": "Real Title"},
                        "rating": {"kinopoisk": {"value": 8.4}},
                        "releaseYears": [{"start": 2023}]
                      }
                    }
                  ]
                }
              }
            }
        """.trimIndent()

        val parsed = repository.parseSuggestV2Response(v2Json)
        assertEquals(1, parsed.size)
        assertEquals("Настоящее Название", parsed[0].title)
        assertEquals(2023, parsed[0].year)
        assertEquals(8.4, parsed[0].ratingKp, 0.01)
    }
}
