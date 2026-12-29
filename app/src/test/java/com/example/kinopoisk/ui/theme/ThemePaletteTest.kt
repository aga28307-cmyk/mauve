package com.example.kinopoisk.ui.theme

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ThemePaletteTest {

    @Test
    fun allThemeAndAccentCombinationsResolveValidPalettes() {
        for (preset in AppThemePreset.entries) {
            for (accent in AppAccentColor.entries) {
                val palette = resolveCinemaPalette(preset, accent)
                assertEquals(preset, palette.preset)
                assertEquals(accent, palette.accentOption)
                assertEquals(preset.isDark, palette.isDark)
                assertNotEquals(palette.canvas, palette.textPrimary)
                assertNotEquals(palette.accent, palette.onAccent)
            }
        }
    }

    @Test
    fun mauveDefaultThemeUsesExactSpecTokens() {
        val mauve = resolveCinemaPalette(AppThemePreset.MAUVE, AppAccentColor.MAUVE)
        assertTrue(mauve.isDark)
        assertEquals(MauveTokens.Background, mauve.canvas)
        assertEquals(MauveTokens.BackgroundTopWash, mauve.canvasAmbientTop)
        assertEquals(MauveTokens.Accent, mauve.accent)
        assertEquals(MauveTokens.OnAccent, mauve.onAccent)
        assertEquals(MauveTokens.TextPrimary, mauve.textPrimary)
        assertEquals(MauveTokens.TextSecondary, mauve.textSecondary)
        assertEquals(MauveTokens.TextMuted, mauve.textMuted)
    }

    @Test
    fun lightThemeHasDarkInkText() {
        val light = resolveCinemaPalette(AppThemePreset.LIGHT_GLASS, AppAccentColor.MAUVE)
        assertFalse(light.isDark)
        assertTrue(light.canvas.red > 0.9f)
        assertTrue(light.textPrimary.red < 0.2f)
    }
}
