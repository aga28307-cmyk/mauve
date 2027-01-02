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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SkipNext
import androidx.compose.material.icons.rounded.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.CuratedMovieCastByKpId
import com.example.kinopoisk.data.MovieCastMember
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.domain.MediaType
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.TelegramGroupedSection
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import kotlinx.coroutines.delay
import java.util.Locale
import kotlin.random.Random

/**
 * Interactive actor / director filmography sheet (#31) showing matches in the Mauve library,
 * user ratings overlap, and a 1-tap jump to catalog search by person name.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CastFilmographyBottomSheet(
    member: MovieCastMember,
    allCatalogMovies: List<CatalogMovie>,
    watchedIds: Set<String>,
    userRatings: Map<String, Int>,
    onSelectMovie: (CatalogMovie) -> Unit,
    onSearchInCatalog: (String) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val knownMovies = remember(member.name, allCatalogMovies) {
        val target = member.name.trim().lowercase()
        allCatalogMovies.filter { movie ->
            val cast = movie.cast.ifEmpty { CuratedMovieCastByKpId[movie.kpId].orEmpty() }
            cast.any { it.name.trim().lowercase() == target || it.name.lowercase().contains(target) }
        }.sortedByDescending { it.ratingKp }
    }

    val highlyRatedCount = remember(knownMovies, userRatings) {
        knownMovies.count { (userRatings[it.kpId] ?: 0) >= 8 }
    }
    val watchedWithPerson = remember(knownMovies, watchedIds) {
        knownMovies.count { it.kpId in watchedIds }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(14.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(54.dp)
                        .clip(CircleShape)
                        .background(colors.accentSoft)
                        .border(1.dp, colors.accent.copy(alpha = 0.45f), CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = member.initials,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                        color = colors.accent
                    )
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = member.name,
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    val subtitle = buildString {
                        if (member.role.isNotBlank()) append("${member.role} · ")
                        append("В библиотеке Mauve: ${knownMovies.size}")
                    }
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }

            if (highlyRatedCount > 0 || watchedWithPerson > 0) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = colors.accentSoft,
                    border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.35f)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.AutoAwesome,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(16.dp)
                        )
                        val msg = if (highlyRatedCount > 0) {
                            "Вы оценили на 8+ уже $highlyRatedCount работ(ы) с участием ${member.name}"
                        } else {
                            "Вы уже посмотрели $watchedWithPerson фильм(а) с участием ${member.name}"
                        }
                        Text(
                            text = msg,
                            style = MaterialTheme.typography.labelMedium,
                            color = colors.textPrimary
                        )
                    }
                }
            }

            if (knownMovies.isNotEmpty()) {
                TelegramGroupedSection(title = "В каталоге Mauve") {
                    knownMovies.forEachIndexed { idx, movie ->
                        val personalScore = userRatings[movie.kpId]
                        val isWatched = movie.kpId in watchedIds
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    onDismiss()
                                    onSelectMovie(movie)
                                }
                                .padding(horizontal = 14.dp, vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            MoviePosterArtwork(
                                movie = movie,
                                compact = true,
                                modifier = Modifier
                                    .width(42.dp)
                                    .aspectRatio(0.68f)
                                    .clip(RoundedCornerShape(8.dp))
                            )
                            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                Text(
                                    text = movie.title,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = FontWeight.Medium,
                                    color = colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = listOfNotNull(
                                        movie.year.takeIf { it > 0 }?.toString(),
                                        movie.formattedRating.takeIf { it.isNotBlank() }?.let { "КП $it" },
                                        movie.genres.firstOrNull()
                                    ).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textSecondary
                                )
                            }
                            if (personalScore != null) {
                                Text(
                                    text = "★ $personalScore",
                                    style = MaterialTheme.typography.labelMedium,
                                    fontWeight = FontWeight.SemiBold,
                                    color = colors.accent
                                )
                            } else if (isWatched) {
                                Icon(
                                    imageVector = Icons.Rounded.CheckCircle,
                                    contentDescription = "Просмотрено",
                                    tint = colors.accent,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }
                        if (idx < knownMovies.lastIndex) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(start = 68.dp)
                                    .height(0.5.dp)
                                    .background(colors.divider)
                            )
                        }
                    }
                }
            }

            MauvePrimaryButton(
                text = "Найти все фильмы с персоной",
                leadingIcon = Icons.Rounded.Search,
                onClick = {
                    onDismiss()
                    onSearchInCatalog(member.name)
                },
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

private enum class RouletteFilter(val label: String) {
    ALL("Все"),
    FILMS("Фильмы"),
    SERIES("Сериалы"),
    TOP_RATED("8.0+")
}

/**
 * Movie-Night Roulette (#33): spins over pending wishlist movies (or unwatched catalog fallback)
 * with filter chips and haptic feedback so the user picks a movie in 5 seconds.
 */
