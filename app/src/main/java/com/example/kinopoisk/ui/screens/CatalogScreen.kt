package com.example.kinopoisk.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import coil.request.CachePolicy
import coil.request.ImageRequest
import coil.size.Precision
import coil.size.Size
import com.example.kinopoisk.data.CatalogFilter
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.RecommendedMovie
import android.content.Context
import android.net.ConnectivityManager
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.runtime.snapshotFlow
import coil.imageLoader
import com.example.kinopoisk.domain.MediaType
import com.example.kinopoisk.ui.components.KinoLogoMark
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.LiquidGlassIconButton
import com.example.kinopoisk.ui.components.LocalWinterModeEnabled
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.MoviePosterCard
import com.example.kinopoisk.ui.components.WinterChristmasTree
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.LocalPerformanceTier
import com.example.kinopoisk.ui.theme.MauveTokens
import com.example.kinopoisk.ui.theme.PerformanceTier
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.launch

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
    onToggleLikedMovie: (CatalogMovie) -> Unit = {}
) {
    val colors = CinemaTheme.colors
    val isSearching = uiState.catalogSearchQuery.isNotBlank()
    var isSearchExpanded by rememberSaveable { mutableStateOf(false) }
    val showSearchBar = isSearchExpanded || isSearching

    val spotlightMovies = remember(uiState.heroSpotlightMovies) {
        uiState.heroSpotlightMovies
    }
    val favoriteIds = remember(uiState.favoriteMovies) {
        uiState.favoriteMovies.map { it.kpId }.toSet()
    }
    val likedIds = remember(uiState.likedMovies) {
        uiState.likedMovies.map { it.kpId }.toSet()
    }
    val personalizedMatchById = remember(uiState.personalizedRecommendations) {
        uiState.personalizedRecommendations.associate { it.movie.kpId to it.matchPercent }
    }

    val top10Movies = remember(uiState.allCatalogMovies) {
        uiState.allCatalogMovies
            .sortedByDescending { it.ratingKp }
            .take(10)
    }
    val seriesShelf = remember(uiState.allCatalogMovies) {
        uiState.allCatalogMovies
            .filter { it.mediaType == MediaType.SERIES }
            .sortedByDescending { it.ratingKp }
            .take(10)
    }
    val newReleasesShelf = remember(uiState.allCatalogMovies) {
        uiState.allCatalogMovies
            .filter { it.isNewRelease || it.year >= 2022 }
            .sortedByDescending { it.year }
            .take(10)
    }
    val tasteStarterMovies = remember(uiState.allCatalogMovies) {
        // Curated genre-diverse starter picks for instant 1-tap taste calibration
        val preferredGenres = listOf("Фантастика", "Триллер", "Драма", "Аниме", "Криминал", "Комедия", "Приключения")
        val picked = LinkedHashMap<String, CatalogMovie>()
        for (g in preferredGenres) {
            uiState.allCatalogMovies
                .firstOrNull { m -> m.kpId !in picked && m.genres.any { it.equals(g, ignoreCase = true) } }
                ?.let { picked[it.kpId] = it }
        }
        uiState.allCatalogMovies.sortedByDescending { it.ratingKp }.forEach {
            if (picked.size < 8) picked.putIfAbsent(it.kpId, it)
        }
        picked.values.toList()
    }

    val displayedMovies = uiState.displayedCatalogMovies
    val gridColumns = if (isExpandedScreen) 4 else 2
    val gridRows = remember(displayedMovies, gridColumns) {
        displayedMovies.chunked(gridColumns)
    }
    val showEditorialFeed = !isSearching && uiState.selectedFilter == CatalogFilter.ALL
    val listState = rememberLazyListState()
    val context = LocalContext.current
    val perfTier = LocalPerformanceTier.current

    // Predictive directional poster prefetch in Coil at exact card size (#92)
    LaunchedEffect(listState, displayedMovies, gridColumns, perfTier) {
        if (displayedMovies.isEmpty()) return@LaunchedEffect
        val imageLoader = context.imageLoader
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        val isMetered = runCatching { cm?.isActiveNetworkMetered == true }.getOrDefault(false)
        val lookaheadCount = if (perfTier == PerformanceTier.ECO || isMetered) 2 else 8
        var lastFirstIndex = 0
        val prefetchedUrls = HashSet<String>(64)

        snapshotFlow { listState.firstVisibleItemIndex }
            .distinctUntilChanged()
            .collect { firstIdx ->
                val scrollingDown = firstIdx >= lastFirstIndex
                lastFirstIndex = firstIdx
                val approxMovieIdx = (firstIdx * gridColumns).coerceIn(0, displayedMovies.lastIndex)
                val range = if (scrollingDown) {
                    approxMovieIdx until (approxMovieIdx + lookaheadCount).coerceAtMost(displayedMovies.size)
                } else {
                    (approxMovieIdx - lookaheadCount).coerceAtLeast(0)..approxMovieIdx
                }
                for (i in range) {
                    val url = displayedMovies[i].posterUrl
                    if (url.isNotBlank() && prefetchedUrls.add(url)) {
                        imageLoader.enqueue(
                            ImageRequest.Builder(context)
                                .data(url)
                                .size(Size(280, 420))
                                .precision(Precision.INEXACT)
                                .diskCachePolicy(CachePolicy.ENABLED)
                                .memoryCachePolicy(CachePolicy.ENABLED)
                                .build()
                        )
                    }
                }
            }
    }

    MauveBackdrop(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            state = listState,
            modifier = Modifier
                .fillMaxSize()
                .imePadding(),
            contentPadding = PaddingValues(
                bottom = contentPadding.calculateBottomPadding() + 28.dp
            ),
            verticalArrangement = Arrangement.spacedBy(22.dp)
        ) {
            // 1. Cinematic Full-Bleed Hero Banner (with floating glass top bar overlaid!)
            //    Or compact solid header when actively searching/filtering.
            if (showEditorialFeed && spotlightMovies.isNotEmpty() && !showSearchBar) {
                item(key = "editorial_hero", contentType = "hero") {
                    EditorialHeroCarousel(
                        movies = spotlightMovies,
                        favoriteIds = favoriteIds,
                        personalizedMatchById = personalizedMatchById,
                        isExpandedScreen = isExpandedScreen,
                        onOpenDrawer = onOpenDrawer,
                        onOpenSearch = { isSearchExpanded = true },
                        onOpenAiAdvisor = onOpenAiAdvisor,
                        onOpenAppearanceSettings = onOpenAppearanceSettings,
                        onWatchNow = onResumeMovie,
                        onOpenDetails = onPlayMovie,
                        onToggleBookmark = onToggleFavoriteMovie
                    )
                }
            } else {
                item(key = "compact_header", contentType = "header") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MauveTokens.ScreenHorizontalPadding),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        Spacer(
                            Modifier.windowInsetsTopHeight(
                                WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                            )
                        )
                        CatalogTopBar(
                            showMenuButton = !isExpandedScreen,
                            isSearchActive = showSearchBar,
                            onOpenDrawer = onOpenDrawer,
                            onToggleSearch = {
                                if (showSearchBar) {
                                    isSearchExpanded = false
                                    if (uiState.catalogSearchQuery.isNotEmpty()) {
                                        onSearchQueryChange("")
                                    }
                                } else {
                                    isSearchExpanded = true
                                }
                            },
                            onOpenAiAdvisor = onOpenAiAdvisor,
                            onOpenAppearanceSettings = onOpenAppearanceSettings
                        )
                        AnimatedVisibility(
                            visible = showSearchBar,
                            enter = fadeIn() + expandVertically(),
                            exit = fadeOut() + shrinkVertically()
                        ) {
                            CatalogSearchField(
                                query = uiState.catalogSearchQuery,
                                isSearchingOnline = uiState.isSearchingOnline,
                                onQueryChange = onSearchQueryChange,
                                onSubmit = {
                                    displayedMovies.firstOrNull()?.let(onPlayMovie)
                                },
                                onCloseSearch = {
                                    isSearchExpanded = false
                                    onSearchQueryChange("")
                                }
                            )
                        }
                    }
                }
            }

            // 2. Continue Watching Ribbon (wide 16:9 progress cards)
            if (showEditorialFeed && uiState.unfinishedMovies.isNotEmpty()) {
                item(key = "continue_watching", contentType = "continue_row") {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        SectionTitleRow(
                            title = "Продолжить просмотр",
                            subtitle = "${uiState.unfinishedMovies.size}",
                            modifier = Modifier.padding(horizontal = MauveTokens.ScreenHorizontalPadding)
                        )
                        LazyRow(
                            contentPadding = PaddingValues(horizontal = MauveTokens.ScreenHorizontalPadding),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            items(
                                items = uiState.unfinishedMovies.take(8),
                                key = { "cont_${it.first.kpId}" }
                            ) { (movie, progress) ->
                                CinematicContinueCard(
                                    movie = movie,
                                    progress = progress,
                                    onClick = { onResumeMovie(movie) }
                                )
                            }
                        }
                    }
                }
            }

            // 3. Revamped Personalized Recommendations ("Для вас") OR Interactive Taste Starter
            if (showEditorialFeed) {
                item(key = "personalized_recs", contentType = "recs_section") {
                    PersonalizedRecommendationsSection(
                        basis = uiState.recommendationBasis,
                        recommendations = uiState.personalizedRecommendations,
                        starterMovies = tasteStarterMovies,
                        likedIds = likedIds,
                        isRefreshing = uiState.isLoadingLiveRecommendations,
                        onSelectBasis = onSelectRecommendationBasis,
                        onRefresh = onRefreshRecommendations,
                        onOpenAiAdvisor = onOpenAiAdvisor,
                        onPlayMovie = onPlayMovie,
                        onToggleLiked = onToggleLikedMovie
                    )
                }
            }

            // 4. Filter Pills Bar
            item(key = "catalog_filters", contentType = "filter_strip") {
                LazyRow(
                    contentPadding = PaddingValues(horizontal = MauveTokens.ScreenHorizontalPadding),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(CatalogFilter.entries, key = { it.name }) { filter ->
                        val selected = filter == uiState.selectedFilter
                        val shape = RoundedCornerShape(100.dp)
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
                                .padding(horizontal = 15.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
                                color = if (selected) colors.onAccent else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // 5. Curated Editorial Shelves (when browsing ALL without search)
            if (showEditorialFeed) {
                if (top10Movies.isNotEmpty()) {
                    item(key = "shelf_top10", contentType = "top10_shelf") {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            SectionTitleRow(
                                title = "Топ 10 по рейтингу",
                                subtitle = "Кинопоиск",
                                modifier = Modifier.padding(horizontal = MauveTokens.ScreenHorizontalPadding)
                            )
                            LazyRow(
                                contentPadding = PaddingValues(horizontal = MauveTokens.ScreenHorizontalPadding),
                                horizontalArrangement = Arrangement.spacedBy(14.dp)
                            ) {
                                itemsIndexed(
                                    items = top10Movies,
                                    key = { _, m -> "top10_${m.kpId}" }
                                ) { idx, movie ->
                                    TopRankedPosterCard(
                                        rank = idx + 1,
                                        movie = movie,
                                        onClick = { onPlayMovie(movie) }
                                    )
                                }
                            }
                        }
                    }
                }

                if (seriesShelf.isNotEmpty()) {
                    item(key = "shelf_series", contentType = "poster_shelf") {
                        HorizontalMovieShelf(
                            title = "Сериалы на выходные",
                            subtitle = "Высокий рейтинг",
                            movies = seriesShelf,
                            onPlayMovie = onPlayMovie
                        )
                    }
                }

                if (newReleasesShelf.isNotEmpty()) {
                    item(key = "shelf_new", contentType = "poster_shelf") {
                        HorizontalMovieShelf(
                            title = "Новинки и хиты",
                            subtitle = "Свежее в каталоге",
                            movies = newReleasesShelf,
                            onPlayMovie = onPlayMovie
                        )
                    }
                }
            }

            // 6. Grid Section Header
            item(key = "catalog_section_header", contentType = "section_header") {
                SectionTitleRow(
                    title = if (isSearching) {
                        "Найдено · ${displayedMovies.size}"
                    } else {
                        when (uiState.selectedFilter) {
                            CatalogFilter.ALL -> "Весь каталог"
                            else -> uiState.selectedFilter.label
                        }
                    },
                    subtitle = if (isSearching && uiState.isSearchingOnline) {
                        "Поиск онлайн…"
                    } else {
                        "${displayedMovies.size} тайтлов"
                    },
                    modifier = Modifier.padding(horizontal = MauveTokens.ScreenHorizontalPadding)
                )
            }

            // 7. Empty Search State or Poster Grid
            if (displayedMovies.isEmpty()) {
                item(key = "catalog_empty", contentType = "empty_state") {
                    LiquidGlassCard(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MauveTokens.ScreenHorizontalPadding)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (uiState.isSearchingOnline) {
                                    "Ищем на Кинопоиске..."
                                } else {
                                    "Ничего не найдено"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Введите название фильма, сериала, ID или ссылку Кинопоиска",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                items(
                    items = gridRows,
                    key = { row -> "grid_${row.joinToString("_") { it.kpId }}" },
                    contentType = { "poster_row" }
                ) { rowMovies ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = MauveTokens.ScreenHorizontalPadding),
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

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun EditorialHeroCarousel(
    movies: List<CatalogMovie>,
    favoriteIds: Set<String>,
    personalizedMatchById: Map<String, Int>,
    isExpandedScreen: Boolean,
    onOpenDrawer: () -> Unit,
    onOpenSearch: () -> Unit,
    onOpenAiAdvisor: () -> Unit,
    onOpenAppearanceSettings: () -> Unit,
    onWatchNow: (CatalogMovie) -> Unit,
    onOpenDetails: (CatalogMovie) -> Unit,
    onToggleBookmark: (CatalogMovie) -> Unit
) {
    val colors = CinemaTheme.colors
    val pagerState = rememberPagerState(pageCount = { movies.size })
    val scope = rememberCoroutineScope()
    val context = LocalContext.current
    val heroHeight = if (isExpandedScreen) 470.dp else 440.dp

    // Prefetch next Hero Spotlight slide poster so transitions are instant (#92)
    LaunchedEffect(pagerState.currentPage, movies) {
        if (movies.size <= 1) return@LaunchedEffect
        val nextMovie = movies[(pagerState.currentPage + 1) % movies.size]
        val url = nextMovie.posterUrl
        if (url.isNotBlank()) {
            context.imageLoader.enqueue(
                ImageRequest.Builder(context)
                    .data(url)
                    .size(Size(600, 900))
                    .precision(Precision.INEXACT)
                    .diskCachePolicy(CachePolicy.ENABLED)
                    .memoryCachePolicy(CachePolicy.ENABLED)
                    .build()
            )
        }
    }

    // Gentle auto-advance every 9s when user isn't dragging
    LaunchedEffect(movies.size, pagerState.isScrollInProgress) {
        if (movies.size <= 1 || pagerState.isScrollInProgress) return@LaunchedEffect
        delay(9000L)
        val next = (pagerState.currentPage + 1) % movies.size
        pagerState.animateScrollToPage(next)
    }

    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(heroHeight)
    ) {
        HorizontalPager(
            state = pagerState,
            modifier = Modifier.fillMaxSize()
        ) { page ->
            val movie = movies[page]
            val matchPercent = personalizedMatchById[movie.kpId]
            val isBookmarked = movie.kpId in favoriteIds

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .clickable { onOpenDetails(movie) }
            ) {
                HeroFullBleedArtwork(
                    movie = movie,
                    modifier = Modifier.fillMaxSize()
                )

                // Top protective vignette for floating status bar & header controls
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(140.dp)
                        .align(Alignment.TopCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Black.copy(alpha = 0.72f),
                                0.55f to Color.Black.copy(alpha = 0.30f),
                                1f to Color.Transparent
                            )
                        )
                )

                // Smooth cinematic bottom scrim merging seamlessly into app canvas
                Box(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(heroHeight * 0.72f)
                        .align(Alignment.BottomCenter)
                        .background(
                            Brush.verticalGradient(
                                0f to Color.Transparent,
                                0.32f to colors.canvas.copy(alpha = 0.45f),
                                0.68f to colors.canvas.copy(alpha = 0.88f),
                                1f to colors.canvas
                            )
                        )
                )

                // Editorial movie info & CTA buttons anchored cleanly at bottom
                Column(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .fillMaxWidth()
                        .padding(
                            start = MauveTokens.ScreenHorizontalPadding,
                            end = MauveTokens.ScreenHorizontalPadding,
                            bottom = 26.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    // Eyebrow label
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = if (matchPercent != null) {
                                "ПОДОБРАНО ДЛЯ ВАС · $matchPercent%"
                            } else {
                                "ФИЛЬМ ВЕЧЕРА"
                            },
                            style = MaterialTheme.typography.labelSmall,
                            fontWeight = FontWeight.SemiBold,
                            letterSpacing = 1.1.sp,
                            color = colors.accent
                        )
                    }

                    Text(
                        text = movie.title,
                        style = MaterialTheme.typography.headlineLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )

                    // Metadata row: Rating badge · Year · Genres · Duration
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (movie.ratingKp > 0.0) {
                            Row(
                                modifier = Modifier
                                    .clip(RoundedCornerShape(7.dp))
                                    .background(colors.accent.copy(alpha = 0.18f))
                                    .border(
                                        0.75.dp,
                                        colors.accent.copy(alpha = 0.38f),
                                        RoundedCornerShape(7.dp)
                                    )
                                    .padding(horizontal = 7.dp, vertical = 2.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(3.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(12.dp)
                                )
                                Text(
                                    text = movie.formattedRating,
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.Bold,
                                    color = colors.textPrimary
                                )
                            }
                        }

                        val meta = buildList {
                            if (movie.year > 0) add(movie.year.toString())
                            movie.genres.take(2).forEach(::add)
                            if (movie.duration.isNotBlank()) add(movie.duration)
                        }.joinToString(" · ")
                        if (meta.isNotBlank()) {
                            Text(
                                text = meta,
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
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

                    Spacer(Modifier.height(2.dp))

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        MauvePrimaryButton(
                            text = "Смотреть",
                            leadingIcon = Icons.Rounded.PlayArrow,
                            onClick = { onWatchNow(movie) },
                            height = 46.dp,
                            modifier = Modifier.weight(1f)
                        )

                        LiquidGlassIconButton(
                            icon = Icons.Rounded.Info,
                            contentDescription = "Подробнее",
                            onClick = { onOpenDetails(movie) },
                            size = 46.dp,
                            iconSize = 20.dp,
                            tint = colors.textPrimary
                        )

                        LiquidGlassIconButton(
                            icon = if (isBookmarked) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                            contentDescription = "В избранное",
                            onClick = { onToggleBookmark(movie) },
                            size = 46.dp,
                            iconSize = 20.dp,
                            tint = if (isBookmarked) colors.accent else colors.textPrimary,
                            highlighted = isBookmarked
                        )
                    }
                }
            }
        }

        // Floating Glass Top Bar overlaid on Hero
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding)
        ) {
            Spacer(
                Modifier.windowInsetsTopHeight(
                    WindowInsets.statusBarsIgnoringVisibility.union(WindowInsets.displayCutout)
                )
            )
            Spacer(Modifier.height(6.dp))
            CatalogTopBar(
                showMenuButton = !isExpandedScreen,
                isSearchActive = false,
                onOpenDrawer = onOpenDrawer,
                onToggleSearch = onOpenSearch,
                onOpenAiAdvisor = onOpenAiAdvisor,
                onOpenAppearanceSettings = onOpenAppearanceSettings,
                overDarkMedia = true
            )
        }

        // Minimal Pager Indicator Pills at very bottom of Hero
        if (movies.size > 1) {
            Row(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 6.dp),
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                repeat(movies.size) { idx ->
                    val active = idx == pagerState.currentPage
                    Box(
                        modifier = Modifier
                            .height(4.dp)
                            .width(if (active) 22.dp else 6.dp)
                            .clip(CircleShape)
                            .background(
                                if (active) colors.accent else colors.textMuted.copy(alpha = 0.55f)
                            )
                            .clickable {
                                scope.launch { pagerState.animateScrollToPage(idx) }
                            }
                    )
                }
            }
        }
    }
}

