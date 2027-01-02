package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.kinopoisk.data.OfflineDownloadItem
import com.example.kinopoisk.data.OfflineDownloadManager
import com.example.kinopoisk.data.OfflineDownloadStatus
import com.example.kinopoisk.ui.components.LiquidGlassIconButton
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun DownloadsScreen(
    downloads: List<OfflineDownloadItem>,
    showMenuButton: Boolean,
    onOpenDrawer: () -> Unit,
    onPlayOffline: (OfflineDownloadItem) -> Unit,
    onCancelDownload: (String) -> Unit,
    onDeleteDownload: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val completed = downloads.filter { it.status == OfflineDownloadStatus.COMPLETED }
    val totalBytes = completed.sumOf { it.totalBytes }

    MauveBackdrop(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        LazyColumn(
            modifier = Modifier
                .widthIn(max = 900.dp)
                .fillMaxSize()
                .windowInsetsPadding(
                    WindowInsets.statusBarsIgnoringVisibility
                        .union(WindowInsets.displayCutout)
                        .only(WindowInsetsSides.Top)
                )
                .navigationBarsPadding(),
            contentPadding = PaddingValues(
                start = MauveTokens.ScreenHorizontalPadding,
                end = MauveTokens.ScreenHorizontalPadding,
                top = 12.dp,
                bottom = 110.dp
            ),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item(key = "dl_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (showMenuButton) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Menu,
                            contentDescription = "Меню",
                            onClick = onOpenDrawer,
                            size = 38.dp,
                            iconSize = 20.dp
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Загрузки (Офлайн)",
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.Bold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "${completed.size} фильмов на устройстве · ${OfflineDownloadManager.formatBytes(totalBytes)}",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            if (downloads.isEmpty()) {
                item(key = "dl_empty") {
                    Surface(
                        shape = RoundedCornerShape(MauveTokens.RadiusCard),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(26.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DownloadDone,
                                contentDescription = null,
                                tint = colors.accent,
                                modifier = Modifier.size(34.dp)
                            )
                            Text(
                                text = "Нет скачанных фильмов",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Откройте любой фильм и нажмите «Скачать», чтобы смотреть его без интернета.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(downloads, key = { it.id }) { item ->
                    Surface(
                        shape = RoundedCornerShape(MauveTokens.RadiusCard),
                        color = colors.surface,
                        border = BorderStroke(1.dp, colors.cardBorder),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(MauveTokens.RadiusCard))
                            .clickable(enabled = item.status == OfflineDownloadStatus.COMPLETED) {
                                onPlayOffline(item)
                            }
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            AsyncImage(
                                model = item.posterUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .width(54.dp)
                                    .height(78.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(colors.surfaceElevated)
                            )

                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                val subtitle = when (item.status) {
                                    OfflineDownloadStatus.COMPLETED -> buildString {
                                        append("Офлайн · ${item.quality}p · ${OfflineDownloadManager.formatBytes(item.totalBytes)}")
                                        if (item.audioName.isNotBlank()) append(" · ${item.audioName}")
                                    }
                                    OfflineDownloadStatus.DOWNLOADING -> {
                                        val pct = (item.progress * 100f).toInt()
                                        val sizeTxt = if (item.totalBytes > 0L) {
                                            "${OfflineDownloadManager.formatBytes(item.downloadedBytes)} / ${OfflineDownloadManager.formatBytes(item.totalBytes)}"
                                        } else {
                                            OfflineDownloadManager.formatBytes(item.downloadedBytes)
                                        }
                                        "Скачивание $pct% · $sizeTxt"
                                    }
                                    OfflineDownloadStatus.FAILED ->
                                        item.errorMessage.ifBlank { "Ошибка загрузки" }
                                }
                                Text(
                                    text = subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = if (item.status == OfflineDownloadStatus.FAILED) {
                                        MaterialTheme.colorScheme.error
                                    } else {
                                        colors.textSecondary
                                    },
                                    maxLines = 2,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (item.status == OfflineDownloadStatus.DOWNLOADING) {
                                    Spacer(Modifier.height(2.dp))
                                    LinearProgressIndicator(
                                        progress = { item.progress.coerceIn(0f, 1f) },
                                        color = colors.accent,
                                        trackColor = colors.surfaceElevated,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(4.dp)
                                            .clip(RoundedCornerShape(2.dp))
                                    )
                                }
                            }

                            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                if (item.status == OfflineDownloadStatus.COMPLETED) {
                                    LiquidGlassIconButton(
                                        icon = Icons.Rounded.PlayArrow,
                                        contentDescription = "Смотреть офлайн",
                                        onClick = { onPlayOffline(item) },
                                        size = 38.dp,
                                        iconSize = 20.dp
                                    )
                                }
                                LiquidGlassIconButton(
                                    icon = if (item.status == OfflineDownloadStatus.DOWNLOADING) {
                                        Icons.Rounded.Close
                                    } else {
                                        Icons.Rounded.DeleteOutline
                                    },
                                    contentDescription = if (item.status == OfflineDownloadStatus.DOWNLOADING) "Отмена" else "Удалить",
                                    onClick = {
                                        if (item.status == OfflineDownloadStatus.DOWNLOADING) {
                                            onCancelDownload(item.id)
                                        } else {
                                            onDeleteDownload(item.id)
                                        }
                                    },
                                    size = 38.dp,
                                    iconSize = 18.dp
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
