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
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Devices
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.HandoffConfig
import com.example.kinopoisk.data.MovieTimecodeNote
import com.example.kinopoisk.data.SeriesProgressState
import com.example.kinopoisk.data.formatPlaybackTime
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

/**
 * Per-episode Series Tracker card (`SxxExx`, #23) for MovieDetailScreen.
 */
@OptIn(ExperimentalLayoutApi::class)
@Composable
fun SeriesEpisodeTrackerCard(
    kpId: String,
    state: SeriesProgressState?,
    onToggleEpisode: (season: Int, episode: Int) -> Unit,
    onMarkNextWatched: () -> Unit,
    onSelectSeason: (Int) -> Unit,
    onAddSeason: () -> Unit,
    onAddEpisodeSlot: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val effective = state ?: SeriesProgressState(kpId = kpId)
    val season = effective.currentSeason.coerceIn(1, effective.seasonCount)
    val nextLabel = effective.nextUnwatchedLabel

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MauveTokens.RadiusCard))
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(MauveTokens.RadiusCard))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Трекер серий",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = if (nextLabel != null) {
                        "Просмотрено ${effective.watchedCount} из ${effective.totalEpisodes} · Далее $nextLabel"
                    } else {
                        "Все ${effective.watchedCount} серий отмечены"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            if (nextLabel != null) {
                Surface(
                    onClick = onMarkNextWatched,
                    shape = RoundedCornerShape(10.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.45f))
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Check,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = nextLabel,
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.accent
                        )
                    }
                }
            }
        }

        LinearProgressIndicator(
            progress = { effective.progressFraction },
            color = colors.accent,
            trackColor = colors.surfaceSecondaryButton,
            modifier = Modifier
                .fillMaxWidth()
                .height(5.dp)
                .clip(CircleShape)
        )

        // Season selector row
        LazyRow(
            horizontalArrangement = Arrangement.spacedBy(7.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            items((1..effective.seasonCount).toList()) { s ->
                val isSelected = s == season
                val sWatched = effective.watchedCountInSeason(s)
                Surface(
                    onClick = { onSelectSeason(s) },
                    shape = RoundedCornerShape(9.dp),
                    color = if (isSelected) colors.accent else colors.surfaceSecondaryButton,
                    border = BorderStroke(
                        1.dp,
                        if (isSelected) colors.accent else colors.cardBorder
                    )
                ) {
                    Text(
                        text = if (sWatched > 0) "С$s ($sWatched)" else "Сезон $s",
                        style = MaterialTheme.typography.labelSmall,
                        fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Medium,
                        color = if (isSelected) colors.onAccent else colors.textSecondary,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                    )
                }
            }
            item {
                Surface(
                    onClick = onAddSeason,
                    shape = RoundedCornerShape(9.dp),
                    color = colors.surfaceSecondaryButton,
                    border = BorderStroke(1.dp, colors.cardBorder)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = "Добавить сезон",
                            tint = colors.textSecondary,
                            modifier = Modifier.size(13.dp)
                        )
                        Text(
                            text = "Сезон",
                            style = MaterialTheme.typography.labelSmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }
        }

        // Episode grid chips for active season
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            for (ep in 1..effective.episodesPerSeason) {
                val code = SeriesProgressState.episodeCode(season, ep)
                val watched = code in effective.watchedEpisodes
                Surface(
                    onClick = { onToggleEpisode(season, ep) },
                    shape = RoundedCornerShape(8.dp),
                    color = if (watched) colors.accent else colors.surfaceSecondaryButton,
                    border = BorderStroke(
                        1.dp,
                        if (watched) colors.accent else colors.cardBorder
                    )
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(3.dp)
                    ) {
                        if (watched) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = colors.onAccent,
                                modifier = Modifier.size(12.dp)
                            )
                        }
                        Text(
                            text = "E%02d".format(ep),
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = if (watched) FontWeight.Bold else FontWeight.Medium,
                            color = if (watched) colors.onAccent else colors.textPrimary
                        )
                    }
                }
            }
            Surface(
                onClick = onAddEpisodeSlot,
                shape = RoundedCornerShape(8.dp),
                color = colors.surfaceSecondaryButton,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Text(
                    text = "+2 серии",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textMuted,
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 6.dp)
                )
            }
        }
    }
}

