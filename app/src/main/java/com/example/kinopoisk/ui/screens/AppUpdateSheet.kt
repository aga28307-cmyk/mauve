package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ErrorOutline
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material.icons.rounded.SystemUpdate
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.kinopoisk.data.update.AppUpdateState
import com.example.kinopoisk.data.update.AppUpdateStatus
import com.example.kinopoisk.data.update.UpdateSourceType
import com.example.kinopoisk.ui.components.MauveInsetOptionRow
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.components.TelegramSettingsRow
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import java.time.Instant
import java.time.ZoneId
import java.time.format.DateTimeFormatter

@Composable
fun AppUpdateBanner(
    updateState: AppUpdateState,
    onOpenSheet: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val release = updateState.availableRelease ?: return
    val colors = CinemaTheme.colors

    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MauveTokens.RadiusCard))
            .background(colors.glassStrongFill)
            .border(MauveTokens.BorderHairline, colors.accent.copy(alpha = 0.35f), RoundedCornerShape(MauveTokens.RadiusCard))
            .clickable(onClick = onOpenSheet)
            .padding(horizontal = 14.dp, vertical = 11.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Box(
            modifier = Modifier
                .size(34.dp)
                .clip(CircleShape)
                .background(colors.accentSoft),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.SystemUpdate,
                contentDescription = null,
                tint = colors.accent,
                modifier = Modifier.size(18.dp)
            )
        }

        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Text(
                text = if (updateState.status == AppUpdateStatus.READY_TO_INSTALL) {
                    "Готово к установке · v${release.versionName}"
                } else {
                    "Доступно обновление Mauve v${release.versionName}"
                },
                style = MaterialTheme.typography.titleSmall,
                color = colors.textPrimary,
                fontWeight = FontWeight.SemiBold,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (updateState.status == AppUpdateStatus.READY_TO_INSTALL) {
                    "Нажмите, чтобы установить APK"
                } else {
                    "Нажмите, чтобы скачать и установить"
                },
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }

        if (!release.isMandatory) {
            IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Скрыть",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(16.dp)
                )
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AppUpdateBottomSheet(
    updateState: AppUpdateState,
    onCheckNow: () -> Unit,
    onDownloadAndInstall: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onSelectSourceType: (UpdateSourceType) -> Unit,
    onSaveSourceConfig: (githubRepo: String, customUrl: String) -> Unit,
    onToggleAutoCheck: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val isDismissLocked = updateState.status == AppUpdateStatus.DOWNLOADING ||
        (updateState.availableRelease?.isMandatory == true && updateState.status in setOf(
            AppUpdateStatus.AVAILABLE,
            AppUpdateStatus.DOWNLOADING,
            AppUpdateStatus.READY_TO_INSTALL,
            AppUpdateStatus.NEEDS_PERMISSION
        ))
    val sheetState = rememberModalBottomSheetState(
        skipPartiallyExpanded = true,
        confirmValueChange = { it != SheetValue.Hidden || !isDismissLocked }
    )

    var showSourceSettings by remember { mutableStateOf(false) }
    var githubDraft by remember(updateState.githubRepo) { mutableStateOf(updateState.githubRepo) }
    var customUrlDraft by remember(updateState.customManifestUrl) { mutableStateOf(updateState.customManifestUrl) }

    ModalBottomSheet(
        onDismissRequest = { if (!isDismissLocked) onDismiss() },
        sheetState = sheetState,
        containerColor = colors.canvas,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 6.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Header
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(colors.accentSoft),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.SystemUpdate,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Text(
                            text = "Обновления Mauve",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary,
                            fontWeight = FontWeight.SemiBold
                        )
                        Text(
                            text = "Текущая версия: v${updateState.currentVersionName} (${updateState.currentVersionCode})",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            // Status Card (Inset Grouped)
            TelegramGroupedSection(title = "Статус") {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    val release = updateState.availableRelease
                    when (updateState.status) {
                        AppUpdateStatus.CHECKING -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                CircularProgressIndicator(
                                    modifier = Modifier.size(20.dp),
                                    strokeWidth = 2.dp,
                                    color = colors.accent
                                )
                                Text(
                                    text = "Проверяем наличие новых версий…",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textPrimary
                                )
                            }
                        }

                        AppUpdateStatus.UP_TO_DATE -> {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(22.dp)
                                )
                                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                    Text(
                                        text = "Установлена актуальная версия",
                                        style = MaterialTheme.typography.titleSmall,
                                        color = colors.textPrimary,
                                        fontWeight = FontWeight.SemiBold
                                    )
                                    val hint = updateState.statusHint
                                        ?: formatLastChecked(updateState.lastCheckedAtMs)
                                    Text(
                                        text = hint,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }

                        AppUpdateStatus.AVAILABLE,
                        AppUpdateStatus.DOWNLOADING,
                        AppUpdateStatus.READY_TO_INSTALL,
                        AppUpdateStatus.NEEDS_PERMISSION -> {
                            if (release != null) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = "Mauve v${release.versionName}",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = colors.textPrimary,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                        val meta = buildList {
                                            if (release.sourceLabel.isNotBlank()) add(release.sourceLabel)
                                            if (release.publishedAt.isNotBlank()) add(release.publishedAt)
                                            if (release.fileSizeBytes > 0L) add(formatSizeMb(release.fileSizeBytes))
                                        }.joinToString(" · ")
                                        if (meta.isNotBlank()) {
                                            Text(
                                                text = meta,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = colors.textSecondary
                                            )
                                        }
                                    }
                                    if (release.isMandatory) {
                                        Text(
                                            text = "Важное",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.accent,
                                            fontWeight = FontWeight.SemiBold
                                        )
                                    }
                                }

                                if (release.releaseNotes.isNotBlank()) {
                                    HorizontalDivider(
                                        thickness = MauveTokens.DividerThickness,
                                        color = colors.divider
                                    )
                                    Text(
                                        text = release.releaseNotes,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.textSecondary,
                                        lineHeight = 19.sp
                                    )
                                }

                                if (updateState.status == AppUpdateStatus.DOWNLOADING) {
                                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                        if (updateState.totalBytes > 0L) {
                                            LinearProgressIndicator(
                                                progress = { updateState.downloadProgress.coerceIn(0f, 1f) },
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = colors.accent,
                                                trackColor = colors.surfaceElevated
                                            )
                                        } else {
                                            LinearProgressIndicator(
                                                modifier = Modifier
                                                    .fillMaxWidth()
                                                    .height(6.dp)
                                                    .clip(RoundedCornerShape(3.dp)),
                                                color = colors.accent,
                                                trackColor = colors.surfaceElevated
                                            )
                                        }
                                        val progressText = if (updateState.totalBytes > 0L) {
                                            val pct = (updateState.downloadProgress * 100).toInt()
                                            "Скачивание: $pct% (${formatSizeMb(updateState.downloadedBytes)} / ${formatSizeMb(updateState.totalBytes)})"
                                        } else {
                                            "Скачивание: ${formatSizeMb(updateState.downloadedBytes)}"
                                        }
                                        Text(
                                            text = progressText,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                }

                                if (updateState.status == AppUpdateStatus.NEEDS_PERMISSION) {
                                    Text(
                                        text = "Разрешите установку приложений из этого источника в настройках Android, затем нажмите «Установить APK» ещё раз.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = colors.accent
                                    )
                                }
                            }
                        }

                        AppUpdateStatus.ERROR -> {
                            Row(
                                verticalAlignment = Alignment.Top,
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ErrorOutline,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(20.dp)
                                )
                                Text(
                                    text = updateState.errorMessage ?: "Не удалось проверить обновления",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }
                        }

                        AppUpdateStatus.IDLE -> {
                            Text(
                                text = updateState.statusHint
                                    ?: "Нажмите «Проверить обновления», чтобы узнать о новых версиях.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }

                    // Primary / Secondary Action Buttons
                    when (updateState.status) {
                        AppUpdateStatus.DOWNLOADING -> {
                            MauveSecondaryButton(
                                text = "Отменить загрузку",
                                onClick = onCancelDownload
                            )
                        }

                        AppUpdateStatus.READY_TO_INSTALL,
                        AppUpdateStatus.NEEDS_PERMISSION -> {
                            MauvePrimaryButton(
                                text = "Установить APK",
                                onClick = onInstallDownloaded
                            )
                        }

                        AppUpdateStatus.AVAILABLE -> {
                            if (release != null && release.downloadUrl.isNotBlank()) {
                                if (release.isDirectApk) {
                                    MauvePrimaryButton(
                                        text = "Скачать и установить v${release.versionName}",
                                        onClick = onDownloadAndInstall
                                    )
                                } else {
                                    MauvePrimaryButton(
                                        text = "Открыть страницу загрузки",
                                        onClick = onOpenInBrowser
                                    )
                                }
                                if (release.isDirectApk) {
                                    MauveSecondaryButton(
                                        text = "Открыть в браузере",
                                        onClick = onOpenInBrowser
                                    )
                                }
                            } else {
                                MauvePrimaryButton(
                                    text = "Проверить снова",
                                    onClick = onCheckNow
                                )
                            }
                        }

                        else -> {
                            MauvePrimaryButton(
                                text = if (updateState.status == AppUpdateStatus.CHECKING) {
                                    "Проверка…"
                                } else {
                                    "Проверить обновления"
                                },
                                enabled = updateState.status != AppUpdateStatus.CHECKING,
                                onClick = onCheckNow
                            )
                        }
                    }
                }
            }

            // Auto-check toggle & Source configuration
            TelegramGroupedSection(title = "Параметры проверки") {
                TelegramSettingsRow(
                    icon = Icons.Rounded.Refresh,
                    title = "Проверять при запуске",
                    subtitle = "Тихая фоновая проверка новых версий",
                    trailingText = if (updateState.autoCheckOnLaunch) "Вкл" else "Выкл",
                    highlighted = updateState.autoCheckOnLaunch,
                    onClick = { onToggleAutoCheck(!updateState.autoCheckOnLaunch) },
                    showDivider = true
                )
                TelegramSettingsRow(
                    icon = Icons.Rounded.Settings,
                    title = "Источник обновлений",
                    subtitle = updateState.sourceType.title,
                    trailingText = if (showSourceSettings) "Скрыть" else "Настроить",
                    onClick = { showSourceSettings = !showSourceSettings }
                )
            }

            if (showSourceSettings) {
                TelegramGroupedSection(title = "Режим источника") {
                    UpdateSourceType.entries.forEachIndexed { index, type ->
                        MauveInsetOptionRow(
                            title = type.title,
                            subtitle = type.subtitle,
                            selected = updateState.sourceType == type,
                            onClick = { onSelectSourceType(type) },
                            showDivider = index < UpdateSourceType.entries.lastIndex
                        )
                    }
                }

                TelegramGroupedSection(title = "GitHub и JSON-манифест") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        val fieldColors = OutlinedTextFieldDefaults.colors(
                            focusedBorderColor = colors.accent,
                            unfocusedBorderColor = colors.cardBorder,
                            focusedTextColor = colors.textPrimary,
                            unfocusedTextColor = colors.textPrimary,
                            focusedLabelColor = colors.accent,
                            unfocusedLabelColor = colors.textSecondary,
                            cursorColor = colors.accent
                        )

                        OutlinedTextField(
                            value = githubDraft,
                            onValueChange = { githubDraft = it },
                            label = { Text("GitHub репозиторий (owner/repo)") },
                            placeholder = { Text("например: alex/mauve-cinema", color = colors.textMuted) },
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        OutlinedTextField(
                            value = customUrlDraft,
                            onValueChange = { customUrlDraft = it },
                            label = { Text("URL на update.json (опционально)") },
                            placeholder = { Text("https://.../update.json", color = colors.textMuted) },
                            singleLine = true,
                            colors = fieldColors,
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        )

                        MauveSecondaryButton(
                            text = "Сохранить и проверить",
                            onClick = {
                                onSaveSourceConfig(githubDraft, customUrlDraft)
                            }
                        )

                        Text(
                            text = "Firebase работает автоматически без ввода URL: достаточно создать документ app_config/updates в Firestore Console.",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textMuted
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(10.dp))
        }
    }
}

