package com.example.kinopoisk.ui.state

import com.example.kinopoisk.data.AiAdvisorMode
import com.example.kinopoisk.data.AiAdvisorResult
import com.example.kinopoisk.data.AiChatTurn
import com.example.kinopoisk.data.AiModelOption
import com.example.kinopoisk.data.CatalogFilter
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.CuratedKinopoiskCatalog
import com.example.kinopoisk.data.HandoffConfig
import com.example.kinopoisk.data.MirrorHealthSnapshot
import com.example.kinopoisk.data.MovieCollection
import com.example.kinopoisk.data.MovieTimecodeNote
import com.example.kinopoisk.data.OfflineDownloadItem
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.PlayerSettingsState
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.RecommendedMovie
import com.example.kinopoisk.data.SeriesProgressState
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.data.WishlistFilter
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.data.auth.AuthUser
import com.example.kinopoisk.data.sync.CloudSyncState
import com.example.kinopoisk.data.update.AppUpdateState
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppBackgroundTint
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.PerformanceProfile

/**
 * Main UI state snapshot. Intentionally omits `@Immutable` under Strong Skipping Mode
 * so Compose compares large lists via O(1) reference equality (`===`) instead of O(N) deep `.equals()`,
 * while expensive derived projections (`displayedCatalogMovies`, `unfinishedMovies`,
 * `personalizedRecommendations`, `heroSpotlightMovies`) are precomputed off the Main thread
 * on `Dispatchers.Default` in [KinopoiskViewModel] (#21).
 */
data class KinopoiskUiState(
    // Cloud Account, Auth & Offline-First Sync State
    val authUser: AuthUser? = null,
    val syncState: CloudSyncState = CloudSyncState(),
    val userRatings: Map<String, Int> = emptyMap(),
    val isAccountSheetOpen: Boolean = false,
    val accountSheetInitialTab: Int = 0,
    val isAuthBusy: Boolean = false,
    val authErrorMessage: String? = null,
    val authSuccessMessage: String? = null,

    // In-App Update System State
    val appUpdate: AppUpdateState = AppUpdateState(),

    // Appearance & Adaptive Performance Profile (#37 / #91) + Incognito Privacy (#87)
    val themePreset: AppThemePreset = AppThemePreset.MAUVE,
    val accentColor: AppAccentColor = AppAccentColor.MAUVE,
    val backgroundTint: AppBackgroundTint = AppBackgroundTint.THEME_DEFAULT,
    val performanceProfile: PerformanceProfile = PerformanceProfile.AUTO,
    val isWinterModeEnabled: Boolean = true,
    val isIncognitoMode: Boolean = false,
    val backupStatusMessage: String? = null,
    val isAppearanceSheetOpen: Boolean = false,
    val isAppSettingsSheetOpen: Boolean = false,

    // Movie Detail Screen live enrichment (cast portraits + synopsis)
    val enrichedMovieDetails: Map<String, CatalogMovie> = emptyMap(),
    val loadingDetailMovieIds: Set<String> = emptySet(),

    // First-Launch Onboarding & Live Personalization State
    val showOnboarding: Boolean = false,
    val recommendationBasis: RecommendationBasis = RecommendationBasis.WATCHED,
    val likedMovies: List<CatalogMovie> = emptyList(),
    val liveRecommendationCandidates: List<CatalogMovie> = emptyList(),
    val liveRecommendationReasons: Map<String, String> = emptyMap(),
    val isLoadingLiveRecommendations: Boolean = false,
    val recommendationRefreshSeed: Int = 0,

    // AI Movie Advisor (Multi-turn Chat, Movie-for-Two, Forgotten Plot — #18 / #35)
    val isAiAdvisorOpen: Boolean = false,
    val aiAdvisorMode: AiAdvisorMode = AiAdvisorMode.CHAT,
    val selectedAiModel: AiModelOption = AiModelOption.BUILT_IN_SEMANTIC,
    val geminiApiKey: String = "",
    val aiPrompt: String = "",
    val aiPartnerPrompt: String = "",
    val aiChatHistory: List<AiChatTurn> = emptyList(),
    val isAiThinking: Boolean = false,
    val aiResult: AiAdvisorResult? = null,

    // Series Tracker SxxExx (#23), Timecode Notes (#24), Collections (#28), Mirror Health (#8) & LAN Handoff (#14 / #84)
    val seriesProgressMap: Map<String, SeriesProgressState> = emptyMap(),
    val timecodeNotesMap: Map<String, List<MovieTimecodeNote>> = emptyMap(),
    val collections: List<MovieCollection> = emptyList(),
    val mirrorHealthMap: Map<PlayerMirror, MirrorHealthSnapshot> = emptyMap(),
    val handoffConfig: HandoffConfig = HandoffConfig(),
    val isHandoffSheetOpen: Boolean = false,
    val isHandoffBusy: Boolean = false,
    val handoffStatusMessage: String? = null,

    // Internal Native Catalog & Built-in Player State
    val allCatalogMovies: List<CatalogMovie> = CuratedKinopoiskCatalog,
    val filteredLocalMovies: List<CatalogMovie> = CuratedKinopoiskCatalog,
    val onlineSearchResults: List<CatalogMovie> = emptyList(),
    val catalogSearchQuery: String = "",
    val isSearchingOnline: Boolean = false,
    val selectedFilter: CatalogFilter = CatalogFilter.ALL,
    val activePlayerMovie: CatalogMovie? = null,
    val activePlayerMirror: PlayerMirror = PlayerMirror.KINOKINO_RED,
    val activeOfflineFilePath: String? = null,
    val offlineDownloads: List<OfflineDownloadItem> = emptyList(),
    val playerSettings: PlayerSettingsState = PlayerSettingsState(),
    val isPlayerFullscreen: Boolean = false,

    // Mini-Player & Resume Unfinished Playback State
    val isMiniPlayerVisible: Boolean = false,
    val playbackProgressMap: Map<String, PlaybackProgress> = emptyMap(),
    val pendingResumeMovieId: String? = null,
    val pendingSeekSeconds: Long? = null,

    // Wishlist (Text + Screenshot OCR) State
    val wishlistItems: List<WishlistItem> = emptyList(),
    val selectedWishlistFilter: WishlistFilter = WishlistFilter.ALL,
    val isImportWishlistSheetOpen: Boolean = false,
    val importWishlistDraft: String = "",
    val isRecognizingScreenshot: Boolean = false,
    val screenshotOcrError: String? = null,

    // Watched, Favorites & History State
    val watchedItems: List<WatchedItem> = emptyList(),
    val favoriteMovies: List<CatalogMovie> = emptyList(),
    val recentlyWatched: List<CatalogMovie> = emptyList(),

    // Precomputed off-main-thread projections (#21)
    val displayedCatalogMovies: List<CatalogMovie> = filteredLocalMovies,
    val unfinishedMovies: List<Pair<CatalogMovie, PlaybackProgress>> = emptyList(),
    val personalizedRecommendations: List<RecommendedMovie> = emptyList(),
    val heroSpotlightMovies: List<CatalogMovie> = CuratedKinopoiskCatalog.filter { it.isFeatured }.take(5)
) {
    val hasAnyRecommendationSignals: Boolean
        get() = watchedItems.isNotEmpty() ||
            likedMovies.isNotEmpty() ||
            favoriteMovies.isNotEmpty() ||
            userRatings.any { it.value >= 8 }
}

val DefaultSampleWishlist: List<WishlistItem> = emptyList()

val DefaultSampleWatched: List<WatchedItem> = emptyList()