@Composable
private fun HeroFullBleedArtwork(
    movie: CatalogMovie,
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) {
        Box(modifier = modifier.background(Color(0xFF23161D)))
        return
    }
    val context = LocalContext.current
    val url = movie.effectiveBackdropUrl
    val request = remember(context, url) {
        ImageRequest.Builder(context)
            .data(url)
            .size(Size(900, 1200))
            .precision(Precision.INEXACT)
            .memoryCachePolicy(CachePolicy.ENABLED)
            .diskCachePolicy(CachePolicy.ENABLED)
            .crossfade(280)
            .build()
    }
    Box(modifier = modifier.background(Color(0xFF1A1116))) {
        AsyncImage(
            model = request,
            contentDescription = movie.title,
            contentScale = ContentScale.Crop,
            alignment = Alignment.TopCenter,
            modifier = Modifier.fillMaxSize()
        )
    }
}

@Composable
private fun CatalogTopBar(
    showMenuButton: Boolean,
    isSearchActive: Boolean,
    onOpenDrawer: () -> Unit,
    onToggleSearch: () -> Unit,
    onOpenAiAdvisor: () -> Unit,
    onOpenAppearanceSettings: () -> Unit,
    overDarkMedia: Boolean = false
) {
    val colors = CinemaTheme.colors
    val titleColor = if (overDarkMedia) Color(0xFFF6EEF2) else colors.textPrimary

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (showMenuButton) {
                LiquidGlassIconButton(
                    icon = Icons.Rounded.Menu,
                    contentDescription = "Меню",
                    onClick = onOpenDrawer,
                    size = 38.dp,
                    iconSize = 19.dp
                )
            }
            KinoLogoMark(size = 28.dp)
            Text(
                text = "Mauve",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = titleColor
            )
            if (LocalWinterModeEnabled.current) {
                WinterChristmasTree(size = 22.dp)
            }
        }

        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            LiquidGlassIconButton(
                icon = if (isSearchActive) Icons.Rounded.Close else Icons.Rounded.Search,
                contentDescription = "Поиск",
                onClick = onToggleSearch,
                size = 38.dp,
                iconSize = 19.dp,
                tint = if (isSearchActive) colors.accent else colors.textPrimary,
                highlighted = isSearchActive
            )
            LiquidGlassIconButton(
                icon = Icons.Rounded.AutoAwesome,
                contentDescription = "AI-подбор",
                onClick = onOpenAiAdvisor,
                size = 38.dp,
                iconSize = 18.dp,
                tint = colors.accent
            )
            LiquidGlassIconButton(
                icon = Icons.Rounded.Palette,
                contentDescription = "Оформление",
                onClick = onOpenAppearanceSettings,
                size = 38.dp,
                iconSize = 18.dp,
                tint = colors.textSecondary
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
    onCloseSearch: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(MauveTokens.RadiusInput),
        color = colors.surfaceElevated,
        border = BorderStroke(
            width = 1.dp,
            color = if (query.isNotEmpty()) colors.accent.copy(alpha = 0.55f) else colors.cardBorder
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
                        text = "Фильм, сериал, актёр или ID Кинопоиска",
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

            IconButton(
                onClick = {
                    if (query.isNotEmpty()) onQueryChange("") else onCloseSearch()
                },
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

@Composable
private fun SectionTitleRow(
    title: String,
    subtitle: String = "",
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = title,
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            color = colors.textPrimary
        )
        if (subtitle.isNotBlank()) {
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textMuted
            )
        }
    }
}

