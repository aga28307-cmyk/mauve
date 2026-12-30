package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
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
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kinopoisk.data.AudioTrackPreset
import com.example.kinopoisk.data.PlaybackSpeed
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.PlayerSettingsState
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.VideoQuality
import com.example.kinopoisk.ui.components.MauveInsetOptionRow
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.components.TelegramSettingsRow
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppSettingsBottomSheet(
    playerSettings: PlayerSettingsState,
    activeMirror: PlayerMirror,
    recommendationBasis: RecommendationBasis,
    isRefreshingRecommendations: Boolean,
    onSelectQuality: (VideoQuality) -> Unit,
    onSelectAudioPreset: (AudioTrackPreset) -> Unit,
    onCustomVoiceoverChange: (String) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectMirror: (PlayerMirror) -> Unit,
    onSelectRecommendationBasis: (RecommendationBasis) -> Unit,
    onRefreshRecommendations: () -> Unit,
    onClearHistory: () -> Unit,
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
        AppSettingsSheetContent(
            playerSettings = playerSettings,
            activeMirror = activeMirror,
            recommendationBasis = recommendationBasis,
            isRefreshingRecommendations = isRefreshingRecommendations,
            onSelectQuality = onSelectQuality,
            onSelectAudioPreset = onSelectAudioPreset,
            onCustomVoiceoverChange = onCustomVoiceoverChange,
            onSelectSpeed = onSelectSpeed,
            onSelectMirror = onSelectMirror,
            onSelectRecommendationBasis = onSelectRecommendationBasis,
            onRefreshRecommendations = onRefreshRecommendations,
            onClearHistory = onClearHistory,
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
private fun AppSettingsSheetContent(
    playerSettings: PlayerSettingsState,
    activeMirror: PlayerMirror,
    recommendationBasis: RecommendationBasis,
    isRefreshingRecommendations: Boolean,
    onSelectQuality: (VideoQuality) -> Unit,
    onSelectAudioPreset: (AudioTrackPreset) -> Unit,
    onCustomVoiceoverChange: (String) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectMirror: (PlayerMirror) -> Unit,
    onSelectRecommendationBasis: (RecommendationBasis) -> Unit,
    onRefreshRecommendations: () -> Unit,
    onClearHistory: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = "Плеер и рекомендации",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = "${playerSettings.quality.shortLabel} · ${playerSettings.defaultAudioSummaryLabel} · ${playerSettings.speed.label}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        // Default Video Quality & Voiceover (persisted across launches)
        TelegramGroupedSection(title = "Качество и озвучка по умолчанию") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                SettingsChipSection(title = "Качество видео") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        VideoQuality.entries.forEach { quality ->
                            SettingsChoiceChip(
                                label = quality.label,
                                selected = playerSettings.quality == quality,
                                onClick = { onSelectQuality(quality) }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = MauveTokens.DividerThickness, color = colors.divider)

                SettingsChipSection(title = "Озвучка / студия") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        AudioTrackPreset.entries.forEach { preset ->
                            SettingsChoiceChip(
                                label = preset.shortLabel,
                                selected = playerSettings.audioPreset == preset,
                                onClick = { onSelectAudioPreset(preset) }
                            )
                        }
                    }
                }

                // Custom preferred studio / dub keyword
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text(
                        text = "Своя студия озвучки (необязательно)",
                        style = MaterialTheme.typography.labelMedium,
                        color = colors.textSecondary,
                        fontSize = 12.sp
                    )
                    Surface(
                        shape = RoundedCornerShape(12.dp),
                        color = colors.surfaceSecondaryButton,
                        border = BorderStroke(
                            width = 1.dp,
                            color = if (playerSettings.customVoiceover.isNotBlank()) {
                                colors.accent.copy(alpha = 0.5f)
                            } else {
                                colors.cardBorder
                            }
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 12.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Box(modifier = Modifier.weight(1f)) {
                                if (playerSettings.customVoiceover.isEmpty()) {
                                    Text(
                                        text = "Например: Пифагор, RHS, Jaskier, Субтитры",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textMuted
                                    )
                                }
                                BasicTextField(
                                    value = playerSettings.customVoiceover,
                                    onValueChange = onCustomVoiceoverChange,
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (playerSettings.customVoiceover.isNotEmpty()) {
                                IconButton(
                                    onClick = { onCustomVoiceoverChange("") },
                                    modifier = Modifier.size(22.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Очистить",
                                        tint = colors.textSecondary,
                                        modifier = Modifier.size(15.dp)
                                    )
                                }
                            }
                        }
                    }
                    Text(
                        text = "Применяется автоматически при каждом запуске фильма, если дорожка доступна в плеере.",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted
                    )
                }

                HorizontalDivider(thickness = MauveTokens.DividerThickness, color = colors.divider)

                SettingsChipSection(title = "Скорость и источник") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(7.dp)
                    ) {
                        listOf(
                            PlaybackSpeed.X0_75,
                            PlaybackSpeed.X1_0,
                            PlaybackSpeed.X1_25,
                            PlaybackSpeed.X1_5,
                            PlaybackSpeed.X2_0
                        ).forEach { speed ->
                            SettingsChoiceChip(
                                label = speed.label,
                                selected = playerSettings.speed == speed,
                                onClick = { onSelectSpeed(speed) }
                            )
                        }
                    }
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.padding(top = 6.dp)
                    ) {
                        PlayerMirror.entries.forEach { mirror ->
                            SettingsChoiceChip(
                                label = mirror.label,
                                selected = activeMirror == mirror,
                                onClick = { onSelectMirror(mirror) }
                            )
                        }
                    }
                }
            }
        }

        // Live Recommendations Basis & Refresh
        TelegramGroupedSection(title = "Живые рекомендации") {
            RecommendationBasis.entries.forEach { basis ->
                MauveInsetOptionRow(
                    title = basis.title,
                    subtitle = basis.description,
                    selected = recommendationBasis == basis,
                    onClick = { onSelectRecommendationBasis(basis) },
                    showDivider = true
                )
            }
            TelegramSettingsRow(
                icon = Icons.Rounded.Refresh,
                title = if (isRefreshingRecommendations) "Обновляем подборку…" else "Обновить подборку сейчас",
                subtitle = "Загрузить свежие фильмы по вашим вкусам",
                onClick = onRefreshRecommendations
            )
        }

        // Playback History
        TelegramGroupedSection(title = "История") {
            TelegramSettingsRow(
                icon = Icons.Rounded.DeleteSweep,
                title = "Очистить историю «Продолжить»",
                subtitle = "Сбросить сохранённые позиции недосмотренных фильмов",
                iconTint = colors.textSecondary,
                onClick = {
                    onClearHistory()
                    onDone()
                }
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
private fun SettingsChipSection(
    title: String,
    content: @Composable () -> Unit
) {
    val colors = CinemaTheme.colors
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text(
            text = title,
            style = MaterialTheme.typography.labelMedium,
            color = colors.textSecondary,
            fontSize = 12.sp
        )
        content()
    }
}

@Composable
private fun SettingsChoiceChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(10.dp)
    Box(
        modifier = Modifier
            .clip(shape)
            .background(if (selected) colors.accent else colors.surfaceSecondaryButton)
            .border(
                width = 1.dp,
                color = if (selected) colors.accent else colors.cardBorder,
                shape = shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 12.dp, vertical = 7.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onAccent else colors.textSecondary
        )
    }
}
