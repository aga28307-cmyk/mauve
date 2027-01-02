package com.example.kinopoisk.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AccountCircle
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CloudDone
import androidx.compose.material.icons.rounded.CloudOff
import androidx.compose.material.icons.rounded.CloudSync
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material.icons.rounded.TableChart
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.UploadFile
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.BuildConfig
import com.example.kinopoisk.data.sync.SyncStatusMode
import com.example.kinopoisk.data.update.AppUpdateStatus
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.AppBackgroundTint
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

/**
 * Streamlined, minimalist iOS / Telegram-inspired side drawer:
 * Compact profile header + 2 tidy grouped sections (zero inline chip walls).
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CinemaSideDrawerContent(
    uiState: KinopoiskUiState,
    isFavoritesSelected: Boolean,
    isDownloadsSelected: Boolean = false,
    showCloseButton: Boolean,
    onClose: () -> Unit,
    onOpenAccountSheet: () -> Unit,
    onOpenUpdateSheet: () -> Unit = {},
    onOpenAppearanceSettings: () -> Unit,
    onOpenAppSettings: () -> Unit,
    onOpenAiAdvisor: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenDownloads: () -> Unit = {},
    onOpenWishlistImport: () -> Unit,
    onPlayRandomMovie: () -> Unit,
    onToggleIncognitoMode: () -> Unit = {},
    onOpenHandoffSheet: () -> Unit = {},
    onExportBackupJson: () -> Unit = {},
    onExportBackupCsv: () -> Unit = {},
    onImportBackupJson: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors

    val accountUser = uiState.authUser
    val syncSubtitle = when {
        accountUser == null -> "Войти для синхронизации"
        uiState.syncState.mode == SyncStatusMode.SYNCING -> "Синхронизация…"
        uiState.syncState.mode == SyncStatusMode.SYNCED -> "${accountUser.email} · В облаке"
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

    val appearanceSummary = buildString {
        append(uiState.themePreset.title)
        if (uiState.backgroundTint != AppBackgroundTint.THEME_DEFAULT) {
            append(" · ")
            append(uiState.backgroundTint.title)
        }
    }

    val playerSummary = "${uiState.playerSettings.quality.shortLabel} · ${uiState.playerSettings.defaultAudioSummaryLabel}"

    val upd = uiState.appUpdate
    val availableRelease = upd.availableRelease
    val hasNewRelease = availableRelease != null &&
        (upd.status == AppUpdateStatus.AVAILABLE ||
            upd.status == AppUpdateStatus.DOWNLOADING ||
            upd.status == AppUpdateStatus.READY_TO_INSTALL)
    val updateTrailing = when {
        upd.status == AppUpdateStatus.DOWNLOADING -> "${(upd.downloadProgress * 100).toInt()}%"
        upd.status == AppUpdateStatus.READY_TO_INSTALL -> "Установить"
        hasNewRelease -> "v${availableRelease.versionName}"
        else -> "v${BuildConfig.VERSION_NAME}"
    }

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
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // Brand Row
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                KinoLogoMark(size = 34.dp)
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
                        WinterChristmasTree(size = 19.dp)
                    }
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

        // Compact Account & Sync Card
        Surface(
            shape = RoundedCornerShape(MauveTokens.RadiusCard),
            color = colors.surface,
            border = BorderStroke(1.dp, colors.cardBorder),
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MauveTokens.RadiusCard))
                .clickable {
                    onClose()
                    onOpenAccountSheet()
                }
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 13.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = accountIcon,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }

                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = accountUser?.effectiveName ?: "Войти в Mauve",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = syncSubtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                Icon(
                    imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                    contentDescription = null,
                    tint = colors.textMuted,
                    modifier = Modifier.size(18.dp)
                )
            }
        }

        // Group 1: Discovery & Collections (short, crisp rows)
        TelegramGroupedSection(title = "Библиотека") {
            val completedDlCount = uiState.offlineDownloads.count {
                it.status == com.example.kinopoisk.data.OfflineDownloadStatus.COMPLETED
            }
            val activeDlCount = uiState.offlineDownloads.count {
                it.status == com.example.kinopoisk.data.OfflineDownloadStatus.DOWNLOADING
            }
            val dlTrailing = if (activeDlCount > 0) "$completedDlCount+$activeDlCount" else "$completedDlCount"
            TelegramSettingsRow(
                icon = Icons.Rounded.Download,
                title = "Загрузки (Офлайн)",
                trailingText = dlTrailing,
                highlighted = isDownloadsSelected || activeDlCount > 0,
                onClick = {
                    onOpenDownloads()
                    onClose()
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
                icon = Icons.Rounded.ImageSearch,
                title = "Импорт списка",
                trailingText = "Фото / текст",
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

        // Group 2: Settings (clean modal entry points — no cluttered inline controls)
        TelegramGroupedSection(title = "Настройки") {
            TelegramSettingsRow(
                icon = Icons.Rounded.Palette,
                title = "Оформление",
                trailingText = appearanceSummary,
                onClick = {
                    onClose()
                    onOpenAppearanceSettings()
                },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.Tune,
                title = "Плеер и рекомендации",
                trailingText = playerSummary,
                onClick = {
                    onClose()
                    onOpenAppSettings()
                },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.SystemUpdate,
                title = "Обновления",
                trailingText = updateTrailing,
                highlighted = hasNewRelease,
                onClick = {
                    onClose()
                    onOpenUpdateSheet()
                }
            )
        }

        // Group 3: Privacy, Handoff & Portable Backups (#14 / #87 / #11)
        TelegramGroupedSection(title = "Устройства и бэкап") {
            TelegramSettingsRow(
                icon = Icons.Rounded.CastConnected,
                title = "Handoff с Mauve PC",
                trailingText = if (uiState.handoffConfig.isConfigured) "Подключено" else "Настроить",
                highlighted = uiState.handoffConfig.isConfigured,
                onClick = {
                    onClose()
                    onOpenHandoffSheet()
                },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.VisibilityOff,
                title = "Режим инкогнито",
                trailingText = if (uiState.isIncognitoMode) "Вкл" else "Выкл",
                highlighted = uiState.isIncognitoMode,
                onClick = { onToggleIncognitoMode() },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.Download,
                title = "Экспорт бэкапа (JSON)",
                onClick = {
                    onClose()
                    onExportBackupJson()
                },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.TableChart,
                title = "Экспорт таблицы (CSV)",
                onClick = {
                    onClose()
                    onExportBackupCsv()
                },
                showDivider = true
            )
            TelegramSettingsRow(
                icon = Icons.Rounded.UploadFile,
                title = "Импорт бэкапа (JSON)",
                onClick = {
                    onClose()
                    onImportBackupJson()
                }
            )
        }

        Spacer(Modifier.weight(1f, fill = false))

        Text(
            text = "Mauve v${BuildConfig.VERSION_NAME}",
            style = MaterialTheme.typography.labelSmall,
            color = colors.textMuted,
            modifier = Modifier
                .align(Alignment.CenterHorizontally)
                .padding(top = 6.dp, bottom = 4.dp)
        )
    }
}
