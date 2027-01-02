package com.example.kinopoisk.ui.state

import androidx.compose.runtime.Immutable
import com.example.kinopoisk.data.AiAdvisorResult
import com.example.kinopoisk.data.AiModelOption
import com.example.kinopoisk.data.CatalogFilter
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.CuratedKinopoiskCatalog
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.PlayerSettingsState
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.RecommendedMovie
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.data.WishlistFilter
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.data.auth.AuthUser
import com.example.kinopoisk.data.sync.CloudSyncState
import com.example.kinopoisk.data.update.AppUpdateState
import com.example.kinopoisk.domain.RecommendationEngine
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppBackgroundTint
import com.example.kinopoisk.ui.theme.AppThemePreset

@Immutable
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

    // Appearance: Mauve Native iOS Inset Grouped + Classic & New Editions + Custom Background
    val themePreset: AppThemePreset = AppThemePreset.MAUVE,
    val accentColor: AppAccentColor = AppAccentColor.MAUVE,
    val backgroundTint: AppBackgroundTint = AppBackgroundTint.THEME_DEFAULT,
    val isWinterModeEnabled: Boolean = true,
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

    // AI Movie Advisor (LLM / Semantic) State
    val isAiAdvisorOpen: Boolean = false,
    val selectedAiModel: AiModelOption = AiModelOption.BUILT_IN_SEMANTIC,
    val geminiApiKey: String = "",
    val aiPrompt: String = "",
    val isAiThinking: Boolean = false,
    val aiResult: AiAdvisorResult? = null,

    // Internal Native Catalog & Built-in Player State
    val allCatalogMovies: List<CatalogMovie> = CuratedKinopoiskCatalog,
    val filteredLocalMovies: List<CatalogMovie> = CuratedKinopoiskCatalog,
    val onlineSearchResults: List<CatalogMovie> = emptyList(),
    val catalogSearchQuery: String = "",
    val isSearchingOnline: Boolean = false,
    val selectedFilter: CatalogFilter = CatalogFilter.ALL,
    val activePlayerMovie: CatalogMovie? = null,
    val activePlayerMirror: PlayerMirror = PlayerMirror.KINOKINO_RED,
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
    val recentlyWatched: List<CatalogMovie> = emptyList()
) {
    val displayedCatalogMovies: List<CatalogMovie>
        get() {
            if (catalogSearchQuery.isBlank()) return filteredLocalMovies
            val seen = LinkedHashMap<String, CatalogMovie>()
            onlineSearchResults.forEach { seen[it.kpId] = it }
            filteredLocalMovies.forEach { seen.putIfAbsent(it.kpId, it) }
            return seen.values.toList()
        }

    val unfinishedMovies: List<Pair<CatalogMovie, PlaybackProgress>>
        get() {
            val watchedIds = watchedItems.map { it.movie.kpId }.toSet()
            return recentlyWatched
                .filter { it.kpId !in watchedIds }
                .mapNotNull { movie ->
                    val progress = playbackProgressMap[movie.kpId]
                    if (progress != null && progress.canResume) movie to progress else null
                }
        }

    val hasAnyRecommendationSignals: Boolean
        get() = watchedItems.isNotEmpty() ||
            likedMovies.isNotEmpty() ||
            favoriteMovies.isNotEmpty() ||
            userRatings.any { it.value >= 8 }

    val personalizedRecommendations: List<RecommendedMovie>
        get() = RecommendationEngine.generateRecommendations(
            basis = recommendationBasis,
            allMovies = allCatalogMovies,
            watchedItems = watchedItems,
            likedMovies = likedMovies,
            favoriteMovies = favoriteMovies,
            userRatings = userRatings,
            limit = 12,
            liveCandidates = liveRecommendationCandidates,
            liveReasonHints = liveRecommendationReasons,
            refreshSeed = recommendationRefreshSeed
        )

    val heroSpotlightMovies: List<CatalogMovie>
        get() {
            val out = LinkedHashMap<String, CatalogMovie>()
            // Prioritize top personalized discoveries + featured flagship cinema hits
            personalizedRecommendations.take(2).forEach { out[it.movie.kpId] = it.movie }
            allCatalogMovies.filter { it.isFeatured }.forEach { out.putIfAbsent(it.kpId, it) }
            allCatalogMovies.sortedByDescending { it.ratingKp }.take(5).forEach { out.putIfAbsent(it.kpId, it) }
            return out.values.take(5).toList()
        }
}

val DefaultSampleWishlist: List<WishlistItem> = emptyList()

val DefaultSampleWatched: List<WatchedItem> = emptyList()
