package com.example.kinopoisk.ui.theme

import android.app.Activity
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.core.view.WindowCompat

val LocalCinemaPalette = staticCompositionLocalOf<CinemaPalette> {
    resolveCinemaPalette(
        preset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    )
}

object CinemaTheme {
    val colors: CinemaPalette
        @Composable
        @ReadOnlyComposable
        get() = LocalCinemaPalette.current
}

@Composable
fun KinopoiskTheme(
    themePreset: AppThemePreset = AppThemePreset.MAUVE,
    accentColor: AppAccentColor = AppAccentColor.MAUVE,
    backgroundTint: AppBackgroundTint = AppBackgroundTint.THEME_DEFAULT,
    content: @Composable () -> Unit
) {
    val palette = remember(themePreset, accentColor, backgroundTint) {
        resolveCinemaPalette(themePreset, accentColor, backgroundTint)
    }

    val colorScheme = remember(palette) {
        if (palette.isDark) {
            darkColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentSoft,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.accentSecondary,
                onSecondary = palette.onAccent,
                secondaryContainer = palette.surfaceElevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.accent,
                onTertiary = palette.onAccent,
                background = palette.canvas,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                surfaceContainerLowest = palette.canvas,
                surfaceContainerLow = palette.surface,
                surfaceContainer = palette.surfaceElevated,
                surfaceContainerHigh = palette.surfaceHighest,
                surfaceContainerHighest = palette.surfaceHighest,
                outline = palette.cardBorder,
                outlineVariant = palette.divider,
                error = palette.danger,
                onError = Color(0xFF140E12)
            )
        } else {
            lightColorScheme(
                primary = palette.accent,
                onPrimary = palette.onAccent,
                primaryContainer = palette.accentSoft,
                onPrimaryContainer = palette.textPrimary,
                secondary = palette.accentSecondary,
                onSecondary = palette.onAccent,
                secondaryContainer = palette.surfaceElevated,
                onSecondaryContainer = palette.textPrimary,
                tertiary = palette.accent,
                onTertiary = palette.onAccent,
                background = palette.canvas,
                onBackground = palette.textPrimary,
                surface = palette.surface,
                onSurface = palette.textPrimary,
                surfaceVariant = palette.surfaceElevated,
                onSurfaceVariant = palette.textSecondary,
                surfaceContainerLowest = palette.surface,
                surfaceContainerLow = palette.surfaceElevated,
                surfaceContainer = palette.surfaceElevated,
                surfaceContainerHigh = palette.surfaceHighest,
                surfaceContainerHighest = palette.surfaceHighest,
                outline = palette.cardBorder,
                outlineVariant = palette.divider,
                error = palette.danger,
                onError = Color.White
            )
        }
    }

    if (!LocalInspectionMode.current) {
        val view = LocalView.current
        SideEffect {
            val activity = view.context as? com.example.kinopoisk.MainActivity
            if (activity?.isImmersiveFullscreen == true) return@SideEffect
            val window = (view.context as? Activity)?.window ?: return@SideEffect
            val controller = WindowCompat.getInsetsController(window, view)
            controller.isAppearanceLightStatusBars = !palette.isDark
            controller.isAppearanceLightNavigationBars = !palette.isDark
        }
    }

    CompositionLocalProvider(LocalCinemaPalette provides palette) {
        MaterialTheme(
            colorScheme = colorScheme,
            typography = Typography,
            content = content
        )
    }
}
