package com.example.kinopoisk.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlayerTracksParserTest {

    @Test
    fun parsesDetectedKinoboxTracksJson() {
        val json = """
            [
              {"index": 0, "label": "Alloha • Дубляж • 1080p", "active": true},
              {"index": 1, "label": "Collaps • LostFilm", "active": false}
            ]
        """.trimIndent()

        val tracks = parseDetectedTracksJson(json)
        assertEquals(2, tracks.size)
        assertEquals(0, tracks[0].index)
        assertEquals("Alloha • Дубляж • 1080p", tracks[0].label)
        assertTrue(tracks[0].isActive)
        assertFalse(tracks[1].isActive)
    }

    @Test
    fun handlesMalformedOrEmptyJsonGracefully() {
        assertTrue(parseDetectedTracksJson("").isEmpty())
        assertTrue(parseDetectedTracksJson("not-json").isEmpty())
    }
}
