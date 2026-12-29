package com.example.kinopoisk.data

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class PlaybackProgressTest {

    @Test
    fun formatsMinutesAndHoursProperly() {
        assertEquals("00:00", formatPlaybackTime(0L))
        assertEquals("00:45", formatPlaybackTime(45L))
        assertEquals("14:28", formatPlaybackTime(868L))
        assertEquals("1:05:09", formatPlaybackTime(3909L))
    }

    @Test
    fun determinesResumeEligibilityAndProgressFraction() {
        val tooEarly = PlaybackProgress(kpId = "258687", positionSeconds = 5L, durationSeconds = 1000L)
        assertFalse(tooEarly.canResume)

        val resumable = PlaybackProgress(kpId = "258687", positionSeconds = 500L, durationSeconds = 1000L)
        assertTrue(resumable.canResume)
        assertEquals(0.5f, resumable.progressFraction, 0.01f)
        assertEquals("08:20", resumable.formattedPosition)
        assertEquals("16:40", resumable.formattedDuration)
    }
}
