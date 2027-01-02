package com.example.kinopoisk.ui.screens

import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.windowInsetsTopHeight
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.TextSnippet
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Casino
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.ImageSearch
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.WishlistFilter
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.domain.WishlistTextParser
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.MauveBackdrop
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.components.MauveSwipeTones
import com.example.kinopoisk.ui.components.MauveTelegramSwipeRow
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.TelegramSwipeAction
import com.example.kinopoisk.ui.components.TelegramSwipeGroupState
import com.example.kinopoisk.ui.components.rememberTelegramSwipeGroupState
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun WishlistScreen(
    uiState: KinopoiskUiState,
    isExpandedScreen: Boolean,
    contentPadding: PaddingValues,
    onSelectFilter: (WishlistFilter) -> Unit,
    onQuickAddTitle: (String) -> Unit,
    onImportRawText: (String) -> Unit,
    onImportScreenshot: (Uri) -> Unit,
    onUpdateImportDraft: (String) -> Unit,
    onOpenImportSheet: (Boolean) -> Unit,
    onToggleCompleted: (String) -> Unit,
    onPlayMovie: (CatalogMovie) -> Unit,
    onToggleLiked: (CatalogMovie) -> Unit,
    onRetryMatch: (String) -> Unit,
    onRetryAllUnmatched: () -> Unit,
    onRemoveItem: (String) -> Unit,
    modifier: Modifier = Modifier,
    previewRevealItemId: String? = null
) {
    val colors = CinemaTheme.colors
    var quickInput by remember { mutableStateOf("") }
    var showRouletteSheet by remember { mutableStateOf(false) }
    val swipeGroupState = rememberTelegramSwipeGroupState()
    val likedIds = remember(uiState.likedMovies) { uiState.likedMovies.map { it.kpId }.toSet() }

    val totalCount = uiState.wishlistItems.size
    val completedCount = uiState.wishlistItems.count { it.isCompleted }
    val pendingCount = totalCount - completedCount
    val unmatchedCount = uiState.wishlistItems.count { it.matchedMovie == null && !it.isSearching }
    val progressTarget = if (totalCount > 0) completedCount.toFloat() / totalCount.toFloat() else 0f
    val animatedProgress by animateFloatAsState(
        targetValue = progressTarget,
        label = "wishlist_progress"
    )

    val visibleItems = remember(uiState.wishlistItems, uiState.selectedWishlistFilter) {
        when (uiState.selectedWishlistFilter) {
            WishlistFilter.ALL -> uiState.wishlistItems
            WishlistFilter.PENDING -> uiState.wishlistItems.filter { !it.isCompleted }
            WishlistFilter.COMPLETED -> uiState.wishlistItems.filter { it.isCompleted }
        }
    }

    val photoPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onOpenImportSheet(true)
            onImportScreenshot(uri)
        }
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
                    .widthIn(max = 1040.dp)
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
            // Header + Progress Card
            item(key = "wl_hero", contentType = "wl_hero") {
                WishlistProgressHero(
                    totalCount = totalCount,
                    completedCount = completedCount,
                    pendingCount = pendingCount,
                    unmatchedCount = unmatchedCount,
                    progress = animatedProgress,
                    onImportText = { onOpenImportSheet(true) },
                    onImportScreenshot = {
                        photoPickerLauncher.launch(
                            PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                        )
                    },
                    onOpenRoulette = { showRouletteSheet = true },
                    onRetryAllUnmatched = onRetryAllUnmatched
                )
            }

            // Quick Single-Movie Add Field
            item(key = "wl_quick_add", contentType = "wl_quick_add") {
                Surface(
                    shape = RoundedCornerShape(MauveTokens.RadiusInput),
                    color = colors.surface,
                    border = BorderStroke(
                        1.dp,
                        if (quickInput.isNotBlank()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = null,
                            tint = colors.accent,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Box(
                            modifier = Modifier.weight(1f),
                            contentAlignment = Alignment.CenterStart
                        ) {
                            if (quickInput.isEmpty()) {
                                Text(
                                    text = "Добавить фильм и найти...",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = colors.textMuted,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                            BasicTextField(
                                value = quickInput,
                                onValueChange = { quickInput = it },
                                singleLine = true,
                                textStyle = MaterialTheme.typography.bodyLarge.copy(color = colors.textPrimary),
                                cursorBrush = SolidColor(colors.accent),
                                keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                                keyboardActions = KeyboardActions(
                                    onDone = {
                                        if (quickInput.isNotBlank()) {
                                            onQuickAddTitle(quickInput)
                                            quickInput = ""
                                        }
                                    }
                                ),
                                modifier = Modifier.fillMaxWidth()
                            )
                        }
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(10.dp))
                                .background(
                                    if (quickInput.isNotBlank()) colors.accent else colors.surfaceSecondaryButton
                                )
                                .clickable(enabled = quickInput.isNotBlank()) {
                                    onQuickAddTitle(quickInput)
                                    quickInput = ""
                                }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "Найти",
                                style = MaterialTheme.typography.labelLarge,
                                color = if (quickInput.isNotBlank()) colors.onAccent else colors.textMuted
                            )
                        }
                    }
                }
            }

            // Filter Row
            item(key = "wl_filters", contentType = "wl_filters") {
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(
                        items = WishlistFilter.entries,
                        key = { it.name },
                        contentType = { "wl_filter" }
                    ) { filter ->
                        val selected = uiState.selectedWishlistFilter == filter
                        val count = when (filter) {
                            WishlistFilter.ALL -> totalCount
                            WishlistFilter.PENDING -> pendingCount
                            WishlistFilter.COMPLETED -> completedCount
                        }
                        val shape = RoundedCornerShape(11.dp)
                        Box(
                            modifier = Modifier
                                .clip(shape)
                                .background(if (selected) colors.accent else colors.surface)
                                .border(
                                    1.dp,
                                    if (selected) colors.accent else colors.cardBorder,
                                    shape
                                )
                                .clickable { onSelectFilter(filter) }
                                .padding(horizontal = 14.dp, vertical = 8.dp)
                        ) {
                            Text(
                                text = "${filter.label} · $count",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
                                color = if (selected) colors.onAccent else colors.textSecondary
                            )
                        }
                    }
                }
            }

            // Empty State or Single Inset Grouped Checklist Container
            if (visibleItems.isEmpty()) {
                item(key = "wl_empty", contentType = "wl_empty") {
                    LiquidGlassCard(modifier = Modifier.fillMaxWidth()) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.spacedBy(6.dp)
                        ) {
                            Text(
                                text = if (totalCount == 0) {
                                    "Список желаний пуст"
                                } else {
                                    "В этой категории пусто"
                                },
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            Text(
                                text = "Вставьте список текстом или загрузите скриншот из заметок — фильмы найдутся автоматически.",
                                style = MaterialTheme.typography.bodySmall,
                                color = colors.textSecondary
                            )
                        }
                    }
                }
            } else {
                itemsIndexed(
                    items = visibleItems,
                    key = { _, item -> "wl_row_${item.id}" },
                    contentType = { _, _ -> "wl_row" }
                ) { _, item ->
                    val isLiked = item.matchedMovie?.kpId?.let { it in likedIds } == true
                    LiquidGlassCard(
                        shape = RoundedCornerShape(MauveTokens.RadiusCard),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        WishlistMovieRow(
                            item = item,
                            isLiked = isLiked,
                            swipeGroupState = swipeGroupState,
                            initialRevealTrailing = previewRevealItemId == item.id,
                            onToggleCompleted = { onToggleCompleted(item.id) },
                            onPlay = { item.matchedMovie?.let(onPlayMovie) },
                            onToggleLiked = { item.matchedMovie?.let(onToggleLiked) },
                            onRetryMatch = { onRetryMatch(item.id) },
                            onRemove = { onRemoveItem(item.id) },
                            showDivider = false
                        )
                    }
                }

                item(key = "wl_swipe_hint", contentType = "wl_swipe_hint") {
                    Text(
                        text = "Свайп вправо — отметить · свайп влево — действия",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textMuted,
                        modifier = Modifier.padding(horizontal = 6.dp)
                    )
                }
            }
        }
        }
    }

    if (uiState.isImportWishlistSheetOpen) {
        ImportWishlistBottomSheet(
            draftText = uiState.importWishlistDraft,
            isRecognizingScreenshot = uiState.isRecognizingScreenshot,
            ocrError = uiState.screenshotOcrError,
            onDraftChange = onUpdateImportDraft,
            onPickScreenshot = {
                photoPickerLauncher.launch(
                    PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)
                )
            },
            onConfirmImport = {
                onImportRawText(uiState.importWishlistDraft)
            },
            onDismiss = { onOpenImportSheet(false) }
        )
    }
    if (showRouletteSheet) {
        WishlistRouletteBottomSheet(
            wishlistItems = uiState.wishlistItems,
            fallbackCatalog = uiState.allCatalogMovies,
            onPlayMovie = onPlayMovie,
            onDismiss = { showRouletteSheet = false }
        )
    }
}