@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun WishlistRouletteBottomSheet(
    wishlistItems: List<WishlistItem>,
    fallbackCatalog: List<CatalogMovie>,
    onPlayMovie: (CatalogMovie) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val haptic = LocalHapticFeedback.current
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    var selectedFilter by remember { mutableStateOf(RouletteFilter.ALL) }
    var skippedIds by remember { mutableStateOf(emptySet<String>()) }
    var spinNonce by remember { mutableIntStateOf(0) }
    var isSpinning by remember { mutableStateOf(false) }
    var activePick by remember { mutableStateOf<CatalogMovie?>(null) }

    val basePool = remember(wishlistItems, fallbackCatalog) {
        val pendingMatched = wishlistItems
            .filter { !it.isCompleted }
            .mapNotNull { it.matchedMovie }
            .distinctBy { it.kpId }
        if (pendingMatched.size >= 2) pendingMatched else fallbackCatalog
    }
    val usingWishlistPool = remember(wishlistItems) {
        wishlistItems.count { !it.isCompleted && it.matchedMovie != null } >= 2
    }

    val filteredPool = remember(basePool, selectedFilter, skippedIds) {
        basePool.filter { movie ->
            if (movie.kpId in skippedIds) return@filter false
            when (selectedFilter) {
                RouletteFilter.ALL -> true
                RouletteFilter.FILMS -> movie.mediaType == MediaType.FILM
                RouletteFilter.SERIES -> movie.mediaType == MediaType.SERIES
                RouletteFilter.TOP_RATED -> movie.ratingKp >= 8.0
            }
        }
    }

    LaunchedEffect(spinNonce, filteredPool) {
        if (filteredPool.isEmpty()) {
            activePick = null
            isSpinning = false
            return@LaunchedEffect
        }
        if (spinNonce == 0) {
            activePick = filteredPool.first()
            return@LaunchedEffect
        }
        isSpinning = true
        val steps = 12
        var chosen = filteredPool.random(Random)
        for (step in 0 until steps) {
            chosen = filteredPool[Random.nextInt(filteredPool.size)]
            activePick = chosen
            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
            delay(55L + step * 18L)
        }
        isSpinning = false
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "Киновечер-рулетка",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary
                )
                Text(
                    text = if (usingWishlistPool) {
                        "Выбор из вашего списка желаний (${filteredPool.size})"
                    } else {
                        "Выбор из каталога Mauve (${filteredPool.size})"
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }

            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                RouletteFilter.entries.forEach { f ->
                    val sel = f == selectedFilter
                    Surface(
                        onClick = {
                            selectedFilter = f
                            spinNonce++
                        },
                        shape = RoundedCornerShape(10.dp),
                        color = if (sel) colors.accent else colors.surfaceSecondaryButton,
                        border = BorderStroke(1.dp, if (sel) colors.accent else colors.cardBorder)
                    ) {
                        Text(
                            text = f.label,
                            style = MaterialTheme.typography.labelMedium,
                            fontWeight = if (sel) FontWeight.SemiBold else FontWeight.Normal,
                            color = if (sel) colors.onAccent else colors.textSecondary,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            val pick = activePick
            if (pick != null) {
                LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MoviePosterArtwork(
                            movie = pick,
                            compact = true,
                            modifier = Modifier
                                .width(86.dp)
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(12.dp))
                        )
                        Column(
                            modifier = Modifier.weight(1f),
                            verticalArrangement = Arrangement.spacedBy(5.dp)
                        ) {
                            Text(
                                text = if (isSpinning) "Крутим барабан..." else "Выбор на вечер",
                                style = MaterialTheme.typography.labelSmall,
                                color = colors.accent
                            )
                            Text(
                                text = pick.title,
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = listOfNotNull(
                                    pick.formattedRating.takeIf { it.isNotBlank() }?.let { "★ $it" },
                                    pick.year.takeIf { it > 0 }?.toString(),
                                    pick.duration.takeIf { it.isNotBlank() }
                                ).joinToString(" · "),
                                style = MaterialTheme.typography.labelMedium,
                                color = colors.textSecondary
                            )
                            if (pick.genres.isNotEmpty()) {
                                Text(
                                    text = pick.genres.take(3).joinToString(" · "),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                MauvePrimaryButton(
                    text = "Смотреть сейчас",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    enabled = !isSpinning,
                    onClick = {
                        onDismiss()
                        onPlayMovie(pick)
                    },
                    modifier = Modifier.fillMaxWidth()
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MauveSecondaryButton(
                        text = "Крутить ещё",
                        leadingIcon = Icons.Rounded.Casino,
                        enabled = !isSpinning,
                        onClick = { spinNonce++ },
                        modifier = Modifier.weight(1f)
                    )
                    MauveSecondaryButton(
                        text = "Отложить",
                        leadingIcon = Icons.Rounded.SkipNext,
                        enabled = !isSpinning && filteredPool.size > 1,
                        onClick = {
                            skippedIds = skippedIds + pick.kpId
                            spinNonce++
                        },
                        modifier = Modifier.weight(1f)
                    )
                }
            } else {
                Text(
                    text = "Нет подходящих фильмов под выбранный фильтр. Сбросьте фильтр или добавьте фильмы в список.",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
            Spacer(Modifier.height(6.dp))
        }
    }
}

/**
 * Local Mauve Wrapped ("Итоги года", #34): 100% on-device visual summary computed from
 * watchedItems, likedMovies, favoriteMovies, userRatings, and wishlistItems.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MauveWrappedBottomSheet(
    watchedItems: List<WatchedItem>,
    likedMovies: List<CatalogMovie>,
    favoriteMovies: List<CatalogMovie>,
    wishlistItems: List<WishlistItem>,
    userRatings: Map<String, Int>,
    onOpenMovie: (CatalogMovie) -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    val allSignalMovies = remember(watchedItems, likedMovies, favoriteMovies) {
        (watchedItems.map { it.movie } + likedMovies + favoriteMovies).distinctBy { it.kpId }
    }
    val filmsCount = remember(watchedItems) { watchedItems.count { it.movie.mediaType == MediaType.FILM } }
    val seriesCount = remember(watchedItems) { watchedItems.count { it.movie.mediaType == MediaType.SERIES } }
    val topGenres = remember(allSignalMovies) {
        val counts = LinkedHashMap<String, Int>()
        allSignalMovies.forEach { m ->
            m.genres
                .filterNot { it.equals("Фильм", true) || it.equals("Сериал", true) }
                .forEach { g -> counts[g] = (counts[g] ?: 0) + 1 }
        }
        val total = counts.values.sum().coerceAtLeast(1)
        counts.entries
            .sortedByDescending { it.value }
            .take(3)
            .map { (g, c) -> Triple(g, c, c.toFloat() / total.toFloat()) }
    }
    val avgKp = remember(watchedItems) {
        val vals = watchedItems.map { it.movie.ratingKp }.filter { it > 0.0 }
        if (vals.isNotEmpty()) String.format(Locale.US, "%.1f", vals.average()) else "—"
    }
    val avgPersonal = remember(userRatings) {
        if (userRatings.isNotEmpty()) String.format(Locale.US, "%.1f", userRatings.values.average()) else "—"
    }
    val wishlistCompletionPct = remember(wishlistItems) {
        if (wishlistItems.isEmpty()) 0 else (wishlistItems.count { it.isCompleted } * 100 / wishlistItems.size)
    }
    val topFavoriteMovie = remember(allSignalMovies, userRatings) {
        allSignalMovies.maxByOrNull { m ->
            (userRatings[m.kpId]?.toDouble() ?: 0.0) * 10.0 + m.ratingKp
        }
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .verticalScroll(rememberScrollState())
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                Text(
                    text = "MAUVE WRAPPED",
                    style = MaterialTheme.typography.labelSmall,
                    letterSpacing = 1.2.sp,
                    color = colors.accent,
                    fontWeight = FontWeight.SemiBold
                )
                Text(
                    text = "Ваши киноитоги",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WrappedMetricTile(
                    value = "${watchedItems.size}",
                    label = "Просмотрено",
                    modifier = Modifier.weight(1f)
                )
                WrappedMetricTile(
                    value = "$filmsCount / $seriesCount",
                    label = "Фильм / сер.",
                    modifier = Modifier.weight(1f)
                )
                WrappedMetricTile(
                    value = "$wishlistCompletionPct%",
                    label = "Желания",
                    modifier = Modifier.weight(1f)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                WrappedMetricTile(
                    value = avgPersonal,
                    label = "Ваша ср. оценка",
                    modifier = Modifier.weight(1f)
                )
                WrappedMetricTile(
                    value = avgKp,
                    label = "Ср. рейтинг КП",
                    modifier = Modifier.weight(1f)
                )
            }

            if (topGenres.isNotEmpty()) {
                TelegramGroupedSection(title = "Топ-3 жанра") {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        topGenres.forEach { (genre, count, frac) ->
                            Column(verticalArrangement = Arrangement.spacedBy(5.dp)) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.SpaceBetween
                                ) {
                                    Text(
                                        text = genre,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.Medium,
                                        color = colors.textPrimary
                                    )
                                    Text(
                                        text = "$count",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = colors.accent
                                    )
                                }
                                Box(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(6.dp)
                                        .clip(CircleShape)
                                        .background(colors.divider)
                                ) {
                                    Box(
                                        modifier = Modifier
                                            .fillMaxWidth(frac.coerceIn(0.12f, 1f))
                                            .fillMaxHeight()
                                            .clip(CircleShape)
                                            .background(colors.accent)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            if (topFavoriteMovie != null) {
                TelegramGroupedSection(title = "Главный фаворит") {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onDismiss()
                                onOpenMovie(topFavoriteMovie)
                            }
                            .padding(14.dp),
                        horizontalArrangement = Arrangement.spacedBy(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        MoviePosterArtwork(
                            movie = topFavoriteMovie,
                            compact = true,
                            modifier = Modifier
                                .width(56.dp)
                                .aspectRatio(0.68f)
                                .clip(RoundedCornerShape(10.dp))
                        )
                        Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                            Text(
                                text = topFavoriteMovie.title,
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                                color = colors.textPrimary,
                                maxLines = 2,
                                overflow = TextOverflow.Ellipsis
                            )
                            val scoreText = userRatings[topFavoriteMovie.kpId]?.let { "Ваша оценка: $it/10" }
                                ?: "КП ${topFavoriteMovie.formattedRating}"
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Star,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(14.dp)
                                )
                                Text(
                                    text = scoreText,
                                    style = MaterialTheme.typography.labelMedium,
                                    color = colors.accent
                                )
                            }
                        }
                    }
                }
            }

            MauvePrimaryButton(
                text = "Закрыть",
                onClick = onDismiss,
                modifier = Modifier.fillMaxWidth()
            )
            Spacer(Modifier.height(4.dp))
        }
    }
}

@Composable
private fun WrappedMetricTile(
    value: String,
    label: String,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(14.dp),
        color = colors.surface,
        border = BorderStroke(1.dp, colors.cardBorder)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.Bold,
                color = colors.accent,
                maxLines = 1
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textSecondary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