/**
 * Personal timecode notes section with tap-to-reveal spoiler shields (#24).
 */
@Composable
fun TimecodeNotesSection(
    notes: List<MovieTimecodeNote>,
    defaultPositionSeconds: Long,
    onAddNote: (positionSeconds: Long, text: String, isSpoiler: Boolean) -> Unit,
    onDeleteNote: (noteId: String) -> Unit,
    onJumpToTimecode: (positionSeconds: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    var showAddDialog by remember { mutableStateOf(false) }
    var revealedIds by remember { mutableStateOf(setOf<String>()) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(MauveTokens.RadiusCard))
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, RoundedCornerShape(MauveTokens.RadiusCard))
            .padding(horizontal = 14.dp, vertical = 13.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(7.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.EditNote,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Таймкод-заметки (${notes.size})",
                    style = MaterialTheme.typography.labelLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
            }
            Surface(
                onClick = { showAddDialog = true },
                shape = RoundedCornerShape(9.dp),
                color = colors.surfaceSecondaryButton,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Add,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = "Заметка",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                }
            }
        }

        if (notes.isEmpty()) {
            Text(
                text = "Сохраняйте цитаты и любимые моменты с привязкой к минуте фильма — можно скрыть под шторкой спойлера.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                notes.forEach { note ->
                    val isRevealed = !note.isSpoiler || note.id in revealedIds
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(10.dp))
                            .background(colors.surfaceSecondaryButton)
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(10.dp))
                            .padding(horizontal = 10.dp, vertical = 9.dp),
                        verticalAlignment = Alignment.Top,
                        horizontalArrangement = Arrangement.spacedBy(9.dp)
                    ) {
                        Surface(
                            onClick = { onJumpToTimecode(note.positionSeconds) },
                            shape = RoundedCornerShape(8.dp),
                            color = colors.accentSoft,
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.4f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 7.dp, vertical = 4.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Перейти к таймкоду",
                                    tint = colors.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                Text(
                                    text = note.formattedTimecode,
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent
                                )
                            }
                        }

                        Column(
                            modifier = Modifier
                                .weight(1f)
                                .clickable(enabled = note.isSpoiler) {
                                    revealedIds = if (note.id in revealedIds) {
                                        revealedIds - note.id
                                    } else {
                                        revealedIds + note.id
                                    }
                                },
                            verticalArrangement = Arrangement.spacedBy(2.dp)
                        ) {
                            if (isRevealed) {
                                Text(
                                    text = note.text,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textPrimary
                                )
                                if (note.isSpoiler) {
                                    Text(
                                        text = "Спойлер открыт · нажмите, чтобы скрыть",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textMuted
                                    )
                                }
                            } else {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp),
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(6.dp))
                                        .background(colors.surface)
                                        .padding(horizontal = 8.dp, vertical = 5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.VisibilityOff,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(13.dp)
                                    )
                                    Text(
                                        text = "Спойлер · нажмите, чтобы открыть",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }

                        Icon(
                            imageVector = Icons.Rounded.DeleteOutline,
                            contentDescription = "Удалить заметку",
                            tint = colors.textMuted,
                            modifier = Modifier
                                .size(18.dp)
                                .clickable { onDeleteNote(note.id) }
                        )
                    }
                }
            }
        }
    }

    if (showAddDialog) {
        AddTimecodeNoteDialog(
            initialSeconds = defaultPositionSeconds,
            onSave = { sec, text, spoiler ->
                onAddNote(sec, text, spoiler)
                showAddDialog = false
            },
            onDismiss = { showAddDialog = false }
        )
    }
}

