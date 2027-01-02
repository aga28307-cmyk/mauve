package com.example.kinopoisk.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.BorderStroke
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.Icon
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.LiquidGlassIconButton
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauveSegmentedSwitch
import com.example.kinopoisk.ui.components.MauveSwipeTones
import com.example.kinopoisk.ui.components.MauveTelegramSwipeRow
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.MoviePosterCard
import com.example.kinopoisk.ui.components.TelegramSwipeAction
import com.example.kinopoisk.ui.components.TelegramSwipeGroupState
import com.example.kinopoisk.ui.components.rememberTelegramSwipeGroupState
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun BookmarksScreen(
    uiState: KinopoiskUiState,
    isExpandedScreen: Boolean,
    contentPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onToggleFavorite: (CatalogMovie) -> Unit,
    onToggleWishlist: (CatalogMovie) -> Unit,
    onMarkAsWatched: (CatalogMovie) -> Unit,
    onCreateCollection: (name: String, emoji: String) -> Unit = { _, _ -> },
    onDeleteCollection: (collectionId: String) -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    var viewMode by remember { mutableIntStateOf(0) } // 0 = Список (Telegram swipe), 1 = Сетка
    var selectedCollectionId by remember { mutableStateOf<String?>(null) }
    var showCreateCollectionDialog by remember { mutableStateOf(false) }
    val swipeGroupState = rememberTelegramSwipeGroupState()
    val gridColumns = if (isExpandedScreen) 4 else 2

    val activeCollection = remember(uiState.collections, selectedCollectionId) {
        uiState.collections.firstOrNull { it.id == selectedCollectionId }
    }
    val allKnownMoviesById = remember(
        uiState.favoriteMovies,
        uiState.watchedItems,
        uiState.likedMovies,
        uiState.recentlyWatched,
        uiState.allCatalogMovies
    ) {
        buildMap<String, CatalogMovie> {
            uiState.allCatalogMovies.forEach { put(it.kpId, it) }
            uiState.watchedItems.forEach { put(it.movie.kpId, it.movie) }
            uiState.likedMovies.forEach { put(it.kpId, it) }
            uiState.recentlyWatched.forEach { put(it.kpId, it) }
            uiState.favoriteMovies.forEach { put(it.kpId, it) }
        }
    }
    val displayedSavedMovies = remember(activeCollection, uiState.favoriteMovies, allKnownMoviesById) {
        if (activeCollection == null) {
            uiState.favoriteMovies
        } else {
            activeCollection.kpIds.map { id ->
                allKnownMoviesById[id] ?: CatalogMovie(kpId = id, title = "Фильм #$id")
            }
        }
    }

    val wishlistIds = remember(uiState.wishlistItems) {
        uiState.wishlistItems.mapNotNull { it.matchedMovie?.kpId }.toSet()
    }
    val watchedIds = remember(uiState.watchedItems) {
        uiState.watchedItems.map { it.movie.kpId }.toSet()
    }
    val favoriteRows = remember(displayedSavedMovies, gridColumns) {
        displayedSavedMovies.chunked(gridColumns)
    }

    MauveBackdrop(
        modifier = modifier,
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
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
            item(key = "bm_title", contentType = "bm_title") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    if (!isExpandedScreen) {
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Menu,
                            contentDescription = "Меню",
                            onClick = onOpenDrawer
                        )
                    }
                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(2.dp)
                    ) {
                        Text(
                            text = "Избранное",
                            style = MaterialTheme.typography.headlineMedium,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary
                        )
                        Text(
                            text = "Сохранённые фильмы и недавние запуски",
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )
                    }
                }
            }

            if (uiState.recentlyWatched.isNotEmpty()) {
                item(key = "bm_recent", contentType = "bm_recent") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        Text(
                            text = "Недавно смотрели",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            items(
                                items = uiState.recentlyWatched,
                                key = { "rec_${it.kpId}" },
                                contentType = { "bm_recent_card" }
                            ) { movie ->
                                MoviePosterCard(
                                    movie = movie,
                                    onClick = { onPlayMovie(movie) },
                                    modifier = Modifier.width(140.dp)
                                )
                            }
                        }
                    }
                }
            }

            // Custom Collections / Folders Strip (#28)
            item(key = "bm_collections", contentType = "bm_collections") {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Мои коллекции",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        if (activeCollection != null) {
                            Text(
                                text = "Удалить папку",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.textMuted,
                                modifier = Modifier.clickable {
                                    onDeleteCollection(activeCollection.id)
                                    selectedCollectionId = null
                                }
                            )
                        }
                    }
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        item(key = "col_all") {
                            val selected = activeCollection == null
                            Surface(
                                onClick = { selectedCollectionId = null },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colors.accent else colors.surface,
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.cardBorder)
                            ) {
                                Text(
                                    text = "Все (${uiState.favoriteMovies.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) colors.onAccent else colors.textSecondary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        items(uiState.collections, key = { "col_${it.id}" }) { col ->
                            val selected = activeCollection?.id == col.id
                            Surface(
                                onClick = { selectedCollectionId = if (selected) null else col.id },
                                shape = RoundedCornerShape(10.dp),
                                color = if (selected) colors.accent else colors.surface,
                                border = BorderStroke(1.dp, if (selected) colors.accent else colors.cardBorder)
                            ) {
                                Text(
                                    text = "${col.emoji} ${col.name} (${col.kpIds.size})",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                    color = if (selected) colors.onAccent else colors.textPrimary,
                                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                                )
                            }
                        }
                        item(key = "col_new") {
                            Surface(
                                onClick = { showCreateCollectionDialog = true },
                                shape = RoundedCornerShape(10.dp),
                                color = colors.surfaceSecondaryButton,
                                border = BorderStroke(1.dp, colors.cardBorder)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Add,
                                        contentDescription = "Новая коллекция",
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                    Text(
                                        text = "Папка",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.textSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bm_saved_header", contentType = "bm_saved_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (activeCollection != null) {
                            "${activeCollection.emoji} ${activeCollection.name} · ${displayedSavedMovies.size}"
                        } else {
                            "Сохранённые · ${displayedSavedMovies.size}"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = colors.textPrimary
                    )
                    if (displayedSavedMovies.isNotEmpty()) {
                        MauveSegmentedSwitch(
                            options = listOf("Список", "Сетка"),
                            selectedIndex = viewMode,
                            onSelect = { viewMode = it }
                        )
                    }
                }
            }

            if (displayedSavedMovies.isEmpty()) {
                item(key = "bm_empty", contentType = "bm_empty") {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier.padding(22.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (activeCollection != null) "В папке пока пусто" else "Пока пусто",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = if (activeCollection != null) {
                                    "Откройте карточку любого фильма и нажмите «В коллекцию», чтобы добавить его сюда."
                                } else {
                                    "Сохраняйте фильмы в плеере или из подборки дня — они появятся здесь."
                                },
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else if (viewMode == 0) {
                itemsIndexed(
                    items = displayedSavedMovies,
                    key = { _, movie -> "bm_swipe_${movie.kpId}" },
                    contentType = { _, _ -> "bm_swipe_row" }
                ) { _, movie ->
                    LiquidGlassCard(
                        shape = RoundedCornerShape(MauveTokens.RadiusCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        BookmarkSwipeRow(
                            movie = movie,
                            isInWishlist = movie.kpId in wishlistIds,
                            isWatched = movie.kpId in watchedIds,
                            swipeGroupState = swipeGroupState,
                            onPlay = { onPlayMovie(movie) },
                            onToggleWishlist = { onToggleWishlist(movie) },
                            onMarkAsWatched = { onMarkAsWatched(movie) },
                            onRemoveFavorite = { onToggleFavorite(movie) },
                            showDivider = false
                        )
                    }
                }

                item(key = "bm_swipe_hint", contentType = "bm_swipe_hint") {
                    Text(
                        text = "Свайп вправо — в желания · свайп влево — действия",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 4.dp)
                    )
                }
            } else {
                items(
                    items = favoriteRows,
                    key = { row -> "fav_${row.joinToString("_") { it.kpId }}" },
                    contentType = { "bm_grid_row" }
                ) { rowMovies ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        rowMovies.forEach { movie ->
                            MoviePosterCard(
                                movie = movie,
                                onClick = { onPlayMovie(movie) },
                                modifier = Modifier.weight(1f)
                            )
                        }
                        repeat(gridColumns - rowMovies.size) {
                            Spacer(Modifier.weight(1f))
                        }
                    }
                }
            }
        }
        }
    }

    if (showCreateCollectionDialog) {
        CreateCollectionDialog(
            onCreate = onCreateCollection,
            onDismiss = { showCreateCollectionDialog = false }
        )
    }
}

