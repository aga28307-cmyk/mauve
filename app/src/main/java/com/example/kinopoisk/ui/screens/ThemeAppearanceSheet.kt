package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.ui.components.AccentColorOrb
import com.example.kinopoisk.ui.components.MauveInsetOptionRow
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppBackgroundTint
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import com.example.kinopoisk.ui.theme.PerformanceProfile

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeAppearanceBottomSheet(
    selectedTheme: AppThemePreset,
    selectedAccent: AppAccentColor,
    selectedBackground: AppBackgroundTint,
    selectedPerformanceProfile: PerformanceProfile = PerformanceProfile.AUTO,
    isWinterModeEnabled: Boolean,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSelectAccent: (AppAccentColor) -> Unit,
    onSelectBackground: (AppBackgroundTint) -> Unit,
    onSelectPerformanceProfile: (PerformanceProfile) -> Unit = {},
    onToggleWinterMode: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 36.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.textMuted.copy(alpha = 0.5f))
            )
        }
    ) {
        ThemeAppearanceContent(
            selectedTheme = selectedTheme,
            selectedAccent = selectedAccent,
            selectedBackground = selectedBackground,
            selectedPerformanceProfile = selectedPerformanceProfile,
            isWinterModeEnabled = isWinterModeEnabled,
            onSelectTheme = onSelectTheme,
            onSelectAccent = onSelectAccent,
            onSelectBackground = onSelectBackground,
            onSelectPerformanceProfile = onSelectPerformanceProfile,
            onToggleWinterMode = onToggleWinterMode,
            onDone = onDismiss,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 10.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun ThemeAppearanceContent(
    selectedTheme: AppThemePreset,
    selectedAccent: AppAccentColor,
    selectedBackground: AppBackgroundTint,
    selectedPerformanceProfile: PerformanceProfile = PerformanceProfile.AUTO,
    isWinterModeEnabled: Boolean,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSelectAccent: (AppAccentColor) -> Unit,
    onSelectBackground: (AppBackgroundTint) -> Unit,
    onSelectPerformanceProfile: (PerformanceProfile) -> Unit = {},
    onToggleWinterMode: (Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val classicThemes = AppThemePreset.entries.filter { !it.isNewEdition }
    val newThemes = AppThemePreset.entries.filter { it.isNewEdition }
    val classicAccents = AppAccentColor.entries.filter { !it.isNewPalette }
    val newAccents = AppAccentColor.entries.filter { it.isNewPalette }

    val summaryText = buildString {
        append(selectedTheme.title)
        append(" · ")
        append(selectedAccent.title)
        if (selectedBackground != AppBackgroundTint.THEME_DEFAULT) {
            append(" · Фон: ")
            append(selectedBackground.title)
        }
    }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Оформление",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = summaryText,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        // Seasonal Winter / New Year Mode
        TelegramGroupedSection(title = "Атмосфера") {
            MauveInsetOptionRow(
                title = "Зимний режим",
                subtitle = "Снег в интерфейсе и новогодняя ёлочка (кроме плеера)",
                selected = isWinterModeEnabled,
                onClick = { onToggleWinterMode(!isWinterModeEnabled) },
                showDivider = false
            )
        }

        // Adaptive Performance & Battery Profile (#37 / #91)
        TelegramGroupedSection(title = "Производительность и батарея") {
            PerformanceProfile.entries.forEachIndexed { idx, profile ->
                MauveInsetOptionRow(
                    title = profile.title,
                    subtitle = profile.subtitle,
                    selected = profile == selectedPerformanceProfile,
                    onClick = { onSelectPerformanceProfile(profile) },
                    showDivider = idx < PerformanceProfile.entries.lastIndex
                )
            }
        }

        // Independent Background Color Picker
        TelegramGroupedSection(title = "Цвет фона") {
            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                items(AppBackgroundTint.entries, key = { it.name }) { bgOption ->
                    val isSelected = bgOption == selectedBackground
                    val swatchCanvas = if (bgOption == AppBackgroundTint.THEME_DEFAULT) {
                        selectedTheme.previewCanvas
                    } else {
                        bgOption.canvas
                    }
                    val swatchTop = if (bgOption == AppBackgroundTint.THEME_DEFAULT) {
                        selectedTheme.previewSurface
                    } else {
                        bgOption.ambientTop
                    }
                    val isLightSwatch = bgOption.isDark == false ||
                        (bgOption == AppBackgroundTint.THEME_DEFAULT && !selectedTheme.isDark)

                    Column(
                        modifier = Modifier
                            .width(62.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .clickable { onSelectBackground(bgOption) }
                            .padding(vertical = 2.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Box(
                            modifier = Modifier
                                .size(44.dp)
                                .clip(RoundedCornerShape(13.dp))
                                .background(
                                    Brush.verticalGradient(listOf(swatchTop, swatchCanvas))
                                )
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) colors.accent else colors.cardBorder,
                                    shape = RoundedCornerShape(13.dp)
                                ),
                            contentAlignment = Alignment.Center
                        ) {
                            if (isSelected) {
                                Icon(
                                    imageVector = Icons.Rounded.Check,
                                    contentDescription = bgOption.title,
                                    tint = if (isLightSwatch) Color(0xFF1A1418) else Color(0xFFF6F2F5),
                                    modifier = Modifier.size(18.dp)
                                )
                            } else if (bgOption == AppBackgroundTint.THEME_DEFAULT) {
                                Icon(
                                    imageVector = Icons.Rounded.AutoAwesome,
                                    contentDescription = bgOption.title,
                                    tint = if (isLightSwatch) Color(0xFF5D4D56) else Color(0xFFD6C7D0),
                                    modifier = Modifier.size(15.dp)
                                )
                            }
                        }
                        Text(
                            text = bgOption.title,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (isSelected) colors.textPrimary else colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }
        }

        // New Theme Editions
        TelegramGroupedSection(title = "Новые оформления") {
            newThemes.forEachIndexed { index, preset ->
                ThemePresetPreviewRow(
                    preset = preset,
                    selected = preset == selectedTheme,
                    onClick = { onSelectTheme(preset) },
                    showDivider = index < newThemes.lastIndex
                )
            }
        }

        // Classic Themes (all old ones preserved untouched!)
        TelegramGroupedSection(title = "Классические оформления") {
            classicThemes.forEachIndexed { index, preset ->
                ThemePresetPreviewRow(
                    preset = preset,
                    selected = preset == selectedTheme,
                    onClick = { onSelectTheme(preset) },
                    showDivider = index < classicThemes.lastIndex
                )
            }
        }

        // New Accent Color Palette
        TelegramGroupedSection(title = "Новая палитра акцентов") {
            AccentPaletteGrid(
                accents = newAccents,
                selectedAccent = selectedAccent,
                isDarkTheme = colors.isDark,
                onSelectAccent = onSelectAccent
            )
        }

        // Classic Accent Color Palette (all old ones preserved untouched!)
        TelegramGroupedSection(title = "Классические акценты") {
            AccentPaletteGrid(
                accents = classicAccents,
                selectedAccent = selectedAccent,
                isDarkTheme = colors.isDark,
                onSelectAccent = onSelectAccent
            )
        }

        MauvePrimaryButton(
            text = "Готово",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(4.dp))
    }
}

@Composable
private fun ThemePresetPreviewRow(
    preset: AppThemePreset,
    selected: Boolean,
    onClick: () -> Unit,
    showDivider: Boolean
) {
    val colors = CinemaTheme.colors
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .padding(horizontal = MauveTokens.RowHorizontalPadding, vertical = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Dual-layer theme swatch (canvas + surface + recommended accent dot)
            Box(
                modifier = Modifier
                    .size(width = 36.dp, height = 28.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(preset.previewCanvas)
                    .border(1.dp, preset.previewBorder, RoundedCornerShape(8.dp))
                    .padding(4.dp)
            ) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(width = 16.dp, height = 10.dp)
                        .clip(RoundedCornerShape(4.dp))
                        .background(preset.previewSurface)
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(preset.recommendedAccent.primary(preset.isDark))
                )
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(1.dp)
            ) {
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (selected) {
                Icon(
                    imageVector = Icons.Rounded.Check,
                    contentDescription = "Выбрано",
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        if (showDivider) {
            HorizontalDivider(
                modifier = Modifier.padding(start = 64.dp),
                thickness = MauveTokens.DividerThickness,
                color = colors.divider
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AccentPaletteGrid(
    accents: List<AppAccentColor>,
    selectedAccent: AppAccentColor,
    isDarkTheme: Boolean,
    onSelectAccent: (AppAccentColor) -> Unit
) {
    val colors = CinemaTheme.colors
    FlowRow(
        modifier = Modifier
            .fillMaxWidth()
            .padding(horizontal = 12.dp, vertical = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        maxItemsInEachRow = 4
    ) {
        accents.forEach { accent ->
            val isSelected = accent == selectedAccent
            Column(
                modifier = Modifier
                    .weight(1f)
                    .clip(RoundedCornerShape(12.dp))
                    .clickable { onSelectAccent(accent) }
                    .padding(vertical = 4.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.spacedBy(5.dp)
            ) {
                AccentColorOrb(
                    option = accent,
                    selected = isSelected,
                    isDarkTheme = isDarkTheme,
                    onClick = { onSelectAccent(accent) },
                    orbSize = 30.dp
                )
                Text(
                    text = accent.title,
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                    color = if (isSelected) colors.textPrimary else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}
