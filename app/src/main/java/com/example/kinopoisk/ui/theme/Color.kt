package com.example.kinopoisk.ui.theme

import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color

// Core Cinema Obsidian Surfaces
val ObsidianVoid = Color(0xFF090A0E)
val ObsidianSurface = Color(0xFF11131B)
val ObsidianSurfaceElevated = Color(0xFF191C27)
val ObsidianSurfaceHighest = Color(0xFF222736)
val ObsidianBorder = Color(0xFF2C3246)
val ObsidianGlass = Color(0xE6141722)

// Signature Kinopoisk Brand Accents
val KinoOrange = Color(0xFFFF5500)
val KinoOrangeBright = Color(0xFFFF7A1A)
val KinoAmber = Color(0xFFFF9E1B)
val KinoOrangeContainer = Color(0xFF3A1B0C)
val KinoOnOrangeContainer = Color(0xFFFFD8C2)

// Kinokino.red Free Cinema Accent
val KinoRed = Color(0xFFFF2E54)
val KinoRedGlow = Color(0xFFFF5370)
val KinoRedContainer = Color(0xFF3A101B)
val KinoOnRedContainer = Color(0xFFFFD4DC)

// Functional & Editorial Accents
val KinoGold = Color(0xFFFFC107)
val KinoEmerald = Color(0xFF1DD18C)
val KinoViolet = Color(0xFF7B61FF)
val KinoCyan = Color(0xFF22C7E5)

// Text Hierarchy (Dark Cinema)
val TextPrimaryDark = Color(0xFFF5F7FF)
val TextSecondaryDark = Color(0xFF9EA6BE)
val TextMutedDark = Color(0xFF687089)

// Light Theme Counterparts
val LightBackground = Color(0xFFF7F7FA)
val LightSurface = Color(0xFFFFFFFF)
val LightSurfaceElevated = Color(0xFFEEEFF5)
val LightBorder = Color(0xFFDFE2EC)
val TextPrimaryLight = Color(0xFF12141C)
val TextSecondaryLight = Color(0xFF565D73)

object KinoGradients {
    val BrandOrange = Brush.linearGradient(
        colors = listOf(KinoOrange, KinoAmber)
    )

    val CinemaRed = Brush.linearGradient(
        colors = listOf(KinoRed, KinoOrange)
    )

    val HeroAmbient = Brush.radialGradient(
        colors = listOf(
            KinoOrange.copy(alpha = 0.34f),
            KinoRed.copy(alpha = 0.14f),
            Color.Transparent
        )
    )

    val Top250Card = Brush.linearGradient(
        colors = listOf(Color(0xFF3D2808), Color(0xFF1E150A))
    )

    val MoviesCard = Brush.linearGradient(
        colors = listOf(Color(0xFF3E180B), Color(0xFF1C1216))
    )

    val SeriesCard = Brush.linearGradient(
        colors = listOf(Color(0xFF211842), Color(0xFF131326))
    )

    val ReleasesCard = Brush.linearGradient(
        colors = listOf(Color(0xFF3D1022), Color(0xFF1B1018))
    )

    val AnimeCard = Brush.linearGradient(
        colors = listOf(Color(0xFF0C2D3A), Color(0xFF101924))
    )

    val CartoonsCard = Brush.linearGradient(
        colors = listOf(Color(0xFF0F3226), Color(0xFF101B1B))
    )
}
