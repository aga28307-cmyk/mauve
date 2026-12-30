package com.example.kinopoisk.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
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
import androidx.compose.foundation.layout.height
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Psychology
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.CatalogFilter
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.RecommendedMovie
import com.example.kinopoisk.ui.components.KinoLogoMark
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.LiquidGlassIconButton
import com.example.kinopoisk.ui.components.LocalWinterModeEnabled
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.MoviePosterCard
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.components.TelegramSettingsRow
import com.example.kinopoisk.ui.components.WinterChristmasTree
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CatalogScreen(
    uiState: KinopoiskUiState,
    isExpandedScreen: Boolean,
    contentPadding: PaddingValues,
    onOpenDrawer: () -> Unit,
    onOpenAppearanceSettings: () -> Unit,
    onOpenAiAdvisor: () -> Unit,
    onSelectRecommendationBasis: (RecommendationBasis) -> Unit,
    onRefreshRecommendations: () -> Unit = {},
    onSearchQueryChange: (String) -> Unit,
    onSelectFilter: (CatalogFilter) -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onResumeMovie: (CatalogMovie) -> Unit,
    onToggleFavoriteMovie: (CatalogMovie) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val featuredMovies = remember(uiState.allCatalogMovies) {
        uiState.allCatalogMovies.filter { it.isFeatured }.ifEmpty { uiState.allCatalogMovies.take(4) }
    }
    var spotlightIndex by remember { mutableIntStateOf(0) }
    val activeSpotlight = featuredMovies.getOrNull(spotlightIndex % featuredMovies.size.coerceAtLeast(1))
    val displayedMovies = remember(
        uiState.catalogSearchQuery,
        uiState.onlineSearchResults,
        uiState.filteredLocalMovies
    ) {
        uiState.displayedCatalogMovies
    }
    val recommendations = remember(
        uiState.recommendationBasis,
        uiState.allCatalogMovies,
        uiState.watchedItems,
        uiState.likedMovies,
        uiState.favoriteMovies
    ) {
        uiState.personalizedRecommendations
    }
    val unfinishedIds = remember(uiState.unfinishedMovies) {
        uiState.unfinishedMovies.map { it.first.kpId }.toSet()
    }
    val isSearching = uiState.catalogSearchQuery.isNotBlank()
    val gridColumns = if (isExpandedScreen) 4 else 2
    val gridRows = remember(displayedMovies, gridColumns) {
        displayedMovies.chunked(gridColumns)
    }

    MauveBackdrop(
        modifier = modifier.imePadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier.fillMaxSize(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Layout-phase status bar + display cutout spacer so header never overlaps system bar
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
                    top = 10.dp,
                    bottom = contentPadding.calculateBottomPadding() + 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
            // Native iOS Header + Search Bar
            item(key = "catalog_header", contentType = "header") {
                if (isExpandedScreen) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(14.dp)
                    ) {
                        CatalogHeader(
                            showMenuButton = false,
                            showTrailingPalette = false,
                            onOpenDrawer = onOpenDrawer,
                            onOpenAppearanceSettings = onOpenAppearanceSettings
                        )
                        CatalogSearchField(
                            query = uiState.catalogSearchQuery,
                            isSearchingOnline = uiState.isSearchingOnline,
                            onQueryChange = onSearchQueryChange,
                            onSubmit = { displayedMovies.firstOrNull()?.let(onPlayMovie) },
                            modifier = Modifier.weight(1f)
                        )
                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Palette,
                            contentDescription = "Оформление",
                            onClick = onOpenAppearanceSettings,
                            tint = colors.accent
                        )
                    }
                } else {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        CatalogHeader(
                            showMenuButton = true,
                            showTrailingPalette = true,
                            onOpenDrawer = onOpenDrawer,
                            onOpenAppearanceSettings = onOpenAppearanceSettings
                        )
                        CatalogSearchField(
                            query = uiState.catalogSearchQuery,
                            isSearchingOnline = uiState.isSearchingOnline,
                            onQueryChange = onSearchQueryChange,
                            onSubmit = { displayedMovies.firstOrNull()?.let(onPlayMovie) }
                        )
                    }
                }
            }

            // Quiet Inset Grouped AI Picker Row (zero sparkles or promo chrome)
            if (!isSearching) {
                item(key = "catalog_ai_row", contentType = "ai_row") {
                    TelegramGroupedSection {
                        TelegramSettingsRow(
                            icon = Icons.Rounded.Psychology,
                            title = "Подбор по описанию",
                            subtitle = "Настроение, жанр или похожий фильм",
                            trailingText = uiState.selectedAiModel.title,
                            onClick = onOpenAiAdvisor
                        )
                    }
                }
            }

            // Continue Watching Strip
            if (!isSearching && uiState.recentlyWatched.isNotEmpty()) {
                item(key = "catalog_continue", contentType = "continue_strip") {
                    val orderedContinue = remember(uiState.recentlyWatched, unfinishedIds) {
                        val unfinished = uiState.unfinishedMovies.map { it.first }
                        val others = uiState.recentlyWatched.filter { it.kpId !in unfinishedIds }
                        (unfinished + others).take(8)
                    }

                    Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text(
                            text = "Продолжить",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary
                        )
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(
                                items = orderedContinue,
                                key = { "cont_${it.kpId}" },
                                contentType = { "continue_card" }
                            ) { movie ->
                                val progress = uiState.playbackProgressMap[movie.kpId]
                                ContinueWatchingCard(
                                    movie = movie,
                                    progress = progress,
                                    onClick = {
                                        if (progress?.canResume == true) {
                                            onResumeMovie(movie)
                                        } else {
                                            onPlayMovie(movie)
                                        }
                                    }
                                )
                            }
                        }
                    }
                }
            }

            // Editorial Spotlight Card
            if (!isSearching && activeSpotlight != null) {
                item(key = "catalog_spotlight", contentType = "spotlight") {
                    val isBookmarked = uiState.favoriteMovies.any { it.kpId == activeSpotlight.kpId }
                    HeroSpotlightCard(
                        movie = activeSpotlight,
                        featuredCount = featuredMovies.size,
                        activeIndex = spotlightIndex % featuredMovies.size,
                        isExpandedScreen = isExpandedScreen,
                        isBookmarked = isBookmarked,
                        onPlay = { onPlayMovie(activeSpotlight) },
                        onToggleBookmark = { onToggleFavoriteMovie(activeSpotlight) },
                        onSelectSpotlight = { spotlightIndex = it }
                    )
                }
            }

            // Live Personalized Recommendations Section (shown only when user has real signals)
            if (!isSearching && (recommendations.isNotEmpty() || uiState.hasAnyRecommendationSignals)) {
                item(key = "catalog_recs", contentType = "recs_strip") {
                    PersonalizedRecommendationsSection(
                        basis = uiState.recommendationBasis,
                        recommendations = recommendations,
                        isRefreshing = uiState.isLoadingLiveRecommendations,
                        onSelectBasis = onSelectRecommendationBasis,
                        onRefresh = onRefreshRecommendations,
                        onPlayMovie = onPlayMovie
                    )
                }
            }

            // Flat Monochrome Filter Row
            item(key = "catalog_filters", contentType = "filter_strip") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = CatalogFilter.entries,
                        key = { it.name },
                        contentType = { "filter_chip" }
                    ) { filter ->
                        val selected = uiState.selectedFilter == filter
                        val shape = RoundedCornerShape(11.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (selected) colors.accent else colors.surface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.accent else colors.cardBorder,
                                    shape = shape
                                )
                                .clickable { onSelectFilter(filter) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.onAccent else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Clean Section Header
            item(key = "catalog_section_header", contentType = "section_header") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = if (isSearching) {
                            "Найдено · ${displayedMovies.size}"
                        } else {
                            when (uiState.selectedFilter) {
                                CatalogFilter.ALL -> "Каталог"
                                else -> uiState.selectedFilter.label
                            }
                        },
                        style = MaterialTheme.typography.titleLarge,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Встроенный плеер",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }

            // Empty Search State or Poster Grid
            if (displayedMovies.isEmpty()) {
                item(key = "catalog_empty", contentType = "empty_state") {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (uiState.isSearchingOnline) {
                                    "Ищем в каталоге..."
                                } else {
                                    "Ничего не найдено"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Попробуйте другое название, ID фильма или ссылку",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(
                    items = gridRows,
                    key = { row -> row.joinToString("_") { it.kpId } },
                    contentType = { "poster_row" }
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
}

@Composable
private fun CatalogHeader(
    showMenuButton: Boolean,
    showTrailingPalette: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenAppearanceSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(11.dp)
        ) {
            if (showMenuButton) {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Menu,
                    contentDescription = "Меню",
                    onClick = onOpenDrawer
                )
            }
            KinoLogoMark(size = 32.dp)
            Text(
                text = "Mauve",
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            if (LocalWinterModeEnabled.current) {
                WinterChristmasTree(size = 24.dp)
            }
        }

        if (showTrailingPalette) {
            LiquidGlassIconButton(
                icon = Icons.Rounded.Palette,
                contentDescription = "Оформление",
                onClick = onOpenAppearanceSettings,
                tint = colors.accent
            )
        }
    }
}

@Composable
private fun CatalogSearchField(
    query: String,
    isSearchingOnline: Boolean,
    onQueryChange: (String) -> Unit,
    onSubmit: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MauveTokens.RadiusInput),
        color = colors.surface,
        border = BorderStroke(
            width = 1.dp,
            color = if (query.isNotEmpty()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
        )
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Rounded.Search,
                contentDescription = "Поиск",
                tint = if (query.isNotEmpty()) colors.accent else colors.textMuted,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(10.dp))
            Box(
                modifier = Modifier.weight(1f),
                contentAlignment = Alignment.CenterStart
            ) {
                if (query.isEmpty()) {
                    Text(
                        text = "Название, сериал или ID",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                BasicTextField(
                    value = query,
                    onValueChange = onQueryChange,
                    singleLine = true,
                    textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { onSubmit() }),
                    modifier = Modifier.fillMaxWidth()
                )
            }

            AnimatedVisibility(visible = isSearchingOnline, enter = fadeIn(), exit = fadeOut()) {
                CircularProgressIndicator(
                    color = colors.accent,
                    strokeWidth = 2.dp,
                    modifier = Modifier
                        .padding(end = 6.dp)
                        .size(15.dp)
                )
            }

            if (query.isNotEmpty()) {
                IconButton(
                    onClick = { onQueryChange("") },
                    modifier = Modifier.size(24.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Очистить",
                        tint = colors.textSecondary,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroSpotlightCard(
    movie: CatalogMovie,
    featuredCount: Int,
    activeIndex: Int,
    isExpandedScreen: Boolean,
    isBookmarked: Boolean,
    onPlay: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSelectSpotlight: (Int) -> Unit
) {
    val colors = CinemaTheme.colors

    LiquidGlassCard(
        shape = RoundedCornerShape(MauveTokens.RadiusCard),
        modifier = Modifier.fillMaxWidth()
    ) {
        if (isExpandedScreen) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp),
                horizontalArrangement = Arrangement.spacedBy(20.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 140.dp, height = 200.dp)
                        .clip(RoundedCornerShape(MauveTokens.RadiusPoster))
                        .border(1.dp, colors.cardBorder, RoundedCornerShape(MauveTokens.RadiusPoster))
                        .clickable(onClick = onPlay)
                ) {
                    MoviePosterArtwork(movie = movie, modifier = Modifier.fillMaxSize())
                }

                SpotlightContentColumn(
                    movie = movie,
                    featuredCount = featuredCount,
                    activeIndex = activeIndex,
                    isBookmarked = isBookmarked,
                    onPlay = onPlay,
                    onToggleBookmark = onToggleBookmark,
                    onSelectSpotlight = onSelectSpotlight,
                    modifier = Modifier.weight(1f)
                )
            }
        } else {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(14.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Box(
                        modifier = Modifier
                            .size(width = 88.dp, height = 126.dp)
                            .clip(RoundedCornerShape(MauveTokens.RadiusPoster))
                            .border(1.dp, colors.cardBorder, RoundedCornerShape(MauveTokens.RadiusPoster))
                            .clickable(onClick = onPlay)
                    ) {
                        MoviePosterArtwork(movie = movie, modifier = Modifier.fillMaxSize())
                    }

                    Column(
                        modifier = Modifier.weight(1f),
                        verticalArrangement = Arrangement.spacedBy(5.dp)
                    ) {
                        Text(
                            text = "Фильм вечера",
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.accent
                        )

                        Text(
                            text = movie.title,
                            style = MaterialTheme.typography.headlineSmall,
                            fontWeight = FontWeight.SemiBold,
                            color = colors.textPrimary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )

                        Text(
                            text = listOfNotNull(
                                movie.formattedRating.takeIf { it.isNotBlank() },
                                movie.year.takeIf { it > 0 }?.toString(),
                                movie.duration.takeIf { it.isNotBlank() }
                            ).joinToString(" · "),
                            style = MaterialTheme.typography.bodySmall,
                            color = colors.textSecondary
                        )

                        if (movie.genres.isNotEmpty()) {
                            Text(
                                text = movie.genres.take(3).joinToString(" · "),
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textMuted,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }

                if (movie.synopsis.isNotBlank()) {
                    Text(
                        text = movie.synopsis,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                SpotlightActionsRow(
                    isBookmarked = isBookmarked,
                    featuredCount = featuredCount,
                    activeIndex = activeIndex,
                    onPlay = onPlay,
                    onToggleBookmark = onToggleBookmark,
                    onSelectSpotlight = onSelectSpotlight
                )
            }
        }
    }
}

@Composable
private fun SpotlightContentColumn(
    movie: CatalogMovie,
    featuredCount: Int,
    activeIndex: Int,
    isBookmarked: Boolean,
    onPlay: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSelectSpotlight: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = "Фильм вечера",
            style = MaterialTheme.typography.labelMedium,
            color = colors.accent
        )

        Text(
            text = movie.title,
            style = MaterialTheme.typography.displaySmall,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        Text(
            text = listOfNotNull(
                movie.formattedRating.takeIf { it.isNotBlank() },
                movie.year.takeIf { it > 0 }?.toString(),
                movie.country.takeIf { it.isNotBlank() },
                movie.duration.takeIf { it.isNotBlank() },
                movie.genres.take(3).joinToString(", ").takeIf { it.isNotBlank() }
            ).joinToString(" · "),
            style = MaterialTheme.typography.bodySmall,
            color = colors.textSecondary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )

        if (movie.synopsis.isNotBlank()) {
            Text(
                text = movie.synopsis,
                style = MaterialTheme.typography.bodyMedium,
                color = colors.textSecondary,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }

        Spacer(Modifier.height(4.dp))

        SpotlightActionsRow(
            isBookmarked = isBookmarked,
            featuredCount = featuredCount,
            activeIndex = activeIndex,
            onPlay = onPlay,
            onToggleBookmark = onToggleBookmark,
            onSelectSpotlight = onSelectSpotlight
        )
    }
}

@Composable
private fun SpotlightActionsRow(
    isBookmarked: Boolean,
    featuredCount: Int,
    activeIndex: Int,
    onPlay: () -> Unit,
    onToggleBookmark: () -> Unit,
    onSelectSpotlight: (Int) -> Unit
) {
    val colors = CinemaTheme.colors
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            MauvePrimaryButton(
                text = "Смотреть",
                leadingIcon = Icons.Rounded.PlayArrow,
                onClick = onPlay,
                height = 42.dp
            )

            LiquidGlassIconButton(
                icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                contentDescription = "В избранное",
                onClick = onToggleBookmark,
                size = 42.dp,
                iconSize = 19.dp,
                tint = if (isBookmarked) colors.accent else colors.textSecondary,
                highlighted = isBookmarked
            )
        }

        if (featuredCount > 1) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(5.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(featuredCount) { idx ->
                    val active = idx == activeIndex
                    Box(
                        modifier = Modifier
                            .height(5.dp)
                            .width(if (active) 18.dp else 5.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) colors.accent else colors.textMuted.copy(alpha = 0.45f)
                            )
                            .clickable { onSelectSpotlight(idx) }
                    )
                }
            }
        }
    }
}

@Composable
private fun ContinueWatchingCard(
    movie: CatalogMovie,
    progress: PlaybackProgress?,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    LiquidGlassCard(
        onClick = onClick,
        shape = RoundedCornerShape(MauveTokens.RadiusCard)
    ) {
        Column(modifier = Modifier.width(236.dp)) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(width = 38.dp, height = 50.dp)
                        .clip(RoundedCornerShape(8.dp))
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
                        text = if (progress != null && progress.canResume) {
                            "С ${progress.formattedPosition}"
                        } else {
                            movie.formattedRating.ifBlank { movie.mediaTypeLabel }
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (progress?.canResume == true) colors.accent else colors.textSecondary,
                        maxLines = 1
                    )
                }
                Box(
                    modifier = Modifier
                        .size(32.dp)
                        .clip(RoundedCornerShape(10.dp))
                        .background(colors.accent),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.PlayArrow,
                        contentDescription = "Продолжить",
                        tint = colors.onAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }

            if (progress != null && progress.canResume) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(2.dp)
                        .background(colors.divider)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth(progress.progressFraction)
                            .height(2.dp)
                            .background(colors.accent)
                    )
                }
            }
        }
    }
}

