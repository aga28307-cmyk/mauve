package com.example.kinopoisk.ui.theme

import androidx.compose.runtime.Immutable
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.lerp

enum class AppThemePreset(
    val title: String,
    val subtitle: String,
    val isDark: Boolean,
    val previewCanvas: Color,
    val previewSurface: Color,
    val previewBorder: Color,
    val recommendedAccent: AppAccentColor,
    val isNewEdition: Boolean = false
) {
    // --- Existing Classic Themes (preserved untouched) ---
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
    ),

    // --- New Curated Editions ---
    MIDNIGHT_FOREST(
        title = "Хвойная ночь",
        subtitle = "Глубокий изумруд",
        isDark = true,
        previewCanvas = Color(0xFF070E0B),
        previewSurface = Color(0xFF13221C),
        previewBorder = Color(0x248CD1BC),
        recommendedAccent = AppAccentColor.MINT_JADE,
        isNewEdition = true
    ),
    VELVET_PLUM(
        title = "Бархатная слива",
        subtitle = "Вино и графит",
        isDark = true,
        previewCanvas = Color(0xFF11070C),
        previewSurface = Color(0xFF23121B),
        previewBorder = Color(0x26E07A8E),
        recommendedAccent = AppAccentColor.CRIMSON_VELVET,
        isNewEdition = true
    ),
    COFFEE_ESPRESSO(
        title = "Эспрессо",
        subtitle = "Тёплый шоколад",
        isDark = true,
        previewCanvas = Color(0xFF0E0A08),
        previewSurface = Color(0xFF1F1713),
        previewBorder = Color(0x26E5C185),
        recommendedAccent = AppAccentColor.AMBER_GOLD,
        isNewEdition = true
    ),
    NORDIC_FROST(
        title = "Северный лёд",
        subtitle = "Полярный сапфир",
        isDark = true,
        previewCanvas = Color(0xFF091017),
        previewSurface = Color(0xFF14212E),
        previewBorder = Color(0x268EC8F6),
        recommendedAccent = AppAccentColor.SKY_AZURE,
        isNewEdition = true
    ),
    WARM_PAPER(
        title = "Тёплая бумага",
        subtitle = "Кремовый светлый",
        isDark = false,
        previewCanvas = Color(0xFFF5EFE6),
        previewSurface = Color(0xFFFFFCF7),
        previewBorder = Color(0x1F52412E),
        recommendedAccent = AppAccentColor.AMBER_GOLD,
        isNewEdition = true
    ),
    ROSE_QUARTZ_LIGHT(
        title = "Розовый кварц",
        subtitle = "Нежный светлый",
        isDark = false,
        previewCanvas = Color(0xFFF8EFF3),
        previewSurface = Color(0xFFFFFFFF),
        previewBorder = Color(0x1F6C3E52),
        recommendedAccent = AppAccentColor.CORAL_ROSE,
        isNewEdition = true
    )
}

