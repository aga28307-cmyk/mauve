package com.example.kinopoisk.ui.screens

import android.annotation.SuppressLint
import android.graphics.Bitmap
import android.graphics.Color as AndroidColor
import android.os.Handler
import android.os.Looper
import android.view.View
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.JavascriptInterface
import android.webkit.WebChromeClient
import android.webkit.WebResourceError
import android.webkit.WebStorage
import android.webkit.WebResourceRequest
import android.webkit.WebResourceResponse
import android.webkit.WebSettings
import android.webkit.WebView
import android.webkit.WebViewClient
import android.widget.FrameLayout
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.shrinkVertically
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
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.combinedClickable
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AddTask
import androidx.compose.material.icons.rounded.Bedtime
import androidx.compose.material.icons.rounded.Bookmark
import androidx.compose.material.icons.rounded.BookmarkBorder
import androidx.compose.material.icons.rounded.CastConnected
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.EditNote
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Favorite
import androidx.compose.material.icons.rounded.FavoriteBorder
import androidx.compose.material.icons.rounded.Fullscreen
import androidx.compose.material.icons.rounded.FullscreenExit
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.HighQuality
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.KeyboardArrowDown
import androidx.compose.material.icons.rounded.Lock
import androidx.compose.material.icons.rounded.LockOpen
import androidx.compose.material.icons.rounded.PictureInPictureAlt
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Replay
import androidx.compose.material.icons.rounded.Speed
import androidx.compose.material.icons.rounded.SwapHoriz
import androidx.compose.material.icons.rounded.TaskAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WifiOff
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
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.movableContentOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalInspectionMode
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import com.example.kinopoisk.findMainActivity
import com.example.kinopoisk.data.AudioTrackPreset
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.DetectedPlayerTrack
import com.example.kinopoisk.data.MirrorHealthSnapshot
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.PlaybackSpeed
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.PlayerSettingsState
import com.example.kinopoisk.data.SourceSelectionMode
import com.example.kinopoisk.data.VideoQuality
import com.example.kinopoisk.domain.UrlInterceptor
import com.example.kinopoisk.ui.components.LiquidGlassCard
import com.example.kinopoisk.ui.components.LiveStatusDot
import com.example.kinopoisk.ui.components.MauvePrimaryButton
import com.example.kinopoisk.ui.components.MauveSecondaryButton
import com.example.kinopoisk.ui.components.MoviePosterArtwork
import com.example.kinopoisk.ui.components.MoviePosterCard
import com.example.kinopoisk.ui.components.RatingPill
import com.example.kinopoisk.ui.theme.CinemaTheme
import com.example.kinopoisk.ui.theme.MauveTokens
import com.squareup.moshi.Moshi
import com.squareup.moshi.Types
import kotlinx.coroutines.delay
import java.io.ByteArrayInputStream
import java.net.URI