/**
 * Automatic update offer dialog shown on Android when a newer GitHub Release is detected.
 * Displays current -> new version comparison, release notes, live APK download progress,
 * and one-tap Download & Install / Install APK actions.
 */
@Composable
fun AppUpdatePromptDialog(
    updateState: AppUpdateState,
    onDownloadAndInstall: () -> Unit,
    onInstallDownloaded: () -> Unit,
    onCancelDownload: () -> Unit,
    onOpenInBrowser: () -> Unit,
    onDismissLater: () -> Unit
) {
    val release = updateState.availableRelease ?: return
    val colors = CinemaTheme.colors

    Dialog(
        onDismissRequest = {
            if (!release.isMandatory && updateState.status != AppUpdateStatus.DOWNLOADING) {
                onDismissLater()
            }
        },
        properties = DialogProperties(
            dismissOnBackPress = !release.isMandatory && updateState.status != AppUpdateStatus.DOWNLOADING,
            dismissOnClickOutside = !release.isMandatory && updateState.status != AppUpdateStatus.DOWNLOADING
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(MauveTokens.RadiusSheet))
                .background(colors.canvas)
                .border(
                    MauveTokens.BorderHairline,
                    colors.accent.copy(alpha = 0.32f),
                    RoundedCornerShape(MauveTokens.RadiusSheet)
                )
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(42.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(colors.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.SystemUpdate,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Доступна новая версия",
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary,
                        fontWeight = FontWeight.SemiBold
                    )
                    Text(
                        text = "v${updateState.currentVersionName} → v${release.versionName}" +
                            if (release.fileSizeBytes > 0L) " · ${formatSizeMb(release.fileSizeBytes)}" else "",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.accent,
                        fontWeight = FontWeight.Medium
                    )
                }
            }

            if (release.releaseNotes.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(14.dp))
                        .background(colors.surface)
                        .border(MauveTokens.BorderHairline, colors.cardBorder, RoundedCornerShape(14.dp))
                        .padding(12.dp)
                ) {
                    Text(
                        text = release.releaseNotes,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 7,
                        overflow = TextOverflow.Ellipsis,
                        lineHeight = 18.sp
                    )
                }
            }

            if (updateState.status == AppUpdateStatus.DOWNLOADING) {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    if (updateState.totalBytes > 0L) {
                        LinearProgressIndicator(
                            progress = { updateState.downloadProgress.coerceIn(0f, 1f) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = colors.accent,
                            trackColor = colors.surfaceElevated
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(6.dp)
                                .clip(RoundedCornerShape(3.dp)),
                            color = colors.accent,
                            trackColor = colors.surfaceElevated
                        )
                    }
                    val progressText = if (updateState.totalBytes > 0L) {
                        val pct = (updateState.downloadProgress * 100).toInt()
                        "Загрузка APK: $pct% (${formatSizeMb(updateState.downloadedBytes)} / ${formatSizeMb(updateState.totalBytes)})"
                    } else {
                        "Загрузка APK: ${formatSizeMb(updateState.downloadedBytes)}"
                    }
                    Text(
                        text = progressText,
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary
                    )
                }
            }

            if (updateState.status == AppUpdateStatus.NEEDS_PERMISSION) {
                Text(
                    text = "Разрешите установку из этого источника в настройках Android и нажмите «Установить APK».",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent
                )
            }

            if (updateState.status == AppUpdateStatus.ERROR && !updateState.errorMessage.isNullOrBlank()) {
                Text(
                    text = updateState.errorMessage,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.danger
                )
            }

            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                when (updateState.status) {
                    AppUpdateStatus.DOWNLOADING -> {
                        MauveSecondaryButton(
                            text = "Отменить загрузку",
                            onClick = onCancelDownload
                        )
                    }
                    AppUpdateStatus.READY_TO_INSTALL,
                    AppUpdateStatus.NEEDS_PERMISSION -> {
                        MauvePrimaryButton(
                            text = "Установить APK v${release.versionName}",
                            onClick = onInstallDownloaded
                        )
                    }
                    else -> {
                        if (release.isDirectApk) {
                            MauvePrimaryButton(
                                text = "Скачать и установить v${release.versionName}",
                                onClick = onDownloadAndInstall
                            )
                        } else {
                            MauvePrimaryButton(
                                text = "Скачать на GitHub",
                                onClick = onOpenInBrowser
                            )
                        }
                    }
                }

                if (!release.isMandatory && updateState.status != AppUpdateStatus.DOWNLOADING) {
                    MauveSecondaryButton(
                        text = "Позже",
                        onClick = onDismissLater
                    )
                }
            }
        }
    }
}

private fun formatSizeMb(bytes: Long): String {
    if (bytes <= 0L) return "0 МБ"
    val mb = bytes / (1024.0 * 1024.0)
    return if (mb >= 1.0) String.format("%.1f МБ", mb) else "${bytes / 1024} КБ"
}

private fun formatLastChecked(epochMs: Long): String {
    if (epochMs <= 0L) return "Проверено только что"
    return runCatching {
        val formatter = DateTimeFormatter.ofPattern("HH:mm").withZone(ZoneId.systemDefault())
        "Проверено в ${formatter.format(Instant.ofEpochMilli(epochMs))}"
    }.getOrDefault("Проверено только что")
}