@Composable
private fun WishlistProgressHero(
    totalCount: Int,
    completedCount: Int,
    pendingCount: Int,
    unmatchedCount: Int,
    progress: Float,
    onImportText: () -> Unit,
    onImportScreenshot: () -> Unit,
    onOpenRoulette: () -> Unit,
    onRetryAllUnmatched: () -> Unit
) {
    val colors = CinemaTheme.colors
    val percent = (progress * 100f).roundToInt()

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
                Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(
                        text = "Список желаний",
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "$completedCount из $totalCount просмотрено · осталось $pendingCount",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                Text(
                    text = "$percent%",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.accent
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(5.dp)
                    .clip(CircleShape)
                    .background(colors.divider)
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(progress.coerceIn(0f, 1f))
                        .fillMaxHeight()
                        .clip(CircleShape)
                        .background(colors.accent)
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MauvePrimaryButton(
                    text = "Текст",
                    leadingIcon = Icons.AutoMirrored.Rounded.TextSnippet,
                    onClick = onImportText,
                    height = 44.dp,
                    modifier = Modifier.weight(1f)
                )
                MauveSecondaryButton(
                    text = "Скриншот",
                    leadingIcon = Icons.Rounded.ImageSearch,
                    onClick = onImportScreenshot,
                    height = 44.dp,
                    modifier = Modifier.weight(1f)
                )
                MauveSecondaryButton(
                    text = "Рулетка",
                    leadingIcon = Icons.Rounded.Casino,
                    onClick = onOpenRoulette,
                    height = 44.dp,
                    modifier = Modifier.weight(1f)
                )
            }

            if (unmatchedCount > 0) {
                MauveSecondaryButton(
                    text = "Повторить поиск для ненайденных ($unmatchedCount)",
                    leadingIcon = Icons.Rounded.Refresh,
                    onClick = onRetryAllUnmatched,
                    height = 40.dp,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }
    }
}

@Composable
private fun WishlistMovieRow(
    item: WishlistItem,
    isLiked: Boolean,
    swipeGroupState: TelegramSwipeGroupState,
    initialRevealTrailing: Boolean,
    onToggleCompleted: () -> Unit,
    onPlay: () -> Unit,
    onToggleLiked: () -> Unit,
    onRetryMatch: () -> Unit,
    onRemove: () -> Unit,
    showDivider: Boolean
) {
    val colors = CinemaTheme.colors
    val movie = item.matchedMovie

    val leadingAction = TelegramSwipeAction(
        label = if (item.isCompleted) "Вернуть" else "Готово",
        icon = if (item.isCompleted) Icons.Rounded.Replay else Icons.Rounded.CheckCircle,
        backgroundColor = MauveSwipeTones.accentBg(colors),
        contentColor = MauveSwipeTones.accentFg(colors),
        onClick = onToggleCompleted
    )

    val trailingActions = buildList {
        if (movie != null) {
            add(
                TelegramSwipeAction(
                    label = "Смотреть",
                    icon = Icons.Rounded.PlayArrow,
                    backgroundColor = MauveSwipeTones.primaryBg(colors),
                    contentColor = MauveSwipeTones.primaryFg(colors),
                    onClick = onPlay
                )
            )
            add(
                TelegramSwipeAction(
                    label = if (isLiked) "Убрать" else "Лайк",
                    icon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                    backgroundColor = MauveSwipeTones.secondaryBg(colors),
                    contentColor = MauveSwipeTones.secondaryFg(colors),
                    onClick = onToggleLiked
                )
            )
        } else {
            add(
                TelegramSwipeAction(
                    label = "Найти",
                    icon = Icons.Rounded.Search,
                    backgroundColor = MauveSwipeTones.primaryBg(colors),
                    contentColor = MauveSwipeTones.primaryFg(colors),
                    onClick = onRetryMatch
                )
            )
        }
        add(
            TelegramSwipeAction(
                label = "Удалить",
                icon = Icons.Rounded.DeleteOutline,
                backgroundColor = MauveSwipeTones.destructiveBg(colors),
                contentColor = MauveSwipeTones.destructiveFg(colors),
                onClick = onRemove
            )
        )
    }

    MauveTelegramSwipeRow(
        itemKey = item.id,
        leadingAction = leadingAction,
        trailingActions = trailingActions,
        groupState = swipeGroupState,
        enableFullSwipeTrailing = true,
        initialRevealTrailing = initialRevealTrailing,
        showDivider = showDivider,
        dividerStartPadding = 102.dp,
        onClick = { if (movie != null) onPlay() else onRetryMatch() }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 11.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Native monochrome checkmark toggle
            Box(
                modifier = Modifier
                    .size(24.dp)
                    .clip(CircleShape)
                    .background(if (item.isCompleted) colors.accent else Color.Transparent)
                    .border(
                        width = 1.5.dp,
                        color = if (item.isCompleted) colors.accent else colors.textMuted,
                        shape = CircleShape
                    )
                    .clickable(onClick = onToggleCompleted),
                contentAlignment = Alignment.Center
            ) {
                if (item.isCompleted) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Просмотрено",
                        tint = colors.onAccent,
                        modifier = Modifier.size(15.dp)
                    )
                }
            }

            Box(
                modifier = Modifier
                    .size(width = 40.dp, height = 54.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(colors.surfaceSecondaryButton),
                contentAlignment = Alignment.Center
            ) {
                if (movie != null) {
                    MoviePosterArtwork(
                        movie = movie,
                        compact = true,
                        modifier = Modifier.fillMaxSize()
                    )
                } else if (item.isSearching) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(16.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.LocalMovies,
                        contentDescription = null,
                        tint = colors.textMuted,
                        modifier = Modifier.size(17.dp)
                    )
                }
            }

            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(
                    text = item.displayTitle,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Medium,
                    color = if (item.isCompleted) colors.textMuted else colors.textPrimary,
                    textDecoration = if (item.isCompleted) TextDecoration.LineThrough else TextDecoration.None,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )

                val statusLine = when {
                    movie != null -> listOfNotNull(
                        movie.formattedRating.takeIf { it.isNotBlank() },
                        movie.year.takeIf { it > 0 }?.toString(),
                        movie.genres.firstOrNull() ?: movie.mediaTypeLabel
                    ).joinToString(" · ")

                    item.isSearching -> "Ищем в каталоге..."
                    else -> "Не найдено · нажмите для повтора"
                }

                Text(
                    text = statusLine,
                    style = MaterialTheme.typography.bodySmall,
                    color = if (item.isSearching) colors.accent else colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (movie != null) {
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
            } else if (!item.isSearching) {
                IconButton(
                    onClick = onRetryMatch,
                    modifier = Modifier.size(32.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Найти фильм",
                        tint = colors.accent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun ImportWishlistBottomSheet(
    draftText: String,
    isRecognizingScreenshot: Boolean,
    ocrError: String?,
    onDraftChange: (String) -> Unit,
    onPickScreenshot: () -> Unit,
    onConfirmImport: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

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
        ImportWishlistSheetContent(
            draftText = draftText,
            isRecognizingScreenshot = isRecognizingScreenshot,
            ocrError = ocrError,
            onDraftChange = onDraftChange,
            onPickScreenshot = onPickScreenshot,
            onConfirmImport = onConfirmImport,
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .imePadding()
                .padding(horizontal = MauveTokens.ScreenHorizontalPadding, vertical = 10.dp)
        )
    }
}

@Composable
fun ImportWishlistSheetContent(
    draftText: String,
    isRecognizingScreenshot: Boolean,
    ocrError: String?,
    onDraftChange: (String) -> Unit,
    onPickScreenshot: () -> Unit,
    onConfirmImport: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    val parsedTitles = remember(draftText) { WishlistTextParser.parseEntries(draftText) }

    Column(
        modifier = modifier.verticalScroll(rememberScrollState()),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        Column(verticalArrangement = Arrangement.spacedBy(3.dp)) {
            Text(
                text = "Импорт списка",
                style = MaterialTheme.typography.titleLarge,
                fontWeight = FontWeight.SemiBold,
                color = colors.textPrimary
            )
            Text(
                text = "Вставьте названия построчно или выберите скриншот — фильмы найдутся автоматически.",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        // Screenshot Picker Secondary Glass Button
        LiquidGlassCard(
            onClick = { if (!isRecognizingScreenshot) onPickScreenshot() },
            containerColor = colors.surfaceSecondaryButton,
            borderBrush = SolidColor(colors.secondaryBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (isRecognizingScreenshot) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        strokeWidth = 2.dp,
                        modifier = Modifier.size(18.dp)
                    )
                } else {
                    Icon(
                        imageVector = Icons.Rounded.ImageSearch,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(20.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = if (isRecognizingScreenshot) {
                            "Распознаём скриншот..."
                        } else {
                            "Выбрать скриншот из галереи"
                        },
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Русский и английский текст, тёмные и светлые скриншоты",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }
            }
        }

        AnimatedVisibility(
            visible = ocrError != null,
            enter = fadeIn(),
            exit = fadeOut()
        ) {
            Text(
                text = ocrError.orEmpty(),
                style = MaterialTheme.typography.bodySmall,
                color = colors.accent,
                modifier = Modifier.padding(horizontal = 4.dp)
            )
        }

        // Multi-line Text Area
        Surface(
            shape = RoundedCornerShape(MauveTokens.RadiusCard),
            color = colors.surface,
            border = BorderStroke(
                1.dp,
                if (draftText.isNotBlank()) colors.accent.copy(alpha = 0.45f) else colors.cardBorder
            ),
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 136.dp, max = 230.dp)
        ) {
            Box(modifier = Modifier.padding(14.dp)) {
                if (draftText.isEmpty()) {
                    Text(
                        text = "1. Интерстеллар\n2. Начало\n3. Бойцовский клуб\n4. Во все тяжкие",
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textMuted
                    )
                }
                BasicTextField(
                    value = draftText,
                    onValueChange = onDraftChange,
                    textStyle = MaterialTheme.typography.bodyMedium.copy(color = colors.textPrimary),
                    cursorBrush = SolidColor(colors.accent),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        }

        if (parsedTitles.isNotEmpty()) {
            Text(
                text = "Распознано фильмов: ${parsedTitles.size}",
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        MauvePrimaryButton(
            text = if (parsedTitles.isNotEmpty()) {
                "Добавить (${parsedTitles.size}) и найти"
            } else {
                "Вставьте список или выберите скриншот"
            },
            enabled = parsedTitles.isNotEmpty() && !isRecognizingScreenshot,
            onClick = onConfirmImport,
            modifier = Modifier.fillMaxWidth()
        )
    }
}
