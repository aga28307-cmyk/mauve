package com.example.kinopoisk.ui

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.displayCutout
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.union
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.MenuOpen
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Checklist
import androidx.compose.material.icons.rounded.LocalMovies
import androidx.compose.material.icons.rounded.Menu
import androidx.compose.material.icons.rounded.Palette
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.adaptive.currentWindowAdaptiveInfoV2
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Devices
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.ui.NavDisplay
import androidx.window.core.layout.WindowSizeClass
import com.example.kinopoisk.data.AiAdvisorResult
import com.example.kinopoisk.data.AiModelOption
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.CuratedKinopoiskCatalog
import com.example.kinopoisk.data.DetectedPlayerTrack
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.PlaybackSpeed
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.PlayerSettingsState
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.RecommendedMovie
import com.example.kinopoisk.data.VideoQuality
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.ui.components.CinemaMiniPlayer
import com.example.kinopoisk.ui.components.CinemaSideDrawerContent
import com.example.kinopoisk.ui.components.KinoLogoMark
import com.example.kinopoisk.ui.components.LocalWinterModeEnabled
import com.example.kinopoisk.ui.components.WinterSnowfallOverlay
import com.example.kinopoisk.ui.screens.AccountAuthBottomSheet
import com.example.kinopoisk.ui.screens.AiMovieAdvisorBottomSheet
import com.example.kinopoisk.ui.screens.AiMovieAdvisorContent
import com.example.kinopoisk.ui.screens.AppSettingsBottomSheet
import com.example.kinopoisk.IncomingMediaAction
import com.example.kinopoisk.IncomingMediaIntentBus
import com.example.kinopoisk.findMainActivity
import com.example.kinopoisk.ui.screens.AppUpdateBanner
import com.example.kinopoisk.ui.screens.AppUpdateBottomSheet
import com.example.kinopoisk.ui.screens.AppUpdatePromptDialog
import com.example.kinopoisk.ui.screens.BookmarksScreen
import com.example.kinopoisk.ui.screens.CatalogScreen
import com.example.kinopoisk.ui.screens.DownloadsScreen
import com.example.kinopoisk.ui.screens.HandoffBottomSheet
import com.example.kinopoisk.ui.screens.MovieDetailScreen
import com.example.kinopoisk.ui.screens.PlayerScreen
import com.example.kinopoisk.ui.screens.RecommendationOnboardingContent
import com.example.kinopoisk.ui.screens.RecommendationOnboardingDialog
import com.example.kinopoisk.ui.screens.ThemeAppearanceBottomSheet
import com.example.kinopoisk.ui.screens.ThemeAppearanceContent
import com.example.kinopoisk.ui.screens.WatchedScreen
import com.example.kinopoisk.ui.screens.WishlistScreen
import com.example.kinopoisk.ui.state.KinopoiskUiState
import com.example.kinopoisk.ui.state.KinopoiskViewModel
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppBackgroundTint
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.KinopoiskTheme
import com.example.kinopoisk.ui.theme.LocalPerformanceTier
import com.example.kinopoisk.ui.theme.MauveTokens
import com.example.kinopoisk.ui.theme.rememberResolvedPerformanceTier
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable

@Serializable
data object CatalogDestination : NavKey

@Serializable
data object WishlistDestination : NavKey

@Serializable
data object WatchedDestination : NavKey

@Serializable
data object BookmarksDestination : NavKey

@Serializable
data object DownloadsDestination : NavKey

@Serializable
data class MovieDetailDestination(val kpId: String) : NavKey

@Serializable
data class PlayerDestination(val kpId: String) : NavKey