@Composable
fun PlayerScreen(
    movie: CatalogMovie,
    relatedMovies: List<CatalogMovie>,
    isFavorite: Boolean,
    isLiked: Boolean,
    isWatched: Boolean,
    isInWishlist: Boolean,
    isExpandedScreen: Boolean,
    isFullscreen: Boolean,
    isIncognitoMode: Boolean = false,
    activeMirror: PlayerMirror,
    mirrorHealthMap: Map<PlayerMirror, MirrorHealthSnapshot> = emptyMap(),
    offlineFilePath: String? = null,
    playerSettings: PlayerSettingsState,
    savedProgress: PlaybackProgress?,
    showResumePrompt: Boolean,
    pendingSeekSeconds: Long?,
    onBack: () -> Unit,
    onMinimizeToMiniPlayer: () -> Unit,
    onSelectMovie: (CatalogMovie) -> Unit,
    onToggleFavorite: (CatalogMovie) -> Unit,
    onToggleLiked: (CatalogMovie) -> Unit,
    onToggleWatched: (CatalogMovie) -> Unit,
    onToggleWishlist: (CatalogMovie) -> Unit,
    onToggleFullscreen: (Boolean) -> Unit,
    onSelectMirror: (PlayerMirror) -> Unit,
    onSelectSourceMode: (SourceSelectionMode) -> Unit = {},
    onSwitchToNextMirror: () -> Unit = {},
    onReportMirrorSuccess: (PlayerMirror, Long) -> Unit = { _, _ -> },
    onReportMirrorFailure: (PlayerMirror) -> Unit = {},
    onSelectQuality: (VideoQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectAudioPreset: (AudioTrackPreset) -> Unit,
    onSelectDetectedTrack: (Int) -> Unit,
    onDetectedTracksChanged: (List<DetectedPlayerTrack>) -> Unit,
    onProgressReported: (positionSeconds: Long, durationSeconds: Long) -> Unit,
    onResumeSavedPosition: () -> Unit,
    onStartFromBeginning: () -> Unit,
    onDismissResumePrompt: () -> Unit,
    onSeekConsumed: () -> Unit,
    onAddTimecodeNote: (positionSeconds: Long, text: String, isSpoiler: Boolean) -> Unit = { _, _, _ -> },
    onSendToPc: (positionSeconds: Long) -> Unit = {},
    modifier: Modifier = Modifier
) {
    var reloadNonce by remember { mutableIntStateOf(0) }
    var showSettingsSheet by remember { mutableStateOf(false) }
    var showAddNoteDialog by remember { mutableStateOf(false) }

    val watchUrl = remember(movie.kpId, movie.mediaType, activeMirror) {
        movie.watchUrl(activeMirror)
    }
    val mirrorStartMs = remember(watchUrl, reloadNonce) { System.currentTimeMillis() }
    var reportedMirrorLoad by remember(watchUrl, reloadNonce) { mutableStateOf(false) }
    val activeMirrorBadge = remember(activeMirror, mirrorHealthMap, playerSettings.sourceSelectionMode, offlineFilePath) {
        if (!offlineFilePath.isNullOrBlank()) {
            "Офлайн-файл"
        } else {
            val modePrefix = if (playerSettings.sourceSelectionMode == SourceSelectionMode.AUTO) "Авто" else "Ручной"
            val snap = mirrorHealthMap[activeMirror]
            if (snap != null && snap.ewmaLatencyMs > 0L) {
                "$modePrefix · ${activeMirror.label} · ${snap.ewmaLatencyMs} мс"
            } else {
                "$modePrefix · ${activeMirror.label}"
            }
        }
    }

    var showLoadingVeil by remember(watchUrl, reloadNonce, offlineFilePath) { mutableStateOf(offlineFilePath.isNullOrBlank()) }
    var loadingProgress by remember(watchUrl, reloadNonce) { mutableIntStateOf(10) }
    var playerError by remember(watchUrl, reloadNonce) { mutableStateOf<String?>(null) }
    var hasNativeTimeUpdate by remember(watchUrl, reloadNonce) { mutableStateOf(false) }

    // Safety timeout: never let the loading overlay block interaction with the embedded player
    LaunchedEffect(watchUrl, reloadNonce, offlineFilePath) {
        if (!offlineFilePath.isNullOrBlank()) {
            showLoadingVeil = false
            return@LaunchedEffect
        }
        delay(4500L)
        showLoadingVeil = false
    }

    // Smart fallback progress ticker when a cross-origin iframe isolates HTML5 <video> currentTime
    val latestProgressReported by rememberUpdatedState(onProgressReported)
    val latestDetectedTracksChanged by rememberUpdatedState(onDetectedTracksChanged)
    val latestSeekConsumed by rememberUpdatedState(onSeekConsumed)
    val latestToggleFullscreen by rememberUpdatedState(onToggleFullscreen)
    LaunchedEffect(movie.kpId, showLoadingVeil, playerError, offlineFilePath) {
        if (!offlineFilePath.isNullOrBlank() || showLoadingVeil || playerError != null) return@LaunchedEffect
        var elapsed = savedProgress?.positionSeconds ?: 0L
        while (true) {
            delay(5000L)
            if (!hasNativeTimeUpdate) {
                elapsed += 5L
                latestProgressReported(elapsed, savedProgress?.durationSeconds ?: 0L)
            }
        }
    }

    // Keep a single live player instance across fullscreen & orientation transitions without reloading!
    val livePlayerParams = LivePlayerParams(
        watchUrl = watchUrl,
        movie = movie,
        activeMirror = activeMirror,
        playerSettings = playerSettings,
        reloadNonce = reloadNonce,
        showLoadingVeil = showLoadingVeil,
        loadingProgress = loadingProgress,
        errorMessage = playerError,
        pendingSeekSeconds = pendingSeekSeconds
    )
    val livePlayerContent = remember(offlineFilePath) {
        movableContentOf<LivePlayerParams> { p ->
            if (!offlineFilePath.isNullOrBlank()) {
                OfflineNativeVideoPlayerView(
                    filePath = offlineFilePath,
                    initialSeekSeconds = p.pendingSeekSeconds ?: savedProgress?.takeIf { it.canResume }?.positionSeconds ?: 0L,
                    onPlaybackTimeReported = { pos, dur -> latestProgressReported(pos, dur) },
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                EmbeddedCinemaPlayerView(
                    watchUrl = p.watchUrl,
                    movie = p.movie,
                    activeMirror = p.activeMirror,
                    playerSettings = p.playerSettings,
                    reloadNonce = p.reloadNonce,
                    showLoadingVeil = p.showLoadingVeil,
                    loadingProgress = p.loadingProgress,
                    errorMessage = p.errorMessage,
                    pendingSeekSeconds = p.pendingSeekSeconds,
                    onLoadingVeilChanged = { stillLoading ->
                        showLoadingVeil = stillLoading
                        if (!stillLoading && !reportedMirrorLoad && playerError == null) {
                            reportedMirrorLoad = true
                            onReportMirrorSuccess(activeMirror, System.currentTimeMillis() - mirrorStartMs)
                        }
                    },
                    onProgressChanged = { loadingProgress = it },
                    onErrorChanged = { err ->
                        playerError = err
                        if (err != null && !reportedMirrorLoad) {
                            reportedMirrorLoad = true
                            onReportMirrorFailure(activeMirror)
                        }
                    },
                    onRetry = { reloadNonce++ },
                    onDetectedTracksChanged = { latestDetectedTracksChanged(it) },
                    onPlaybackTimeReported = { pos, dur ->
                        hasNativeTimeUpdate = true
                        latestProgressReported(pos, dur)
                    },
                    onSeekConsumed = { latestSeekConsumed() },
                    onNativeFullscreenChanged = { latestToggleFullscreen(it) },
                    modifier = Modifier.fillMaxSize()
                )
            }
        }
    }

    val colors = CinemaTheme.colors
    val hostView = LocalView.current
    val hostActivity = remember(hostView) { hostView.context.findMainActivity() }
    val isInPipMode by (hostActivity?.isInPipMode?.collectAsStateWithLifecycle()
        ?: remember { mutableStateOf(false) })

    // Clear WebView cookies & storage when closing player after Incognito playback (#87)
    DisposableEffect(isIncognitoMode) {
        onDispose {
            if (isIncognitoMode) {
                runCatching {
                    CookieManager.getInstance().removeAllCookies(null)
                    CookieManager.getInstance().flush()
                    WebStorage.getInstance().deleteAllData()
                }
            }
        }
    }

    // True immersive fullscreen: landscape + hide status & navigation bars via MainActivity
    if (!LocalInspectionMode.current) {
        DisposableEffect(isFullscreen, hostActivity) {
            hostActivity?.setImmersiveFullscreen(isFullscreen)
            onDispose {
                if (isFullscreen) {
                    hostActivity?.setImmersiveFullscreen(false)
                }
            }
        }
        // Re-hide system bars after closing settings bottom sheet while still in fullscreen
        LaunchedEffect(isFullscreen, showSettingsSheet) {
            if (isFullscreen && !showSettingsSheet) {
                delay(120L)
                hostActivity?.reapplyFullscreenIfNeeded()
            }
        }
    }

    var fullscreenControlsExpanded by remember(isFullscreen) { mutableStateOf(false) }
    var fullscreenHandleDimmed by remember(isFullscreen) { mutableStateOf(false) }
    // Touch Lock & Sleep Timer (#30)
    var isTouchLocked by remember { mutableStateOf(false) }
    var showUnlockHint by remember { mutableStateOf(false) }
    var sleepTimerRemainingSeconds by remember { mutableIntStateOf(0) }
    var sleepTimerTriggeredNotice by remember { mutableStateOf(false) }

    BackHandler(enabled = isTouchLocked) {
        showUnlockHint = true
    }

    LaunchedEffect(showUnlockHint, isTouchLocked) {
        if (showUnlockHint && isTouchLocked) {
            delay(2800L)
            showUnlockHint = false
        }
    }

    LaunchedEffect(sleepTimerRemainingSeconds) {
        if (sleepTimerRemainingSeconds <= 0) return@LaunchedEffect
        delay(1000L)
        val next = sleepTimerRemainingSeconds - 1
        sleepTimerRemainingSeconds = next
        if (next == 0) {
            isTouchLocked = false
            sleepTimerTriggeredNotice = true
            if (isFullscreen) {
                latestToggleFullscreen(false)
            }
            onMinimizeToMiniPlayer()
        }
    }

    // Auto-collapse expanded fullscreen controls after 4s, and fade tiny handle down after 2.5s
    LaunchedEffect(isFullscreen, fullscreenControlsExpanded) {
        if (!isFullscreen) return@LaunchedEffect
        if (fullscreenControlsExpanded) {
            fullscreenHandleDimmed = false
            delay(4000L)
            fullscreenControlsExpanded = false
        } else {
            fullscreenHandleDimmed = false
            delay(2500L)
            fullscreenHandleDimmed = true
        }
    }

    val handleAlpha by animateFloatAsState(
        targetValue = when {
            fullscreenControlsExpanded -> 0.96f
            fullscreenHandleDimmed -> 0.22f
            else -> 0.65f
        },
        label = "fullscreen_handle_alpha"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(colors.canvas)
    ) {
        // Native Cinema Player Header (collapses cleanly in fullscreen or PiP mode)
        AnimatedVisibility(
            visible = !isFullscreen && !isInPipMode,
            enter = expandVertically() + fadeIn(),
            exit = shrinkVertically() + fadeOut()
        ) {
            PlayerTopBar(
                movie = movie,
                isFavorite = isFavorite,
                onBack = onBack,
                onMinimizeToMiniPlayer = onMinimizeToMiniPlayer,
                onOpenSettings = { showSettingsSheet = true },
                onToggleFavorite = { onToggleFavorite(movie) },
                onReload = { reloadNonce++ },
                onToggleFullscreen = { onToggleFullscreen(true) }
            )
        }

        if (isFullscreen || isInPipMode) {
            // Full-viewport Theater / System PiP Player
            Box(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .background(Color.Black)
            ) {
                livePlayerContent(livePlayerParams)

                // Discreet collapsible floating handle in top-right corner (hidden completely during system PiP #3)
                if (!isInPipMode) Row(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .displayCutoutPadding()
                        .padding(top = 10.dp, end = 12.dp)
                        .alpha(handleAlpha),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    AnimatedVisibility(
                        visible = fullscreenControlsExpanded,
                        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
                    ) {
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Surface(
                                onClick = {
                                    fullscreenControlsExpanded = false
                                    showSettingsSheet = true
                                },
                                shape = CircleShape,
                                color = colors.glassStrongFill,
                                border = BorderStroke(1.dp, colors.glassBorderBrush)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.Tune,
                                        contentDescription = "Настройки плеера",
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "${playerSettings.quality.shortLabel} · ${playerSettings.speed.label}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    fullscreenControlsExpanded = false
                                    hostActivity?.enterPlayerPictureInPicture()
                                },
                                shape = CircleShape,
                                color = colors.glassStrongFill,
                                border = BorderStroke(1.dp, colors.glassBorderBrush)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.PictureInPictureAlt,
                                        contentDescription = "Картинка в картинке",
                                        tint = colors.accent,
                                        modifier = Modifier.size(15.dp)
                                    )
                                    Text(
                                        text = "PiP",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }

                            Surface(
                                onClick = {
                                    fullscreenControlsExpanded = false
                                    onToggleFullscreen(false)
                                },
                                shape = CircleShape,
                                color = colors.glassStrongFill,
                                border = BorderStroke(1.dp, colors.glassBorderBrush)
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.FullscreenExit,
                                        contentDescription = "Выйти из полноэкранного режима",
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Свернуть",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = colors.textPrimary
                                    )
                                }
                            }
                        }
                    }

                    // Touch Lock button inside fullscreen controls (#30)
                    AnimatedVisibility(
                        visible = fullscreenControlsExpanded && !isTouchLocked,
                        enter = expandHorizontally(expandFrom = Alignment.End) + fadeIn(),
                        exit = shrinkHorizontally(shrinkTowards = Alignment.End) + fadeOut()
                    ) {
                        Surface(
                            onClick = {
                                fullscreenControlsExpanded = false
                                isTouchLocked = true
                                showUnlockHint = true
                            },
                            shape = CircleShape,
                            color = colors.glassStrongFill,
                            border = BorderStroke(1.dp, colors.glassBorderBrush)
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Lock,
                                    contentDescription = "Заблокировать экран",
                                    tint = colors.accent,
                                    modifier = Modifier.size(15.dp)
                                )
                                Text(
                                    text = "Замок",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = colors.textPrimary
                                )
                            }
                        }
                    }

                    // Sleep timer live countdown badge (#30)
                    if (sleepTimerRemainingSeconds > 0) {
                        Surface(
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = 0.65f),
                            border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.55f))
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 9.dp, vertical = 5.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Bedtime,
                                    contentDescription = null,
                                    tint = colors.accent,
                                    modifier = Modifier.size(13.dp)
                                )
                                val mins = sleepTimerRemainingSeconds / 60
                                val secs = sleepTimerRemainingSeconds % 60
                                Text(
                                    text = String.format(java.util.Locale.US, "%d:%02d", mins, secs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = Color.White
                                )
                            }
                        }
                    }

                    // Compact auto-dimming trigger pill (32dp) — almost invisible when idle
                    if (!isTouchLocked) {
                        Surface(
                            onClick = { fullscreenControlsExpanded = !fullscreenControlsExpanded },
                            shape = CircleShape,
                            color = Color.Black.copy(alpha = if (fullscreenControlsExpanded) 0.78f else 0.52f),
                            border = BorderStroke(
                                width = 1.dp,
                                color = if (fullscreenControlsExpanded) colors.accent.copy(alpha = 0.55f) else Color.White.copy(alpha = 0.22f)
                            ),
                            modifier = Modifier.size(34.dp)
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                Icon(
                                    imageVector = if (fullscreenControlsExpanded) Icons.Rounded.Close else Icons.Rounded.Tune,
                                    contentDescription = if (fullscreenControlsExpanded) "Скрыть панель" else "Показать кнопки плеера",
                                    tint = if (fullscreenControlsExpanded) colors.textPrimary else colors.accent,
                                    modifier = Modifier.size(16.dp)
                                )
                            }
                        }
                    }
                }

                // Touch Lock transparent absorber overlay — unlock by long press (#30)
                if (isTouchLocked) {
                    @OptIn(ExperimentalFoundationApi::class)
                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .combinedClickable(
                                onClick = { showUnlockHint = true },
                                onLongClick = {
                                    isTouchLocked = false
                                    showUnlockHint = false
                                }
                            )
                    ) {
                        androidx.compose.animation.AnimatedVisibility(
                            visible = showUnlockHint,
                            enter = fadeIn(),
                            exit = fadeOut(),
                            modifier = Modifier
                                .align(Alignment.BottomCenter)
                                .padding(bottom = 26.dp)
                        ) {
                            Surface(
                                shape = CircleShape,
                                color = Color.Black.copy(alpha = 0.78f),
                                border = BorderStroke(1.dp, colors.accent.copy(alpha = 0.65f))
                            ) {
                                Row(
                                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.LockOpen,
                                        contentDescription = null,
                                        tint = colors.accent,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    Text(
                                        text = "Экран заблокирован · удерживайте для разблокировки",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = Color.White
                                    )
                                }
                            }
                        }
                    }
                }
            }
        } else if (isExpandedScreen) {
            // Adaptive Tablet 2-Pane Cinema Layout: Main Player + Details | Right Up-Next Queue
            Row(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .weight(1.45f)
                        .fillMaxHeight()
                        .verticalScroll(rememberScrollState())
                        .padding(
                            start = 24.dp,
                            end = 18.dp,
                            top = 16.dp,
                            bottom = 28.dp
                        ),
                    verticalArrangement = Arrangement.spacedBy(18.dp)
                ) {
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .aspectRatio(16f / 9f)
                            .clip(RoundedCornerShape(26.dp))
                            .border(1.dp, colors.glassBorderBrush, RoundedCornerShape(26.dp))
                    ) {
                        livePlayerContent(livePlayerParams)
                    }

                    if (showResumePrompt && savedProgress != null && savedProgress.canResume) {
                        ResumePlaybackBanner(
                            progress = savedProgress,
                            onResume = onResumeSavedPosition,
                            onStartOver = onStartFromBeginning,
                            onDismiss = onDismissResumePrompt
                        )
                    }

                    MovieDetailsSection(
                        movie = movie,
                        isFavorite = isFavorite,
                        isLiked = isLiked,
                        isWatched = isWatched,
                        isInWishlist = isInWishlist,
                        savedProgress = savedProgress,
                        playerSettings = playerSettings,
                        onOpenSettings = { showSettingsSheet = true },
                        onResumeSaved = onResumeSavedPosition,
                        onToggleFavorite = { onToggleFavorite(movie) },
                        onToggleLiked = { onToggleLiked(movie) },
                        onToggleWatched = { onToggleWatched(movie) },
                        onToggleWishlist = { onToggleWishlist(movie) },
                        onOpenAddNote = { showAddNoteDialog = true },
                        onSendToPc = { onSendToPc(savedProgress?.positionSeconds ?: 0L) },
                        mirrorBadgeLabel = activeMirrorBadge,
                        onSwitchMirror = onSwitchToNextMirror,
                        onReload = { reloadNonce++ },
                        onFullscreen = { onToggleFullscreen(true) }
                    )
                }

                // Right Vertical Divider
                Box(
                    modifier = Modifier
                        .width(0.75.dp)
                        .fillMaxHeight()
                        .background(colors.divider)
                )

                // Related Movies Queue Sidebar
                LazyColumn(
                    modifier = Modifier
                        .weight(0.65f)
                        .fillMaxHeight()
                        .background(colors.surface.copy(alpha = 0.65f)),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    item {
                        Text(
                            text = "Смотрите также",
                            style = MaterialTheme.typography.titleMedium,
                            color = colors.textPrimary,
                            modifier = Modifier.padding(bottom = 4.dp)
                        )
                    }
                    items(relatedMovies, key = { "queue_${it.kpId}" }) { item ->
                        RelatedMovieQueueRow(
                            movie = item,
                            onClick = { onSelectMovie(item) }
                        )
                    }
                }
            }
        } else {
            // Compact Phone Portrait Cinema Layout: Pinned 16:9 Player on Top + Scrollable Info & Related Below
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .aspectRatio(16f / 9f)
                    .background(Color.Black)
            ) {
                livePlayerContent(livePlayerParams)
            }

            LazyColumn(
                modifier = Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .navigationBarsPadding(),
                contentPadding = PaddingValues(
                    start = 16.dp,
                    end = 16.dp,
                    top = 16.dp,
                    bottom = 28.dp
                ),
                verticalArrangement = Arrangement.spacedBy(18.dp)
            ) {
                if (showResumePrompt && savedProgress != null && savedProgress.canResume) {
                    item {
                        ResumePlaybackBanner(
                            progress = savedProgress,
                            onResume = onResumeSavedPosition,
                            onStartOver = onStartFromBeginning,
                            onDismiss = onDismissResumePrompt
                        )
                    }
                }

                item {
                    MovieDetailsSection(
                        movie = movie,
                        isFavorite = isFavorite,
                        isLiked = isLiked,
                        isWatched = isWatched,
                        isInWishlist = isInWishlist,
                        savedProgress = savedProgress,
                        playerSettings = playerSettings,
                        onOpenSettings = { showSettingsSheet = true },
                        onResumeSaved = onResumeSavedPosition,
                        onToggleFavorite = { onToggleFavorite(movie) },
                        onToggleLiked = { onToggleLiked(movie) },
                        onToggleWatched = { onToggleWatched(movie) },
                        onToggleWishlist = { onToggleWishlist(movie) },
                        onOpenAddNote = { showAddNoteDialog = true },
                        onSendToPc = { onSendToPc(savedProgress?.positionSeconds ?: 0L) },
                        mirrorBadgeLabel = activeMirrorBadge,
                        onSwitchMirror = onSwitchToNextMirror,
                        onReload = { reloadNonce++ },
                        onFullscreen = { onToggleFullscreen(true) }
                    )
                }

                if (relatedMovies.isNotEmpty()) {
                    item {
                        Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                            Text(
                                text = "Похожие фильмы и сериалы",
                                style = MaterialTheme.typography.titleMedium,
                                color = colors.textPrimary
                            )
                            LazyRow(
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                items(relatedMovies, key = { "rel_${it.kpId}" }) { relMovie ->
                                    MoviePosterCard(
                                        movie = relMovie,
                                        onClick = { onSelectMovie(relMovie) },
                                        modifier = Modifier.width(138.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    if (showSettingsSheet) {
        PlayerSettingsBottomSheet(
            settings = playerSettings,
            activeMirror = activeMirror,
            mirrorHealthMap = mirrorHealthMap,
            sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
            isTouchLocked = isTouchLocked,
            onSelectQuality = onSelectQuality,
            onSelectSpeed = onSelectSpeed,
            onSelectAudioPreset = onSelectAudioPreset,
            onSelectDetectedTrack = onSelectDetectedTrack,
            onSelectMirror = onSelectMirror,
            onSelectSourceMode = onSelectSourceMode,
            onSelectSleepTimerMinutes = { mins ->
                sleepTimerRemainingSeconds = if (mins <= 0) 0 else mins * 60
                sleepTimerTriggeredNotice = false
            },
            onEnableTouchLock = {
                showSettingsSheet = false
                if (!isFullscreen) onToggleFullscreen(true)
                isTouchLocked = true
                showUnlockHint = true
            },
            onDismiss = { showSettingsSheet = false }
        )
    }

    if (showAddNoteDialog) {
        AddTimecodeNoteDialog(
            initialSeconds = savedProgress?.positionSeconds ?: 0L,
            onSave = { sec, text, spoiler ->
                onAddTimecodeNote(sec, text, spoiler)
                showAddNoteDialog = false
            },
            onDismiss = { showAddNoteDialog = false }
        )
    }
}

@Composable
private fun PlayerTopBar(
    movie: CatalogMovie,
    isFavorite: Boolean,
    onBack: () -> Unit,
    onMinimizeToMiniPlayer: () -> Unit,
    onOpenSettings: () -> Unit,
    onToggleFavorite: () -> Unit,
    onReload: () -> Unit,
    onToggleFullscreen: () -> Unit
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.surface)
            .statusBarsPadding()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(3.dp)
        ) {
            IconButton(onClick = onMinimizeToMiniPlayer, modifier = Modifier.size(38.dp)) {
                Icon(
                    imageVector = Icons.Rounded.KeyboardArrowDown,
                    contentDescription = "Свернуть в мини-плеер",
                    tint = colors.textPrimary,
                    modifier = Modifier.size(26.dp)
                )
            }

            Column(
                modifier = Modifier
                    .weight(1f)
                    .clickable(onClick = onBack)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.SemiBold,
                    color = colors.textPrimary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveStatusDot(color = colors.success, size = 6.dp)
                    Text(
                        text = "Встроенный плеер",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textSecondary,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            Surface(
                onClick = onOpenSettings,
                shape = RoundedCornerShape(10.dp),
                color = colors.surfaceSecondaryButton,
                border = BorderStroke(1.dp, colors.cardBorder)
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(5.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = "Настройки плеера",
                        tint = colors.accent,
                        modifier = Modifier.size(15.dp)
                    )
                    Text(
                        text = "Настройки",
                        style = MaterialTheme.typography.labelSmall,
                        color = colors.textPrimary
                    )
                }
            }

            IconButton(onClick = onReload, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Refresh,
                    contentDescription = "Перезагрузить плеер",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(onClick = onToggleFavorite, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                    contentDescription = "Избранное",
                    tint = if (isFavorite) colors.warning else colors.textSecondary,
                    modifier = Modifier.size(19.dp)
                )
            }

            IconButton(onClick = onToggleFullscreen, modifier = Modifier.size(36.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Fullscreen,
                    contentDescription = "На весь экран",
                    tint = colors.textSecondary,
                    modifier = Modifier.size(21.dp)
                )
            }
        }

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(0.75.dp)
                .background(colors.divider)
        )
    }
}

@Composable
private fun ResumePlaybackBanner(
    progress: PlaybackProgress,
    onResume: () -> Unit,
    onStartOver: () -> Unit,
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    LiquidGlassCard(
        shape = RoundedCornerShape(MauveTokens.RadiusCard),
        containerColor = colors.surface,
        borderBrush = SolidColor(colors.cardBorder),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.History,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Продолжить с ${progress.formattedPosition}?",
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.SemiBold,
                        color = colors.textPrimary
                    )
                    Text(
                        text = "Вернём вас к сохранённому моменту",
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textSecondary
                    )
                }

                IconButton(onClick = onDismiss, modifier = Modifier.size(28.dp)) {
                    Icon(
                        imageVector = Icons.Rounded.Close,
                        contentDescription = "Закрыть",
                        tint = colors.textMuted,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MauvePrimaryButton(
                    text = "Продолжить (${progress.formattedPosition})",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    onClick = onResume,
                    height = 42.dp,
                    modifier = Modifier.weight(1f)
                )
                MauveSecondaryButton(
                    text = "Сначала",
                    leadingIcon = Icons.Rounded.Replay,
                    onClick = onStartOver,
                    height = 42.dp
                )
            }
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun MovieDetailsSection(
    movie: CatalogMovie,
    isFavorite: Boolean,
    isLiked: Boolean,
    isWatched: Boolean,
    isInWishlist: Boolean,
    savedProgress: PlaybackProgress?,
    playerSettings: PlayerSettingsState,
    onOpenSettings: () -> Unit,
    onResumeSaved: () -> Unit,
    onToggleFavorite: () -> Unit,
    onToggleLiked: () -> Unit,
    onToggleWatched: () -> Unit,
    onToggleWishlist: () -> Unit,
    onOpenAddNote: () -> Unit = {},
    onSendToPc: () -> Unit = {},
    mirrorBadgeLabel: String = "Сервер 1",
    onSwitchMirror: () -> Unit = {},
    onReload: () -> Unit,
    onFullscreen: () -> Unit
) {
    val colors = CinemaTheme.colors

    Column(verticalArrangement = Arrangement.spacedBy(15.dp)) {
        // Quick Player Settings Bar (16.dp Mauve surface)
        LiquidGlassCard(
            onClick = onOpenSettings,
            shape = RoundedCornerShape(MauveTokens.RadiusCard),
            containerColor = colors.surface,
            borderBrush = SolidColor(colors.cardBorder),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 10.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerSettingBadge(
                    icon = Icons.Rounded.HighQuality,
                    label = "Качество",
                    value = playerSettings.quality.shortLabel,
                    accent = colors.accent,
                    modifier = Modifier.weight(1f)
                )
                PlayerSettingBadge(
                    icon = Icons.Rounded.GraphicEq,
                    label = "Дорожка",
                    value = playerSettings.activeAudioLabel,
                    accent = colors.accent,
                    modifier = Modifier.weight(1.15f)
                )
                PlayerSettingBadge(
                    icon = Icons.Rounded.Speed,
                    label = "Скорость",
                    value = playerSettings.speed.label,
                    accent = colors.accent,
                    modifier = Modifier.weight(0.95f)
                )
            }
        }

        // Minimalist Title & Metadata
        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                if (movie.ratingKp > 0.0) {
                    RatingPill(rating = movie.ratingKp, formatted = movie.formattedRating)
                }
                Text(
                    text = listOfNotNull(
                        movie.mediaTypeLabel,
                        movie.year.takeIf { it > 0 }?.toString(),
                        movie.duration.takeIf { it.isNotBlank() },
                        movie.country.takeIf { it.isNotBlank() }
                    ).joinToString(" · "),
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Text(
                text = movie.title,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold,
                color = colors.textPrimary
            )

            if (movie.originalTitle.isNotBlank()) {
                Text(
                    text = movie.originalTitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textMuted
                )
            }
        }

        // Flat Monochrome Action Buttons (14.dp)
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (savedProgress != null && savedProgress.canResume) {
                MauvePrimaryButton(
                    text = "Продолжить ${savedProgress.formattedPosition}",
                    leadingIcon = Icons.Rounded.PlayArrow,
                    onClick = onResumeSaved,
                    height = 40.dp
                )
            }

            if (savedProgress?.canResume == true) {
                MauveSecondaryButton(
                    text = "На весь экран",
                    leadingIcon = Icons.Rounded.Fullscreen,
                    onClick = onFullscreen,
                    height = 40.dp
                )
            } else {
                MauvePrimaryButton(
                    text = "На весь экран",
                    leadingIcon = Icons.Rounded.Fullscreen,
                    onClick = onFullscreen,
                    height = 40.dp
                )
            }

            MauveSecondaryButton(
                text = if (isLiked) "Нравится" else "Лайк",
                leadingIcon = if (isLiked) Icons.Rounded.Favorite else Icons.Rounded.FavoriteBorder,
                active = isLiked,
                onClick = onToggleLiked,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = if (isWatched) "Просмотрено" else "Отметить просмотр",
                leadingIcon = if (isWatched) Icons.Rounded.CheckCircle else Icons.Rounded.TaskAlt,
                active = isWatched,
                onClick = onToggleWatched,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = if (isInWishlist) "В желаниях" else "В желания",
                leadingIcon = Icons.Rounded.AddTask,
                active = isInWishlist,
                onClick = onToggleWishlist,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = if (isFavorite) "В избранном" else "Сохранить",
                leadingIcon = if (isFavorite) Icons.Rounded.Bookmark else Icons.Rounded.BookmarkBorder,
                active = isFavorite,
                onClick = onToggleFavorite,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = "Заметка",
                leadingIcon = Icons.Rounded.EditNote,
                onClick = onOpenAddNote,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = "На ПК",
                leadingIcon = Icons.Rounded.CastConnected,
                onClick = onSendToPc,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = "$mirrorBadgeLabel ⇄",
                leadingIcon = Icons.Rounded.SwapHoriz,
                onClick = onSwitchMirror,
                height = 40.dp
            )

            MauveSecondaryButton(
                text = "Обновить",
                leadingIcon = Icons.Rounded.Refresh,
                onClick = onReload,
                height = 40.dp
            )
        }

        // Calm Genre Text Line
        if (movie.genres.isNotEmpty()) {
            Text(
                text = movie.genres.joinToString(" · "),
                style = MaterialTheme.typography.bodySmall,
                color = colors.textSecondary
            )
        }

        // Synopsis Card (16.dp)
        if (movie.synopsis.isNotBlank()) {
            LiquidGlassCard(
                shape = RoundedCornerShape(MauveTokens.RadiusCard),
                containerColor = colors.surface,
                borderBrush = SolidColor(colors.cardBorder),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = "О фильме",
                        style = MaterialTheme.typography.titleSmall,
                        color = colors.textPrimary
                    )
                    Text(
                        text = movie.synopsis,
                        style = MaterialTheme.typography.bodyMedium,
                        color = colors.textSecondary
                    )
                }
            }
        }
    }
}

