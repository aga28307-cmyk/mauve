package com.example.kinopoisk.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.core.net.toUri
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.PlayCircleOutline
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import android.widget.Toast
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.DownloadDone
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.TextButton
import androidx.compose.runtime.rememberCoroutineScope
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.MovieCastMember
import com.example.kinopoisk.data.MovieCollection
import com.example.kinopoisk.data.MovieShareCardGenerator
import com.example.kinopoisk.data.MovieTimecodeNote
import com.example.kinopoisk.data.OfflineDownloadItem
import com.example.kinopoisk.data.OfflineDownloadManager
import com.example.kinopoisk.data.OfflineDownloadStatus
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.SeriesProgressState
import com.example.kinopoisk.domain.MediaType
import kotlinx.coroutines.launch
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MovieDetailScreen(
    movie: CatalogMovie,
    relatedMovies: List<CatalogMovie>,
    matchPercent: Int,
    isLoadingDetails: Boolean,
    isFavorite: Boolean,
    isLiked: Boolean,
    isWatched: Boolean,
    isInWishlist: Boolean,
    userRating: Int? = null,
    savedProgress: PlaybackProgress?,
    isExpandedScreen: Boolean,
    allCatalogMovies: List<CatalogMovie> = emptyList(),
    watchedIds: Set<String> = emptySet(),
    userRatings: Map<String, Int> = emptyMap(),
    seriesProgress: SeriesProgressState? = null,
    timecodeNotes: List<MovieTimecodeNote> = emptyList(),
    collections: List<MovieCollection> = emptyList(),
    onLoadDetails: () -> Unit,
    onBack: () -> Unit,
    onWatchNow: (resumeImmediately: Boolean) -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleLiked: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleWishlist: () -> Unit,
    onSetUserRating: (Int?) -> Unit = {},
    onToggleSeriesEpisode: (season: Int, episode: Int) -> Unit = { _, _ -> },
    onMarkNextSeriesEpisode: () -> Unit = {},
    onSelectSeriesSeason: (Int) -> Unit = {},
    onAddSeriesSeason: () -> Unit = {},
    onAddSeriesEpisodeSlot: () -> Unit = {},
    onAddTimecodeNote: (positionSeconds: Long, text: String, isSpoiler: Boolean) -> Unit = { _, _, _ -> },
    onDeleteTimecodeNote: (noteId: String) -> Unit = {},
    onJumpToTimecode: (positionSeconds: Long) -> Unit = {},
    onToggleMovieCollection: (collectionId: String) -> Unit = {},
    onCreateMovieCollection: (name: String, emoji: String) -> Unit = { _, _ -> },
    onDeleteMovieCollection: (collectionId: String) -> Unit = {},
    onSendToPc: () -> Unit = {},
    downloadItem: OfflineDownloadItem? = null,
    onStartDownload: (quality: Int) -> Unit = {},
    onCancelDownload: (String) -> Unit = {},
    onDeleteDownload: (String) -> Unit = {},
    onPlayOffline: (OfflineDownloadItem) -> Unit = {},
    onSelectRelatedMovie: (CatalogMovie) -> Unit,
    onSearchCastInCatalog: (String) -> Unit = {},
    onOpenAiSimilar: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val scrollState = rememberScrollState()
    var synopsisExpanded by remember(movie.kpId) { mutableStateOf(false) }
    var selectedCastMember by remember(movie.kpId) { mutableStateOf<MovieCastMember?>(null) }
    var showCollectionsSheet by remember(movie.kpId) { mutableStateOf(false) }
    var showDownloadQualityDialog by remember(movie.kpId) { mutableStateOf(false) }
    var isGeneratingCard by remember(movie.kpId) { mutableStateOf(false) }

    LaunchedEffect(movie.kpId) {
        scrollState.scrollTo(0)
        onLoadDetails()
    }

    val heroHeight = if (isExpandedScreen) 440.dp else 390.dp
    val horizontalPad = if (isExpandedScreen) 28.dp else MauveTokens.ScreenHorizontalPadding

    fun shareMovie() {
        runCatching {
            val shareText = buildString {
                append(movie.title)
                if (movie.year > 0) append(" (${movie.year})")
                if (movie.formattedRating.isNotBlank()) append(" · КП ${movie.formattedRating}")
                append("\nhttps://www.kinopoisk.ru/${movie.pathSegment}/${movie.kpId}/")
            }
            val intent = Intent(Intent.ACTION_SEND).apply {
                type = "text/plain"
                putExtra(Intent.EXTRA_TEXT, shareText)
            }
            context.startActivity(Intent.createChooser(intent, "Поделиться фильмом"))
        }
    }

    fun openTrailerSearch() {
        runCatching {
            val query = Uri.encode("${movie.title} ${if (movie.year > 0) movie.year else ""} официальный трейлер")
            val intent = Intent(Intent.ACTION_VIEW, "https://www.youtube.com/results?search_query=$query".toUri())
            context.startActivity(intent)
        }
    }

    MauveBackdrop(
        modifier = modifier,
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxSize()
                .verticalScroll(scrollState)
                .navigationBarsPadding()
                .padding(bottom = 28.dp)
        ) {
            // ==========================================
            // 1. Full-Bleed Hero Banner + Floating Controls
            // ==========================================
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(heroHeight)
            ) {
                MoviePosterArtwork(
                    movie = movie,
                    modifier = Modifier.fillMaxSize()
                )

                // Top status-bar scrim
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(120.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.62f),
                                1f to Color.Transparent
                            )
                        )
                )

                // Smooth bottom fade into Mauve canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight * 0.72f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.38f to colors.canvas.copy(alpha = 0.48f),
                                0.74f to colors.canvas.copy(alpha = 0.90f),
                                1f to colors.canvas
                            )
                        )
                )

                // Top Floating Navigation & Actions Row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .statusBarsPadding()
                        .padding(horizontal = horizontalPad, vertical = 10.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    HeroCircleIconButton(
                        icon = Icons.AutoMirrored.Rounded.KeyboardArrowLeft,
                        contentDescription = "Назад",
                        onClick = onBack
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        HeroCircleIconButton(
                            icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                            contentDescription = "Нравится",
                            tint = if (isLiked) colors.accent else Color.White,
                            onClick = onToggleLiked
                        )
                        HeroCircleIconButton(
                            icon = Icons.Rounded.Share,
                            contentDescription = "Поделиться",
                            onClick = ::shareMovie
                        )
                        HeroCircleIconButton(
                            icon = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "Избранное",
                            tint = if (isFavorite) colors.accent else Color.White,
                            onClick = onToggleFavorite
                        )
                    }
                }

                // Bottom-anchored Movie Title + Metadata Pills
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .align(Alignment.BottomStart)
                        .padding(horizontal = horizontalPad, vertical = 6.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.headlineLarge,
                        fontSize = 30.sp,
                        lineHeight = 34.sp,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    FlowRow(
                        horizontalArrangement = Arrangement.spacedBy(7.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        if (movie.formattedRating.isNotBlank()) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp),
                                modifier = Modifier.padding(end = 2.dp)
                            ) {
                                Text(
                                    text = movie.formattedRating,
                                    style = MaterialTheme.typography.titleMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                                Box(
                                    modifier = Modifier
                                        .clip(RoundedCornerShape(5.dp))
                                        .background(colors.accent)
                                        .padding(horizontal = 6.dp, vertical = 2.dp)
                                ) {
                                    Text(
                                        text = "КП",
                                        style = MaterialTheme.typography.labelSmall,
                                        fontWeight = FontWeight.Bold,
                                        color = colors.onAccent
                                    )
                                }
                            }
                        }

                        if (movie.year > 0) {
                            DetailMetaPill(text = movie.year.toString())
                        }
                        if (movie.duration.isNotBlank()) {
                            DetailMetaPill(text = movie.duration)
                        }
                        DetailMetaPill(text = movie.mediaTypeLabel)
                        if (movie.qualityTag.isNotBlank()) {
                            DetailMetaPill(text = movie.qualityTag)
                        }
                    }
                }
            }

            // ==========================================
            // 2. Primary CTA + Secondary Action Buttons
            // ==========================================
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .padding(top = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                val hasResume = savedProgress?.canResume == true
                val primaryLabel = when {
                    hasResume -> "Продолжить · ${savedProgress.formattedPosition}"
                    movie.mediaType == MediaType.SERIES -> "Смотреть сериал"
                    else -> "Смотреть фильм"
                }

                MauvePrimaryButton(
                    text = primaryLabel,
                    leadingIcon = Icons.Rounded.PlayArrow,
                    height = 52.dp,
                    onClick = { onWatchNow(hasResume) },
                    modifier = Modifier.fillMaxWidth()
                )

                // Offline Download / Offline Play CTA row
                if (downloadItem?.status == OfflineDownloadStatus.COMPLETED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MauveSecondaryButton(
                            text = "Смотреть офлайн (${OfflineDownloadManager.formatBytes(downloadItem.totalBytes)})",
                            leadingIcon = Icons.Rounded.DownloadDone,
                            active = true,
                            height = 46.dp,
                            onClick = { onPlayOffline(downloadItem) },
                            modifier = Modifier.weight(1f)
                        )
                        MauveSecondaryButton(
                            text = "Удалить",
                            leadingIcon = Icons.Rounded.DeleteOutline,
                            height = 46.dp,
                            onClick = { onDeleteDownload(downloadItem.id) },
                            modifier = Modifier.weight(0.45f)
                        )
                    }
                } else if (downloadItem?.status == OfflineDownloadStatus.DOWNLOADING) {
                    val pct = (downloadItem.progress * 100f).toInt()
                    MauveSecondaryButton(
                        text = "Скачивание $pct% · Отмена",
                        leadingIcon = Icons.Rounded.Close,
                        active = true,
                        height = 46.dp,
                        onClick = { onCancelDownload(downloadItem.id) },
                        modifier = Modifier.fillMaxWidth()
                    )
                } else {
                    MauveSecondaryButton(
                        text = if (downloadItem?.status == OfflineDownloadStatus.FAILED) {
                            "Скачать снова (офлайн)"
                        } else {
                            "Скачать для офлайн-просмотра"
                        },
                        leadingIcon = Icons.Rounded.Download,
                        height = 46.dp,
                        onClick = { showDownloadQualityDialog = true },
                        modifier = Modifier.fillMaxWidth()
                    )
                }

                if (showDownloadQualityDialog) {
                    AlertDialog(
                        onDismissRequest = { showDownloadQualityDialog = false },
                        containerColor = colors.surfaceElevated,
                        titleContentColor = colors.textPrimary,
                        textContentColor = colors.textSecondary,
                        title = { Text("Скачать для офлайн-просмотра") },
                        text = {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("Выберите качество MP4. Фильм сохранится в «Загрузки» и будет работать без интернета.")
                                listOf(
                                    360 to "360p · Компактно",
                                    480 to "480p · Стандарт",
                                    720 to "720p HD · Рекомендуется",
                                    1080 to "1080p Full HD"
                                ).forEach { (q, lbl) ->
                                    MauveSecondaryButton(
                                        text = lbl,
                                        leadingIcon = Icons.Rounded.Download,
                                        active = q == 720,
                                        height = 42.dp,
                                        onClick = {
                                            showDownloadQualityDialog = false
                                            onStartDownload(q)
                                            Toast.makeText(context, "Загрузка ${q}p запущена", Toast.LENGTH_SHORT).show()
                                        },
                                        modifier = Modifier.fillMaxWidth()
                                    )
                                }
                            }
                        },
                        confirmButton = {},
                        dismissButton = {
                            TextButton(onClick = { showDownloadQualityDialog = false }) {
                                Text("Отмена", color = colors.accent)
                            }
                        }
                    )
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MauveSecondaryButton(
                        text = "Трейлер",
                        leadingIcon = Icons.Rounded.PlayCircleOutline,
                        height = 46.dp,
                        onClick = ::openTrailerSearch,
                        modifier = Modifier.weight(1f)
                    )
                    MauveSecondaryButton(
                        text = if (isInWishlist) "В желаниях" else "В желания",
                        leadingIcon = if (isInWishlist) Icons.Rounded.Check else Icons.Rounded.Add,
                        active = isInWishlist,
                        height = 46.dp,
                        onClick = onToggleWishlist,
                        modifier = Modifier.weight(1f)
                    )
                    MauveSecondaryButton(
                        text = "На ПК",
                        leadingIcon = Icons.Rounded.CastConnected,
                        height = 46.dp,
                        onClick = onSendToPc,
                        modifier = Modifier.weight(0.75f)
                    )
                }

                // Utility row: Custom Collections (#28) + PNG Share Postcard (#32)
                val memberCollectionsCount = collections.count { movie.kpId in it.kpIds }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MauveSecondaryButton(
                        text = if (memberCollectionsCount > 0) "В папках ($memberCollectionsCount)" else "В коллекцию",
                        leadingIcon = Icons.Rounded.CreateNewFolder,
                        active = memberCollectionsCount > 0,
                        height = 42.dp,
                        onClick = { showCollectionsSheet = true },
                        modifier = Modifier.weight(1f)
                    )
                    MauveSecondaryButton(
                        text = if (isGeneratingCard) "Создаём..." else "Открытка PNG",
                        leadingIcon = Icons.Rounded.Image,
                        height = 42.dp,
                        onClick = {
                            if (isGeneratingCard) return@MauveSecondaryButton
                            isGeneratingCard = true
                            scope.launch {
                                val res = MovieShareCardGenerator.generateAndShare(context, movie, userRating)
                                isGeneratingCard = false
                                res.onFailure {
                                    Toast.makeText(context, "Не удалось создать открытку", Toast.LENGTH_SHORT).show()
                                }
                            }
                        },
                        modifier = Modifier.weight(1f)
                    )
                }

                // Compact genres + watched status row
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    val subtitleLine = listOfNotNull(
                        movie.genres.take(3).joinToString(" · ").takeIf { it.isNotBlank() },
                        movie.country.takeIf { it.isNotBlank() }
                    ).joinToString("  •  ")

                    if (subtitleLine.isNotBlank()) {
                        Text(
                            text = subtitleLine,
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.weight(1f)
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }

                    Row(
                        modifier = Modifier
                            .clip(RoundedCornerShape(10.dp))
                            .background(if (isWatched) colors.accentSoft else colors.surfaceSecondaryButton)
                            .border(
                                1.dp,
                                if (isWatched) colors.accent.copy(alpha = 0.45f) else colors.cardBorder,
                                RoundedCornerShape(10.dp)
                            )
                            .clickable(onClick = onToggleWatched)
                            .padding(horizontal = 10.dp, vertical = 5.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = if (isWatched) colors.accent else colors.textMuted,
                            modifier = Modifier.size(14.dp)
                        )
                        Text(
                            text = if (isWatched) "Просмотрено" else "Отметить",
                            style = MaterialTheme.typography.labelSmall,
                            color = if (isWatched) colors.accent else colors.textSecondary
                        )
                    }
                }

                // ==========================================
                // 2.5 Personal Rating Selector (1–10, synced to Room & Firestore)
                // ==========================================
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .clip(RoundedCornerShape(MauveTokens.RadiusCard))
                        .background(colors.surface)
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(MauveTokens.RadiusCard))
                        .padding(horizontal = 14.dp, vertical = 12.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Моя оценка",
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = userRating?.let { "$it / 10" } ?: "Не оценено",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.Medium,
                                color = if (userRating != null) colors.accent else colors.textSecondary
                            )
                            if (userRating != null) {
                                Text(
                                    text = "Сбросить",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    modifier = Modifier.clickable { onSetUserRating(null) }
                                )
                            }
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        for (score in 1..10) {
                            val selected = userRating == score
                            Box(
                                modifier = Modifier
                                    .weight(1f)
                                    .height(32.dp)
                                    .clip(RoundedCornerShape(8.dp))
                                    .background(
                                        if (selected) colors.accent else colors.surfaceSecondaryButton
                                    )
                                    .border(
                                        1.dp,
                                        if (selected) colors.accent else colors.cardBorder,
                                        RoundedCornerShape(8.dp)
                                    )
                                    .clickable {
                                        onSetUserRating(if (selected) null else score)
                                    },
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "$score",
                                    style = MaterialTheme.typography.labelSmall,
                                    fontWeight = if (selected) FontWeight.Bold else FontWeight.Medium,
                                    color = if (selected) colors.onAccent else colors.textSecondary
                                )
                            }
                        }
                    }
                }

                // ==========================================
                // 2.6 Per-Episode Series Tracker SxxExx (#23)
                // ==========================================
                if (movie.mediaType == MediaType.SERIES) {
                    SeriesEpisodeTrackerCard(
                        kpId = movie.kpId,
                        state = seriesProgress,
                        onToggleEpisode = onToggleSeriesEpisode,
                        onMarkNextWatched = onMarkNextSeriesEpisode,
                        onSelectSeason = onSelectSeriesSeason,
                        onAddSeason = onAddSeriesSeason,
                        onAddEpisodeSlot = onAddSeriesEpisodeSlot,
                        modifier = Modifier.padding(top = 8.dp)
                    )
                }

                // ==========================================
                // 2.7 Personal Timecode Notes with Spoiler Shield (#24)
                // ==========================================
                TimecodeNotesSection(
                    notes = timecodeNotes,
                    defaultPositionSeconds = savedProgress?.positionSeconds ?: 0L,
                    onAddNote = onAddTimecodeNote,
                    onDeleteNote = onDeleteTimecodeNote,
                    onJumpToTimecode = onJumpToTimecode,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // ==========================================
            // 3. Description / Synopsis
            // ==========================================
            if (movie.synopsis.isNotBlank()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = horizontalPad)
                        .padding(top = 16.dp)
                        .animateContentSize()
                        .clickable { synopsisExpanded = !synopsisExpanded },
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Text(
                        text = movie.synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        lineHeight = 21.sp,
                        color = colors.textPrimary.copy(alpha = 0.90f),
                        maxLines = if (synopsisExpanded) Int.MAX_VALUE else 4,
                        overflow = TextOverflow.Ellipsis
                    )
                    if (movie.synopsis.length > 155) {
                        Text(
                            text = if (synopsisExpanded) "Свернуть" else "Читать полностью",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )
                    }
                }
            }

            // ==========================================
            // 4. Cast Carousel ("В главных ролях")
            // ==========================================
            if (movie.cast.isNotEmpty() || isLoadingDetails) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "В главных ролях",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )

                    if (movie.cast.isNotEmpty()) {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = horizontalPad),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            itemsIndexed(
                                items = movie.cast,
                                key = { index, member -> "${movie.kpId}_cast_${index}_${member.name}" },
                                contentType = { _, _ -> "cast_avatar" }
                            ) { _, member ->
                                CastMemberAvatarItem(
                                    member = member,
                                    onClick = { selectedCastMember = member }
                                )
                            }
                        }
                    } else {
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = horizontalPad),
                            horizontalArrangement = Arrangement.spacedBy(14.dp)
                        ) {
                            items(
                                count = 5,
                                key = { "cast_ph_$it" },
                                contentType = { "cast_placeholder" }
                            ) {
                                CastPlaceholderItem()
                            }
                        }
                    }
                }
            }

            // ==========================================
            // 5. Similar Movies Carousel ("Похожие фильмы")
            // ==========================================
            if (relatedMovies.isNotEmpty()) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 22.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Похожие фильмы",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary,
                        modifier = Modifier.padding(horizontal = horizontalPad)
                    )

                    LazyRow(
                        contentPadding = PaddingValues(horizontal = horizontalPad),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(
                            items = relatedMovies,
                            key = { "rel_detail_${it.kpId}" },
                            contentType = { "similar_card" }
                        ) { related ->
                            SimilarMovieCompactCard(
                                movie = related,
                                onClick = { onSelectRelatedMovie(related) }
                            )
                        }
                    }
                }
            }

            // ==========================================
            // 6. Bottom KinoAI Match Bar
            // ==========================================
            Surface(
                onClick = onOpenAiSimilar,
                shape = RoundedCornerShape(MauveTokens.RadiusButton),
                color = colors.surface,
                border = BorderStroke(1.dp, colors.cardBorder),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = horizontalPad)
                    .padding(top = 20.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 14.dp, vertical = 13.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Psychology,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(19.dp)
                    )
                    Text(
                        text = "KinoAI: Подходит вам на $matchPercent% по вкусам",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }

        selectedCastMember?.let { member ->
            CastFilmographyBottomSheet(
                member = member,
                allCatalogMovies = allCatalogMovies,
                watchedIds = watchedIds,
                userRatings = userRatings,
                onSelectMovie = onSelectRelatedMovie,
                onSearchInCatalog = onSearchCastInCatalog,
                onDismiss = { selectedCastMember = null }
            )
        }

        if (showCollectionsSheet) {
            AddToCollectionSheet(
                movieTitle = movie.title,
                kpId = movie.kpId,
                collections = collections,
                onToggleMembership = onToggleMovieCollection,
                onCreateCollection = onCreateMovieCollection,
                onDeleteCollection = onDeleteMovieCollection,
                onDismiss = { showCollectionsSheet = false }
            )
        }
    }
}