@Composable
fun KinopoiskApp(
    viewModel: KinopoiskViewModel = viewModel()
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()

    val performanceTier = rememberResolvedPerformanceTier(uiState.performanceProfile)

    KinopoiskTheme(
        themePreset = uiState.themePreset,
        accentColor = uiState.accentColor,
        backgroundTint = uiState.backgroundTint
    ) {
        CompositionLocalProvider(
            LocalWinterModeEnabled provides uiState.isWinterModeEnabled,
            LocalPerformanceTier provides performanceTier
        ) {
        val colors = CinemaTheme.colors
        val backStack = rememberNavBackStack(CatalogDestination)
        val activeDestination = backStack.lastOrNull() ?: CatalogDestination

        val adaptiveInfo = currentWindowAdaptiveInfoV2()
        val isExpandedScreen = adaptiveInfo.windowSizeClass.isWidthAtLeastBreakpoint(
            WindowSizeClass.WIDTH_DP_MEDIUM_LOWER_BOUND
        )

        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        var isTabletSidebarExpanded by remember { mutableStateOf(false) }
        val scope = rememberCoroutineScope()
        val appContext = LocalContext.current
        val mainActivity = remember(appContext) { appContext.findMainActivity() }

        // SAF Launchers for Portable JSON/CSV Backup & Restore (#11)
        val exportJsonLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("application/json")
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val json = viewModel.exportLibraryBackupJson()
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(json.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(appContext, "Бэкап Mauve (JSON) сохранён", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(appContext, "Не удалось сохранить JSON", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val exportCsvLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.CreateDocument("text/csv")
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val csv = viewModel.exportLibraryCsv()
                    appContext.contentResolver.openOutputStream(uri)?.use { out ->
                        out.write(csv.toByteArray(Charsets.UTF_8))
                    }
                    Toast.makeText(appContext, "Таблица Mauve (CSV) сохранена", Toast.LENGTH_SHORT).show()
                }.onFailure {
                    Toast.makeText(appContext, "Не удалось сохранить CSV", Toast.LENGTH_SHORT).show()
                }
            }
        }
        val importJsonLauncher = rememberLauncherForActivityResult(
            ActivityResultContracts.OpenDocument()
        ) { uri ->
            if (uri != null) {
                runCatching {
                    val raw = appContext.contentResolver.openInputStream(uri)?.use {
                        it.bufferedReader(Charsets.UTF_8).readText()
                    }.orEmpty()
                    if (raw.isNotBlank()) viewModel.importLibraryBackupJson(raw)
                }.onFailure {
                    Toast.makeText(appContext, "Не удалось прочитать файл бэкапа", Toast.LENGTH_SHORT).show()
                }
            }
        }

        // Apply FLAG_SECURE when Incognito Mode is active (#87 / #88)
        LaunchedEffect(uiState.isIncognitoMode, mainActivity) {
            mainActivity?.setScreenPrivacyFlag(uiState.isIncognitoMode)
        }

        // Show Toast feedback when backup import finishes
        LaunchedEffect(uiState.backupStatusMessage) {
            val msg = uiState.backupStatusMessage ?: return@LaunchedEffect
            Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
            viewModel.clearBackupStatusMessage()
        }

        // Show Toast feedback for LAN Handoff when sheet is closed
        LaunchedEffect(uiState.handoffStatusMessage, uiState.isHandoffSheetOpen) {
            val msg = uiState.handoffStatusMessage ?: return@LaunchedEffect
            if (!uiState.isHandoffSheetOpen) {
                Toast.makeText(appContext, msg, Toast.LENGTH_LONG).show()
                viewModel.clearHandoffStatus()
            }
        }

        // Update dynamic launcher App Shortcuts ("Продолжить: <Название>", #4)
        LaunchedEffect(uiState.unfinishedMovies, uiState.recentlyWatched, mainActivity) {
            val shortcutItems = (uiState.unfinishedMovies.map { it.first } + uiState.recentlyWatched)
                .distinctBy { it.kpId }
                .take(3)
                .map { it.kpId to it.title }
            mainActivity?.updateContinueWatchingShortcuts(shortcutItems)
        }

        fun openDrawer() {
            if (isExpandedScreen) {
                isTabletSidebarExpanded = !isTabletSidebarExpanded
            } else {
                scope.launch { drawerState.open() }
            }
        }

        fun closeDrawer() {
            if (isExpandedScreen) {
                isTabletSidebarExpanded = false
            } else {
                scope.launch { drawerState.close() }
            }
        }

        fun navigateToTopLevel(destination: NavKey) {
            if (backStack.lastOrNull() is PlayerDestination) {
                viewModel.minimizePlayer()
                backStack.removeLastOrNull()
            }
            if (backStack.lastOrNull() == destination) return
            when (destination) {
                CatalogDestination -> {
                    while (backStack.size > 1) {
                        backStack.removeLastOrNull()
                    }
                }
                else -> {
                    if (backStack.contains(destination)) {
                        while (backStack.size > 1 && backStack.lastOrNull() != destination) {
                            backStack.removeLastOrNull()
                        }
                    } else {
                        backStack.add(destination)
                    }
                }
            }
        }

        fun openMovieDetail(movie: CatalogMovie) {
            viewModel.loadMovieDetails(movie.kpId)
            val detailKey = MovieDetailDestination(movie.kpId)
            val current = backStack.lastOrNull()
            if (current is MovieDetailDestination && current.kpId == movie.kpId) return
            if (current is PlayerDestination) {
                viewModel.minimizePlayer()
                backStack.removeLastOrNull()
            }
            backStack.add(detailKey)
        }

        fun openMovieInPlayer(movie: CatalogMovie, resumeImmediately: Boolean = false) {
            viewModel.playMovie(movie, resumeImmediately = resumeImmediately)
            val playerKey = PlayerDestination(movie.kpId)
            val current = backStack.lastOrNull()
            if (current is PlayerDestination) {
                if (current.kpId != movie.kpId) {
                    backStack.removeLastOrNull()
                    backStack.add(playerKey)
                }
            } else {
                backStack.add(playerKey)
            }
        }

        fun minimizeCurrentPlayer() {
            viewModel.minimizePlayer()
            if (backStack.lastOrNull() is PlayerDestination) {
                backStack.removeLastOrNull()
            }
        }

        // Handle incoming mauve:// Deep Links and Android Share Sheet links (#2 / #4)
        val pendingIncomingAction by IncomingMediaIntentBus.pending.collectAsStateWithLifecycle()
        LaunchedEffect(pendingIncomingAction) {
            val action = pendingIncomingAction ?: return@LaunchedEffect
            IncomingMediaIntentBus.consume()
            when (action) {
                is IncomingMediaAction.WatchKpId -> {
                    openMovieInPlayer(viewModel.resolveMovieById(action.kpId), resumeImmediately = true)
                }
                is IncomingMediaAction.OpenDetailKpId -> {
                    openMovieDetail(viewModel.resolveMovieById(action.kpId))
                }
                is IncomingMediaAction.SearchQuery -> {
                    navigateToTopLevel(CatalogDestination)
                    viewModel.onCatalogSearchQueryChanged(action.query)
                }
            }
        }

        fun closeCurrentPlayer() {
            viewModel.closePlayerWithoutMiniPlayer()
            if (backStack.lastOrNull() is PlayerDestination) {
                backStack.removeLastOrNull()
            }
        }

        // Never leave a floating mini-player visible when user swipes out / backgrounds the app
        val lifecycleOwner = LocalLifecycleOwner.current
        DisposableEffect(lifecycleOwner) {
            val observer = LifecycleEventObserver { _, event ->
                if (event == Lifecycle.Event.ON_STOP) {
                    viewModel.dismissMiniPlayerIfVisible()
                }
            }
            lifecycleOwner.lifecycle.addObserver(observer)
            onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
        }

        // LIFO BackHandler order: drawer and fullscreen handlers are registered inside/after NavDisplay
        val shellContent: @Composable () -> Unit = {
            KinopoiskShell(
                uiState = uiState,
                activeDestination = activeDestination,
                isExpandedScreen = isExpandedScreen,
                isTabletSidebarExpanded = isTabletSidebarExpanded,
                onToggleTabletSidebar = { isTabletSidebarExpanded = !isTabletSidebarExpanded },
                onSelectDestination = { destination ->
                    if (destination is PlayerDestination) {
                        uiState.activePlayerMovie?.let { openMovieInPlayer(it, resumeImmediately = true) }
                    } else {
                        navigateToTopLevel(destination)
                    }
                },
                onExpandMiniPlayer = {
                    uiState.activePlayerMovie?.let { openMovieInPlayer(it, resumeImmediately = false) }
                },
                onResumeMiniPlayer = {
                    uiState.activePlayerMovie?.let { openMovieInPlayer(it, resumeImmediately = true) }
                },
                onCloseMiniPlayer = viewModel::closeMiniPlayer,
                onOpenAccountSheet = { viewModel.setAccountSheetOpen(true) },
                onOpenUpdateSheet = { viewModel.setUpdateSheetOpen(true) },
                onDismissUpdateBanner = viewModel::dismissUpdateBanner,
                onOpenAppearanceSettings = { viewModel.setAppearanceSheetOpen(true) },
                onOpenAppSettings = { viewModel.setAppSettingsSheetOpen(true) },
                onOpenAiAdvisor = { viewModel.setAiAdvisorOpen(true) },
                onOpenFavorites = { navigateToTopLevel(BookmarksDestination) },
                onOpenWishlistImport = {
                    navigateToTopLevel(WishlistDestination)
                    viewModel.setImportWishlistSheetOpen(true)
                },
                onPlayRandomMovie = {
                    viewModel.pickRandomUnwatchedMovie()?.let { openMovieInPlayer(it) }
                },
                content = { contentPadding ->
                    NavDisplay(
                        backStack = backStack,
                        onBack = {
                            if (backStack.lastOrNull() is PlayerDestination) {
                                if (uiState.isPlayerFullscreen) {
                                    viewModel.setPlayerFullscreen(false)
                                } else {
                                    closeCurrentPlayer()
                                }
                            } else if (backStack.size > 1) {
                                backStack.removeLastOrNull()
                            }
                        },
                        entryProvider = { key ->
                            when (key) {
                                CatalogDestination -> NavEntry(key) {
                                    CatalogScreen(
                                        uiState = uiState,
                                        isExpandedScreen = isExpandedScreen,
                                        contentPadding = contentPadding,
                                        onOpenDrawer = ::openDrawer,
                                        onOpenAppearanceSettings = {
                                            viewModel.setAppearanceSheetOpen(true)
                                        },
                                        onOpenAiAdvisor = { viewModel.setAiAdvisorOpen(true) },
                                        onSelectRecommendationBasis = viewModel::setRecommendationBasis,
                                        onRefreshRecommendations = {
                                            viewModel.refreshLiveRecommendations(forceRotate = true)
                                        },
                                        onSearchQueryChange = viewModel::onCatalogSearchQueryChanged,
                                        onSelectFilter = viewModel::selectCatalogFilter,
                                        onPlayMovie = ::openMovieDetail,
                                        onResumeMovie = { openMovieInPlayer(it, resumeImmediately = true) },
                                        onToggleFavoriteMovie = viewModel::toggleFavoriteMovie,
                                        onToggleLikedMovie = viewModel::toggleLikedMovie
                                    )
                                }

                                WishlistDestination -> NavEntry(key) {
                                    WishlistScreen(
                                        uiState = uiState,
                                        isExpandedScreen = isExpandedScreen,
                                        contentPadding = contentPadding,
                                        onSelectFilter = viewModel::selectWishlistFilter,
                                        onQuickAddTitle = viewModel::addSingleWishlistTitle,
                                        onImportRawText = viewModel::importWishlistFromRawText,
                                        onImportScreenshot = viewModel::recognizeWishlistScreenshot,
                                        onUpdateImportDraft = viewModel::updateImportWishlistDraft,
                                        onOpenImportSheet = viewModel::setImportWishlistSheetOpen,
                                        onToggleCompleted = viewModel::toggleWishlistCompleted,
                                        onPlayMovie = ::openMovieDetail,
                                        onToggleLiked = viewModel::toggleLikedMovie,
                                        onRetryMatch = viewModel::retryWishlistMatch,
                                        onRetryAllUnmatched = viewModel::retryAllUnmatchedWishlistItems,
                                        onRemoveItem = viewModel::removeWishlistItem
                                    )
                                }

                                WatchedDestination -> NavEntry(key) {
                                    WatchedScreen(
                                        uiState = uiState,
                                        isExpandedScreen = isExpandedScreen,
                                        contentPadding = contentPadding,
                                        onPlayMovie = ::openMovieDetail,
                                        onMarkAsWatched = viewModel::markMovieAsWatched,
                                        onToggleLiked = viewModel::toggleLikedMovie,
                                        onToggleWishlist = viewModel::toggleMovieInWishlist,
                                        onRemoveWatched = viewModel::removeWatchedMovie
                                    )
                                }

                                BookmarksDestination -> NavEntry(key) {
                                    BookmarksScreen(
                                        uiState = uiState,
                                        isExpandedScreen = isExpandedScreen,
                                        contentPadding = contentPadding,
                                        onOpenDrawer = ::openDrawer,
                                        onPlayMovie = ::openMovieDetail,
                                        onToggleFavorite = viewModel::toggleFavoriteMovie,
                                        onToggleWishlist = viewModel::toggleMovieInWishlist,
                                        onMarkAsWatched = viewModel::markMovieAsWatched,
                                        onCreateCollection = { name, emoji -> viewModel.createCollection(name, emoji) },
                                        onDeleteCollection = viewModel::deleteCollection
                                    )
                                }

                                DownloadsDestination -> NavEntry(key) {
                                    DownloadsScreen(
                                        downloads = uiState.offlineDownloads,
                                        showMenuButton = !isExpandedScreen,
                                        onOpenDrawer = ::openDrawer,
                                        onPlayOffline = { item ->
                                            viewModel.playOfflineDownload(item)
                                            backStack.add(PlayerDestination(item.kpId))
                                        },
                                        onCancelDownload = viewModel::cancelMovieDownload,
                                        onDeleteDownload = viewModel::deleteMovieDownload
                                    )
                                }

                                is MovieDetailDestination -> NavEntry(key) {
                                    val movie = viewModel.resolveMovieById(key.kpId)
                                    val related = viewModel.getRelatedMovies(movie)
                                    val isFavorite = uiState.favoriteMovies.any { it.kpId == movie.kpId }
                                    val isLiked = uiState.likedMovies.any { it.kpId == movie.kpId }
                                    val isWatched = uiState.watchedItems.any { it.movie.kpId == movie.kpId }
                                    val isInWishlist = uiState.wishlistItems.any {
                                        it.matchedMovie?.kpId == movie.kpId ||
                                            it.rawTitle.equals(movie.title, ignoreCase = true)
                                    }
                                    val savedProgress = uiState.playbackProgressMap[movie.kpId]
                                    val matchPercent = viewModel.computeMovieMatchPercent(movie)

                                    MovieDetailScreen(
                                        movie = movie,
                                        relatedMovies = related,
                                        matchPercent = matchPercent,
                                        isLoadingDetails = movie.kpId in uiState.loadingDetailMovieIds,
                                        isFavorite = isFavorite,
                                        isLiked = isLiked,
                                        isWatched = isWatched,
                                        isInWishlist = isInWishlist,
                                        userRating = uiState.userRatings[movie.kpId],
                                        savedProgress = savedProgress,
                                        isExpandedScreen = isExpandedScreen,
                                        allCatalogMovies = uiState.allCatalogMovies,
                                        watchedIds = uiState.watchedItems.mapTo(HashSet()) { it.movie.kpId },
                                        userRatings = uiState.userRatings,
                                        seriesProgress = uiState.seriesProgressMap[movie.kpId],
                                        timecodeNotes = uiState.timecodeNotesMap[movie.kpId].orEmpty(),
                                        collections = uiState.collections,
                                        onLoadDetails = { viewModel.loadMovieDetails(movie.kpId) },
                                        onBack = {
                                            if (backStack.size > 1) backStack.removeLastOrNull()
                                        },
                                        onWatchNow = { resume ->
                                            openMovieInPlayer(movie, resumeImmediately = resume)
                                        },
                                        onToggleFavorite = { viewModel.toggleFavoriteMovie(movie) },
                                        onToggleLiked = { viewModel.toggleLikedMovie(movie) },
                                        onToggleWatched = { viewModel.toggleMovieWatched(movie) },
                                        onToggleWishlist = { viewModel.toggleMovieInWishlist(movie) },
                                        onSetUserRating = { score -> viewModel.setUserRating(movie, score) },
                                        onToggleSeriesEpisode = { s, e -> viewModel.toggleSeriesEpisode(movie.kpId, s, e) },
                                        onMarkNextSeriesEpisode = { viewModel.markNextSeriesEpisodeWatched(movie.kpId) },
                                        onSelectSeriesSeason = { s -> viewModel.selectSeriesSeason(movie.kpId, s) },
                                        onAddSeriesSeason = { viewModel.addSeriesSeason(movie.kpId) },
                                        onAddSeriesEpisodeSlot = { viewModel.addSeriesEpisodeSlot(movie.kpId) },
                                        onAddTimecodeNote = { sec, text, spoiler ->
                                            viewModel.addTimecodeNote(movie.kpId, sec, text, spoiler)
                                        },
                                        onDeleteTimecodeNote = { id -> viewModel.deleteTimecodeNote(movie.kpId, id) },
                                        onJumpToTimecode = { sec ->
                                            viewModel.openMovieAtTimecode(movie, sec)
                                            val playerKey = PlayerDestination(movie.kpId)
                                            if (backStack.lastOrNull() !is PlayerDestination) {
                                                backStack.add(playerKey)
                                            }
                                        },
                                        onToggleMovieCollection = { colId ->
                                            viewModel.toggleMovieInCollection(colId, movie.kpId)
                                        },
                                        onCreateMovieCollection = { name, emoji ->
                                            viewModel.createCollection(name, emoji, initialKpId = movie.kpId)
                                        },
                                        onDeleteMovieCollection = viewModel::deleteCollection,
                                        onSendToPc = { viewModel.sendMovieToPc(movie) },
                                        downloadItem = uiState.offlineDownloads.firstOrNull { it.kpId == movie.kpId },
                                        onStartDownload = { quality -> viewModel.startMovieDownload(movie, quality) },
                                        onCancelDownload = viewModel::cancelMovieDownload,
                                        onDeleteDownload = viewModel::deleteMovieDownload,
                                        onPlayOffline = { item ->
                                            viewModel.playOfflineDownload(item)
                                            backStack.add(PlayerDestination(item.kpId))
                                        },
                                        onSelectRelatedMovie = ::openMovieDetail,
                                        onSearchCastInCatalog = { actorName ->
                                            navigateToTopLevel(CatalogDestination)
                                            viewModel.onCatalogSearchQueryChanged(actorName)
                                        },
                                        onOpenAiSimilar = {
                                            viewModel.updateAiPrompt("Фильмы похожие на «${movie.title}»")
                                            viewModel.setAiAdvisorOpen(true)
                                        }
                                    )
                                }

                                is PlayerDestination -> NavEntry(key) {
                                    BackHandler(enabled = uiState.isPlayerFullscreen) {
                                        viewModel.setPlayerFullscreen(false)
                                    }
                                    val movie = viewModel.resolveMovieById(key.kpId)
                                    val related = viewModel.getRelatedMovies(movie)
                                    val isFavorite = uiState.favoriteMovies.any { it.kpId == movie.kpId }
                                    val isLiked = uiState.likedMovies.any { it.kpId == movie.kpId }
                                    val isWatched = uiState.watchedItems.any { it.movie.kpId == movie.kpId }
                                    val isInWishlist = uiState.wishlistItems.any {
                                        it.matchedMovie?.kpId == movie.kpId ||
                                            it.rawTitle.equals(movie.title, ignoreCase = true)
                                    }
                                    val savedProgress = uiState.playbackProgressMap[movie.kpId]
                                    val showResumePrompt = uiState.pendingResumeMovieId == movie.kpId

                                    PlayerScreen(
                                        movie = movie,
                                        relatedMovies = related,
                                        isFavorite = isFavorite,
                                        isLiked = isLiked,
                                        isWatched = isWatched,
                                        isInWishlist = isInWishlist,
                                        isExpandedScreen = isExpandedScreen,
                                        isFullscreen = uiState.isPlayerFullscreen,
                                        isIncognitoMode = uiState.isIncognitoMode,
                                        activeMirror = uiState.activePlayerMirror,
                                        mirrorHealthMap = uiState.mirrorHealthMap,
                                        offlineFilePath = uiState.activeOfflineFilePath,
                                        playerSettings = uiState.playerSettings,
                                        savedProgress = savedProgress,
                                        showResumePrompt = showResumePrompt,
                                        pendingSeekSeconds = uiState.pendingSeekSeconds,
                                        onBack = ::closeCurrentPlayer,
                                        onMinimizeToMiniPlayer = ::minimizeCurrentPlayer,
                                        onSelectMovie = { openMovieInPlayer(it, resumeImmediately = false) },
                                        onToggleFavorite = viewModel::toggleFavoriteMovie,
                                        onToggleLiked = viewModel::toggleLikedMovie,
                                        onToggleWatched = viewModel::toggleMovieWatched,
                                        onToggleWishlist = viewModel::toggleMovieInWishlist,
                                        onToggleFullscreen = viewModel::setPlayerFullscreen,
                                        onSelectMirror = { mirror -> viewModel.selectPlayerMirror(mirror, switchToManual = true) },
                                        onSelectSourceMode = viewModel::setSourceSelectionMode,
                                        onSwitchToNextMirror = viewModel::switchToNextHealthyMirror,
                                        onReportMirrorSuccess = viewModel::reportMirrorSuccess,
                                        onReportMirrorFailure = viewModel::reportMirrorFailure,
                                        onSelectQuality = viewModel::selectVideoQuality,
                                        onSelectSpeed = viewModel::selectPlaybackSpeed,
                                        onSelectAudioPreset = viewModel::selectAudioPreset,
                                        onSelectDetectedTrack = viewModel::selectDetectedTrack,
                                        onDetectedTracksChanged = viewModel::updateDetectedTracks,
                                        onProgressReported = { pos, dur ->
                                            viewModel.recordPlaybackProgress(movie.kpId, pos, dur)
                                        },
                                        onResumeSavedPosition = {
                                            viewModel.triggerResumeSavedPosition(movie.kpId)
                                        },
                                        onStartFromBeginning = {
                                            viewModel.startMovieFromBeginning(movie.kpId)
                                        },
                                        onDismissResumePrompt = viewModel::dismissResumePrompt,
                                        onSeekConsumed = viewModel::consumePendingSeek,
                                        onAddTimecodeNote = { sec, text, spoiler ->
                                            viewModel.addTimecodeNote(movie.kpId, sec, text, spoiler)
                                            Toast.makeText(appContext, "Заметка сохранена", Toast.LENGTH_SHORT).show()
                                        },
                                        onSendToPc = { posSec ->
                                            viewModel.sendMovieToPc(movie, posSec)
                                        }
                                    )
                                }

                                else -> error("Unknown destination: $key")
                            }
                        }
                    )
                }
            )
        }

        if (isExpandedScreen) {
            shellContent()
        } else {
            ModalNavigationDrawer(
                drawerState = drawerState,
                gesturesEnabled = activeDestination !is PlayerDestination,
                scrimColor = Color.Black.copy(alpha = if (colors.isDark) 0.65f else 0.35f),
                drawerContent = {
                    ModalDrawerSheet(
                        drawerContainerColor = colors.canvas,
                        drawerContentColor = colors.textPrimary,
                        drawerShape = RoundedCornerShape(
                            topEnd = MauveTokens.RadiusSheet,
                            bottomEnd = MauveTokens.RadiusSheet
                        ),
                        windowInsets = WindowInsets(0, 0, 0, 0),
                        modifier = Modifier.width(314.dp)
                    ) {
                        CinemaSideDrawerContent(
                            uiState = uiState,
                            isFavoritesSelected = activeDestination == BookmarksDestination,
                            isDownloadsSelected = activeDestination == DownloadsDestination,
                            showCloseButton = true,
                            onClose = ::closeDrawer,
                            onOpenAccountSheet = { viewModel.setAccountSheetOpen(true) },
                            onOpenUpdateSheet = { viewModel.setUpdateSheetOpen(true) },
                            onOpenAppearanceSettings = { viewModel.setAppearanceSheetOpen(true) },
                            onOpenAppSettings = { viewModel.setAppSettingsSheetOpen(true) },
                            onOpenAiAdvisor = { viewModel.setAiAdvisorOpen(true) },
                            onOpenFavorites = { navigateToTopLevel(BookmarksDestination) },
                            onOpenDownloads = { navigateToTopLevel(DownloadsDestination) },
                            onOpenWishlistImport = {
                                navigateToTopLevel(WishlistDestination)
                                viewModel.setImportWishlistSheetOpen(true)
                            },
                            onPlayRandomMovie = {
                                viewModel.pickRandomUnwatchedMovie()?.let { openMovieInPlayer(it) }
                            },
                            onToggleIncognitoMode = viewModel::toggleIncognitoMode,
                            onOpenHandoffSheet = { viewModel.setHandoffSheetOpen(true) },
                            onExportBackupJson = { exportJsonLauncher.launch("mauve-backup.json") },
                            onExportBackupCsv = { exportCsvLauncher.launch("mauve-library.csv") },
                            onImportBackupJson = { importJsonLauncher.launch(arrayOf("application/json", "text/*")) }
                        )
                        BackHandler(enabled = drawerState.isOpen) {
                            closeDrawer()
                        }
                    }
                },
                content = shellContent
            )
        }

        if (uiState.showOnboarding) {
            RecommendationOnboardingDialog(
                initialBasis = uiState.recommendationBasis,
                initialModel = uiState.selectedAiModel,
                authUser = uiState.authUser,
                onComplete = { basis, model -> viewModel.completeOnboarding(basis, model) },
                onOpenSignIn = { basis, model -> viewModel.completeOnboarding(basis, model, openAccountTab = 0) },
                onOpenRegister = { basis, model -> viewModel.completeOnboarding(basis, model, openAccountTab = 1) }
            )
        }

        if (uiState.isAiAdvisorOpen) {
            AiMovieAdvisorBottomSheet(
                prompt = uiState.aiPrompt,
                partnerPrompt = uiState.aiPartnerPrompt,
                mode = uiState.aiAdvisorMode,
                chatHistory = uiState.aiChatHistory,
                selectedModel = uiState.selectedAiModel,
                geminiApiKey = uiState.geminiApiKey,
                isThinking = uiState.isAiThinking,
                result = uiState.aiResult,
                onSelectMode = viewModel::setAiAdvisorMode,
                onPromptChange = viewModel::updateAiPrompt,
                onPartnerPromptChange = viewModel::updateAiPartnerPrompt,
                onClearChat = viewModel::clearAiChat,
                onSelectModel = viewModel::selectAiModel,
                onGeminiKeyChange = viewModel::updateGeminiApiKey,
                onSubmit = viewModel::runAiRecommendation,
                onPlayMovie = {
                    viewModel.setAiAdvisorOpen(false)
                    openMovieDetail(it)
                },
                onAddToWishlist = viewModel::toggleMovieInWishlist,
                onDismiss = { viewModel.setAiAdvisorOpen(false) }
            )
        }

        if (uiState.isHandoffSheetOpen) {
            HandoffBottomSheet(
                config = uiState.handoffConfig,
                isBusy = uiState.isHandoffBusy,
                statusMessage = uiState.handoffStatusMessage,
                onSaveAndTest = viewModel::testHandoffConnection,
                onPullFromPc = {
                    viewModel.pullLatestFromPc { movie, posSec ->
                        viewModel.openMovieAtTimecode(movie, posSec)
                        val playerKey = PlayerDestination(movie.kpId)
                        if (backStack.lastOrNull() !is PlayerDestination) {
                            backStack.add(playerKey)
                        }
                    }
                },
                onDismiss = { viewModel.setHandoffSheetOpen(false) }
            )
        }

        if (uiState.isAppearanceSheetOpen) {
            ThemeAppearanceBottomSheet(
                selectedTheme = uiState.themePreset,
                selectedAccent = uiState.accentColor,
                selectedBackground = uiState.backgroundTint,
                selectedPerformanceProfile = uiState.performanceProfile,
                isWinterModeEnabled = uiState.isWinterModeEnabled,
                onSelectTheme = { preset -> viewModel.setThemePreset(preset) },
                onSelectAccent = viewModel::setAccentColor,
                onSelectBackground = viewModel::setBackgroundTint,
                onSelectPerformanceProfile = viewModel::setPerformanceProfile,
                onToggleWinterMode = viewModel::setWinterModeEnabled,
                onDismiss = { viewModel.setAppearanceSheetOpen(false) }
            )
        }

        if (uiState.isAppSettingsSheetOpen) {
            AppSettingsBottomSheet(
                playerSettings = uiState.playerSettings,
                activeMirror = uiState.activePlayerMirror,
                recommendationBasis = uiState.recommendationBasis,
                isRefreshingRecommendations = uiState.isLoadingLiveRecommendations,
                onSelectQuality = viewModel::selectVideoQuality,
                onSelectAudioPreset = viewModel::selectAudioPreset,
                onCustomVoiceoverChange = viewModel::setCustomVoiceover,
                onSelectSpeed = viewModel::selectPlaybackSpeed,
                onSelectMirror = viewModel::selectPlayerMirror,
                onSelectRecommendationBasis = viewModel::setRecommendationBasis,
                onRefreshRecommendations = {
                    viewModel.refreshLiveRecommendations(forceRotate = true)
                },
                onClearHistory = viewModel::clearPlaybackHistory,
                onDismiss = { viewModel.setAppSettingsSheetOpen(false) }
            )
        }

        if (uiState.isAccountSheetOpen) {
            val activityContext = LocalContext.current
            AccountAuthBottomSheet(
                authUser = uiState.authUser,
                syncState = uiState.syncState,
                favoritesCount = uiState.favoriteMovies.size,
                watchedCount = uiState.watchedItems.size,
                ratingsCount = uiState.userRatings.size,
                wishlistCount = uiState.wishlistItems.size,
                isBusy = uiState.isAuthBusy,
                errorMessage = uiState.authErrorMessage,
                successMessage = uiState.authSuccessMessage,
                initialTabIndex = uiState.accountSheetInitialTab,
                onRegister = viewModel::registerAccount,
                onSignIn = viewModel::signInAccount,
                onSignInWithGoogle = { viewModel.signInWithGoogle(activityContext) },
                onSendPasswordReset = viewModel::sendPasswordReset,
                onUpdateDisplayName = viewModel::updateAccountDisplayName,
                onSyncNow = viewModel::triggerManualSync,
                onSignOut = viewModel::signOutAccount,
                onClearMessages = viewModel::clearAuthMessages,
                onDismiss = { viewModel.setAccountSheetOpen(false) }
            )
        }

        if (uiState.appUpdate.isUpdateSheetOpen) {
            AppUpdateBottomSheet(
                updateState = uiState.appUpdate,
                onCheckNow = { viewModel.checkForAppUpdates(silent = false) },
                onDownloadAndInstall = viewModel::startUpdateDownloadAndInstall,
                onInstallDownloaded = viewModel::installDownloadedUpdate,
                onCancelDownload = viewModel::cancelUpdateDownload,
                onOpenInBrowser = viewModel::openUpdateReleaseInBrowser,
                onSelectSourceType = viewModel::setUpdateSourceType,
                onSaveSourceConfig = viewModel::saveUpdateSourceConfig,
                onToggleAutoCheck = viewModel::setAutoCheckUpdates,
                onDismiss = { viewModel.setUpdateSheetOpen(false) }
            )
        } else if (uiState.appUpdate.isUpdatePromptVisible && !uiState.showOnboarding) {
            AppUpdatePromptDialog(
                updateState = uiState.appUpdate,
                onDownloadAndInstall = viewModel::startUpdateDownloadAndInstall,
                onInstallDownloaded = viewModel::installDownloadedUpdate,
                onCancelDownload = viewModel::cancelUpdateDownload,
                onOpenInBrowser = viewModel::openUpdateReleaseInBrowser,
                onDismissLater = { viewModel.dismissUpdatePrompt(rememberDismissal = false) }
            )
        }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KinopoiskShell(
    uiState: KinopoiskUiState,
    activeDestination: NavKey,
    isExpandedScreen: Boolean,
    isTabletSidebarExpanded: Boolean,
    onToggleTabletSidebar: () -> Unit,
    onSelectDestination: (NavKey) -> Unit,
    onExpandMiniPlayer: () -> Unit,
    onResumeMiniPlayer: () -> Unit,
    onCloseMiniPlayer: () -> Unit,
    onOpenAccountSheet: () -> Unit = {},
    onOpenUpdateSheet: () -> Unit = {},
    onDismissUpdateBanner: () -> Unit = {},
    onOpenAppearanceSettings: () -> Unit,
    onOpenAppSettings: () -> Unit = {},
    onOpenAiAdvisor: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenWishlistImport: () -> Unit,
    onPlayRandomMovie: () -> Unit,
    content: @Composable (PaddingValues) -> Unit
) {
    val colors = CinemaTheme.colors
    val isPlayerRoute = activeDestination is PlayerDestination
    val isDetailRoute = activeDestination is MovieDetailDestination
    val showWinterSnow = uiState.isWinterModeEnabled && !isPlayerRoute
    val navBottom = WindowInsets.navigationBars.asPaddingValues().calculateBottomPadding()
    val showCompactTabBar = !isExpandedScreen && !isPlayerRoute && !isDetailRoute
    val miniPlayerMovie = uiState.activePlayerMovie
    val showMiniPlayer = !isPlayerRoute && !isDetailRoute && uiState.isMiniPlayerVisible && miniPlayerMovie != null

    val bottomExtra = when {
        showCompactTabBar && showMiniPlayer -> 150.dp
        showCompactTabBar -> 68.dp
        showMiniPlayer -> 90.dp
        else -> 0.dp
    }

    // Top safe area (status bar + display cutout) is applied in layout phase directly by each screen
    // so content never overlaps the status bar even on cutout/HyperOS/MIUI devices.
    val innerPadding = PaddingValues(
        top = 0.dp,
        bottom = navBottom + bottomExtra
    )

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        Row(modifier = Modifier.fillMaxSize()) {
            AnimatedVisibility(
                visible = isExpandedScreen && !uiState.isPlayerFullscreen,
                enter = expandHorizontally() + fadeIn(),
                exit = shrinkHorizontally() + fadeOut()
            ) {
                ExpandableTabletSidebar(
                    uiState = uiState,
                    activeDestination = activeDestination,
                    expanded = isTabletSidebarExpanded,
                    onToggleExpanded = onToggleTabletSidebar,
                    onSelectDestination = onSelectDestination,
                    onOpenAccountSheet = onOpenAccountSheet,
                    onOpenUpdateSheet = onOpenUpdateSheet,
                    onOpenAppearanceSettings = onOpenAppearanceSettings,
                    onOpenAppSettings = onOpenAppSettings,
                    onOpenAiAdvisor = onOpenAiAdvisor,
                    onOpenFavorites = onOpenFavorites,
                    onOpenWishlistImport = onOpenWishlistImport,
                    onPlayRandomMovie = onPlayRandomMovie
                )
            }

            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxHeight()
            ) {
                content(innerPadding)

                androidx.compose.animation.AnimatedVisibility(
                    visible = !isPlayerRoute && uiState.appUpdate.hasUpdateBanner,
                    enter = slideInVertically { -it } + fadeIn(),
                    exit = slideOutVertically { -it } + fadeOut(),
                    modifier = Modifier
                        .align(Alignment.TopCenter)
                        .windowInsetsPadding(
                            WindowInsets.statusBarsIgnoringVisibility
                                .union(WindowInsets.displayCutout)
                                .only(WindowInsetsSides.Top)
                        )
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                        .widthIn(max = 520.dp)
                ) {
                    AppUpdateBanner(
                        updateState = uiState.appUpdate,
                        onOpenSheet = onOpenUpdateSheet,
                        onDismiss = onDismissUpdateBanner
                    )
                }

                if (isExpandedScreen) {
                    androidx.compose.animation.AnimatedVisibility(
                        visible = showMiniPlayer,
                        enter = slideInVertically { it } + fadeIn(),
                        exit = slideOutVertically { it } + fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .navigationBarsPadding()
                            .padding(18.dp)
                            .widthIn(max = 380.dp)
                    ) {
                        if (miniPlayerMovie != null) {
                            CinemaMiniPlayer(
                                movie = miniPlayerMovie,
                                progress = uiState.playbackProgressMap[miniPlayerMovie.kpId],
                                onExpand = onExpandMiniPlayer,
                                onResume = onResumeMiniPlayer,
                                onClose = onCloseMiniPlayer
                            )
                        }
                    }
                } else {
                    Column(
                        modifier = Modifier
                            .align(Alignment.BottomCenter)
                            .fillMaxWidth()
                    ) {
                        AnimatedVisibility(
                            visible = showMiniPlayer,
                            enter = slideInVertically { it } + fadeIn(),
                            exit = slideOutVertically { it } + fadeOut(),
                            modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp)
                        ) {
                            if (miniPlayerMovie != null) {
                                CinemaMiniPlayer(
                                    movie = miniPlayerMovie,
                                    progress = uiState.playbackProgressMap[miniPlayerMovie.kpId],
                                    onExpand = onExpandMiniPlayer,
                                    onResume = onResumeMiniPlayer,
                                    onClose = onCloseMiniPlayer
                                )
                            }
                        }

                        if (showCompactTabBar) {
                            NativeIosTabBar(
                                activeDestination = activeDestination,
                                onSelectDestination = onSelectDestination
                            )
                        }
                    }
                }
            }
        }

        // Winter / New Year falling snow everywhere EXCEPT inside the player
        if (showWinterSnow) {
            WinterSnowfallOverlay(
                enabled = true,
                modifier = Modifier.fillMaxSize()
            )
        }
    }
}