@Composable
private fun PlayerSettingBadge(
    icon: ImageVector,
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Row(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(colors.surfaceElevated)
            .padding(horizontal = 10.dp, vertical = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = accent,
            modifier = Modifier.size(17.dp)
        )
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = colors.textMuted,
                maxLines = 1
            )
            Text(
                text = value,
                style = MaterialTheme.typography.labelLarge,
                color = colors.textPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PlayerSettingsBottomSheet(
    settings: PlayerSettingsState,
    activeMirror: PlayerMirror,
    mirrorHealthMap: Map<PlayerMirror, MirrorHealthSnapshot> = emptyMap(),
    sleepTimerRemainingSeconds: Int = 0,
    isTouchLocked: Boolean = false,
    onSelectQuality: (VideoQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectAudioPreset: (AudioTrackPreset) -> Unit,
    onSelectDetectedTrack: (Int) -> Unit,
    onSelectMirror: (PlayerMirror) -> Unit,
    onSelectSourceMode: (SourceSelectionMode) -> Unit = {},
    onSelectSleepTimerMinutes: (Int) -> Unit = {},
    onEnableTouchLock: () -> Unit = {},
    onDismiss: () -> Unit
) {
    val colors = CinemaTheme.colors
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = colors.glassStrongFill,
        contentColor = colors.textPrimary,
        shape = RoundedCornerShape(topStart = 34.dp, topEnd = 34.dp),
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 6.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(colors.textMuted.copy(alpha = 0.45f))
            )
        }
    ) {
        PlayerSettingsContent(
            settings = settings,
            activeMirror = activeMirror,
            mirrorHealthMap = mirrorHealthMap,
            sleepTimerRemainingSeconds = sleepTimerRemainingSeconds,
            isTouchLocked = isTouchLocked,
            onSelectQuality = onSelectQuality,
            onSelectSpeed = onSelectSpeed,
            onSelectAudioPreset = onSelectAudioPreset,
            onSelectDetectedTrack = onSelectDetectedTrack,
            onSelectMirror = onSelectMirror,
            onSelectSourceMode = onSelectSourceMode,
            onSelectSleepTimerMinutes = onSelectSleepTimerMinutes,
            onEnableTouchLock = onEnableTouchLock,
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 12.dp)
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun PlayerSettingsContent(
    settings: PlayerSettingsState,
    activeMirror: PlayerMirror,
    mirrorHealthMap: Map<PlayerMirror, MirrorHealthSnapshot> = emptyMap(),
    sleepTimerRemainingSeconds: Int = 0,
    isTouchLocked: Boolean = false,
    onSelectQuality: (VideoQuality) -> Unit,
    onSelectSpeed: (PlaybackSpeed) -> Unit,
    onSelectAudioPreset: (AudioTrackPreset) -> Unit,
    onSelectDetectedTrack: (Int) -> Unit,
    onSelectMirror: (PlayerMirror) -> Unit,
    onSelectSourceMode: (SourceSelectionMode) -> Unit = {},
    onSelectSleepTimerMinutes: (Int) -> Unit = {},
    onEnableTouchLock: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    val colors = CinemaTheme.colors
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(40.dp)
                    .clip(CircleShape)
                    .background(colors.accentSoft)
                    .border(1.dp, colors.accentGlowBorderBrush, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.Tune,
                    contentDescription = null,
                    tint = colors.accent,
                    modifier = Modifier.size(20.dp)
                )
            }
            Column {
                Text(
                    text = "Настройки плеера",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    color = colors.textPrimary
                )
                Text(
                    text = "Качество, аудиодорожка и скорость",
                    style = MaterialTheme.typography.bodySmall,
                    color = colors.textSecondary
                )
            }
        }

        // 1. Video Quality
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSectionTitle(
                icon = Icons.Rounded.HighQuality,
                title = "Качество видео",
                accent = colors.accent
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                VideoQuality.entries.forEach { quality ->
                    SelectableSettingChip(
                        label = quality.label,
                        selected = settings.quality == quality,
                        activeBrush = colors.accentBrush,
                        selectedTextColor = colors.onAccent,
                        onClick = { onSelectQuality(quality) }
                    )
                }
            }
        }

        // 2. Audio Track / Voiceover
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSectionTitle(
                icon = Icons.Rounded.GraphicEq,
                title = "Аудиодорожка и озвучка",
                accent = colors.danger
            )

            if (settings.detectedTracks.isNotEmpty()) {
                Text(
                    text = "Доступные потоки плеера",
                    style = MaterialTheme.typography.labelMedium,
                    color = colors.textSecondary
                )
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    settings.detectedTracks.forEach { track ->
                        val isSelected = track.index == settings.selectedTrackIndex ||
                            (settings.selectedTrackIndex == null && track.isActive)
                        Surface(
                            onClick = { onSelectDetectedTrack(track.index) },
                            shape = RoundedCornerShape(18.dp),
                            color = if (isSelected) colors.accentSoft else colors.surfaceElevated,
                            border = BorderStroke(
                                1.dp,
                                if (isSelected) colors.accent.copy(alpha = 0.65f) else colors.divider
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = track.cleanLabel,
                                    style = MaterialTheme.typography.bodyMedium,
                                    fontWeight = if (isSelected) FontWeight.SemiBold else FontWeight.Normal,
                                    color = if (isSelected) colors.accent else colors.textPrimary,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                if (isSelected) {
                                    Icon(
                                        imageVector = Icons.Rounded.Check,
                                        contentDescription = "Выбрано",
                                        tint = colors.accent,
                                        modifier = Modifier.size(18.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Text(
                text = "Предпочитаемая озвучка",
                style = MaterialTheme.typography.labelMedium,
                color = colors.textSecondary
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                AudioTrackPreset.entries.forEach { preset ->
                    val selected = settings.audioPreset == preset && settings.selectedTrackIndex == null
                    SelectableSettingChip(
                        label = preset.label,
                        selected = selected,
                        activeBrush = colors.accentBrush,
                        selectedTextColor = colors.onAccent,
                        onClick = { onSelectAudioPreset(preset) }
                    )
                }
            }
        }

        // 3. Playback Speed
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSectionTitle(
                icon = Icons.Rounded.Speed,
                title = "Скорость воспроизведения",
                accent = colors.success
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlaybackSpeed.entries.forEach { speed ->
                    SelectableSettingChip(
                        label = speed.label,
                        selected = settings.speed == speed,
                        activeBrush = colors.accentBrush,
                        selectedTextColor = colors.onAccent,
                        onClick = { onSelectSpeed(speed) }
                    )
                }
            }
        }

        // 4. Auto / Manual Source & Mirror Selector
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSectionTitle(
                icon = Icons.Rounded.SwapHoriz,
                title = "Источник видео (${settings.sourceSelectionMode.shortLabel})",
                accent = colors.warning
            )
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                SourceSelectionMode.entries.forEach { mode ->
                    SelectableSettingChip(
                        label = mode.shortLabel,
                        selected = settings.sourceSelectionMode == mode,
                        activeBrush = colors.accentBrush,
                        selectedTextColor = colors.onAccent,
                        onClick = { onSelectSourceMode(mode) }
                    )
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                PlayerMirror.entries.forEach { mirror ->
                    val snap = mirrorHealthMap[mirror]
                    val label = if (snap != null && snap.ewmaLatencyMs > 0L) {
                        "${mirror.label} · ${snap.badgeText}"
                    } else {
                        mirror.label
                    }
                    SelectableSettingChip(
                        label = label,
                        selected = activeMirror == mirror,
                        activeBrush = colors.accentBrush,
                        selectedTextColor = colors.onAccent,
                        onClick = { onSelectMirror(mirror) }
                    )
                }
            }
        }

        // 5. Sleep Timer & Touch Lock (#30)
        Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
            SettingsSectionTitle(
                icon = Icons.Rounded.Bedtime,
                title = if (sleepTimerRemainingSeconds > 0) {
                    val m = sleepTimerRemainingSeconds / 60
                    val s = sleepTimerRemainingSeconds % 60
                    String.format(java.util.Locale.US, "Таймер сна (%d:%02d)", m, s)
                } else {
                    "Таймер сна и блокировка"
                },
                accent = colors.accent
            )
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                listOf(0 to "Выкл", 15 to "15 мин", 30 to "30 мин", 45 to "45 мин", 60 to "60 мин").forEach { (mins, label) ->
                    val selected = if (mins == 0) sleepTimerRemainingSeconds == 0
                    else sleepTimerRemainingSeconds in ((mins - 1) * 60 + 1)..(mins * 60)
                    SelectableSettingChip(
                        label = label,
                        selected = selected,
                        activeBrush = colors.accentBrush,
                        selectedTextColor = colors.onAccent,
                        onClick = { onSelectSleepTimerMinutes(mins) }
                    )
                }
                SelectableSettingChip(
                    label = if (isTouchLocked) "Экран заблокирован" else "Заблокировать экран",
                    selected = isTouchLocked,
                    activeBrush = colors.accentBrush,
                    selectedTextColor = colors.onAccent,
                    onClick = onEnableTouchLock
                )
            }
        }
    }
}