@Composable
fun AddTimecodeNoteDialog(
    initialSeconds: Long,
    onSave: (positionSeconds: Long, text: String, isSpoiler: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    var timeInput by remember { mutableStateOf(formatPlaybackTime(initialSeconds)) }
    var textInput by remember { mutableStateOf("") }
    var isSpoiler by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = colors.glassStrongFill,
        titleContentColor = colors.textPrimary,
        textContentColor = colors.textPrimary,
        title = {
            Text(
                text = "Новая таймкод-заметка",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Таймкод (ММ:СС или Ч:ММ:СС)",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    BasicTextField(
                        value = timeInput,
                        onValueChange = { timeInput = it },
                        singleLine = true,
                        textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                        cursorBrush = SolidColor(colors.accent),
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)
                    )
                }

                Text(
                    text = "Текст заметки",
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.textSecondary
                )
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.cardBorder),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                        if (textInput.isEmpty()) {
                            Text(
                                text = "Цитата, поворот сюжета или саундтрек...",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted
                            )
                        }
                        BasicTextField(
                            value = textInput,
                            onValueChange = { textInput = it },
                            textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                            cursorBrush = SolidColor(colors.accent),
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Icon(
                            imageVector = if (isSpoiler) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        Text(
                            text = "Скрыть как спойлер",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary
                        )
                    }
                    Switch(
                        checked = isSpoiler,
                        onCheckedChange = { isSpoiler = it },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = colors.onAccent,
                            checkedTrackColor = colors.accent
                        )
                    )
                }
            }
        },
        confirmButton = {
            TextButton(
                enabled = textInput.isNotBlank(),
                onClick = {
                    val sec = parseFlexibleTimecode(timeInput) ?: initialSeconds
                    onSave(sec, textInput.trim(), isSpoiler)
                }
            ) {
                Text("Сохранить", color = colors.accent, fontWeight = FontWeight.SemiBold)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Отмена", color = colors.textSecondary)
            }
        }
    )
}

internal fun parseFlexibleTimecode(raw: String): Long? {
    val parts = raw.trim().split(":").mapNotNull { it.trim().toLongOrNull() }
    return when (parts.size) {
        1 -> parts[0].coerceAtLeast(0L)
        2 -> (parts[0] * 60L + parts[1]).coerceAtLeast(0L)
        3 -> (parts[0] * 3600L + parts[1] * 60L + parts[2]).coerceAtLeast(0L)
        else -> null
    }
}

/**
 * Seamless LAN Handoff sheet (Android <-> Mauve PC / iPad, #14 / #84).
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun HandoffBottomSheet(
    config: HandoffConfig,
    isBusy: Boolean,
    statusMessage: String?,
    onSaveAndTest: (host: String, pin: String) -> Unit,
    onPullFromPc: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var hostInput by remember(config.host) { mutableStateOf(config.host) }
    var pinInput by remember(config.pin) { mutableStateOf(config.pin) }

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
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .imePadding()
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Devices,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column {
                    Text(
                        text = "Handoff с Mauve PC",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Передача фильма с точным таймкодом по Wi-Fi",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Column(
                    modifier = Modifier.padding(14.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Откройте Mauve на компьютере → «Handoff (Wi-Fi)» и введите IP-адрес и 6-значный PIN:",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            if (hostInput.isEmpty()) {
                                Text(
                                    text = "IP компьютера, например 192.168.1.15:4177",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            BasicTextField(
                                value = hostInput,
                                onValueChange = { hostInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(10.dp),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Box(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
                            if (pinInput.isEmpty()) {
                                Text(
                                    text = "6-значный PIN сопряжения",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textMuted
                                )
                            }
                            BasicTextField(
                                value = pinInput,
                                onValueChange = { pinInput = it.filter { ch -> ch.isDigit() }.take(8) },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                                cursorBrush = SolidColor(colors.accent),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                    }
                }
            }

            if (!statusMessage.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(10.dp),
                    color = colors.surface,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (isBusy) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(15.dp)
                            )
                        }
                        Text(
                            text = statusMessage,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
            }

            MauvePrimaryButton(
                text = "Сохранить и проверить связь",
                enabled = hostInput.isNotBlank() && pinInput.isNotBlank() && !isBusy,
                onClick = { onSaveAndTest(hostInput, pinInput) },
                modifier = Modifier.fillMaxWidth()
            )

            MauveSecondaryButton(
                text = "Подхватить текущий фильм с ПК",
                leadingIcon = Icons.Rounded.CastConnected,
                enabled = hostInput.isNotBlank() && pinInput.isNotBlank() && !isBusy,
                onClick = onPullFromPc,
                modifier = Modifier.fillMaxWidth()
            )

            Spacer(Modifier.height(6.dp))
        }
    }
}
