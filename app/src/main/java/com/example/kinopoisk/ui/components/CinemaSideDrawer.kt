package com.example.kinopoisk.ui.components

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
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AcUnit
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.DeleteSweep
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kinopoisk.BuildConfig
import com.example.kinopoisk.data.AudioTrackPreset
import com.example.kinopoisk.data.PlaybackSpeed
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.VideoQuality
import com.example.kinopoisk.data.sync.SyncStatusMode
import com.example.kinopoisk.data.update.AppUpdateStatus
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinemaSideDrawerContent(
    uiState: KinopoiskUiState,
    isFavoritesSelected: Boolean,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    onOpenUpdateSheet: () -> Unit = {},
    onOpenAppearanceSettings: () -> Unit,
    onSelectAccentColor: (AppAccentColor) -> Unit,
    onToggleWinterMode: () -> Unit,
    onOpenAiAdvisor: () -> Unit,
    onSelectRecommendationBasis: (RecommendationBasis) -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenWishlistImport: () -> Unit,
    onPlayRandomMovie: () -> Unit,
    onSelectQuality: (VideoQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectAudioPreset: (AudioTrackPreset) -> Unit,
    onSelectMirror: (PlayerMirror) -> Unit,
    onClearHistory: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors

    Column(
        modifier = modifier
            .fillMaxHeight()
            .background(colors.canvas)
            .windowInsetsPadding(
                WindowInsets.statusBarsIgnoringVisibility
                    .union(WindowInsets.displayCutout)
                    .only(WindowInsetsSides.Top)
            )
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 14.dp),
        verticalArrangement = Arrangement.spacedBy(18.dp)
    ) {
        // Minimalist Mauve Brand Header
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                KinoLogoMark(size = 38.dp)
                Column(verticalArrangement = Arrangement.spacedBy(1.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Text(
                            text = "Mauve",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        if (uiState.isWinterModeEnabled) {
                            WinterChristmasTree(size = 20.dp)
                        }
                    }
                    Text(
                        text = "${uiState.watchedItems.size} просмотрено · ${uiState.likedMovies.size} лайков",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            if (showCloseButton) {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Close,
                    contentDescription = "Закрыть меню",
                    onClick = onClose,
                    size = 34.dp,
                    iconSize = 17.dp
                )
            }
        }

        // Inset Grouped: Cloud Account & Sync Status
        val accountUser = uiState.authUser
        val syncSubtitle = when {
            accountUser == null -> "Локальный режим · Войти для облака"
            uiState.syncState.mode == SyncStatusMode.SYNCING -> "Синхронизация…"
            uiState.syncState.mode == SyncStatusMode.SYNCED -> "${accountUser.email} · Синхронизировано"
            uiState.syncState.mode == SyncStatusMode.OFFLINE_PENDING ->
                "${accountUser.email} · Офлайн (${uiState.syncState.pendingChangesCount})"
            else -> accountUser.email
        }
        val accountIcon = when {
            accountUser == null -> Icons.Rounded.AccountCircle
            uiState.syncState.mode == SyncStatusMode.SYNCED -> Icons.Rounded.CloudDone
            uiState.syncState.mode == SyncStatusMode.SYNCING -> Icons.Rounded.CloudSync
            uiState.syncState.mode == SyncStatusMode.OFFLINE_PENDING -> Icons.Rounded.CloudOff
            else -> Icons.Rounded.AccountCircle
        }
        TelegramGroupedSection(title = "Аккаунт и облако") {
            TelegramSettingsRow(
                icon = accountIcon,
                title = accountUser?.effectiveName ?: "Войти в Mauve",
                subtitle = syncSubtitle,
                trailingText = if (accountUser != null) "Профиль" else "Вход",
                highlighted = accountUser != null && uiState.syncState.mode == SyncStatusMode.SYNCED,
                onClick = {
                    onClose()
                    onOpenAccountSheet()
                }
            )
        }

        // Inset Grouped: Appearance & Quick Accent Swatches
        TelegramGroupedSection(title = "Оформление") {
            TelegramSettingsRow(
                icon = Icons.Rounded.Palette,
                title = "Тема и цвета",
                trailingText = uiState.themePreset.title,
                onClick = {
                    onClose()
                    onOpenAppearanceSettings()
                },
                showDivider = true
            )

            TelegramSettingsRow(
                icon = Icons.Rounded.AcUnit,
                title = "Зимний режим",
                subtitle = "Снег и ёлочка (без плеера)",
                trailingText = if (uiState.isWinterModeEnabled) "Вкл" else "Выкл",
                highlighted = uiState.isWinterModeEnabled,
                onClick = onToggleWinterMode,
                showDivider = true
            )

            LazyRow(
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AppAccentColor.entries, key = { it.name }) { accentOption ->
                    AccentColorOrb(
                        option = accentOption,
                        selected = uiState.accentColor == accentOption,
                        isDarkTheme = colors.isDark,
                        onClick = { onSelectAccentColor(accentOption) },
                        orbSize = 24.dp
                    )
                }
            }
        }

        // Inset Grouped: Collections & Discovery
        TelegramGroupedSection(title = "Разделы") {
            TelegramSettingsRow(
                icon = Icons.Rounded.Psychology,
                title = "Подбор по описанию",
                trailingText = uiState.selectedAiModel.title,
                onClick = {
                    onClose()
                    onOpenAiAdvisor()
                },
                showDivider = true
            )

            TelegramSettingsRow(
                icon = Icons.Rounded.Bookmark,
                title = "Избранное",
                trailingText = "${uiState.favoriteMovies.size}",
                highlighted = isFavoritesSelected,
                onClick = {
                    onOpenFavorites()
                    onClose()
                },
                showDivider = true
            )

            TelegramSettingsRow(
                icon = Icons.Rounded.ImageSearch,
                title = "Импорт списка",
                subtitle = "Скриншот или текст",
                onClick = {
                    onOpenWishlistImport()
                    onClose()
                },
                showDivider = true
            )

            TelegramSettingsRow(
                icon = Icons.Rounded.Casino,
                title = "Случайный фильм",
                onClick = {
                    onPlayRandomMovie()
                    onClose()
                }
            )
        }

        // Inset Grouped: Recommendation Source (Single native checkmark per item)
        TelegramGroupedSection(title = "Откуда брать рекомендации") {
            RecommendationBasis.entries.forEachIndexed { index, basis ->
                MauveInsetOptionRow(
                    title = basis.title,
                    selected = uiState.recommendationBasis == basis,
                    onClick = { onSelectRecommendationBasis(basis) },
                    showDivider = index < RecommendationBasis.entries.lastIndex
                )
            }
        }

        // Inset Grouped: Default Player Settings
        TelegramGroupedSection(title = "Плеер по умолчанию") {
            Column(
                modifier = Modifier.padding(14.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                DrawerSettingBlock(title = "Качество") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        VideoQuality.entries.forEach { quality ->
                            DrawerMiniChip(
                                label = quality.shortLabel,
                                selected = uiState.playerSettings.quality == quality,
                                onClick = { onSelectQuality(quality) }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = MauveTokens.DividerThickness, color = colors.divider)

                DrawerSettingBlock(title = "Озвучка") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        AudioTrackPreset.entries.forEach { preset ->
                            DrawerMiniChip(
                                label = preset.shortLabel,
                                selected = uiState.playerSettings.audioPreset == preset,
                                onClick = { onSelectAudioPreset(preset) }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = MauveTokens.DividerThickness, color = colors.divider)

                DrawerSettingBlock(title = "Скорость") {
                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        listOf(
                            PlaybackSpeed.X0_75,
                            PlaybackSpeed.X1_0,
                            PlaybackSpeed.X1_25,
                            PlaybackSpeed.X1_5,
                            PlaybackSpeed.X2_0
                        ).forEach { speed ->
                            DrawerMiniChip(
                                label = speed.label,
                                selected = uiState.playerSettings.speed == speed,
                                onClick = { onSelectSpeed(speed) }
                            )
                        }
                    }
                }

                HorizontalDivider(thickness = MauveTokens.DividerThickness, color = colors.divider)

                DrawerSettingBlock(title = "Источник") {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        PlayerMirror.entries.forEach { mirror ->
                            DrawerMiniChip(
                                label = mirror.label,
                                selected = uiState.activePlayerMirror == mirror,
                                onClick = { onSelectMirror(mirror) }
                            )
                        }
                    }
                }
            }
        }

        // App Updates & Clear History
        val upd = uiState.appUpdate
        val availableRelease = upd.availableRelease
        val hasNewRelease = availableRelease != null &&
            (upd.status == AppUpdateStatus.AVAILABLE ||
                upd.status == AppUpdateStatus.DOWNLOADING ||
                upd.status == AppUpdateStatus.READY_TO_INSTALL)
        val updateSubtitle = when {
            upd.status == AppUpdateStatus.DOWNLOADING -> "Скачивание ${(upd.downloadProgress * 100).toInt()}%"
            upd.status == AppUpdateStatus.READY_TO_INSTALL && availableRelease != null -> "Готово к установке · v${availableRelease.versionName}"
            hasNewRelease -> "Доступна v${availableRelease.versionName}"
            upd.status == AppUpdateStatus.UP_TO_DATE -> "Актуальная · v${BuildConfig.VERSION_NAME}"
            else -> "Текущая · v${BuildConfig.VERSION_NAME}"
        }
        TelegramGroupedSection(title = "Приложение") {
            TelegramSettingsRow(
                icon = Icons.Rounded.SystemUpdate,
                title = "Обновления",
                subtitle = updateSubtitle,
                trailingText = if (hasNewRelease) "Новое" else "Проверить",
                highlighted = hasNewRelease,
                onClick = {
                    onClose()
                    onOpenUpdateSheet()
                },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.DeleteSweep,
                title = "Очистить историю",
                subtitle = "Сбросить «Продолжить»",
                iconTint = colors.textSecondary,
                onClick = {
                    onClearHistory()
                    onClose()
                }
            )
        }

        Text(
            text = "Mauve v${BuildConfig.VERSION_NAME} (${BuildConfig.VERSION_CODE})",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 4.dp, bottom = 8.dp)
        )
    }
}

@Composable
private fun DrawerSettingBlock(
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
private fun DrawerMiniChip(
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
                1.dp,
                if (selected) colors.accent else colors.cardBorder,
                shape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 11.dp, vertical = 6.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.onAccent else colors.textSecondary
        )
    }
}