@Composable
private fun SettingsSectionTitle(
    icon: ImageVector,
    title: String,
    accent: Color
) {
    val colors = CinemaTheme.colors
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(7.dp)
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(18.dp)
        )
        Text(
            text = title,
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.SemiBold,
            color = colors.textPrimary
        )
    }
}

@Composable
private fun SelectableSettingChip(
    label: String,
    selected: Boolean,
    activeBrush: Brush,
    selectedTextColor: Color = Color.White,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    Box(
        modifier = Modifier
            .clip(CircleShape)
            .background(
                brush = if (selected) activeBrush else SolidColor(colors.surfaceElevated)
            )
            .border(
                width = 1.dp,
                color = if (selected) Color.Transparent else colors.divider,
                shape = CircleShape
            )
            .clickable(onClick = onClick)
            .padding(horizontal = 15.dp, vertical = 9.dp)
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            fontWeight = if (selected) FontWeight.SemiBold else FontWeight.Medium,
            color = if (selected) selectedTextColor else colors.textSecondary
        )
    }
}

@Composable
private fun RelatedMovieQueueRow(
    movie: CatalogMovie,
    onClick: () -> Unit
) {
    val colors = CinemaTheme.colors
    LiquidGlassCard(
        onClick = onClick,
        shape = RoundedCornerShape(22.dp),
        containerColor = colors.surfaceElevated,
        borderBrush = colors.subtleGlassBorderBrush,
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(width = 48.dp, height = 64.dp)
                    .clip(RoundedCornerShape(13.dp))
            ) {
                MoviePosterArtwork(movie = movie, compact = true, modifier = Modifier.fillMaxSize())
            }
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(3.dp)
            ) {
                Text(
                    text = movie.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = colors.textPrimary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    if (movie.ratingKp > 0.0) {
                        RatingPill(rating = movie.ratingKp, formatted = movie.formattedRating)
                    }
                    Text(
                        text = movie.year.takeIf { it > 0 }?.toString().orEmpty(),
                        style = MaterialTheme.typography.bodySmall,
                        color = colors.textMuted
                    )
                }
            }
        }
    }
}

