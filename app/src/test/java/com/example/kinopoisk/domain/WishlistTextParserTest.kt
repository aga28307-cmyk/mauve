package com.example.kinopoisk.domain

import com.example.kinopoisk.data.DetectedPlayerTrack
import com.example.kinopoisk.data.ScreenshotOcrService
import org.junit.Assert.assertEquals
import org.junit.Test

class WishlistTextParserTest {

    @Test
    fun parsesNumberedAndBulletedListsAndFiltersScreenshotNoise() {
        val raw = """
            01:32
            77%
            Заметки
            1. Интерстеллар (2014)
            2) Начало ★ 8.7
            - [ ] Дюна: Часть вторая
            • Во все тяжкие
            1. Интерстеллар (2014)
            Назад
        """.trimIndent()

        val parsed = WishlistTextParser.parseEntries(raw)
        assertEquals(
            listOf(
                "Интерстеллар (2014)",
                "Начало ★ 8.7",
                "Дюна: Часть вторая",
                "Во все тяжкие"
            ),
            parsed
        )

        assertEquals("Интерстеллар", WishlistTextParser.normalizeForSearch("Интерстеллар (2014)"))
        assertEquals("Начало", WishlistTextParser.normalizeForSearch("Начало ★ 8.7"))
    }

    @Test
    fun parsesSingleLineCommaSeparatedTitles() {
        val parsed = WishlistTextParser.parseEntries("Матрица, Бойцовский клуб, Зелёная миля")
        assertEquals(listOf("Матрица", "Бойцовский клуб", "Зелёная миля"), parsed)
    }

    @Test
    fun parsesOcrJsonResponse() {
        val ocrJson = """
            {
              "ParsedResults": [
                {"ParsedText": "1. Оппенгеймер\r\n2. Аркейн\r\n"}
              ]
            }
        """.trimIndent()

        val service = ScreenshotOcrService()
        val text = service.parseOcrResponseText(ocrJson).orEmpty()
        assertEquals(listOf("Оппенгеймер", "Аркейн"), WishlistTextParser.parseEntries(text))
    }

    @Test
    fun formatsKinoboxTrackLabelsCleanly() {
        assertEquals("Поток 1", DetectedPlayerTrack(0, "1 :: Не указано", true).cleanLabel)
        assertEquals("Дубляж • 1080p", DetectedPlayerTrack(1, "2 :: Дубляж • 1080p", false).cleanLabel)
    }
}