@Composable
private fun HeroCircleIconButton(
    icon: ImageVector,
    contentDescription: String,
    onClick: () -> Unit,
    tint: Color = Color.White
) {
    Box(
        modifier = Modifier
            .size(40.dp)
            .clip(CircleShape)
            .background(Color(0x88160F13))
            .border(1.dp, Color.White.copy(alpha = 0.18f), CircleShape)
            .clickable(onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            imageVector = icon,
            contentDescription = contentDescription,
            tint = tint,
            modifier = Modifier.size(20.dp)
        )
    }
}

@Composable
private fun DetailMetaPill(text: String) {
    val colors = CinemaTheme.colors
    Box(
        modifier = Modifier
            .clip(RoundedCornerShape(7.dp))
            .background(colors.surfaceSecondaryButton.copy(alpha = 0.90f))
            .border(1.dp, colors.cardBorder, RoundedCornerShape(7.dp))
            .padding(horizontal = 8.dp, vertical = 4.dp)
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = colors.textPrimary.copy(alpha = 0.88f),
            maxLines = 1
        )
    }
}

@Composable
private fun CastMemberAvatarItem(
    member: MovieCastMember,
    onClick: () -> Unit = {}
) {
    val colors = CinemaTheme.colors
    val context = LocalContext.current

    Column(
        modifier = Modifier
            .width(76.dp)
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 2.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .clip(CircleShape)
                .background(colors.surfaceSecondaryButton)
                .border(1.dp, colors.cardBorder, CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (member.photoUrl.isNotBlank()) {
                val request = remember(context, member.photoUrl) {
                    ImageRequest.Builder(context)
                        .data(member.photoUrl)
                        .size(Size(200, 200))
                        .precision(Precision.INEXACT)
                        .memoryCachePolicy(CachePolicy.ENABLED)
                        .diskCachePolicy(CachePolicy.ENABLED)
                        .addHeader("User-Agent", "MauveCinema/1.0")
                        .crossfade(180)
                        .build()
                }
                CastMonogramFallback(member.initials)
                AsyncImage(
                    model = request,
                    contentDescription = member.name,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                CastMonogramFallback(member.initials)
            }
        }

        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(1.dp)
        ) {
            Text(
                text = member.name,
                style = MaterialTheme.typography.labelMedium,
                fontSize = 11.5.sp,
                lineHeight = 14.sp,
                color = colors.textPrimary,
                textAlign = TextAlign.Center,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )
            if (member.role.isNotBlank()) {
                Text(
                    text = member.role,
                    style = MaterialTheme.typography.labelSmall,
                    fontSize = 10.sp,
                    color = colors.textSecondary,
                    textAlign = TextAlign.Center,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun CastMonogramFallback(initials: String) {
    val colors = CinemaTheme.colors
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.linearGradient(
                    listOf(colors.surfaceElevated, colors.surfaceSecondaryButton)
                )
            ),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = initials,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.SemiBold,
            color = colors.accent
        )
    }
}

@Composable
private fun CastPlaceholderItem() {
    val colors = CinemaTheme.colors
    Column(
        modifier = Modifier.width(76.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Box(
            modifier = Modifier
                .size(70.dp)
                .clip(CircleShape)
                .background(colors.surfaceSecondaryButton)
                .border(1.dp, colors.cardBorder, CircleShape)
        )
        Box(
            modifier = Modifier
                .size(width = 56.dp, height = 10.dp)
                .clip(RoundedCornerShape(4.dp))
                .background(colors.surfaceSecondaryButton)
        )
    }
}

@Composable
private fun SimilarMovieCompactCard(
    movie: CatalogMovie,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(MauveTokens.RadiusPoster)
    Box(
        modifier = Modifier
            .width(106.dp)
            .aspectRatio(0.68f)
            .clip(shape)
            .background(colors.surfaceSecondaryButton)
            .border(1.dp, colors.cardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        MoviePosterArtwork(
            movie = movie,
            compact = true,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(64.dp)
                .align(Alignment.BottomCenter)
                .background(
                    Brush.verticalGradient(
                        0f to Color.Transparent,
                        1f to Color.Black.copy(alpha = 0.82f)
                    )
                )
        )
        Text(
            text = movie.title,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = FontWeight.Medium,
            color = Color.White,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(horizontal = 8.dp, vertical = 7.dp)
        )
    }
}