/**
 * Redirect-safe, ad-cleaned embedded cinema player WebView.
 *
 * Key guarantees:
 * 1. Loads [watchUrl] immediately inside factory() and update() whenever movie/mirror/nonce changes.
 * 2. Allows HTTP server redirects (e.g. kinokino.red -> brogiro.lat/watch?id=...) while locking out
 *    external apps, popups, and ad domains.
 * 3. Bridges live Kinobox player tracks, playback speed, and quality controls via JavascriptInterface.
 */
@SuppressLint("SetJavaScriptEnabled")
@Composable
private fun EmbeddedCinemaPlayerView(
    watchUrl: String,
    movie: CatalogMovie,
    activeMirror: PlayerMirror,
    playerSettings: PlayerSettingsState,
    reloadNonce: Int,
    showLoadingVeil: Boolean,
    loadingProgress: Int,
    errorMessage: String?,
    pendingSeekSeconds: Long?,
    onLoadingVeilChanged: (Boolean) -> Unit,
    onProgressChanged: (Int) -> Unit,
    onErrorChanged: (String?) -> Unit,
    onRetry: () -> Unit,
    onDetectedTracksChanged: (List<DetectedPlayerTrack>) -> Unit,
    onPlaybackTimeReported: (Long, Long) -> Unit,
    onSeekConsumed: () -> Unit,
    onNativeFullscreenChanged: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    if (LocalInspectionMode.current) {
        PlayerPreviewStage(
            movie = movie,
            activeMirror = activeMirror,
            playerSettings = playerSettings,
            modifier = modifier
        )
        return
    }

    val loadSignature = "$watchUrl#$reloadNonce"
    val latestMovieId by rememberUpdatedState(movie.kpId)
    val latestSettings by rememberUpdatedState(playerSettings)
    val latestOnVeil by rememberUpdatedState(onLoadingVeilChanged)
    val latestOnProgress by rememberUpdatedState(onProgressChanged)
    val latestOnError by rememberUpdatedState(onErrorChanged)
    val latestOnTracks by rememberUpdatedState(onDetectedTracksChanged)
    val latestOnTimeReported by rememberUpdatedState(onPlaybackTimeReported)
    val latestOnFullscreen by rememberUpdatedState(onNativeFullscreenChanged)

    var webViewRef by remember { mutableStateOf<WebView?>(null) }
    var customFullscreenView by remember { mutableStateOf<View?>(null) }
    var customViewCallback by remember { mutableStateOf<WebChromeClient.CustomViewCallback?>(null) }

    val progressFraction by animateFloatAsState(
        targetValue = if (loadingProgress in 1..99) (loadingProgress / 100f).coerceIn(0.08f, 0.98f) else 0f,
        label = "player_load_progress"
    )

    val latestOnSeekConsumed by rememberUpdatedState(onSeekConsumed)

    // Execute pending resume/restart seek with bounded retry until the <video> element is ready
    LaunchedEffect(pendingSeekSeconds, webViewRef) {
        val targetSeconds = pendingSeekSeconds ?: return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        val seekJs = buildSeekToJs(targetSeconds)
        var applied = false
        for (attempt in 0 until 15) {
            if (applied) break
            val defer = kotlinx.coroutines.CompletableDeferred<Boolean>()
            wv.evaluateJavascript(seekJs) { rawResult ->
                defer.complete(rawResult?.contains("APPLIED") == true)
            }
            applied = defer.await()
            if (!applied) {
                delay(800L)
            }
        }
        latestOnSeekConsumed()
    }

    // Apply live playback speed whenever user changes it
    LaunchedEffect(playerSettings.speed, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        wv.evaluateJavascript(buildApplySpeedJs(playerSettings.speed.rate), null)
    }

    // Apply quality preference whenever user changes it
    LaunchedEffect(playerSettings.quality, webViewRef) {
        val wv = webViewRef ?: return@LaunchedEffect
        wv.evaluateJavascript(
            buildApplyQualityJs(
                shortLabel = playerSettings.quality.shortLabel,
                resolutionHint = playerSettings.quality.resolutionHint
            ),
            null
        )
    }

    // Apply selected detected track index
    LaunchedEffect(playerSettings.selectedTrackIndex, webViewRef) {
        val idx = playerSettings.selectedTrackIndex ?: return@LaunchedEffect
        val wv = webViewRef ?: return@LaunchedEffect
        wv.evaluateJavascript(buildSelectTrackIndexJs(idx), null)
    }

    // Apply default audio preset / custom voiceover or explicit track index once player tracks appear
    var autoAppliedAudioSignature by remember(loadSignature) { mutableStateOf("") }
    LaunchedEffect(
        playerSettings.selectedTrackIndex,
        playerSettings.audioPreset,
        playerSettings.customVoiceover,
        playerSettings.detectedTracks,
        webViewRef
    ) {
        val wv = webViewRef ?: return@LaunchedEffect
        val explicitIdx = playerSettings.selectedTrackIndex
        if (explicitIdx != null) {
            val activeMatches = playerSettings.detectedTracks.any { it.index == explicitIdx && it.isActive }
            if (!activeMatches && playerSettings.detectedTracks.isNotEmpty()) {
                val sig = "$loadSignature|idx:$explicitIdx"
                if (sig != autoAppliedAudioSignature) {
                    autoAppliedAudioSignature = sig
                    wv.evaluateJavascript(buildSelectTrackIndexJs(explicitIdx), null)
                }
            }
            return@LaunchedEffect
        }
        val keywords = playerSettings.effectiveAudioKeywords
        if (keywords.isEmpty()) return@LaunchedEffect
        val sig = "$loadSignature|${keywords.joinToString(",")}|${playerSettings.detectedTracks.size > 0}"
        if (sig == autoAppliedAudioSignature) return@LaunchedEffect
        autoAppliedAudioSignature = sig
        wv.evaluateJavascript(buildSelectPresetJs(keywords), null)
    }

    DisposableEffect(Unit) {
        onDispose {
            customViewCallback?.onCustomViewHidden()
            webViewRef?.apply {
                removeJavascriptInterface(JS_BRIDGE_NAME)
                stopLoading()
                destroy()
            }
            webViewRef = null
        }
    }

    Box(modifier = modifier.background(Color.Black)) {
        AndroidView(
            modifier = Modifier.fillMaxSize(),
            factory = { context ->
                val mainHandler = Handler(Looper.getMainLooper())
                var resolvedMirrorHost = activeMirror.host.lowercase()

                WebView(context).apply {
                    layoutParams = ViewGroup.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT,
                        ViewGroup.LayoutParams.MATCH_PARENT
                    )
                    setBackgroundColor(AndroidColor.BLACK)

                    settings.apply {
                        javaScriptEnabled = true
                        domStorageEnabled = true
                        databaseEnabled = true
                        loadWithOverviewMode = true
                        useWideViewPort = true
                        mediaPlaybackRequiresUserGesture = false
                        mixedContentMode = WebSettings.MIXED_CONTENT_COMPATIBILITY_MODE
                        javaScriptCanOpenWindowsAutomatically = false
                        setSupportMultipleWindows(false)
                        builtInZoomControls = false
                        displayZoomControls = false
                        // Standard Chrome Mobile UA prevents CDN player throttling on WebView "; wv)" marker
                        userAgentString = CHROME_MOBILE_UA
                    }

                    CookieManager.getInstance().setAcceptCookie(true)
                    CookieManager.getInstance().setAcceptThirdPartyCookies(this, true)

                    addJavascriptInterface(
                        KinoPlayerJsBridge(
                            onTracksJson = { json ->
                                val parsed = parseDetectedTracksJson(json)
                                mainHandler.post { latestOnTracks(parsed) }
                            },
                            onProgressUpdate = { posSec, durSec ->
                                mainHandler.post { latestOnTimeReported(posSec, durSec) }
                            }
                        ),
                        JS_BRIDGE_NAME
                    )

                    webViewClient = object : WebViewClient() {
                        override fun shouldInterceptRequest(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): WebResourceResponse? {
                            val host = request?.url?.host?.lowercase() ?: return null
                            val isBlockedAd = BLOCKED_AD_HOSTS.any { blocked ->
                                host == blocked || host.endsWith(".$blocked")
                            }
                            if (isBlockedAd) {
                                return WebResourceResponse(
                                    "application/javascript",
                                    "utf-8",
                                    ByteArrayInputStream(ByteArray(0))
                                )
                            }
                            return super.shouldInterceptRequest(view, request)
                        }

                        override fun shouldOverrideUrlLoading(
                            view: WebView?,
                            request: WebResourceRequest?
                        ): Boolean {
                            val req = request ?: return false
                            val targetUrl = req.url?.toString() ?: return false

                            // Always allow sub-frame embedded video players (Alloha, Kodik, Collaps, etc.)
                            if (!req.isForMainFrame) {
                                return false
                            }

                            val uri = runCatching { URI(targetUrl) }.getOrNull() ?: return true
                            val scheme = uri.scheme?.lowercase()
                            // Never hand off to external apps or system browsers (tg://, intent://, etc.)
                            if (scheme !in ALLOWED_WEB_SCHEMES) {
                                return true
                            }

                            // Rewrite any kinopoisk.ru film/series link back into kinokino.red
                            val rewritten = UrlInterceptor.toKinokinoUrl(targetUrl)
                            if (rewritten != null) {
                                view?.loadUrl(rewritten)
                                return true
                            }

                            val host = uri.host?.lowercase().orEmpty()
                            val pathAndQuery = "${uri.rawPath.orEmpty()}?${uri.rawQuery.orEmpty()}".lowercase()

                            // Always allow HTTP server redirects from kinokino.red / sspoisk.ru
                            // to their active rotating mirror (e.g. brogiro.lat/watch?id=...)
                            if (req.isRedirect) {
                                if (host.isNotBlank()) resolvedMirrorHost = host
                                return false
                            }

                            val isMediaWatchRoute = pathAndQuery.contains(latestMovieId) ||
                                pathAndQuery.contains("/watch") ||
                                pathAndQuery.contains("/film/") ||
                                pathAndQuery.contains("/series/")

                            val isSameMirror = host.isNotBlank() && (
                                host == resolvedMirrorHost ||
                                    host.endsWith(".$resolvedMirrorHost") ||
                                    host == "kinokino.red" ||
                                    host.endsWith(".kinokino.red") ||
                                    host == "sspoisk.ru" ||
                                    host.endsWith(".sspoisk.ru")
                                )

                            if (isMediaWatchRoute || isSameMirror) {
                                if (host.isNotBlank()) resolvedMirrorHost = host
                                return false
                            }

                            // Block unrelated popup ad domains so the user stays inside the player
                            return true
                        }

                        override fun onPageStarted(view: WebView?, url: String?, favicon: Bitmap?) {
                            super.onPageStarted(view, url, favicon)
                            val host = url?.let { runCatching { URI(it).host?.lowercase() }.getOrNull() }
                            if (!host.isNullOrBlank()) {
                                resolvedMirrorHost = host
                            }
                            latestOnError(null)
                        }

                        override fun onPageCommitVisible(view: WebView?, url: String?) {
                            super.onPageCommitVisible(view, url)
                            latestOnVeil(false)
                            view?.evaluateJavascript(PLAYER_CLEANUP_CSS_JS, null)
                        }

                        override fun onPageFinished(view: WebView?, url: String?) {
                            super.onPageFinished(view, url)
                            latestOnVeil(false)
                            latestOnProgress(100)
                            view?.let { wv ->
                                wv.evaluateJavascript(PLAYER_CLEANUP_CSS_JS, null)
                                wv.evaluateJavascript(INSTALL_PLAYER_BRIDGE_JS, null)
                                wv.evaluateJavascript(buildApplySpeedJs(latestSettings.speed.rate), null)
                                if (latestSettings.quality != VideoQuality.AUTO) {
                                    val qualityJs = buildApplyQualityJs(
                                        latestSettings.quality.shortLabel,
                                        latestSettings.quality.resolutionHint
                                    )
                                    wv.evaluateJavascript(qualityJs, null)
                                    mainHandler.postDelayed({ wv.evaluateJavascript(qualityJs, null) }, 1400L)
                                }
                                val explicitIdx = latestSettings.selectedTrackIndex
                                val voiceKeywords = latestSettings.effectiveAudioKeywords
                                if (explicitIdx != null) {
                                    val idxJs = buildSelectTrackIndexJs(explicitIdx)
                                    mainHandler.postDelayed({ wv.evaluateJavascript(idxJs, null) }, 1100L)
                                    mainHandler.postDelayed({ wv.evaluateJavascript(idxJs, null) }, 2600L)
                                } else if (voiceKeywords.isNotEmpty()) {
                                    val presetJs = buildSelectPresetJs(voiceKeywords)
                                    mainHandler.postDelayed({ wv.evaluateJavascript(presetJs, null) }, 1100L)
                                    mainHandler.postDelayed({ wv.evaluateJavascript(presetJs, null) }, 2600L)
                                }
                            }
                        }

                        override fun onReceivedError(
                            view: WebView?,
                            request: WebResourceRequest?,
                            error: WebResourceError?
                        ) {
                            super.onReceivedError(view, request, error)
                            if (request?.isForMainFrame == true) {
                                latestOnVeil(false)
                                latestOnError(
                                    error?.description?.toString() ?: "Не удалось загрузить плеер"
                                )
                            }
                        }
                    }

                    webChromeClient = object : WebChromeClient() {
                        override fun onProgressChanged(view: WebView?, newProgress: Int) {
                            super.onProgressChanged(view, newProgress)
                            latestOnProgress(newProgress)
                            if (newProgress >= 65) {
                                latestOnVeil(false)
                            }
                        }

                        override fun onShowCustomView(view: View?, callback: CustomViewCallback?) {
                            customFullscreenView = view
                            customViewCallback = callback
                            latestOnFullscreen(true)
                            mainHandler.post {
                                context.findMainActivity()?.setImmersiveFullscreen(true)
                            }
                        }

                        override fun onHideCustomView() {
                            customFullscreenView = null
                            customViewCallback?.onCustomViewHidden()
                            customViewCallback = null
                            latestOnFullscreen(false)
                            mainHandler.post {
                                context.findMainActivity()?.setImmersiveFullscreen(false)
                            }
                        }
                    }

                    // Immediately load the movie URL on first frame (no manual Refresh needed!)
                    tag = loadSignature
                    webViewRef = this
                    loadUrl(watchUrl)
                }
            },
            update = { wv ->
                if (wv.tag != loadSignature) {
                    wv.tag = loadSignature
                    wv.stopLoading()
                    wv.loadUrl(watchUrl)
                }
            }
        )

        // Slim top progress bar while video/scripts finish initializing
        if (loadingProgress in 1..99 && errorMessage == null) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopStart)
                    .fillMaxWidth(progressFraction)
                    .height(2.5.dp)
                    .background(CinemaTheme.colors.accentBrush)
            )
        }

        // Fullscreen HTML5 Video Host
        customFullscreenView?.let { fullscreenView ->
            AndroidView(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color.Black),
                factory = { context ->
                    FrameLayout(context).apply {
                        setBackgroundColor(AndroidColor.BLACK)
                        (fullscreenView.parent as? ViewGroup)?.removeView(fullscreenView)
                        addView(
                            fullscreenView,
                            FrameLayout.LayoutParams(
                                ViewGroup.LayoutParams.MATCH_PARENT,
                                ViewGroup.LayoutParams.MATCH_PARENT
                            )
                        )
                    }
                }
            )
        }

        // Brief Non-Blocking Loading Overlay (auto-dismisses on first paint or safety timeout)
        val colors = CinemaTheme.colors
        AnimatedVisibility(
            visible = showLoadingVeil && errorMessage == null,
            enter = fadeIn(),
            exit = fadeOut(),
            modifier = Modifier.fillMaxSize()
        ) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MauveTokens.Background.copy(alpha = 0.90f)),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    CircularProgressIndicator(
                        color = colors.accent,
                        trackColor = colors.divider,
                        strokeWidth = 2.5.dp,
                        modifier = Modifier.size(32.dp)
                    )
                    Text(
                        text = "Запуск плеера...",
                        style = MaterialTheme.typography.labelLarge,
                        color = MauveTokens.TextPrimary
                    )
                    Text(
                        text = activeMirror.label,
                        style = MaterialTheme.typography.labelSmall,
                        color = MauveTokens.TextSecondary
                    )
                }
            }
        }

        // Error State Overlay inside Player Viewport
        if (errorMessage != null) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(MauveTokens.Background.copy(alpha = 0.94f))
                    .padding(16.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.WifiOff,
                        contentDescription = null,
                        tint = colors.accent,
                        modifier = Modifier.size(28.dp)
                    )
                    Text(
                        text = "Источник временно недоступен",
                        style = MaterialTheme.typography.titleSmall,
                        color = MauveTokens.TextPrimary
                    )
                    Text(
                        text = "Попробуйте повторить или переключить источник ниже",
                        style = MaterialTheme.typography.bodySmall,
                        color = MauveTokens.TextSecondary
                    )
                    MauvePrimaryButton(
                        text = "Повторить",
                        onClick = onRetry,
                        height = 40.dp
                    )
                }
            }
        }
    }
}