@Composable
private fun ExpandableTabletSidebar(
    uiState: KinopoiskUiState,
    activeDestination: NavKey,
    expanded: Boolean,
    onToggleExpanded: () -> Unit,
    onSelectDestination: (NavKey) -> Unit,
    onOpenAccountSheet: () -> Unit = {},
    onOpenUpdateSheet: () -> Unit = {},
    onOpenAppearanceSettings: () -> Unit,
    onOpenAppSettings: () -> Unit = {},
    onOpenAiAdvisor: () -> Unit,
    onOpenFavorites: () -> Unit,
    onOpenWishlistImport: () -> Unit,
    onPlayRandomMovie: () -> Unit
) {
    val colors = CinemaTheme.colors
    val targetWidth by animateDpAsState(
        targetValue = if (expanded) 312.dp else 84.dp,
        label = "tablet_sidebar_width"
    )
    val isPlaying = activeDestination is PlayerDestination

    Row(modifier = Modifier.fillMaxHeight()) {
        if (expanded) {
            CinemaSideDrawerContent(
                uiState = uiState,
                isFavoritesSelected = activeDestination == BookmarksDestination,
                isDownloadsSelected = activeDestination == DownloadsDestination,
                showCloseButton = true,
                onClose = onToggleExpanded,
                onOpenAccountSheet = onOpenAccountSheet,
                onOpenUpdateSheet = onOpenUpdateSheet,
                onOpenAppearanceSettings = onOpenAppearanceSettings,
                onOpenAppSettings = onOpenAppSettings,
                onOpenAiAdvisor = onOpenAiAdvisor,
                onOpenFavorites = onOpenFavorites,
                onOpenDownloads = { onOpenFavorites() },
                onOpenWishlistImport = onOpenWishlistImport,
                onPlayRandomMovie = onPlayRandomMovie,
                modifier = Modifier.width(targetWidth)
            )
        } else {
            Column(
                modifier = Modifier
                    .width(targetWidth)
                    .fillMaxHeight()
                    .background(colors.glassStrongFill)
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(vertical = 14.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(14.dp)
                ) {
                    IconButton(onClick = onToggleExpanded, modifier = Modifier.size(40.dp)) {
                        Icon(
                            imageVector = if (expanded) Icons.AutoMirrored.Rounded.MenuOpen else Icons.Rounded.Menu,
                            contentDescription = "Развернуть меню",
                            tint = colors.textPrimary
                        )
                    }
                    KinoLogoMark(size = 38.dp, isCinemaMirrorActive = isPlaying)

                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        RailNavItem(
                            icon = Icons.Rounded.LocalMovies,
                            label = "Каталог",
                            selected = activeDestination == CatalogDestination,
                            onClick = { onSelectDestination(CatalogDestination) }
                        )
                        RailNavItem(
                            icon = Icons.Rounded.Checklist,
                            label = "Желания",
                            selected = activeDestination == WishlistDestination,
                            onClick = { onSelectDestination(WishlistDestination) }
                        )
                        RailNavItem(
                            icon = Icons.Rounded.CheckCircle,
                            label = "Просмотр.",
                            selected = activeDestination == WatchedDestination,
                            onClick = { onSelectDestination(WatchedDestination) }
                        )
                        if (uiState.activePlayerMovie != null) {
                            RailNavItem(
                                icon = Icons.Rounded.PlayArrow,
                                label = "Плеер",
                                selected = activeDestination is PlayerDestination,
                                onClick = {
                                    onSelectDestination(PlayerDestination(uiState.activePlayerMovie.kpId))
                                }
                            )
                        }
                    }
                }

                IconButton(onClick = onOpenAppearanceSettings, modifier = Modifier.size(40.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Palette,
                        contentDescription = "Оформление",
                        tint = colors.accent
                    )
                }
            }
        }

        Box(
            modifier = Modifier
                .width(0.75.dp)
                .fillMaxHeight()
                .background(colors.divider)
        )
    }
}

