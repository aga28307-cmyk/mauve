package com.example.kinopoisk

import com.example.kinopoisk.data.TurboDirectResolver
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TurboDirectResolverTest {

    @Test
    fun extractMp4Map_parsesAllQualitiesAndUnescapesSlashes() {
        val raw = """[360p]https:\/\/cdn.obrut.show\/s\/360.mp4,[720p]https:\/\/cdn.obrut.show\/s\/720.mp4,[1080p]//cdn.obrut.show/s/1080.mp4,[Auto]https:\/\/cdn.obrut.show\/s\/hls.m3u8"""
        val map = TurboDirectResolver.extractMp4Map(raw)
        assertEquals(3, map.size)
        assertEquals("https://cdn.obrut.show/s/360.mp4", map[360])
        assertEquals("https://cdn.obrut.show/s/720.mp4", map[720])
        assertEquals("https://cdn.obrut.show/s/1080.mp4", map[1080])
    }

    @Test
    fun extractMp4Map_returnsEmptyForBlankInput() {
        assertTrue(TurboDirectResolver.extractMp4Map("").isEmpty())
    }
}
