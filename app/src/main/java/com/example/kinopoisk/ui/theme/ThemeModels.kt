package com.example.kinopoisk.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor

enum class AppThemePreset(
    val title: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewCanvas: Color,
    val previewSurface: Color,
    val previewBorder: Color,
    val recommendedAccent: AppAccentColor
) {
    MAUVE(
        title = "Mauve",
        subtitle = "Пыльная роза",
        isDark = true,
        previewCanvas = MauveTokens.Background,
        previewSurface = Color(0xFF1E161B),
        previewBorder = MauveTokens.CardBorder,
        recommendedAccent = AppAccentColor.MAUVE
    ),
    OBSIDIAN_GLASS(
        title = "Обсидиан",
        subtitle = "Тёмный графит",
        isDark = true,
        previewCanvas = Color(0xFF0A0A0D),
        previewSurface = Color(0xFF17181D),
        previewBorder = Color(0x22FFFFFF),
        recommendedAccent = AppAccentColor.SILVER
    ),
    TELEGRAM_NIGHT(
        title = "Ночной шифер",
        subtitle = "Глубокий синий",
        isDark = true,
        previewCanvas = Color(0xFF0E141C),
        previewSurface = Color(0xFF17202A),
        previewBorder = Color(0x229AB5D6),
        recommendedAccent = AppAccentColor.SLATE_BLUE
    ),
    AMOLED_PURE(
        title = "AMOLED",
        subtitle = "Чистый чёрный",
        isDark = true,
        previewCanvas = Color(0xFF000000),
        previewSurface = Color(0xFF121013),
        previewBorder = Color(0x22C9A6B6),
        recommendedAccent = AppAccentColor.MAUVE
    ),
    LIGHT_GLASS(
        title = "Светлая",
        subtitle = "Светлый iOS",
        isDark = false,
        previewCanvas = Color(0xFFF4F1F3),
        previewSurface = Color(0xFFFFFFFF),
        previewBorder = Color(0x1C3A2832),
        recommendedAccent = AppAccentColor.MAUVE
    )
}

enum class AppAccentColor(
    val title: String,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val darkOnAccent: Color,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val lightOnAccent: Color
) {
    MAUVE(
        title = "Mauve",
        darkPrimary = MauveTokens.Accent,        // #C9A6B6
        darkSecondary = MauveTokens.AccentMuted, // #B88C9E
        darkOnAccent = MauveTokens.OnAccent,     // #140E12
        lightPrimary = Color(0xFF845B6E),
        lightSecondary = Color(0xFF6E4A5B),
        lightOnAccent = Color(0xFFFDF9FB)
    ),
    SILVER(
        title = "Графит",
        darkPrimary = Color(0xFFD6D3D8),
        darkSecondary = Color(0xFFB5B1B8),
        darkOnAccent = Color(0xFF121114),
        lightPrimary = Color(0xFF28252C),
        lightSecondary = Color(0xFF3F3B45),
        lightOnAccent = Color(0xFFFFFFFF)
    ),
    SLATE_BLUE(
        title = "Индиго",
        darkPrimary = Color(0xFF9BB6D4),
        darkSecondary = Color(0xFF7D9BBA),
        darkOnAccent = Color(0xFF0F161E),
        lightPrimary = Color(0xFF3E658C),
        lightSecondary = Color(0xFF537CA5),
        lightOnAccent = Color(0xFFFFFFFF)
    ),
    SAGE(
        title = "Шалфей",
        darkPrimary = Color(0xFFA7C1B2),
        darkSecondary = Color(0xFF8AA897),
        darkOnAccent = Color(0xFF0E1712),
        lightPrimary = Color(0xFF476F5B),
        lightSecondary = Color(0xFF5D8772),
        lightOnAccent = Color(0xFFFFFFFF)
    ),
    SAND(
        title = "Песок",
        darkPrimary = Color(0xFFD4BEA0),
        darkSecondary = Color(0xFFB9A07F),
        darkOnAccent = Color(0xFF19140D),
        lightPrimary = Color(0xFF836847),
        lightSecondary = Color(0xFF9A7D5B),
        lightOnAccent = Color(0xFFFFFFFF)
    ),
    BURGUNDY(
        title = "Бордо",
        darkPrimary = Color(0xFFC88B9A),
        darkSecondary = Color(0xFFA96E7D),
        darkOnAccent = Color(0xFF180D10),
        lightPrimary = Color(0xFF874455),
        lightSecondary = Color(0xFFA0596B),
        lightOnAccent = Color(0xFFFFFFFF)
    );

    fun primary(isDark: Boolean): Color = if (isDark) darkPrimary else lightPrimary
    fun secondary(isDark: Boolean): Color = if (isDark) darkSecondary else lightSecondary
    fun onAccent(isDark: Boolean): Color = if (isDark) darkOnAccent else lightOnAccent
}