private data class LivePlayerParams(
    val watchUrl: String,
    val movie: CatalogMovie,
    val activeMirror: PlayerMirror,
    val playerSettings: PlayerSettingsState,
    val reloadNonce: Int,
    val showLoadingVeil: Boolean,
    val loadingProgress: Int,
    val errorMessage: String?,
    val pendingSeekSeconds: Long?
)

private class KinoPlayerJsBridge(
    private val onTracksJson: (String) -> Unit,
    private val onProgressUpdate: (Long, Long) -> Unit
) {
    @JavascriptInterface
    fun onTracksDetected(json: String) {
        onTracksJson(json)
    }

    @JavascriptInterface
    fun onPlaybackProgress(positionSeconds: Long, durationSeconds: Long) {
        onProgressUpdate(positionSeconds, durationSeconds)
    }
}

private val tracksListAdapter = Moshi.Builder().build().adapter<List<Map<String, Any?>>>(
    Types.newParameterizedType(
        List::class.java,
        Types.newParameterizedType(Map::class.java, String::class.java, Any::class.java)
    )
)

internal fun parseDetectedTracksJson(rawJson: String): List<DetectedPlayerTrack> {
    if (rawJson.isBlank()) return emptyList()
    return runCatching {
        val list = tracksListAdapter.fromJson(rawJson).orEmpty()
        list.mapIndexedNotNull { fallbackIdx, item ->
            val label = (item["label"] as? String)?.trim().orEmpty()
            if (label.isBlank()) return@mapIndexedNotNull null
            val index = (item["index"] as? Number)?.toInt() ?: fallbackIdx
            val active = item["active"] as? Boolean ?: false
            DetectedPlayerTrack(index = index, label = label, isActive = active)
        }
    }.getOrDefault(emptyList())
}