@Composable
private fun CinematicContinueCard(
    movie: CatalogMovie,
    progress: PlaybackProgress,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(16.dp)

    Box(
        modifier = Modifier
            .width(256.dp)
            .height(136.dp)
            .clip(shape)
            .border(1.dp, colors.cardBorder, shape)
            .clickable(onClick = onClick)
    ) {
        MoviePosterArtwork(
            movie = movie,
            modifier = Modifier.fillMaxSize()
        )
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        0f to Color.Black.copy(alpha = 0.25f),
                        0.45f to Color.Black.copy(alpha = 0.55f),
                        1f to Color.Black.copy(alpha = 0.88f)
                    )
                )
        )

        Row(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .padding(start = 12.dp, end = 12.dp, bottom = 12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.SemiBold,
                    color = Color(0xFFF6EEF2),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = if (progress.formattedDuration.isNotBlank()) {
                        "С ${progress.formattedPosition} · ${progress.formattedDuration}"
                    } else {
                        "Продолжить с ${progress.formattedPosition}"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.accent,
                    maxLines = 1
                )
            }

            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .background(colors.accent),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.PlayArrow,
                    contentDescription = "Продолжить",
                    tint = colors.onAccent,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        // Bottom playback progress bar
        Box(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .fillMaxWidth()
                .height(3.dp)
                .background(Color.White.copy(alpha = 0.22f))
        ) {
            Box(
                modifier = Modifier
                    .fillMaxWidth(progress.progressFraction)
                    .height(3.dp)
                    .background(colors.accent)
            )
        }
    }
}

