package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.ui.components.AccentColorOrb
import com.example.kinopoisk.ui.components.MauveInsetOptionRow
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThemeAppearanceBottomSheet(
    selectedTheme: AppThemePreset,
    selectedAccent: AppAccentColor,
    isWinterModeEnabled: Boolean,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSelectAccent: (AppAccentColor) -> Unit,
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
            isWinterModeEnabled = isWinterModeEnabled,
            onSelectTheme = onSelectTheme,
            onSelectAccent = onSelectAccent,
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
    isWinterModeEnabled: Boolean,
    onSelectTheme: (AppThemePreset) -> Unit,
    onSelectAccent: (AppAccentColor) -> Unit,
    onToggleWinterMode: (Boolean) -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Оформление",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = "${selectedTheme.title} · ${selectedAccent.title}",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        // Inset Grouped: Seasonal Winter / New Year Mode
        TelegramGroupedSection(title = "Атмосфера") {
            MauveInsetOptionRow(
                title = "Зимний режим",
                subtitle = "Снег в интерфейсе и новогодняя ёлочка (кроме плеера)",
                selected = isWinterModeEnabled,
                onClick = { onToggleWinterMode(!isWinterModeEnabled) },
                showDivider = false
            )
        }

        // Inset Grouped Theme Selection (single native iOS checkmark on the right)
        TelegramGroupedSection(title = "Тема") {
            AppThemePreset.entries.forEachIndexed { index, preset ->
                MauveInsetOptionRow(
                    title = preset.title,
                    subtitle = preset.subtitle,
                    selected = preset == selectedTheme,
                    onClick = { onSelectTheme(preset) },
                    showDivider = index < AppThemePreset.entries.lastIndex
                )
            }
        }

        // Inset Grouped Accent Swatches
        TelegramGroupedSection(title = "Акцентный цвет") {
            FlowRow(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                maxItemsInEachRow = 3
            ) {
                AppAccentColor.entries.forEach { accent ->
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
                            isDarkTheme = colors.isDark,
                            onClick = { onSelectAccent(accent) },
                            orbSize = 32.dp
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

        MauvePrimaryButton(
            text = "Готово",
            onClick = onDone,
            modifier = Modifier.fillMaxWidth()
        )

        Spacer(Modifier.height(4.dp))
    }
}
