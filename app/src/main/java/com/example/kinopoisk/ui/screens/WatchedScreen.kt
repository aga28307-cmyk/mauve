package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.domain.MediaType
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauveSegmentedSwitch
import com.example.kinopoisk.ui.components.MauveSwipeTones
import com.example.kinopoisk.ui.components.MauveTelegramSwipeRow
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.TelegramSwipeAction
import com.example.kinopoisk.ui.components.TelegramSwipeGroupState
import com.example.kinopoisk.ui.components.rememberTelegramSwipeGroupState
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import java.util.Locale

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WatchedScreen(
    uiState: KinopoiskUiState,
    isExpandedScreen: Boolean,
    contentPadding: PaddingValues,
    onPlayMovie: (CatalogMovie) -> Unit,
    onMarkAsWatched: (CatalogMovie) -> Unit,
    onToggleLiked: (CatalogMovie) -> Unit,
    onToggleWishlist: (CatalogMovie) -> Unit,
    onRemoveWatched: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    var searchQuery by remember { mutableStateOf("") }
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Список (Telegram swipe), 1 = Сетка
    var showWrappedSheet by remember { mutableStateOf(false) }
    val swipeGroupState = rememberTelegramSwipeGroupState()
    val gridColumns = if (isExpandedScreen) 4 else 2

    val watchedIds = remember(uiState.watchedItems) {
        uiState.watchedItems.map { it.movie.kpId }.toSet()
    }
    val likedIds = remember(uiState.likedMovies) {
        uiState.likedMovies.map { it.kpId }.toSet()
    }
    val wishlistIds = remember(uiState.wishlistItems) {
        uiState.wishlistItems.mapNotNull { it.matchedMovie?.kpId }.toSet()
    }
    val unconfirmedRecent = remember(uiState.recentlyWatched, watchedIds) {
        uiState.recentlyWatched.filter { it.kpId !in watchedIds }
    }

    val filteredWatched = remember(uiState.watchedItems, searchQuery) {
        val q = searchQuery.trim().lowercase()
        if (q.isEmpty()) uiState.watchedItems
        else uiState.watchedItems.filter {
            it.movie.title.lowercase().contains(q) ||
                it.movie.originalTitle.lowercase().contains(q)
        }
    }
    val watchedRows = remember(filteredWatched, gridColumns) {
        filteredWatched.chunked(gridColumns)
    }

    val filmsCount = uiState.watchedItems.count { it.movie.mediaType == MediaType.FILM }
    val seriesCount = uiState.watchedItems.count { it.movie.mediaType == MediaType.SERIES }
    val ratedMovies = uiState.watchedItems.map { it.movie.ratingKp }.filter { it > 0.0 }
    val avgRating = if (ratedMovies.isNotEmpty()) {
        String.format(Locale.US, "%.1f", ratedMovies.average())
    } else {
        "—"
    }

    MauveBackdrop(
        modifier = modifier.imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Spacer(
                modifier = Modifier
                    .fillMaxWidth()
                    .windowInsetsTopHeight(
                        WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                    )
            )
            LazyColumn(
                modifier = Modifier
                    .widthIn(max = 1200.dp)
                    .weight(1f)
                    .fillMaxWidth(),
                contentPadding = PaddingValues(
                    start = if (isExpandedScreen) 28.dp else MauveTokens.ScreenHorizontalPadding,
                    end = if (isExpandedScreen) 28.dp else MauveTokens.ScreenHorizontalPadding,
                    top = 12.dp,
                    bottom = contentPadding.calculateBottomPadding() + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
            // Header & Monochrome Stats Card
            item(key = "watched_header", contentType = "watched_header") {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                verticalArrangement = Arrangement.spacedBy(2.dp)
                            ) {
                                Text(
                                    text = "Просмотрено",
                                    style = MaterialTheme.typography.headlineMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.textPrimary
                                )
                                Text(
                                    text = "История завершённых фильмов и сериалов",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = colors.textSecondary
                                )
                            }

                            MauveSegmentedSwitch(
                                options = listOf("Список", "Сетка"),
                                selectedIndex = viewMode,
                                onSelect = { viewMode = it }
                            )
                        }

                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            WatchedStatCell(
                                value = uiState.watchedItems.size.toString(),
                                label = "Всего",
                                modifier = Modifier.weight(1f)
                            )
                            WatchedStatCell(
                                value = "$filmsCount / $seriesCount",
                                label = "Фильм / сер.",
                                modifier = Modifier.weight(1f)
                            )
                            WatchedStatCell(
                                value = avgRating,
                                label = "Ср. рейтинг",
                                modifier = Modifier.weight(1f)
                            )
                        }

                        if (uiState.watchedItems.isNotEmpty() || uiState.likedMovies.isNotEmpty()) {
                            Surface(
                                onClick = { showWrappedSheet = true },
                                shape = RoundedCornerShape(14.dp),
                                color = colors.accentSoft,
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.40f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 14.dp, vertical = 11.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.AutoAwesome,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "Итоги года · Mauve Wrapped",
                                            style = MaterialTheme.typography.titleSmall,
                                            fontWeight = FontWeight.SemiBold,
                                            color = colors.textPrimary
                                        )
                                        Text(
                                            text = "Топ жанров, средняя оценка и главный фаворит",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = colors.textSecondary
                                        )
                                    }
                                    Text(
                                        text = "Открыть",
                                        style = MaterialTheme.typography.labelMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        color = colors.accent
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (uiState.watchedItems.isNotEmpty()) {
                item(key = "watched_search", contentType = "watched_search") {
                    Surface(
                        shape = RoundedCornerShape(MauveTokens.RadiusInput),
                        color = colors.surface,
                        border = BorderStroke(
                            1.dp,
                            if (searchQuery.isNotEmpty()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
                        ),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 11.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Search,
                                contentDescription = null,
                                tint = colors.textMuted,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Box(modifier = Modifier.weight(1f)) {
                                if (searchQuery.isEmpty()) {
                                    Text(
                                        text = "Поиск по просмотренным",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = colors.textMuted
                                    )
                                }
                                BasicTextField(
                                    value = searchQuery,
                                    onValueChange = { searchQuery = it },
                                    singleLine = true,
                                    textStyle = MaterialTheme.typography.bodyMedium.copy(
                                        color = colors.textPrimary
                                    ),
                                    cursorBrush = SolidColor(colors.accent),
                                    modifier = Modifier.fillMaxWidth()
                                )
                            }
                            if (searchQuery.isNotEmpty()) {
                                IconButton(
                                    onClick = { searchQuery = "" },
                                    modifier = Modifier.size(24.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = "Очистить",
                                        tint = colors.textMuted,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (unconfirmedRecent.isNotEmpty()) {
                item(key = "watched_unconfirmed", contentType = "watched_unconfirmed") {
                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Недавно запускали — досмотрели?",
                            style = MaterialTheme.typography.titleSmall,
                            color = colors.textSecondary
                        )

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(
                                items = unconfirmedRecent,
                                key = { "unconf_${it.kpId}" },
                                contentType = { "unconfirmed_recent" }
                            ) { movie ->
                                LiquidGlassCard(onClick = { onPlayMovie(movie) }) {
                                    Row(
                                        modifier = Modifier.padding(9.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                                    ) {
                                        Box(
                                            modifier = Modifier
                                                .size(width = 36.dp, height = 48.dp)
                                                .clip(RoundedCornerShape(8.dp))
                                        ) {
                                            MoviePosterArtwork(
                                                movie = movie,
                                                compact = true,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                        Text(
                                            text = movie.title,
                                            style = MaterialTheme.typography.titleSmall,
                                            color = colors.textPrimary,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis,
                                            modifier = Modifier.widthIn(max = 135.dp)
                                        )
                                        Box(
                                            modifier = Modifier
                                                .size(30.dp)
                                                .clip(CircleShape)
                                                .background(colors.accentSoft)
                                                .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape)
                                                .clickable { onMarkAsWatched(movie) },
                                            contentAlignment = Alignment.Center
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.Check,
                                                contentDescription = "Отметить просмотренным",
                                                tint = colors.accent,
                                                modifier = Modifier.size(16.dp)
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }

            if (filteredWatched.isEmpty()) {
                item(key = "watched_empty", contentType = "watched_empty") {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (uiState.watchedItems.isEmpty()) {
                                    "Просмотренных пока нет"
                                } else {
                                    "Ничего не найдено"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Отмечайте фильмы в списке желаний или на экране плеера.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else if (viewMode == 0) {
                itemsIndexed(
                    items = filteredWatched,
                    key = { _, watchedItem -> "watched_row_${watchedItem.movie.kpId}" },
                    contentType = { _, _ -> "watched_row" }
                ) { _, watchedItem ->
                    val kpId = watchedItem.movie.kpId
                    LiquidGlassCard(
                        shape = RoundedCornerShape(MauveTokens.RadiusCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WatchedSwipeRow(
                            item = watchedItem,
                            isLiked = kpId in likedIds,
                            isInWishlist = kpId in wishlistIds,
                            swipeGroupState = swipeGroupState,
                            onPlay = { onPlayMovie(watchedItem.movie) },
                            onToggleLiked = { onToggleLiked(watchedItem.movie) },
                            onToggleWishlist = { onToggleWishlist(watchedItem.movie) },
                            onRemove = { onRemoveWatched(kpId) },
                            showDivider = false
                        )
                    }
                }

                item(key = "watched_swipe_hint", contentType = "watched_swipe_hint") {
                    Text(
                        text = "Свайп вправо — лайк · свайп влево — действия",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            } else {
                items(
                    items = watchedRows,
                    key = { row -> "watched_${row.joinToString("_") { it.movie.kpId }}" },
                    contentType = { "watched_grid_row" }
                ) { rowItems ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowItems.forEach { watchedItem ->
                            WatchedPosterCard(
                                item = watchedItem,
                                onPlay = { onPlayMovie(watchedItem.movie) },
                                onRemove = { onRemoveWatched(watchedItem.movie.kpId) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowItems.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }

        if (showWrappedSheet) {
            MauveWrappedBottomSheet(
                watchedItems = uiState.watchedItems,
                likedMovies = uiState.likedMovies,
                favoriteMovies = uiState.favoriteMovies,
                wishlistItems = uiState.wishlistItems,
                userRatings = uiState.userRatings,
                onOpenMovie = onPlayMovie,
                onDismiss = { showWrappedSheet = false }
            )
        }
    }
}

@Composable
private fun WatchedSwipeRow(
    item: WatchedItem,
    isLiked: Boolean,
    isInWishlist: Boolean,
    swipeGroupState: TelegramSwipeGroupState,
    onPlay: () -> Unit,
    onToggleLiked: () -> Unit,
    onToggleWishlist: () -> Unit,
    onRemove: () -> Unit,
    showDivider: Boolean
) {
    val colors = CinemaTheme.colors
    val movie = item.movie

    val leadingAction = TelegramSwipeAction(
        label = if (isLiked) "Убрать" else "Нравится",
        icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
        backgroundColor = MauveSwipeTones.accentBg(colors),
        contentColor = MauveSwipeTones.accentFg(colors),
        onClick = onToggleLiked
    )

    val trailingActions = listOf(
        TelegramSwipeAction(
            label = "Смотреть",
            icon = Icons.Rounded.PlayArrow,
            backgroundColor = MauveSwipeTones.primaryBg(colors),
            contentColor = MauveSwipeTones.primaryFg(colors),
            onClick = onPlay
        ),
        TelegramSwipeAction(
            label = if (isInWishlist) "В списке" else "Желания",
            icon = if (isInWishlist) Icons.Rounded.Check else Icons.Rounded.AddTask,
            backgroundColor = MauveSwipeTones.secondaryBg(colors),
            contentColor = MauveSwipeTones.secondaryFg(colors),
            onClick = onToggleWishlist
        ),
        TelegramSwipeAction(
            label = "Убрать",
            icon = Icons.Rounded.DeleteOutline,
            backgroundColor = MauveSwipeTones.destructiveBg(colors),
            contentColor = MauveSwipeTones.destructiveFg(colors),
            onClick = onRemove
        )
    )

    MauveTelegramSwipeRow(
        itemKey = "watched_${movie.kpId}",
        leadingAction = leadingAction,
        trailingActions = trailingActions,
        groupState = swipeGroupState,
        enableFullSwipeTrailing = true,
        showDivider = showDivider,
        dividerStartPadding = 70.dp,
        onClick = onPlay
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 42.dp, height = 58.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceSecondaryButton)
            ) {
                MoviePosterArtwork(movie = movie, compact = true, modifier = Modifier.fillMaxSize())
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Medium,
                        color = colors.textPrimary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f, fill = false)
                    )
                    if (isLiked) {
                        Icon(
                            imageVector = Icons.Rounded.Favorite,
                            contentDescription = "Нравится",
                            tint = colors.accent,
                            modifier = Modifier.size(13.dp)
                        )
                    }
                }
                Text(
                    text = listOfNotNull(
                        movie.formattedRating.takeIf { it.isNotBlank() },
                        movie.year.takeIf { it > 0 }?.toString(),
                        item.watchedAtLabel
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Box(
                modifier = Modifier
                    .size(32.dp)
                    .clip(RoundedCornerShape(10.dp))
                    .background(colors.accent)
                    .clickable(onClick = onPlay),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Смотреть",
                    tint = colors.onAccent,
                    modifier = Modifier.size(18.dp)
                )
            }
        }
    }
}

@Composable
private fun WatchedStatCell(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = colors.surfaceSecondaryButton,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}

@Composable
private fun WatchedPosterCard(
    item: WatchedItem,
    onPlay: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val movie = item.movie
    val shape = RoundedCornerShape(MauveTokens.RadiusCard)

    Column(
        modifier = modifier
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, shape)
            .clickable(onClick = onPlay)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.72f)
                .clip(RoundedCornerShape(topStart = MauveTokens.RadiusCard, topEnd = MauveTokens.RadiusCard))
        ) {
            MoviePosterArtwork(movie = movie, modifier = Modifier.fillMaxSize())

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.55f)
                        )
                    )
            )

            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .padding(8.dp)
                    .size(26.dp)
                    .clip(CircleShape)
                    .background(Color.Black.copy(alpha = 0.58f))
                    .clickable(onClick = onRemove),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Убрать",
                    tint = Color.White.copy(alpha = 0.85f),
                    modifier = Modifier.size(14.dp)
                )
            }
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.Medium,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = listOfNotNull(
                    movie.formattedRating.takeIf { it.isNotBlank() },
                    item.watchedAtLabel
                ).joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 1
            )
        }
    }
}