enum class AppAccentColor(
    val title: String,
    val darkPrimary: Color,
    val darkSecondary: Color,
    val darkOnAccent: Color,
    val lightPrimary: Color,
    val lightSecondary: Color,
    val lightOnAccent: Color,
    val isNewPalette: Boolean = false
) {
    // --- Existing Classic Palette (preserved untouched) ---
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
    ),

    // --- New Accent Palette ---
    LAVENDER(
        title = "Лаванда",
        darkPrimary = Color(0xFFBCA7E8),
        darkSecondary = Color(0xFF9F87D1),
        darkOnAccent = Color(0xFF151022),
        lightPrimary = Color(0xFF654EA3),
        lightSecondary = Color(0xFF7B63BA),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    CORAL_ROSE(
        title = "Коралл",
        darkPrimary = Color(0xFFE89B96),
        darkSecondary = Color(0xFFCE7D78),
        darkOnAccent = Color(0xFF1D0E0D),
        lightPrimary = Color(0xFFB6554F),
        lightSecondary = Color(0xFFCC6C66),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    MINT_JADE(
        title = "Нефрит",
        darkPrimary = Color(0xFF8CD1BC),
        darkSecondary = Color(0xFF6EB59F),
        darkOnAccent = Color(0xFF0A1A15),
        lightPrimary = Color(0xFF2B7A64),
        lightSecondary = Color(0xFF3E917A),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    AMBER_GOLD(
        title = "Янтарь",
        darkPrimary = Color(0xFFE5C185),
        darkSecondary = Color(0xFFC9A364),
        darkOnAccent = Color(0xFF1C1408),
        lightPrimary = Color(0xFF9A722B),
        lightSecondary = Color(0xFFB1873C),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    SKY_AZURE(
        title = "Лазурь",
        darkPrimary = Color(0xFF8EC8F6),
        darkSecondary = Color(0xFF6DAAD9),
        darkOnAccent = Color(0xFF0A1722),
        lightPrimary = Color(0xFF286FA8),
        lightSecondary = Color(0xFF3D84BD),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    CRIMSON_VELVET(
        title = "Рубин",
        darkPrimary = Color(0xFFE07A8E),
        darkSecondary = Color(0xFFC25C70),
        darkOnAccent = Color(0xFF1E0B0F),
        lightPrimary = Color(0xFF9E3048),
        lightSecondary = Color(0xFFB5445C),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    PEACH_SILK(
        title = "Персик",
        darkPrimary = Color(0xFFF0B79E),
        darkSecondary = Color(0xFFD69A80),
        darkOnAccent = Color(0xFF1F120C),
        lightPrimary = Color(0xFFA85E3E),
        lightSecondary = Color(0xFFBF7454),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    ),
    ICE_CYAN(
        title = "Лёд",
        darkPrimary = Color(0xFF9CE0E8),
        darkSecondary = Color(0xFF79C4CE),
        darkOnAccent = Color(0xFF09191B),
        lightPrimary = Color(0xFF2A7A85),
        lightSecondary = Color(0xFF3E919C),
        lightOnAccent = Color(0xFFFFFFFF),
        isNewPalette = true
    );

    fun primary(isDark: Boolean): Color = if (isDark) darkPrimary else lightPrimary
    fun secondary(isDark: Boolean): Color = if (isDark) darkSecondary else lightSecondary
    fun onAccent(isDark: Boolean): Color = if (isDark) darkOnAccent else lightOnAccent
}

/**
 * Independent selectable canvas / background tint.
 * THEME_DEFAULT preserves each theme preset's native background untouched.
 */
enum class AppBackgroundTint(
    val title: String,
    val isDark: Boolean?,
    val canvas: Color,
    val ambientTop: Color
) {
    THEME_DEFAULT("По теме", null, Color.Transparent, Color.Transparent),
    PITCH_BLACK("Угольный", true, Color(0xFF000000), Color(0xFF161318)),
    PLUM_NOIR("Слива", true, Color(0xFF0E060C), Color(0xFF3B1E32)),
    DEEP_OCEAN("Океан", true, Color(0xFF060D16), Color(0xFF17324D)),
    DARK_PINE("Хвоя", true, Color(0xFF060F0B), Color(0xFF163628)),
    WARM_COCOA("Какао", true, Color(0xFF120B08), Color(0xFF382319)),
    MIDNIGHT_VIOLET("Фиолет", true, Color(0xFF0B0816), Color(0xFF291D47)),
    SLATE_GRAPHITE("Асфальт", true, Color(0xFF111317), Color(0xFF282D36)),
    CRIMSON_NIGHT("Винный", true, Color(0xFF14060A), Color(0xFF421723)),
    CREAM_LIGHT("Сливочный", false, Color(0xFFF6F0E8), Color(0xFFE6D9C7)),
    ICE_LIGHT("Ледяной", false, Color(0xFFEEF3F8), Color(0xFFD8E5F2))
}

@Immutable
data class CinemaPalette(
    val preset: AppThemePreset,
    val accentOption: AppAccentColor,
    val backgroundTint: AppBackgroundTint = AppBackgroundTint.THEME_DEFAULT,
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

    // Barely noticeable top wash without sharp transitions
    val ambientTopBrush: Brush
        get() = Brush.verticalGradient(
            0f to canvasAmbientTop.copy(alpha = if (isDark) 0.56f else 0.40f),
            0.55f to canvasAmbientTop.copy(alpha = if (isDark) 0.16f else 0.10f),
            1f to Color.Transparent
        )
}

fun resolveCinemaPalette(
    preset: AppThemePreset,
    accentColor: AppAccentColor,
    backgroundTint: AppBackgroundTint = AppBackgroundTint.THEME_DEFAULT
): CinemaPalette {
    val effectiveIsDark = backgroundTint.isDark ?: preset.isDark
    val accent = accentColor.primary(effectiveIsDark)
    val accentSecondary = accentColor.secondary(effectiveIsDark)
    val onAccent = accentColor.onAccent(effectiveIsDark)

    val basePalette = when (preset) {
        // --- Existing Classic Presets (exact original values preserved!) ---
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
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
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
            textMuted = Color(0xFF8C8C9A),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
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
            textMuted = Color(0xFF8396AC),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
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
            textMuted = Color(0xFF8E7C85),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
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
            textMuted = Color(0xFF6B5964),
            success = MauveTokens.StatusPositiveLight,
            warning = MauveTokens.StatusWarmLight,
            danger = MauveTokens.StatusNegativeLight
        )

        // --- New Curated Editions ---
        AppThemePreset.MIDNIGHT_FOREST -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF070E0B),
            canvasAmbientTop = Color(0xFF183629),
            surface = Color(0xC2111F19),
            surfaceElevated = Color(0xD4172A22),
            surfaceSecondaryButton = Color(0xFF192D24),
            surfaceHighest = Color(0xFF213A2F),
            glassFill = Color(0xCC101D17),
            glassStrongFill = Color(0xF50C1712),
            cardBorder = Color(0x248CD1BC),
            secondaryBorder = Color(0x368CD1BC),
            glassBorderTop = Color(0x248CD1BC),
            glassBorderBottom = Color(0x148CD1BC),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.14f),
            onAccent = onAccent,
            textPrimary = Color(0xFFECF6F1),
            textSecondary = Color(0xFF8AA89C),
            textMuted = Color(0xFF809E92),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
        )

        AppThemePreset.VELVET_PLUM -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF11070C),
            canvasAmbientTop = Color(0xFF421A2C),
            surface = Color(0xC2211119),
            surfaceElevated = Color(0xD42B1621),
            surfaceSecondaryButton = Color(0xFF2F1824),
            surfaceHighest = Color(0xFF3C202E),
            glassFill = Color(0xCC1F0F17),
            glassStrongFill = Color(0xF5180B11),
            cardBorder = Color(0x26E07A8E),
            secondaryBorder = Color(0x38E07A8E),
            glassBorderTop = Color(0x26E07A8E),
            glassBorderBottom = Color(0x14E07A8E),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.14f),
            onAccent = onAccent,
            textPrimary = Color(0xFFF8ECF1),
            textSecondary = Color(0xFFA98897),
            textMuted = Color(0xFF987A88),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
        )

        AppThemePreset.COFFEE_ESPRESSO -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF0E0A08),
            canvasAmbientTop = Color(0xFF342318),
            surface = Color(0xC41D1511),
            surfaceElevated = Color(0xD6261C16),
            surfaceSecondaryButton = Color(0xFF2B2019),
            surfaceHighest = Color(0xFF362820),
            glassFill = Color(0xCC1B130F),
            glassStrongFill = Color(0xF5150F0C),
            cardBorder = Color(0x26E5C185),
            secondaryBorder = Color(0x38E5C185),
            glassBorderTop = Color(0x26E5C185),
            glassBorderBottom = Color(0x14E5C185),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.14f),
            onAccent = onAccent,
            textPrimary = Color(0xFFF6EFE9),
            textSecondary = Color(0xFFA69385),
            textMuted = Color(0xFF968476),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
        )

        AppThemePreset.NORDIC_FROST -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = true,
            canvas = Color(0xFF091017),
            canvasAmbientTop = Color(0xFF1A354A),
            surface = Color(0xC4131E2A),
            surfaceElevated = Color(0xD61A2837),
            surfaceSecondaryButton = Color(0xFF1D2C3D),
            surfaceHighest = Color(0xFF26384C),
            glassFill = Color(0xCC111C27),
            glassStrongFill = Color(0xF50D1620),
            cardBorder = Color(0x268EC8F6),
            secondaryBorder = Color(0x388EC8F6),
            glassBorderTop = Color(0x268EC8F6),
            glassBorderBottom = Color(0x148EC8F6),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.14f),
            onAccent = onAccent,
            textPrimary = Color(0xFFEDF5FC),
            textSecondary = Color(0xFF88A0B8),
            textMuted = Color(0xFF829AB1),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
        )

        AppThemePreset.WARM_PAPER -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = false,
            canvas = Color(0xFFF5EFE6),
            canvasAmbientTop = Color(0xFFE7DAC6),
            surface = Color(0xEDFFFCF7),
            surfaceElevated = Color(0xFFF9F4EC),
            surfaceSecondaryButton = Color(0xFFECE2D4),
            surfaceHighest = Color(0xFFE3D6C4),
            glassFill = Color(0xE8FFFCF7),
            glassStrongFill = Color(0xF8FAF5ED),
            cardBorder = Color(0x1F52412E),
            secondaryBorder = Color(0x3052412E),
            glassBorderTop = Color(0x1F52412E),
            glassBorderBottom = Color(0x1452412E),
            divider = Color(0x143C2E1E),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.12f),
            onAccent = onAccent,
            textPrimary = Color(0xFF1F1912),
            textSecondary = Color(0xFF6B5D4D),
            textMuted = Color(0xFF6C5F4F),
            success = MauveTokens.StatusPositiveLight,
            warning = MauveTokens.StatusWarmLight,
            danger = MauveTokens.StatusNegativeLight
        )

        AppThemePreset.ROSE_QUARTZ_LIGHT -> CinemaPalette(
            preset = preset,
            accentOption = accentColor,
            isDark = false,
            canvas = Color(0xFFF8EFF3),
            canvasAmbientTop = Color(0xFFEBD3DE),
            surface = Color(0xEDFFFFFF),
            surfaceElevated = Color(0xFFFCF6F9),
            surfaceSecondaryButton = Color(0xFFF0E1E8),
            surfaceHighest = Color(0xFFE7D3DC),
            glassFill = Color(0xE8FFFFFF),
            glassStrongFill = Color(0xF8FDF8FA),
            cardBorder = Color(0x1F6C3E52),
            secondaryBorder = Color(0x306C3E52),
            glassBorderTop = Color(0x1F6C3E52),
            glassBorderBottom = Color(0x146C3E52),
            divider = Color(0x14452433),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.12f),
            onAccent = onAccent,
            textPrimary = Color(0xFF21131A),
            textSecondary = Color(0xFF6F5160),
            textMuted = Color(0xFF6E5361),
            success = MauveTokens.StatusPositiveLight,
            warning = MauveTokens.StatusWarmLight,
            danger = MauveTokens.StatusNegativeLight
        )
    }

    if (backgroundTint == AppBackgroundTint.THEME_DEFAULT) {
        return basePalette
    }

    // Derive cohesive surfaces & readable ink on top of the custom chosen background color
    val customCanvas = backgroundTint.canvas
    val customAmbient = backgroundTint.ambientTop
    return if (effectiveIsDark) {
        val lifted = lerp(customCanvas, customAmbient, 0.34f)
        val elevated = lerp(customCanvas, customAmbient, 0.46f)
        val secondaryBtn = lerp(customCanvas, customAmbient, 0.54f)
        val highest = lerp(customCanvas, Color.White, 0.16f)
        val sheetBg = lerp(customCanvas, customAmbient, 0.18f)
        val borderTint = lerp(accent, Color.White, 0.35f)
        basePalette.copy(
            backgroundTint = backgroundTint,
            isDark = true,
            canvas = customCanvas,
            canvasAmbientTop = customAmbient,
            surface = lifted.copy(alpha = 0.78f),
            surfaceElevated = elevated.copy(alpha = 0.84f),
            surfaceSecondaryButton = secondaryBtn,
            surfaceHighest = highest,
            glassFill = lifted.copy(alpha = 0.82f),
            glassStrongFill = sheetBg.copy(alpha = 0.96f),
            cardBorder = borderTint.copy(alpha = 0.15f),
            secondaryBorder = borderTint.copy(alpha = 0.22f),
            glassBorderTop = borderTint.copy(alpha = 0.15f),
            glassBorderBottom = borderTint.copy(alpha = 0.10f),
            divider = Color(0x14FFFFFF),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.14f),
            onAccent = onAccent,
            textPrimary = if (basePalette.isDark) basePalette.textPrimary else Color(0xFFF3EFF4),
            textSecondary = if (basePalette.isDark) basePalette.textSecondary else Color(0xFF9C93A1),
            textMuted = if (basePalette.isDark) basePalette.textMuted else Color(0xFF8E8594),
            success = MauveTokens.StatusPositive,
            warning = MauveTokens.StatusWarm,
            danger = MauveTokens.StatusNegative
        )
    } else {
        val secondaryBtn = lerp(customCanvas, customAmbient, 0.55f)
        val highest = lerp(customCanvas, customAmbient, 0.80f)
        basePalette.copy(
            backgroundTint = backgroundTint,
            isDark = false,
            canvas = customCanvas,
            canvasAmbientTop = customAmbient,
            surface = Color(0xECFFFFFF),
            surfaceElevated = lerp(Color.White, customCanvas, 0.35f),
            surfaceSecondaryButton = secondaryBtn,
            surfaceHighest = highest,
            glassFill = Color(0xE8FFFFFF),
            glassStrongFill = lerp(Color.White, customCanvas, 0.22f).copy(alpha = 0.97f),
            cardBorder = Color(0x1C2B2228),
            secondaryBorder = Color(0x2E2B2228),
            glassBorderTop = Color(0x1C2B2228),
            glassBorderBottom = Color(0x122B2228),
            divider = Color(0x142A1E24),
            accent = accent,
            accentSecondary = accentSecondary,
            accentSoft = accent.copy(alpha = 0.12f),
            onAccent = onAccent,
            textPrimary = if (!basePalette.isDark) basePalette.textPrimary else Color(0xFF1A1418),
            textSecondary = if (!basePalette.isDark) basePalette.textSecondary else Color(0xFF63565E),
            textMuted = if (!basePalette.isDark) basePalette.textMuted else Color(0xFF685A62),
            success = MauveTokens.StatusPositiveLight,
            warning = MauveTokens.StatusWarmLight,
            danger = MauveTokens.StatusNegativeLight
        )
    }
}
