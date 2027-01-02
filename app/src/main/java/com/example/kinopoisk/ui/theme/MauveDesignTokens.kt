package com.example.kinopoisk.ui.theme

import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp

/**
 * Unified Global Design Tokens for Mauve (Native iOS Inset Grouped + Tinted Dark).
 * Single source of truth for palette, surface tints, borders, dividers, radii, and spacing.
 */
object MauveTokens {
    // Background & Top Subtle Wash
    val Background = Color(0xFF0B070A)
    val BackgroundTopWash = Color(0xFF3B2632)
    const val GrainOpacity = 0.028f

    // Translucent Tinted Dark Surfaces & Cards
    val SurfaceCard = Color(0xB81E161B)          // rgba(30, 22, 27, 0.72)
    val SurfaceElevated = Color(0xCC261B21)      // rgba(38, 27, 33, 0.80)
    val SurfaceSecondaryButton = Color(0xFF2A1D24)
    val SurfaceTabBar = Color(0xDE160F13)        // translucent tinted bar matching backdrop
    val SurfaceSheet = Color(0xF5160F13)

    // Borders & Inset Dividers
    val CardBorder = Color(0x24C9A6B6)           // 1px solid rgba(201, 166, 182, 0.14)
    val SecondaryButtonBorder = Color(0x33C9A6B6) // rgba(201, 166, 182, 0.20)
    val DividerInset = Color(0x14FFFFFF)         // rgba(255, 255, 255, 0.08)

    // Unified Monochrome Dusty-Rose Accent
    val Accent = Color(0xFFC9A6B6)
    val AccentMuted = Color(0xFFB88C9E)
    val AccentSoft = Color(0x1FC9A6B6)           // rgba(201, 166, 182, 0.12)
    val OnAccent = Color(0xFF140E12)

    // Typography Hierarchy (SF Pro Tinted)
    val TextPrimary = Color(0xFFF2E9EE)
    val TextSecondary = Color(0xFF9C8490)
    val TextMuted = Color(0xFF8E7884)

    // Subdued Semantic Tones (zero neon)
    val StatusPositive = Color(0xFFA7BFA8)
    val StatusWarm = Color(0xFFD2BA9E)
    val StatusNegative = Color(0xFFD08C99)
    val StatusPositiveLight = Color(0xFF2E6E49)
    val StatusWarmLight = Color(0xFF8C5A1E)
    val StatusNegativeLight = Color(0xFFA8384E)

    // Radii
    val RadiusCard = 16.dp
    val RadiusButton = 14.dp
    val RadiusPoster = 12.dp
    val RadiusInput = 14.dp
    val RadiusSheet = 24.dp

    // Spacing & Borders
    val ScreenHorizontalPadding = 16.dp
    val GroupSpacing = 20.dp
    val RowHorizontalPadding = 16.dp
    val RowVerticalPadding = 13.dp
    val BorderHairline = 1.dp
    val DividerThickness = 0.75.dp
    val InsetDividerStartWithIcon = 54.dp
    val InsetDividerStartTextOnly = 16.dp
}