@Composable
private fun PersonalizedRecommendationsSection(
    basis: RecommendationBasis,
    recommendations: List<RecommendedMovie>,
    starterMovies: List<CatalogMovie>,
    likedIds: Set<String>,
    isRefreshing: Boolean,
    onSelectBasis: (RecommendationBasis) -> Unit,
    onRefresh: () -> Unit,
    onOpenAiAdvisor: () -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onToggleLiked: (CatalogMovie) -> Unit
) {
    val colors = CinemaTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Header Row with Basis Segmented Pill + Refresh + AI
        Column(
            modifier = Modifier.padding(horizontal = MauveTokens.ScreenHorizontalPadding),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = if (recommendations.isNotEmpty()) "Для вас" else "Соберите свой вкус",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = if (recommendations.isNotEmpty()) {
                            "Живой подбор · ${basis.shortLabel.lowercase()}"
                        } else {
                            "Отметьте ♥ пару любимых — сразу подберём похожее"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (recommendations.isNotEmpty()) {
                        Surface(
                            shape = RoundedCornerShape(100.dp),
                            color = colors.surface,
                            border = BorderStroke(1.dp, colors.cardBorder),
                            modifier = Modifier
                                .clip(RoundedCornerShape(100.dp))
                                .clickable(enabled = !isRefreshing, onClick = onRefresh)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(5.dp)
                            ) {
                                if (isRefreshing) {
                                    CircularProgressIndicator(
                                        color = colors.accent,
                                        strokeWidth = 1.8.dp,
                                        modifier = Modifier.size(13.dp)
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Обновить рекомендации",
                                        tint = colors.accent,
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                                Text(
                                    text = "Обновить",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    Surface(
                        shape = RoundedCornerShape(100.dp),
                        color = colors.accentSoft,
                        border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.32f)),
                        modifier = Modifier
                            .clip(RoundedCornerShape(100.dp))
                            .clickable(onClick = onOpenAiAdvisor)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.AutoAwesome,
                                contentDescription = "AI-подбор",
                                tint = colors.accent,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "AI",
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.accent
                            )
                        }
                    }
                }
            }

            // Clean Basis Switcher when recommendations are active
            if (recommendations.isNotEmpty()) {
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    RecommendationBasis.entries.forEach { option ->
                        val selected = option == basis
                        val shape = RoundedCornerShape(100.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (selected) colors.accent else colors.surface)
                                .border(
                                    width = 1.dp,
                                    color = if (selected) colors.accent else colors.cardBorder,
                                    shape = shape
                                )
                                .clickable { onSelectBasis(option) }
                                .padding(horizontal = 13.dp, vertical = 6.dp)
                        ) {
                            Text(
                                text = option.shortLabel,
                                style = MaterialTheme.typography.labelMedium,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.onAccent else colors.textSecondary
                            )
                        }
                    }
                }
            }
        }

        if (recommendations.isNotEmpty()) {
            LazyRow(
                contentPadding = PaddingValues(horizontal = MauveTokens.ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = recommendations,
                    key = { "rec_${it.movie.kpId}" }
                ) { rec ->
                    RecommendationEditorialCard(
                        recommended = rec,
                        onClick = { onPlayMovie(rec.movie) }
                    )
                }
            }
        } else {
            // Interactive Taste Starter — 1 tap on ♥ immediately unlocks live personalized recommendations!
            LazyRow(
                contentPadding = PaddingValues(horizontal = MauveTokens.ScreenHorizontalPadding),
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                items(
                    items = starterMovies,
                    key = { "starter_${it.kpId}" }
                ) { movie ->
                    val isLiked = movie.kpId in likedIds
                    TasteStarterCard(
                        movie = movie,
                        isLiked = isLiked,
                        onOpen = { onPlayMovie(movie) },
                        onToggleLike = { onToggleLiked(movie) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RecommendationEditorialCard(
    recommended: RecommendedMovie,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    val movie = recommended.movie
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(164.dp)
            .clip(shape)
            .clickable(onClick = onClick),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(shape)
                .border(1.dp, colors.cardBorder, shape)
        ) {
            MoviePosterArtwork(movie = movie, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Black.copy(alpha = 0.28f),
                            0.4f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.65f)
                        )
                    )
            )

            // Match % pill top-left
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .padding(7.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.accent.copy(alpha = 0.92f))
                    .padding(horizontal = 6.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "${recommended.matchPercent}%",
                    fontSize = 11.sp,
                    fontWeight = FontWeight.Bold,
                    color = colors.onAccent
                )
            }

            // Rating badge top-right
            if (movie.ratingKp > 0.0) {
                Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(7.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color.Black.copy(alpha = 0.68f))
                        .padding(horizontal = 6.dp, vertical = 2.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Star,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(11.dp)
                    )
                    Text(
                        text = movie.formattedRating,
                        fontSize = 11.sp,
                        fontWeight = FontWeight.SemiBold,
                        color = Color(0xFFF6EEF2)
                    )
                }
            }
        }

        Column(
            modifier = Modifier.padding(horizontal = 2.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = movie.title,
                style = MaterialTheme.typography.titleSmall,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = recommended.reason,
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary,
                maxLines = 2,
                lineHeight = 15.sp,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@Composable
private fun TasteStarterCard(
    movie: CatalogMovie,
    isLiked: Boolean,
    onOpen: () -> Unit,
    onToggleLike: () -> Unit
) {
    val colors = CinemaTheme.colors
    val shape = RoundedCornerShape(14.dp)

    Column(
        modifier = Modifier
            .width(138.dp)
            .clip(shape)
            .clickable(onClick = onOpen),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .aspectRatio(0.68f)
                .clip(shape)
                .border(
                    width = if (isLiked) 1.5.dp else 1.dp,
                    color = if (isLiked) colors.accent else colors.cardBorder,
                    shape = shape
                )
        ) {
            MoviePosterArtwork(movie = movie, modifier = Modifier.fillMaxSize())
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(
                        Brush.verticalGradient(
                            0f to Color.Transparent,
                            0.65f to Color.Transparent,
                            1f to Color.Black.copy(alpha = 0.72f)
                        )
                    )
            )
            Box(
                modifier = Modifier
                    .align(Alignment.BottomEnd)
                    .padding(7.dp)
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (isLiked) colors.accent else Color.Black.copy(alpha = 0.68f))
                    .border(1.dp, Color.White.copy(alpha = 0.22f), CircleShape)
                    .clickable(onClick = onToggleLike),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    contentDescription = "Нравится",
                    tint = if (isLiked) colors.onAccent else Color(0xFFF6EEF2),
                    modifier = Modifier.size(17.dp)
                )
            }
        }
        Text(
            text = movie.title,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = FontWeight.Medium,
            color = colors.textPrimary,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
        Text(
            text = movie.genres.firstOrNull().orEmpty().ifBlank { movie.mediaTypeLabel },
            style = MaterialTheme.typography.bodySmall,
            color = colors.textMuted,
            maxLines = 1,
            modifier = Modifier.padding(horizontal = 2.dp)
        )
    }
}