@Composable
private fun PlayerPreviewStage(
    movie: CatalogMovie,
    activeMirror: PlayerMirror,
    playerSettings: PlayerSettingsState,
    modifier: Modifier = Modifier
) {
    val accent = Color(movie.accentHex)
    Box(
        modifier = modifier
            .background(
                Brush.linearGradient(
                    colors = listOf(accent, Color(0xFF14111B), Color.Black)
                )
            )
    ) {
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .size(64.dp)
                .clip(CircleShape)
                .background(CinemaTheme.colors.accentBrush),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.PlayArrow,
                contentDescription = null,
                tint = CinemaTheme.colors.onAccent,
                modifier = Modifier.size(36.dp)
            )
        }

        Column(
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .fillMaxWidth()
                .background(
                    Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f)))
                )
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(6.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    LiveStatusDot(color = CinemaTheme.colors.accent, size = 6.dp)
                    Text(
                        text = "${playerSettings.quality.shortLabel} · ${playerSettings.speed.label} · ${activeMirror.label}",
                        style = MaterialTheme.typography.labelSmall,
                        color = MauveTokens.TextPrimary
                    )
                }
                Text(
                    text = "00:14:28 / 02:49:00",
                    style = MaterialTheme.typography.labelSmall,
                    color = MauveTokens.TextSecondary
                )
            }
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(4.dp)
                    .clip(CircleShape)
                    .background(Color.White.copy(alpha = 0.2f))
            ) {
                Box(
                    modifier = Modifier
                        .fillMaxWidth(0.24f)
                        .height(4.dp)
                        .clip(CircleShape)
                        .background(CinemaTheme.colors.accentBrush)
                )
            }
        }
    }
}

private const val JS_BRIDGE_NAME = "KinoAndroidBridge"

private const val CHROME_MOBILE_UA =
    "Mozilla/5.0 (Linux; Android 14; Pixel 8) AppleWebKit/537.36 (KHTML, like Gecko) Chrome/126.0.0.0 Mobile Safari/537.36"

private val ALLOWED_WEB_SCHEMES = setOf("http", "https", "about", "blob", "data")

private val BLOCKED_AD_HOSTS = setOf(
    "deltarockme.com",
    "vak345.com",
    "mc.yandex.ru",
    "counter.yadro.ru",
    "doubleclick.net",
    "googlesyndication.com",
    "google-analytics.com",
    "adservice.google.com"
)

private const val PLAYER_CLEANUP_CSS_JS = """
(function() {
  try {
    var id = '__kino_clean_css';
    if (!document.getElementById(id)) {
      var st = document.createElement('style');
      st.id = id;
      st.textContent = `
        html, body { margin: 0 !important; padding: 0 !important; background: #000 !important; overflow: hidden !important; height: 100% !important; width: 100% !important; }
        #tgWrapper, .brand, .topAdPad, #TopAdMb, .adDown, #movie_video { display: none !important; visibility: hidden !important; height: 0 !important; }
        .kinobox__menu, .kinobox__menu--list, .kinobox__menu--button, .kinobox__menuButton, .kinobox__menuBody {
          position: fixed !important; left: -9999px !important; top: -9999px !important;
          opacity: 0 !important; pointer-events: none !important; width: 0 !important; height: 0 !important; overflow: hidden !important;
        }
        .wrapper, .mainContainer, .content, .kinobox, .kinobox__iframeWrapper, .kinobox__iframe {
          width: 100% !important; height: 100% !important; max-width: 100% !important; max-height: 100% !important;
          margin: 0 !important; padding: 0 !important; border: 0 !important;
        }
      `;
      (document.head || document.documentElement).appendChild(st);
    }
  } catch (e) {}
})();
"""