@Composable
private fun BookmarkSwipeRow(
    movie: CatalogMovie,
    isInWishlist: Boolean,
    isWatched: Boolean,
    swipeGroupState: TelegramSwipeGroupState,
    onPlay: () -> Unit,
    onToggleWishlist: () -> Unit,
    onMarkAsWatched: () -> Unit,
    onRemoveFavorite: () -> Unit,
    showDivider: Boolean
) {
    val colors = CinemaTheme.colors

    val leadingAction = TelegramSwipeAction(
        label = if (isInWishlist) "В списке" else "Желания",
        icon = if (isInWishlist) Icons.Rounded.Check else Icons.Rounded.AddTask,
        backgroundColor = MauveSwipeTones.accentBg(colors),
        contentColor = MauveSwipeTones.accentFg(colors),
        onClick = onToggleWishlist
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
            label = if (isWatched) "Смотрели" else "Готово",
            icon = Icons.Rounded.CheckCircle,
            backgroundColor = MauveSwipeTones.secondaryBg(colors),
            contentColor = MauveSwipeTones.secondaryFg(colors),
            onClick = onMarkAsWatched
        ),
        TelegramSwipeAction(
            label = "Убрать",
            icon = Icons.Rounded.DeleteOutline,
            backgroundColor = MauveSwipeTones.destructiveBg(colors),
            contentColor = MauveSwipeTones.destructiveFg(colors),
            onClick = onRemoveFavorite
        )
    )

    MauveTelegramSwipeRow(
        itemKey = "bookmark_${movie.kpId}",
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
                        movie.year.takeIf { it > 0 }?.toString(),
                        movie.genres.firstOrNull() ?: movie.mediaTypeLabel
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