@Immutable
data class CinemaPalette(
    val preset: AppThemePreset,
    val accentOption: AppAccentColor,
    val isDark: Boolean,
    val canvas: Color,
    val canvasAmbientTop: Color,
    val surface: Color,
    val surfaceElevated: Color,
    val surfaceSecondaryButton: Color,
    val surfaceHighest: Color,
    val glassFill: Color,
    val glassStrongFill: Color,
    val cardBorder: Color,
    val secondaryBorder: Color,
    val glassBorderTop: Color,
    val glassBorderBottom: Color,
    val divider: Color,
    val accent: Color,
    val accentSecondary: Color,
    val accentSoft: Color,
    val onAccent: Color,
    val textPrimary: Color,
    val textSecondary: Color,
    val textMuted: Color,
    val success: Color,
    val warning: Color,
    val danger: Color
) {
    // Calm flat borders (no neon shine)
    val glassBorderBrush: Brush
        get() = SolidColor(cardBorder)

    val subtleGlassBorderBrush: Brush
        get() = SolidColor(cardBorder)

    // Flat solid monochrome accent brush (no glossy gradients)
    val accentBrush: Brush
        get() = SolidColor(accent)

    val accentGlowBorderBrush: Brush
        get() = SolidColor(secondaryBorder)

    // Barely noticeable top wash (#3B2632 -> #0B070A) without sharp transitions
    val ambientTopBrush: Brush
        get() = Brush.verticalGradient(
            0f to canvasAmbientTop.copy(alpha = if (isDark) 0.56f else 0.40f),
            0.55f to canvasAmbientTop.copy(alpha = if (isDark) 0.16f else 0.10f),
            1f to Color.Transparent
        )
}