@Composable
private fun TopRankedPosterCard(
    rank: Int,
    movie: CatalogMovie,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    Row(
        modifier = Modifier
            .width(156.dp)
            .clickable(onClick = onClick),
        verticalAlignment = Alignment.Bottom
    ) {
        Text(
            text = "$rank",
            fontSize = 48.sp,
            fontWeight = FontWeight.Black,
            color = colors.accent.copy(alpha = 0.34f),
            lineHeight = 48.sp,
            modifier = Modifier.padding(bottom = 26.dp, end = 2.dp)
        )
        MoviePosterCard(
            movie = movie,
            onClick = onClick,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun HorizontalMovieShelf(
    title: String,
    subtitle: String,
    movies: List<CatalogMovie>,
    onPlayMovie: (CatalogMovie) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        SectionTitleRow(
            title = title,
            subtitle = subtitle,
            modifier = Modifier.padding(horizontal = MauveTokens.ScreenHorizontalPadding)
        )
        LazyRow(
            contentPadding = PaddingValues(horizontal = MauveTokens.ScreenHorizontalPadding),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            items(
                items = movies,
                key = { "${title}_${it.kpId}" }
            ) { movie ->
                MoviePosterCard(
                    movie = movie,
                    onClick = { onPlayMovie(movie) },
                    modifier = Modifier.width(136.dp)
                )
            }
        }
    }
}