@Composable
private fun RailNavItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = Modifier
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .padding(horizontal = 6.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(3.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) colors.accent else colors.textMuted,
            modifier = Modifier.size(21.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.accent else colors.textMuted,
            maxLines = 1
        )
    }
}

/**
 * Native iOS translucent tinted bottom tab bar matching the Mauve backdrop
 * with dusty-rose active state and proper safe-area bottom inset.
 */
@Composable
private fun NativeIosTabBar(
    activeDestination: NavKey,
    onSelectDestination: (NavKey) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = modifier
            .fillMaxWidth()
            .background(
                if (colors.preset == AppThemePreset.MAUVE) MauveTokens.SurfaceTabBar
                else colors.glassStrongFill.copy(alpha = 0.90f)
            )
    ) {
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(colors.cardBorder)
        )
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .navigationBarsPadding()
                .padding(horizontal = 8.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly
        ) {
            IosTabBarItem(
                icon = Icons.Rounded.LocalMovies,
                label = "Каталог",
                selected = activeDestination == CatalogDestination,
                onClick = { onSelectDestination(CatalogDestination) },
                modifier = Modifier.weight(1f)
            )
            IosTabBarItem(
                icon = Icons.Rounded.Checklist,
                label = "Желания",
                selected = activeDestination == WishlistDestination,
                onClick = { onSelectDestination(WishlistDestination) },
                modifier = Modifier.weight(1f)
            )
            IosTabBarItem(
                icon = Icons.Rounded.CheckCircle,
                label = "Просмотрено",
                selected = activeDestination == WatchedDestination,
                onClick = { onSelectDestination(WatchedDestination) },
                modifier = Modifier.weight(1f)
            )
        }
    }
}