fun resolveCinemaPalette(
    preset: AppThemePreset,
    accentColor: AppAccentColor
): CinemaPalette {
    val isDark = preset.isDark
    val accent = accentColor.primary(isDark)
    val accentSecondary = accentColor.secondary(isDark)
    val onAccent = accentColor.onAccent(isDark)

    return when (preset) {
        AppThemePreset.MAUVE -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = MauveTokens.Background,
            canvasAmbientTop = MauveTokens.BackgroundTopWash,
            surface = MauveTokens.SurfaceCard,
            surfaceElevated = MauveTokens.SurfaceElevated,
            surfaceSecondaryButton = MauveTokens.SurfaceSecondaryButton,
            surfaceHighest = Color(0xFF33242C),
            glassFill = MauveTokens.SurfaceCard,
            glassStrongFill = MauveTokens.SurfaceSheet,
            cardBorder = MauveTokens.CardBorder,
            secondaryBorder = MauveTokens.SecondaryButtonBorder,
            glassBorderTop = MauveTokens.CardBorder,
            glassBorderBottom = MauveTokens.CardBorder,
            divider = MauveTokens.DividerInset,
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.13f),
            onAccent = onAccent,
            textPrimary = MauveTokens.TextPrimary,
            textSecondary = MauveTokens.TextSecondary,
            textMuted = MauveTokens.TextMuted,
            success = accent,
            warning = accent,
            danger = accent
        )

        AppThemePreset.OBSIDIAN_GLASS -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF0A0A0D),
            canvasAmbientTop = Color(0xFF24242C),
            surface = Color(0xB818181E),
            surfaceElevated = Color(0xCC212128),
            surfaceSecondaryButton = Color(0xFF23232A),
            surfaceHighest = Color(0xFF2C2C35),
            glassFill = Color(0xCC18181E),
            glassStrongFill = Color(0xF5141418),
            cardBorder = Color(0x22FFFFFF),
            secondaryBorder = Color(0x30FFFFFF),
            glassBorderTop = Color(0x22FFFFFF),
            glassBorderBottom = Color(0x14FFFFFF),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.13f),
            onAccent = onAccent,
            textPrimary = Color(0xFFF3F3F6),
            textSecondary = Color(0xFF9A9AA6),
            textMuted = Color(0xFF686874),
            success = accent,
            warning = accent,
            danger = accent
        )

        AppThemePreset.TELEGRAM_NIGHT -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF0E141C),
            canvasAmbientTop = Color(0xFF203042),
            surface = Color(0xCC17202A),
            surfaceElevated = Color(0xD91E2936),
            surfaceSecondaryButton = Color(0xFF212D3B),
            surfaceHighest = Color(0xFF293748),
            glassFill = Color(0xD4161F29),
            glassStrongFill = Color(0xF5131B24),
            cardBorder = Color(0x229BB6D4),
            secondaryBorder = Color(0x339BB6D4),
            glassBorderTop = Color(0x229BB6D4),
            glassBorderBottom = Color(0x149BB6D4),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.13f),
            onAccent = onAccent,
            textPrimary = Color(0xFFEFF4FA),
            textSecondary = Color(0xFF8C9EB3),
            textMuted = Color(0xFF5D6F84),
            success = accent,
            warning = accent,
            danger = accent
        )

        AppThemePreset.AMOLED_PURE -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF000000),
            canvasAmbientTop = Color(0xFF21161C),
            surface = Color(0xCC141013),
            surfaceElevated = Color(0xD91C161A),
            surfaceSecondaryButton = Color(0xFF1F181D),
            surfaceHighest = Color(0xFF292026),
            glassFill = Color(0xD4120E11),
            glassStrongFill = Color(0xF50E0B0D),
            cardBorder = Color(0x24C9A6B6),
            secondaryBorder = Color(0x33C9A6B6),
            glassBorderTop = Color(0x24C9A6B6),
            glassBorderBottom = Color(0x14C9A6B6),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.13f),
            onAccent = onAccent,
            textPrimary = Color(0xFFF6F0F3),
            textSecondary = Color(0xFF9C8993),
            textMuted = Color(0xFF6B5B63),
            success = accent,
            warning = accent,
            danger = accent
        )

        AppThemePreset.LIGHT_GLASS -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = false,
            canvas = Color(0xFFF4F1F3),
            canvasAmbientTop = Color(0xFFE5D8DF),
            surface = Color(0xE8FFFFFF),
            surfaceElevated = Color(0xFFF8F5F7),
            surfaceSecondaryButton = Color(0xFFEBE4E8),
            surfaceHighest = Color(0xFFE3D9DF),
            glassFill = Color(0xE6FFFFFF),
            glassStrongFill = Color(0xF7FAF7F9),
            cardBorder = Color(0x1A3D2834),
            secondaryBorder = Color(0x2B3D2834),
            glassBorderTop = Color(0x1A3D2834),
            glassBorderBottom = Color(0x143D2834),
            divider = Color(0x142A1B23),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.11f),
            onAccent = onAccent,
            textPrimary = Color(0xFF191216),
            textSecondary = Color(0xFF685560),
            textMuted = Color(0xFF94808B),
            success = accent,
            warning = accent,
            danger = accent
        )
    }
}