private const val INSTALL_PLAYER_BRIDGE_JS = """
(function() {
  try {
    function scanKinoboxTracks() {
      var nodes = document.querySelectorAll('.kinobox__menuItem');
      if (!nodes || nodes.length === 0) return;
      var list = [];
      for (var i = 0; i < nodes.length; i++) {
        var el = nodes[i];
        var txt = (el.innerText || el.textContent || '').replace(/\s+/g, ' ').trim();
        if (txt) {
          list.push({
            index: i,
            label: txt,
            active: el.classList.contains('kinobox__menuItem--active')
          });
        }
      }
      if (list.length > 0 && window.KinoAndroidBridge && window.KinoAndroidBridge.onTracksDetected) {
        window.KinoAndroidBridge.onTracksDetected(JSON.stringify(list));
      }
    }

    window.__kinoScanTracks = scanKinoboxTracks;
    scanKinoboxTracks();

    if (!window.__kinoObserverInstalled) {
      window.__kinoObserverInstalled = true;
      var obs = new MutationObserver(function() {
        scanKinoboxTracks();
        if (window.__kinoDesiredSpeed) {
          window.__kinoApplySpeedToDom(window.__kinoDesiredSpeed);
        }
      });
      obs.observe(document.documentElement, { childList: true, subtree: true, attributes: true });
      setTimeout(scanKinoboxTracks, 900);
      setTimeout(scanKinoboxTracks, 2200);
    }

    window.__kinoApplySpeedToDom = function(rate) {
      window.__kinoDesiredSpeed = rate;
      try {
        var videos = document.querySelectorAll('video');
        for (var i = 0; i < videos.length; i++) {
          videos[i].playbackRate = rate;
        }
        var frames = document.querySelectorAll('iframe');
        for (var j = 0; j < frames.length; j++) {
          try {
            var doc = frames[j].contentDocument;
            if (doc) {
              var innerVideos = doc.querySelectorAll('video');
              for (var k = 0; k < innerVideos.length; k++) {
                innerVideos[k].playbackRate = rate;
              }
            }
          } catch (e) {}
          try {
            frames[j].contentWindow.postMessage({ api: 'speed', set: rate, event: 'setPlaybackRate', playbackRate: rate }, '*');
          } catch (e) {}
        }
      } catch (e) {}
    };

    if (!window.__kinoProgressPoller) {
      window.__kinoProgressPoller = setInterval(function() {
        try {
          var v = document.querySelector('video');
          if (!v) {
            var frames = document.querySelectorAll('iframe');
            for (var j = 0; j < frames.length; j++) {
              try {
                if (frames[j].contentDocument) {
                  var iv = frames[j].contentDocument.querySelector('video');
                  if (iv) { v = iv; break; }
                }
              } catch (e) {}
            }
          }
          if (v && !isNaN(v.currentTime) && v.currentTime >= 5) {
            var dur = (!isNaN(v.duration) && isFinite(v.duration)) ? Math.floor(v.duration) : 0;
            if (window.KinoAndroidBridge && window.KinoAndroidBridge.onPlaybackProgress) {
              window.KinoAndroidBridge.onPlaybackProgress(Math.floor(v.currentTime), dur);
            }
          }
        } catch (e) {}
      }, 4000);
    }
  } catch (e) {}
})();
"""

private fun buildSeekToJs(seconds: Long): String = """
(function() {
  try {
    var applied = false;
    var videos = document.querySelectorAll('video');
    for (var i = 0; i < videos.length; i++) {
      if (videos[i].readyState >= 1) {
        videos[i].currentTime = $seconds;
        if (Math.abs(videos[i].currentTime - $seconds) <= 3) applied = true;
      }
      if (videos[i].paused) { try { videos[i].play(); } catch (e) {} }
    }
    var frames = document.querySelectorAll('iframe');
    for (var j = 0; j < frames.length; j++) {
      try {
        var doc = frames[j].contentDocument;
        if (doc) {
          var innerVideos = doc.querySelectorAll('video');
          for (var k = 0; k < innerVideos.length; k++) {
            if (innerVideos[k].readyState >= 1) {
              innerVideos[k].currentTime = $seconds;
              if (Math.abs(innerVideos[k].currentTime - $seconds) <= 3) applied = true;
            }
            if (innerVideos[k].paused) { try { innerVideos[k].play(); } catch (e) {} }
          }
        }
      } catch (e) {}
      try {
        frames[j].contentWindow.postMessage({ api: 'seek', set: $seconds, currentTime: $seconds, time: $seconds }, '*');
        frames[j].contentWindow.postMessage({ api: 'play' }, '*');
      } catch (e) {}
    }
    return applied ? 'APPLIED' : 'WAITING';
  } catch (e) {
    return 'WAITING';
  }
})();
""".trimIndent()

private fun buildApplySpeedJs(rate: Float): String = """
(function() {
  try {
    if (window.__kinoApplySpeedToDom) {
      window.__kinoApplySpeedToDom($rate);
    } else {
      window.__kinoDesiredSpeed = $rate;
      var videos = document.querySelectorAll('video');
      for (var i = 0; i < videos.length; i++) { videos[i].playbackRate = $rate; }
      var frames = document.querySelectorAll('iframe');
      for (var j = 0; j < frames.length; j++) {
        try { frames[j].contentWindow.postMessage({ api: 'speed', set: $rate, event: 'setPlaybackRate', playbackRate: $rate }, '*'); } catch (e) {}
      }
    }
  } catch (e) {}
})();
""".trimIndent()

private fun buildApplyQualityJs(shortLabel: String, resolutionHint: Int?): String {
    val safeLabel = shortLabel.replace("'", "")
    val resStr = resolutionHint?.toString() ?: "auto"
    return """
(function() {
  try {
    try {
      localStorage.setItem('pljsquality', '$safeLabel');
      localStorage.setItem('quality', '$resStr');
      localStorage.setItem('videoQuality', '$safeLabel');
      localStorage.setItem('kodik_quality', '$resStr');
      localStorage.setItem('alloha_quality', '$resStr');
    } catch (e) {}
    var frames = document.querySelectorAll('iframe');
    for (var j = 0; j < frames.length; j++) {
      try {
        frames[j].contentWindow.postMessage({ api: 'quality', set: '$safeLabel', quality: '$resStr', event: 'setQuality', value: '$resStr' }, '*');
      } catch (e) {}
    }
  } catch (e) {}
})();
""".trimIndent()
}

private fun buildSelectTrackIndexJs(index: Int): String = """
(function() {
  try {
    var nodes = document.querySelectorAll('.kinobox__menuItem');
    if (nodes && nodes[$index]) {
      nodes[$index].click();
      setTimeout(function() {
        if (window.__kinoScanTracks) window.__kinoScanTracks();
      }, 350);
    }
  } catch (e) {}
})();
""".trimIndent()

private fun buildSelectPresetJs(keywords: List<String>): String {
    val jsArray = keywords.joinToString(",") { "'${it.replace("'", "")}'" }
    return """
(function() {
  try {
    var kws = [$jsArray];
    if (!kws.length) return;
    var nodes = document.querySelectorAll('.kinobox__menuItem');
    for (var i = 0; i < nodes.length; i++) {
      var txt = (nodes[i].innerText || nodes[i].textContent || '').toLowerCase();
      for (var k = 0; k < kws.length; k++) {
        if (txt.indexOf(kws[k]) !== -1) {
          nodes[i].click();
          setTimeout(function() {
            if (window.__kinoScanTracks) window.__kinoScanTracks();
          }, 350);
          return;
        }
      }
    }
  } catch (e) {}
})();
""".trimIndent()
}

@Composable
private fun OfflineNativeVideoPlayerView(
    filePath: String,
    initialSeekSeconds: Long,
    onPlaybackTimeReported: (positionSeconds: Long, durationSeconds: Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val latestReport by rememberUpdatedState(onPlaybackTimeReported)
    var videoViewRef by remember(filePath) { mutableStateOf<android.widget.VideoView?>(null) }

    LaunchedEffect(filePath, videoViewRef) {
        val vv = videoViewRef ?: return@LaunchedEffect
        while (true) {
            delay(5000L)
            runCatching {
                if (vv.isPlaying) {
                    val posSec = (vv.currentPosition / 1000L).coerceAtLeast(0L)
                    val durSec = (vv.duration / 1000L).coerceAtLeast(0L)
                    if (posSec > 0L) latestReport(posSec, durSec)
                }
            }
        }
    }

    DisposableEffect(filePath) {
        onDispose {
            runCatching {
                videoViewRef?.let { vv ->
                    val posSec = (vv.currentPosition / 1000L).coerceAtLeast(0L)
                    val durSec = (vv.duration / 1000L).coerceAtLeast(0L)
                    if (posSec > 0L) latestReport(posSec, durSec)
                    vv.stopPlayback()
                }
            }
        }
    }

    Box(
        modifier = modifier.background(Color.Black),
        contentAlignment = Alignment.Center
    ) {
        AndroidView(
            factory = { ctx ->
                android.widget.VideoView(ctx).apply {
                    val controller = android.widget.MediaController(ctx)
                    controller.setAnchorView(this)
                    setMediaController(controller)
                    setVideoPath(filePath)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        if (initialSeekSeconds > 5L) {
                            seekTo((initialSeekSeconds * 1000L).toInt())
                        }
                        start()
                    }
                    videoViewRef = this
                }
            },
            update = { vv ->
                videoViewRef = vv
            },
            modifier = Modifier.fillMaxSize()
        )
    }
}