@Composable
private fun IosTabBarItem(
    icon: ImageVector,
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(10.dp))
            .clickable(onClick = onClick)
            .padding(vertical = 4.dp, horizontal = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = if (selected) colors.accent else colors.textMuted,
            modifier = Modifier.size(22.dp)
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            fontSize = 10.sp,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Normal,
            color = if (selected) colors.accent else colors.textMuted,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

// ==========================================
// Mauve Native iOS Previews
// ==========================================

@Preview(name = "Mauve — Catalog + Mini-Player", device = Devices.PHONE, showSystemUi = true)
@Composable
fun PhoneCatalogWithMiniPlayerPreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        PreviewCatalogShellSample()
    }
}

@Preview(name = "Mauve — Wishlist Telegram Swipe", device = Devices.PHONE, showSystemUi = true)
@Composable
fun PhoneWishlistSwipePreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        val sampleItems = listOf(
            WishlistItem(
                id = "w_1",
                rawTitle = CuratedKinopoiskCatalog[0].title,
                matchedMovie = CuratedKinopoiskCatalog[0],
                isCompleted = false
            ),
            WishlistItem(
                id = "w_2",
                rawTitle = CuratedKinopoiskCatalog[1].title,
                matchedMovie = CuratedKinopoiskCatalog[1],
                isCompleted = false
            ),
            WishlistItem(
                id = "w_3",
                rawTitle = CuratedKinopoiskCatalog[2].title,
                matchedMovie = CuratedKinopoiskCatalog[2],
                isCompleted = true
            )
        )
        WishlistScreen(
            uiState = KinopoiskUiState(
                wishlistItems = sampleItems,
                likedMovies = listOf(CuratedKinopoiskCatalog[1])
            ),
            isExpandedScreen = false,
            contentPadding = PaddingValues(top = 32.dp, bottom = 72.dp),
            onSelectFilter = {},
            onQuickAddTitle = {},
            onImportRawText = {},
            onImportScreenshot = {},
            onUpdateImportDraft = {},
            onOpenImportSheet = {},
            onToggleCompleted = {},
            onPlayMovie = {},
            onToggleLiked = {},
            onRetryMatch = {},
            onRetryAllUnmatched = {},
            onRemoveItem = {},
            previewRevealItemId = "w_2"
        )
    }
}