@Composable
private fun PersonalizedRecommendationsSection(
    basis: RecommendationBasis,
    recommendations: List<RecommendedMovie>,
    isRefreshing: Boolean,
    onSelectBasis: (RecommendationBasis) -> Unit,
    onRefresh: () -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit
) {
    val colors = CinemaTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Для вас",
                            style = MaterialTheme.typography.titleLarge,
                            color = colors.textPrimary
                        )
                        if (isRefreshing) {
                            CircularProgressIndicator(
                                color = colors.accent,
                                strokeWidth = 2.dp,
                                modifier = Modifier.size(14.dp)
                            )
                        }
                    }
                    Text(
                        text = if (isRefreshing) "Обновляем живую подборку…" else "${basis.title} · Живой подбор",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                LiquidGlassIconButton(
                    icon = Icons.Rounded.Refresh,
                    contentDescription = "Обновить рекомендации",
                    onClick = onRefresh,
                    size = 34.dp,
                    iconSize = 17.dp,
                    tint = colors.accent
                )
            }

            // Native iOS Segmented Control
            Surface(
                shape = RoundedCornerShape(12.dp),
                color = colors.surfaceSecondaryButton,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(3.dp),
                    horizontalArrangement = Arrangement.spacedBy(3.dp)
                ) {
                    RecommendationBasis.entries.forEach { option ->
                        val active = option == basis
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(9.dp))
                                .background(if (active) colors.accent else Color.Transparent)
                                .clickable { onSelectBasis(option) }
                                .padding(horizontal = 14.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = option.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (active) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (active) colors.onAccent else colors.textSecondary,
                                maxLines = 1,
                                softWrap = false
                            )
                        }
                    }
                }
            }
        }

        if (recommendations.isEmpty()) {
            LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = if (basis == RecommendationBasis.LIKED) {
                        "Поставьте лайк или добавьте фильм в избранное — здесь сразу появится живая подборка."
                    } else {
                        "Отметьте просмотренный фильм — здесь сразу появится живая подборка."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    modifier = Modifier.padding(14.dp)
                )
            }
        } else {
            LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                items(
                    items = recommendations,
                    key = { "rec_for_you_${it.movie.kpId}" },
                    contentType = { "rec_card" }
                ) { rec ->
                    RecommendedMovieCard(
                        rec = rec,
                        onClick = { onPlayMovie(rec.movie) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendedMovieCard(
    rec: RecommendedMovie,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    val movie = rec.movie
    val shape = RoundedCornerShape(MauveTokens.RadiusCard)

    Column(
        modifier = Modifier
            .width(150.dp)
            .clip(shape)
            .background(colors.surface)
            .border(1.dp, colors.cardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.76f)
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
        }

        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 11.dp, vertical = 9.dp),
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
                text = "${rec.matchPercent}% · ${movie.formattedRating.ifBlank { rec.reason }}",
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