@Preview(name = "Mauve — Onboarding (Откуда брать рекомендации?)", device = Devices.PHONE, showSystemUi = true)
@Composable
fun PhoneOnboardingPreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        RecommendationOnboardingContent(
            initialBasis = RecommendationBasis.LIKED,
            initialModel = AiModelOption.BUILT_IN_SEMANTIC,
            onComplete = { _, _ -> }
        )
    }
}

@Preview(name = "Mauve — Light Theme", device = Devices.PHONE, showSystemUi = true)
@Composable
fun PhoneLightGlassCatalogPreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.LIGHT_GLASS,
        accentColor = AppAccentColor.MAUVE
    ) {
        PreviewCatalogShellSample()
    }
}

@Composable
private fun PreviewCatalogShellSample() {
    val dune = CuratedKinopoiskCatalog[1]
    val progress = PlaybackProgress(kpId = dune.kpId, positionSeconds = 2648L, durationSeconds = 9960L)
    val sampleState = KinopoiskUiState(
        activePlayerMovie = dune,
        isMiniPlayerVisible = true,
        recentlyWatched = listOf(dune, CuratedKinopoiskCatalog[2]),
        playbackProgressMap = mapOf(dune.kpId to progress)
    )
    CompositionLocalProvider(LocalWinterModeEnabled provides true) {
        KinopoiskShell(
            uiState = sampleState,
            activeDestination = CatalogDestination,
            isExpandedScreen = false,
            isTabletSidebarExpanded = false,
            onToggleTabletSidebar = {},
            onSelectDestination = {},
            onExpandMiniPlayer = {},
            onResumeMiniPlayer = {},
            onCloseMiniPlayer = {},
            onOpenAppearanceSettings = {},
            onOpenAppSettings = {},
            onOpenAiAdvisor = {},
            onOpenFavorites = {},
            onOpenWishlistImport = {},
            onPlayRandomMovie = {}
        ) { padding ->
            CatalogScreen(
                uiState = sampleState,
                isExpandedScreen = false,
                contentPadding = padding,
                onOpenDrawer = {},
                onOpenAppearanceSettings = {},
                onOpenAiAdvisor = {},
                onSelectRecommendationBasis = {},
                onSearchQueryChange = {},
                onSelectFilter = {},
                onPlayMovie = {},
                onResumeMovie = {},
                onToggleFavoriteMovie = {}
            )
        }
    }
}

@Preview(name = "Mauve — Appearance Settings", device = Devices.PHONE)
@Composable
fun PhoneAppearanceSettingsPreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        Surface(
            color = CinemaTheme.colors.glassStrongFill,
            shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
        ) {
            ThemeAppearanceContent(
                selectedTheme = AppThemePreset.MAUVE,
                selectedAccent = AppAccentColor.MAUVE,
                selectedBackground = AppBackgroundTint.THEME_DEFAULT,
                isWinterModeEnabled = true,
                onSelectTheme = {},
                onSelectAccent = {},
                onSelectBackground = {},
                onToggleWinterMode = {},
                onDone = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(name = "Mauve — AI Advisor", device = Devices.PHONE)
@Composable
fun PhoneAiAdvisorPreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        Surface(
            color = CinemaTheme.colors.glassStrongFill,
            shape = RoundedCornerShape(topStart = MauveTokens.RadiusSheet, topEnd = MauveTokens.RadiusSheet)
        ) {
            AiMovieAdvisorContent(
                prompt = "Хочу запутанную космическую фантастику как у Нолана",
                selectedModel = AiModelOption.BUILT_IN_SEMANTIC,
                geminiApiKey = "",
                isThinking = false,
                result = AiAdvisorResult(
                    summary = "Подобрал фильмы по вашему запросу: космос и фантастика, запутанный триллер.",
                    recommendations = listOf(
                        RecommendedMovie(
                            movie = CuratedKinopoiskCatalog[0],
                            matchPercent = 97,
                            reason = "Космос и фантастика · Фантастика · Драма"
                        ),
                        RecommendedMovie(
                            movie = CuratedKinopoiskCatalog[3],
                            matchPercent = 94,
                            reason = "Запутанный триллер · Фантастика · Триллер"
                        )
                    ),
                    usedModelLabel = AiModelOption.BUILT_IN_SEMANTIC.title
                ),
                onPromptChange = {},
                onSelectModel = {},
                onGeminiKeyChange = {},
                onSubmit = {},
                onPlayMovie = {},
                onAddToWishlist = {},
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

@Preview(name = "Mauve — Inset Grouped Side Menu", device = Devices.PHONE)
@Composable
fun PhoneSideDrawerPreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        CinemaSideDrawerContent(
            uiState = KinopoiskUiState(),
            isFavoritesSelected = false,
            showCloseButton = true,
            onClose = {},
            onOpenAccountSheet = {},
            onOpenAppearanceSettings = {},
            onOpenAppSettings = {},
            onOpenAiAdvisor = {},
            onOpenFavorites = {},
            onOpenWishlistImport = {},
            onPlayRandomMovie = {},
            modifier = Modifier.width(314.dp)
        )
    }
}

@Preview(name = "Mauve — Player with Resume Banner", device = Devices.PHONE, showSystemUi = true)
@Composable
fun PhonePlayerResumePreview() {
    KinopoiskTheme(
        themePreset = AppThemePreset.MAUVE,
        accentColor = AppAccentColor.MAUVE
    ) {
        val movie = CuratedKinopoiskCatalog.first()
        val progress = PlaybackProgress(kpId = movie.kpId, positionSeconds = 868L, durationSeconds = 10140L)
        PlayerScreen(
            movie = movie,
            relatedMovies = CuratedKinopoiskCatalog.drop(1).take(6),
            isFavorite = true,
            isLiked = true,
            isWatched = false,
            isInWishlist = true,
            isExpandedScreen = false,
            isFullscreen = false,
            activeMirror = PlayerMirror.KINOKINO_RED,
            playerSettings = PlayerSettingsState(
                quality = VideoQuality.Q1080,
                speed = PlaybackSpeed.X1_25,
                detectedTracks = listOf(
                    DetectedPlayerTrack(0, "1 :: Дубляж • 1080p", true)
                )
            ),
            savedProgress = progress,
            showResumePrompt = true,
            pendingSeekSeconds = null,
            onBack = {},
            onMinimizeToMiniPlayer = {},
            onSelectMovie = {},
            onToggleFavorite = {},
            onToggleLiked = {},
            onToggleWatched = {},
            onToggleWishlist = {},
            onToggleFullscreen = {},
            onSelectMirror = {},
            onSelectQuality = {},
            onSelectSpeed = {},
            onSelectAudioPreset = {},
            onSelectDetectedTrack = {},
            onDetectedTracksChanged = {},
            onProgressReported = { _, _ -> },
            onResumeSavedPosition = {},
            onStartFromBeginning = {},
            onDismissResumePrompt = {},
            onSeekConsumed = {}
        )
    }
}
