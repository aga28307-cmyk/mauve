package com.example.kinopoisk.ui.state

import android.app.Application
import android.content.Context
import android.net.Uri
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.kinopoisk.data.AiAdvisorMode
import com.example.kinopoisk.data.AiChatTurn
import com.example.kinopoisk.data.AiModelOption
import com.example.kinopoisk.data.AiMovieAdvisorService
import com.example.kinopoisk.data.AudioTrackPreset
import com.example.kinopoisk.data.CatalogFilter
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.CatalogRepository
import com.example.kinopoisk.data.DetectedPlayerTrack
import com.example.kinopoisk.data.HandoffClient
import com.example.kinopoisk.data.HandoffConfig
import com.example.kinopoisk.data.HandoffPayload
import com.example.kinopoisk.data.LibraryBackupCodec
import com.example.kinopoisk.data.MirrorHealthRanker
import com.example.kinopoisk.data.MovieCollection
import com.example.kinopoisk.data.MovieTimecodeNote
import com.example.kinopoisk.data.OfflineDownloadItem
import com.example.kinopoisk.data.OfflineDownloadManager
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.PlaybackSpeed
import com.example.kinopoisk.data.PlayerMirror
import com.example.kinopoisk.data.PlayerSettingsState
import com.example.kinopoisk.data.RecommendationBasis
import com.example.kinopoisk.data.ScreenshotOcrService
import com.example.kinopoisk.data.SeriesAndNotesStore
import com.example.kinopoisk.data.SeriesProgressState
import com.example.kinopoisk.data.SourceSelectionMode
import com.example.kinopoisk.data.TurboDirectResolver
import com.example.kinopoisk.data.VideoQuality
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.data.WishlistFilter
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.data.auth.FirebaseAuthService
import com.example.kinopoisk.data.auth.GoogleSignInCancelledException
import com.example.kinopoisk.data.auth.GoogleSignInHelper
import com.example.kinopoisk.data.local.MauveDatabase
import com.example.kinopoisk.data.local.RoomLocalUserStore
import com.example.kinopoisk.data.sync.FirestoreCloudSyncRemote
import com.example.kinopoisk.data.sync.MauveUserSyncRepository
import com.example.kinopoisk.data.update.ApkInstallResult
import com.example.kinopoisk.data.update.AppUpdateService
import com.example.kinopoisk.data.update.AppUpdateState
import com.example.kinopoisk.data.update.AppUpdateStatus
import com.example.kinopoisk.data.update.UpdateCheckResult
import com.example.kinopoisk.data.update.UpdateSourceType
import com.example.kinopoisk.domain.MediaType
import com.example.kinopoisk.domain.RecommendationEngine
import com.example.kinopoisk.domain.WishlistTextParser
import com.example.kinopoisk.ui.theme.AppAccentColor
import com.example.kinopoisk.ui.theme.AppBackgroundTint
import com.example.kinopoisk.ui.theme.AppThemePreset
import com.example.kinopoisk.ui.theme.PerformanceProfile
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.util.Locale
import java.util.UUID
import kotlin.math.abs

private val Context.kinoDataStore by preferencesDataStore(name = "kinopoisk_prefs")

class KinopoiskViewModel(application: Application) : AndroidViewModel(application) {

    // Legacy DataStore keys kept for one-time Room migration so existing users keep all data
    private val favoriteMoviesKey = stringPreferencesKey("favorite_movies_v2")
    private val likedMoviesKey = stringPreferencesKey("liked_movies_v1")
    private val recentMoviesKey = stringPreferencesKey("recent_movies_v2")
    private val wishlistKey = stringPreferencesKey("wishlist_items_v1")
    private val watchedKey = stringPreferencesKey("watched_items_v1")
    private val progressKey = stringPreferencesKey("playback_progress_v1")
    private val roomMigrationDoneKey = booleanPreferencesKey("room_migration_v1_done")

    // App UI & AI preferences (stored in DataStore)
    private val onboardingDoneKey = booleanPreferencesKey("onboarding_completed_v1")
    private val recBasisKey = stringPreferencesKey("recommendation_basis_v1")
    private val aiModelKey = stringPreferencesKey("ai_model_v1")
    private val geminiApiKeyPref = stringPreferencesKey("gemini_api_key_v1")
    private val themePresetKey = stringPreferencesKey("app_theme_preset_v1")
    private val accentColorKey = stringPreferencesKey("app_accent_color_v1")
    private val backgroundTintKey = stringPreferencesKey("app_background_tint_v1")
    private val performanceProfileKey = stringPreferencesKey("app_performance_profile_v1")
    private val winterModeKey = booleanPreferencesKey("winter_mode_enabled_v1")
    private val defaultQualityKey = stringPreferencesKey("default_video_quality_v1")
    private val defaultAudioPresetKey = stringPreferencesKey("default_audio_preset_v1")
    private val defaultCustomVoiceoverKey = stringPreferencesKey("default_custom_voiceover_v1")
    private val defaultSpeedKey = stringPreferencesKey("default_playback_speed_v1")
    private val defaultMirrorKey = stringPreferencesKey("default_player_mirror_v1")
    private val sourceSelectionModeKey = stringPreferencesKey("source_selection_mode_v1")
    private val updateSourceKey = stringPreferencesKey("app_update_source_v1")
    private val updateGithubRepoKey = stringPreferencesKey("app_update_github_repo_v1")
    private val updateCustomUrlKey = stringPreferencesKey("app_update_custom_url_v1")
    private val updateAutoCheckKey = booleanPreferencesKey("app_update_auto_check_v1")
    private val updateDismissedVersionKey = stringPreferencesKey("app_update_dismissed_ver_v1")

    private val catalogRepository = CatalogRepository(cacheDir = application.cacheDir)
    private val ocrService = ScreenshotOcrService()
    private val aiAdvisorService = AiMovieAdvisorService(catalogRepository)
    private val appUpdateService = AppUpdateService()
    private val seriesNotesStore = SeriesAndNotesStore(application)
    private val handoffClient = HandoffClient()
    private val mirrorHealthRanker = MirrorHealthRanker()
    private val offlineDownloadManager = OfflineDownloadManager(application)
    private val watchedDateFormatter = DateTimeFormatter.ofPattern("d MMM", Locale.forLanguageTag("ru"))

    private val database = MauveDatabase.getInstance(application)
    private val syncRepository = MauveUserSyncRepository(
        localStore = RoomLocalUserStore(database.mauveDao()),
        authService = FirebaseAuthService(),
        cloudRemote = FirestoreCloudSyncRemote(),
        scope = viewModelScope
    )

    private val _uiState = MutableStateFlow(
        KinopoiskUiState(
            allCatalogMovies = catalogRepository.getAllCuratedMovies(),
            filteredLocalMovies = catalogRepository.getAllCuratedMovies()
        )
    )
    val uiState: StateFlow<KinopoiskUiState> = _uiState.asStateFlow()

    private var onlineSearchJob: Job? = null
    private var updateCheckJob: Job? = null
    private var updateDownloadJob: Job? = null
    private var liveRecommendationsJob: Job? = null
    private var lastLiveRecSeedSignature: String = ""
    private val searchingWishlistIds = MutableStateFlow<Set<String>>(emptySet())
    private var lastPersistedProgressSeconds: MutableMap<String, Long> = mutableMapOf()
    private val restartIgnoreUntilMs: MutableMap<String, Long> = mutableMapOf()

    init {
        observeDerivedUiProjections()
        observeSyncAndLocalDatabase()
        observeOfflineDownloads()
        loadPreferencesAndMigrateLegacyData()
        probeAllMirrorsAsync()
    }

    private fun observeOfflineDownloads() {
        viewModelScope.launch {
            offlineDownloadManager.downloads.collect { items ->
                _uiState.update { it.copy(offlineDownloads = items) }
            }
        }
    }

    fun probeAllMirrorsAsync() {
        viewModelScope.launch(Dispatchers.IO) {
            PlayerMirror.entries.forEach { mirror ->
                val ms = TurboDirectResolver.probeMirrorLatency(mirror)
                val map = if (ms != null) {
                    mirrorHealthRanker.recordSuccess(mirror, ms)
                } else {
                    mirrorHealthRanker.recordFailure(mirror)
                }
                _uiState.update { cur ->
                    val updatedMirror = if (cur.playerSettings.sourceSelectionMode == SourceSelectionMode.AUTO && cur.activePlayerMovie == null) {
                        mirrorHealthRanker.rankedMirrors().first()
                    } else {
                        cur.activePlayerMirror
                    }
                    cur.copy(mirrorHealthMap = map, activePlayerMirror = updatedMirror)
                }
            }
        }
    }

    private data class CatalogDisplayInputs(
        val query: String,
        val filteredLocal: List<CatalogMovie>,
        val onlineResults: List<CatalogMovie>
    )

    private data class UnfinishedInputs(
        val recentlyWatched: List<CatalogMovie>,
        val watchedItems: List<WatchedItem>,
        val playbackProgressMap: Map<String, PlaybackProgress>
    )

    private data class RecommendationInputs(
        val basis: RecommendationBasis,
        val allMovies: List<CatalogMovie>,
        val watchedItems: List<WatchedItem>,
        val likedMovies: List<CatalogMovie>,
        val favoriteMovies: List<CatalogMovie>,
        val userRatings: Map<String, Int>,
        val liveCandidates: List<CatalogMovie>,
        val liveReasonHints: Map<String, String>,
        val refreshSeed: Int
    )

    /**
     * Offloads expensive derived UI projections (`displayedCatalogMovies`, `unfinishedMovies`,
     * `personalizedRecommendations`, `heroSpotlightMovies`) onto `Dispatchers.Default` (#21),
     * ensuring Compose never recomputes them on the Main thread during playback ticks or animations.
     */
    private fun observeDerivedUiProjections() {
        viewModelScope.launch {
            _uiState
                .map { CatalogDisplayInputs(it.catalogSearchQuery, it.filteredLocalMovies, it.onlineSearchResults) }
                .distinctUntilChanged()
                .map { inputs ->
                    if (inputs.query.isBlank()) {
                        inputs.filteredLocal
                    } else {
                        val seen = LinkedHashMap<String, CatalogMovie>(
                            inputs.onlineResults.size + inputs.filteredLocal.size
                        )
                        inputs.onlineResults.forEach { seen[it.kpId] = it }
                        inputs.filteredLocal.forEach { seen.putIfAbsent(it.kpId, it) }
                        seen.values.toList()
                    }
                }
                .flowOn(Dispatchers.Default)
                .collect { displayed ->
                    _uiState.update { it.copy(displayedCatalogMovies = displayed) }
                }
        }

        viewModelScope.launch {
            _uiState
                .map { UnfinishedInputs(it.recentlyWatched, it.watchedItems, it.playbackProgressMap) }
                .distinctUntilChanged()
                .map { inputs ->
                    val watchedIds = inputs.watchedItems.mapTo(HashSet(inputs.watchedItems.size)) { it.movie.kpId }
                    inputs.recentlyWatched.mapNotNull { movie ->
                        if (movie.kpId in watchedIds) return@mapNotNull null
                        val progress = inputs.playbackProgressMap[movie.kpId]
                        if (progress != null && progress.canResume) movie to progress else null
                    }
                }
                .flowOn(Dispatchers.Default)
                .collect { unfinished ->
                    _uiState.update { it.copy(unfinishedMovies = unfinished) }
                }
        }

        viewModelScope.launch {
            _uiState
                .map {
                    RecommendationInputs(
                        basis = it.recommendationBasis,
                        allMovies = it.allCatalogMovies,
                        watchedItems = it.watchedItems,
                        likedMovies = it.likedMovies,
                        favoriteMovies = it.favoriteMovies,
                        userRatings = it.userRatings,
                        liveCandidates = it.liveRecommendationCandidates,
                        liveReasonHints = it.liveRecommendationReasons,
                        refreshSeed = it.recommendationRefreshSeed
                    )
                }
                .distinctUntilChanged()
                .map { inputs ->
                    val recs = RecommendationEngine.generateRecommendations(
                        basis = inputs.basis,
                        allMovies = inputs.allMovies,
                        watchedItems = inputs.watchedItems,
                        likedMovies = inputs.likedMovies,
                        favoriteMovies = inputs.favoriteMovies,
                        userRatings = inputs.userRatings,
                        limit = 12,
                        liveCandidates = inputs.liveCandidates,
                        liveReasonHints = inputs.liveReasonHints,
                        refreshSeed = inputs.refreshSeed
                    )
                    val hero = LinkedHashMap<String, CatalogMovie>(8)
                    recs.take(2).forEach { hero[it.movie.kpId] = it.movie }
                    inputs.allMovies.filter { it.isFeatured }.forEach { hero.putIfAbsent(it.kpId, it) }
                    inputs.allMovies.sortedByDescending { it.ratingKp }.take(5).forEach { hero.putIfAbsent(it.kpId, it) }
                    recs to hero.values.take(5).toList()
                }
                .flowOn(Dispatchers.Default)
                .collect { (recs, hero) ->
                    _uiState.update {
                        it.copy(
                            personalizedRecommendations = recs,
                            heroSpotlightMovies = hero
                        )
                    }
                }
        }
    }

    private fun observeSyncAndLocalDatabase() {
        viewModelScope.launch {
            syncRepository.currentUser.collect { user ->
                _uiState.update { it.copy(authUser = user) }
            }
        }

        viewModelScope.launch {
            syncRepository.syncState.collect { sync ->
                _uiState.update { it.copy(syncState = sync) }
            }
        }

        viewModelScope.launch {
            syncRepository.observeActiveMovies().collect { records ->
                val favorites = records
                    .filter { it.isFavorite }
                    .sortedByDescending { it.updatedAtEpochMs }
                    .map { it.toCatalogMovie(catalogRepository::findById) }

                val liked = records
                    .filter { it.isLiked }
                    .sortedByDescending { it.updatedAtEpochMs }
                    .map { it.toCatalogMovie(catalogRepository::findById) }

                val watched = records
                    .filter { it.isWatched }
                    .sortedByDescending { it.updatedAtEpochMs }
                    .map { it.toWatchedItem(catalogRepository::findById) }

                val recent = records
                    .filter { it.lastPlayedAtEpochMs > 0L }
                    .sortedByDescending { it.lastPlayedAtEpochMs }
                    .take(12)
                    .map { it.toCatalogMovie(catalogRepository::findById) }

                val ratings = records
                    .mapNotNull { rec -> rec.userRating?.takeIf { it in 1..10 }?.let { rec.kpId to it } }
                    .toMap()

                _uiState.update {
                    it.copy(
                        favoriteMovies = favorites,
                        likedMovies = liked,
                        watchedItems = watched,
                        recentlyWatched = recent,
                        userRatings = ratings
                    )
                }
                scheduleLiveRecommendationsRefresh(forceRotate = false)
            }
        }

        viewModelScope.launch {
            syncRepository.observeActiveWishlist().collect { records ->
                val activeSearching = searchingWishlistIds.value
                val items = records.map { rec ->
                    rec.toWishlistItem(catalogRepository::findById).copy(
                        isSearching = rec.itemId in activeSearching
                    )
                }
                _uiState.update { it.copy(wishlistItems = items) }
            }
        }

        viewModelScope.launch {
            syncRepository.observeActiveProgress().collect { records ->
                val map = records.associate { it.kpId to it.toPlaybackProgress() }
                map.forEach { (id, p) ->
                    lastPersistedProgressSeconds[id] = p.positionSeconds
                }
                _uiState.update { it.copy(playbackProgressMap = map) }
            }
        }
    }

    private fun loadPreferencesAndMigrateLegacyData() {
        viewModelScope.launch {
            runCatching {
                val appContext = getApplication<Application>()
                val loaded = withContext(Dispatchers.IO) {
                    val prefs = appContext.kinoDataStore.data.first()
                    val migrationDone = prefs[roomMigrationDoneKey] ?: false
                    val onboardingDone = prefs[onboardingDoneKey] ?: false
                    val savedBasis = prefs[recBasisKey]?.let {
                        runCatching { RecommendationBasis.valueOf(it) }.getOrNull()
                    } ?: RecommendationBasis.WATCHED
                    val savedAiModel = prefs[aiModelKey]?.let {
                        runCatching { AiModelOption.valueOf(it) }.getOrNull()
                    } ?: AiModelOption.BUILT_IN_SEMANTIC
                    val savedGeminiKey = prefs[geminiApiKeyPref].orEmpty()
                    val savedThemePreset = prefs[themePresetKey]?.let {
                        runCatching { AppThemePreset.valueOf(it) }.getOrNull()
                    } ?: AppThemePreset.MAUVE
                    val savedAccentColor = prefs[accentColorKey]?.let {
                        runCatching { AppAccentColor.valueOf(it) }.getOrNull()
                    } ?: AppAccentColor.MAUVE
                    val savedBackgroundTint = prefs[backgroundTintKey]?.let {
                        runCatching { AppBackgroundTint.valueOf(it) }.getOrNull()
                    } ?: AppBackgroundTint.THEME_DEFAULT
                    val savedPerformanceProfile = prefs[performanceProfileKey]?.let {
                        runCatching { PerformanceProfile.valueOf(it) }.getOrNull()
                    } ?: PerformanceProfile.AUTO
                    val savedWinterMode = prefs[winterModeKey] ?: true
                    catalogRepository.warmDiskCache()
                    val savedQuality = prefs[defaultQualityKey]?.let {
                        runCatching { VideoQuality.valueOf(it) }.getOrNull()
                    } ?: VideoQuality.AUTO
                    val savedAudioPreset = prefs[defaultAudioPresetKey]?.let {
                        runCatching { AudioTrackPreset.valueOf(it) }.getOrNull()
                    } ?: AudioTrackPreset.AUTO
                    val savedCustomVoiceover = prefs[defaultCustomVoiceoverKey].orEmpty()
                    val savedSpeed = prefs[defaultSpeedKey]?.let {
                        runCatching { PlaybackSpeed.valueOf(it) }.getOrNull()
                    } ?: PlaybackSpeed.X1_0
                    val savedMirror = prefs[defaultMirrorKey]?.let {
                        runCatching { PlayerMirror.valueOf(it) }.getOrNull()
                    } ?: PlayerMirror.KINOKINO_RED
                    val savedSourceMode = prefs[sourceSelectionModeKey]?.let {
                        runCatching { SourceSelectionMode.valueOf(it) }.getOrNull()
                    } ?: SourceSelectionMode.AUTO
                    val savedUpdateSource = prefs[updateSourceKey]?.let {
                        runCatching { UpdateSourceType.valueOf(it) }.getOrNull()
                    } ?: UpdateSourceType.AUTO
                    val savedGithubRepo = prefs[updateGithubRepoKey]
                        ?.takeIf { it.isNotBlank() }
                        ?: AppUpdateState.DEFAULT_GITHUB_REPO
                    val savedCustomUpdateUrl = prefs[updateCustomUrlKey].orEmpty()
                    val savedAutoCheckUpdates = prefs[updateAutoCheckKey] ?: true
                    val savedDismissedVer = prefs[updateDismissedVersionKey].orEmpty()

                    if (!migrationDone) {
                        val rawFavorites = prefs[favoriteMoviesKey]
                        val rawLiked = prefs[likedMoviesKey]
                        val rawRecent = prefs[recentMoviesKey]
                        val rawWishlist = prefs[wishlistKey]
                        val rawWatched = prefs[watchedKey]
                        val rawProgress = prefs[progressKey]

                        val favorites = rawFavorites?.let(::decodeMovies).orEmpty()
                        val liked = rawLiked?.let(::decodeMovies).orEmpty()
                        val recent = rawRecent?.let(::decodeMovies).orEmpty()
                        val wishlist = rawWishlist?.let(::decodeWishlist).orEmpty()
                        val watched = rawWatched?.let(::decodeWatched).orEmpty()
                        val progressMap = rawProgress?.let(::decodeProgressMap).orEmpty()

                        syncRepository.importLegacyDataIfEmpty(
                            favorites = favorites,
                            liked = liked,
                            recent = recent,
                            wishlist = wishlist,
                            watched = watched,
                            progressMap = progressMap
                        )
                        appContext.kinoDataStore.edit { it[roomMigrationDoneKey] = true }
                    }

                    KinopoiskUiState(
                        themePreset = savedThemePreset,
                        accentColor = savedAccentColor,
                        backgroundTint = savedBackgroundTint,
                        performanceProfile = savedPerformanceProfile,
                        isWinterModeEnabled = savedWinterMode,
                        showOnboarding = !onboardingDone,
                        recommendationBasis = savedBasis,
                        selectedAiModel = savedAiModel,
                        geminiApiKey = savedGeminiKey,
                        activePlayerMirror = savedMirror,
                        playerSettings = PlayerSettingsState(
                            quality = savedQuality,
                            speed = savedSpeed,
                            audioPreset = savedAudioPreset,
                            customVoiceover = savedCustomVoiceover,
                            sourceSelectionMode = savedSourceMode
                        ),
                        appUpdate = AppUpdateState(
                            sourceType = savedUpdateSource,
                            githubRepo = savedGithubRepo,
                            customManifestUrl = savedCustomUpdateUrl,
                            autoCheckOnLaunch = savedAutoCheckUpdates,
                            dismissedVersionName = savedDismissedVer
                        ),
                        seriesProgressMap = seriesNotesStore.loadSeriesProgress(),
                        timecodeNotesMap = seriesNotesStore.loadTimecodeNotes(),
                        collections = seriesNotesStore.loadCollections(),
                        mirrorHealthMap = mirrorHealthRanker.snapshotMap(),
                        handoffConfig = seriesNotesStore.loadHandoffConfig()
                    )
                }

                _uiState.update {
                    it.copy(
                        themePreset = loaded.themePreset,
                        accentColor = loaded.accentColor,
                        backgroundTint = loaded.backgroundTint,
                        performanceProfile = loaded.performanceProfile,
                        isWinterModeEnabled = loaded.isWinterModeEnabled,
                        showOnboarding = loaded.showOnboarding,
                        recommendationBasis = loaded.recommendationBasis,
                        selectedAiModel = loaded.selectedAiModel,
                        geminiApiKey = loaded.geminiApiKey,
                        activePlayerMirror = loaded.activePlayerMirror,
                        playerSettings = it.playerSettings.copy(
                            quality = loaded.playerSettings.quality,
                            speed = loaded.playerSettings.speed,
                            audioPreset = loaded.playerSettings.audioPreset,
                            customVoiceover = loaded.playerSettings.customVoiceover
                        ),
                        appUpdate = loaded.appUpdate,
                        seriesProgressMap = loaded.seriesProgressMap,
                        timecodeNotesMap = loaded.timecodeNotesMap,
                        collections = loaded.collections,
                        mirrorHealthMap = loaded.mirrorHealthMap,
                        handoffConfig = loaded.handoffConfig
                    )
                }

                syncRepository.attachSessionIfSignedIn()
                scheduleLiveRecommendationsRefresh(forceRotate = false)
                if (loaded.appUpdate.autoCheckOnLaunch) {
                    checkForAppUpdates(silent = true)
                }
            }
        }
    }

    // ========================
    // In-App Update System (Firebase Firestore + GitHub Releases + Custom JSON + APK Installer)
    // ========================

    fun setUpdateSheetOpen(open: Boolean) {
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(isUpdateSheetOpen = open))
        }
        if (open) {
            val st = _uiState.value.appUpdate.status
            if (st == AppUpdateStatus.IDLE || st == AppUpdateStatus.ERROR) {
                checkForAppUpdates(silent = false)
            }
        }
    }

    fun checkForAppUpdates(silent: Boolean = false) {
        val current = _uiState.value.appUpdate
        if (current.status == AppUpdateStatus.DOWNLOADING ||
            current.status == AppUpdateStatus.READY_TO_INSTALL
        ) {
            return
        }
        if (updateCheckJob?.isActive == true) {
            if (silent) return
            updateCheckJob?.cancel()
        }

        updateCheckJob = viewModelScope.launch {
            val snapshot = _uiState.value.appUpdate
            if (!silent) {
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            status = AppUpdateStatus.CHECKING,
                            errorMessage = null,
                            statusHint = null
                        )
                    )
                }
            }

            val result = appUpdateService.checkForUpdates(
                currentVersionName = snapshot.currentVersionName,
                currentVersionCode = snapshot.currentVersionCode,
                sourceType = snapshot.sourceType,
                githubRepo = snapshot.githubRepo,
                customManifestUrl = snapshot.customManifestUrl
            )
            val now = System.currentTimeMillis()
            _uiState.update { state ->
                val upd = state.appUpdate
                if (upd.status == AppUpdateStatus.DOWNLOADING ||
                    upd.status == AppUpdateStatus.READY_TO_INSTALL
                ) {
                    return@update state
                }
                val next = when (result) {
                    is UpdateCheckResult.UpdateAvailable -> {
                        val shouldPrompt = silent &&
                            !upd.isUpdateSheetOpen &&
                            (result.release.isMandatory || upd.dismissedVersionName != result.release.versionName)
                        upd.copy(
                            status = AppUpdateStatus.AVAILABLE,
                            availableRelease = result.release,
                            errorMessage = null,
                            statusHint = null,
                            lastCheckedAtMs = now,
                            isUpdatePromptVisible = upd.isUpdatePromptVisible || shouldPrompt
                        )
                    }
                    is UpdateCheckResult.UpToDate -> upd.copy(
                        status = AppUpdateStatus.UP_TO_DATE,
                        availableRelease = null,
                        errorMessage = null,
                        statusHint = "Источник: ${result.checkedSource}",
                        lastCheckedAtMs = now
                    )
                    is UpdateCheckResult.NotConfigured -> if (silent) {
                        upd.copy(lastCheckedAtMs = now)
                    } else {
                        upd.copy(
                            status = AppUpdateStatus.IDLE,
                            availableRelease = null,
                            errorMessage = null,
                            statusHint = result.hint,
                            lastCheckedAtMs = now
                        )
                    }
                    is UpdateCheckResult.Failed -> if (silent) {
                        upd
                    } else {
                        upd.copy(
                            status = AppUpdateStatus.ERROR,
                            errorMessage = result.message,
                            lastCheckedAtMs = now
                        )
                    }
                }
                state.copy(appUpdate = next)
            }
        }
    }

    fun startUpdateDownloadAndInstall() {
        val release = _uiState.value.appUpdate.availableRelease ?: return
        if (release.downloadUrl.isBlank()) return
        if (!release.isDirectApk) {
            openUpdateReleaseInBrowser()
            return
        }

        updateDownloadJob?.cancel()
        updateDownloadJob = viewModelScope.launch {
            _uiState.update {
                it.copy(
                    appUpdate = it.appUpdate.copy(
                        status = AppUpdateStatus.DOWNLOADING,
                        downloadProgress = 0f,
                        downloadedBytes = 0L,
                        totalBytes = release.fileSizeBytes,
                        errorMessage = null
                    )
                )
            }

            val appContext = getApplication<Application>()
            val downloadResult = appUpdateService.downloadApk(
                context = appContext,
                release = release
            ) { downloaded, total, progress ->
                _uiState.update { state ->
                    state.copy(
                        appUpdate = state.appUpdate.copy(
                            downloadedBytes = downloaded,
                            totalBytes = total,
                            downloadProgress = progress
                        )
                    )
                }
            }

            downloadResult.onSuccess { apkFile ->
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            status = AppUpdateStatus.READY_TO_INSTALL,
                            downloadedFilePath = apkFile.absolutePath,
                            downloadProgress = 1f,
                            errorMessage = null
                        )
                    )
                }
                installDownloadedUpdate()
            }.onFailure { err ->
                _uiState.update {
                    it.copy(
                        appUpdate = it.appUpdate.copy(
                            status = AppUpdateStatus.ERROR,
                            errorMessage = err.message ?: "Не удалось скачать APK"
                        )
                    )
                }
            }
        }
    }

    fun cancelUpdateDownload() {
        updateDownloadJob?.cancel()
        updateDownloadJob = null
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    status = if (it.appUpdate.availableRelease != null) {
                        AppUpdateStatus.AVAILABLE
                    } else {
                        AppUpdateStatus.IDLE
                    },
                    downloadProgress = 0f,
                    downloadedBytes = 0L
                )
            )
        }
    }

    fun installDownloadedUpdate() {
        val path = _uiState.value.appUpdate.downloadedFilePath ?: return
        val file = java.io.File(path)
        val appContext = getApplication<Application>()
        when (val result = appUpdateService.installDownloadedApk(appContext, file)) {
            ApkInstallResult.InstallerLaunched -> {
                _uiState.update {
                    it.copy(appUpdate = it.appUpdate.copy(status = AppUpdateStatus.READY_TO_INSTALL, errorMessage = null))
                }
            }
            ApkInstallResult.NeedsInstallPermission -> {
                _uiState.update {
                    it.copy(appUpdate = it.appUpdate.copy(status = AppUpdateStatus.NEEDS_PERMISSION, errorMessage = null))
                }
            }
            is ApkInstallResult.Failed -> {
                _uiState.update {
                    it.copy(appUpdate = it.appUpdate.copy(status = AppUpdateStatus.ERROR, errorMessage = result.reason))
                }
            }
        }
    }

    fun openUpdateReleaseInBrowser() {
        val url = _uiState.value.appUpdate.availableRelease?.downloadUrl ?: return
        appUpdateService.openReleasePageInBrowser(getApplication(), url)
    }

    fun dismissUpdatePrompt(rememberDismissal: Boolean = false) {
        val ver = _uiState.value.appUpdate.availableRelease?.versionName.orEmpty()
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    isUpdatePromptVisible = false,
                    dismissedVersionName = if (rememberDismissal && ver.isNotBlank()) ver else it.appUpdate.dismissedVersionName
                )
            )
        }
        if (rememberDismissal && ver.isNotBlank()) {
            viewModelScope.launch(Dispatchers.IO) {
                runCatching {
                    getApplication<Application>().kinoDataStore.edit { it[updateDismissedVersionKey] = ver }
                }
            }
        }
    }

    fun dismissUpdateBanner() {
        val ver = _uiState.value.appUpdate.availableRelease?.versionName ?: return
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(dismissedVersionName = ver))
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[updateDismissedVersionKey] = ver }
            }
        }
    }

    fun setUpdateSourceType(sourceType: UpdateSourceType) {
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(sourceType = sourceType))
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[updateSourceKey] = sourceType.name }
            }
        }
    }

    fun saveUpdateSourceConfig(githubRepo: String, customManifestUrl: String) {
        val cleanRepo = AppUpdateService.normalizeGithubRepo(githubRepo).ifBlank { githubRepo.trim() }
        val cleanUrl = customManifestUrl.trim()
        _uiState.update {
            it.copy(
                appUpdate = it.appUpdate.copy(
                    githubRepo = cleanRepo,
                    customManifestUrl = cleanUrl
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit {
                    it[updateGithubRepoKey] = cleanRepo
                    it[updateCustomUrlKey] = cleanUrl
                }
            }
        }
        checkForAppUpdates(silent = false)
    }

    fun setAutoCheckUpdates(enabled: Boolean) {
        _uiState.update {
            it.copy(appUpdate = it.appUpdate.copy(autoCheckOnLaunch = enabled))
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[updateAutoCheckKey] = enabled }
            }
        }
    }

    // ========================
    // Cloud Account, Auth & Multi-Device Sync
    // ========================

    fun setAccountSheetOpen(open: Boolean, initialTab: Int = 0) {
        _uiState.update {
            it.copy(
                isAccountSheetOpen = open,
                accountSheetInitialTab = if (open) initialTab else it.accountSheetInitialTab,
                authErrorMessage = if (!open) null else it.authErrorMessage,
                authSuccessMessage = if (!open) null else it.authSuccessMessage
            )
        }
    }

    fun clearAuthMessages() {
        _uiState.update { it.copy(authErrorMessage = null, authSuccessMessage = null) }
    }

    fun registerAccount(email: String, password: String, displayName: String) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authErrorMessage = null, authSuccessMessage = null)
            }
            try {
                val result = syncRepository.register(
                    email = email,
                    password = password,
                    displayName = displayName,
                    migrateGuestData = true
                )
                result.onSuccess {
                    _uiState.update {
                        it.copy(
                            authSuccessMessage = "Аккаунт создан. Локальные данные синхронизируются с облаком."
                        )
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(authErrorMessage = err.message ?: "Не удалось создать аккаунт.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(authErrorMessage = e.message ?: "Не удалось создать аккаунт.")
                }
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
        }
    }

    fun signInAccount(email: String, password: String) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authErrorMessage = null, authSuccessMessage = null)
            }
            try {
                val result = syncRepository.signIn(
                    email = email,
                    password = password,
                    migrateGuestData = true
                )
                result.onSuccess {
                    _uiState.update {
                        it.copy(authSuccessMessage = "Вход выполнен. Данные синхронизированы.")
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(authErrorMessage = err.message ?: "Не удалось войти в аккаунт.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(authErrorMessage = e.message ?: "Не удалось войти в аккаунт.")
                }
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
        }
    }

    fun signInWithGoogle(activityContext: Context) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authErrorMessage = null, authSuccessMessage = null)
            }
            try {
                val tokenResult = GoogleSignInHelper.requestGoogleIdToken(activityContext)
                val idToken = tokenResult.getOrElse { err ->
                    if (err !is GoogleSignInCancelledException) {
                        _uiState.update {
                            it.copy(
                                authErrorMessage = err.message ?: "Не удалось выполнить вход через Google."
                            )
                        }
                    }
                    return@launch
                }

                val authResult = syncRepository.signInWithGoogleIdToken(
                    idToken = idToken,
                    migrateGuestData = true
                )
                authResult.onSuccess {
                    _uiState.update {
                        it.copy(authSuccessMessage = "Вход через Google выполнен. Данные синхронизированы.")
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(authErrorMessage = err.message ?: "Ошибка авторизации Google в Firebase.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(authErrorMessage = e.message ?: "Ошибка авторизации Google в Firebase.")
                }
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
        }
    }

    fun signOutAccount() {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authErrorMessage = null, authSuccessMessage = null)
            }
            try {
                lastPersistedProgressSeconds.clear()
                restartIgnoreUntilMs.clear()
                GoogleSignInHelper.clearCredentialState(getApplication())
                syncRepository.signOut()
                _uiState.update {
                    it.copy(authSuccessMessage = "Вы вышли из аккаунта. Включён локальный офлайн-режим.")
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(authErrorMessage = e.message ?: "Не удалось выйти из аккаунта.")
                }
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
        }
    }

    fun sendPasswordReset(email: String) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authErrorMessage = null, authSuccessMessage = null)
            }
            try {
                val result = syncRepository.sendPasswordReset(email)
                result.onSuccess {
                    _uiState.update {
                        it.copy(authSuccessMessage = "Письмо для сброса пароля отправлено на ${email.trim()}.")
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(authErrorMessage = err.message ?: "Не удалось отправить письмо восстановления.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(authErrorMessage = e.message ?: "Не удалось отправить письмо восстановления.")
                }
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
        }
    }

    fun updateAccountDisplayName(name: String) {
        if (_uiState.value.isAuthBusy) return
        viewModelScope.launch {
            _uiState.update {
                it.copy(isAuthBusy = true, authErrorMessage = null, authSuccessMessage = null)
            }
            try {
                val result = syncRepository.updateDisplayName(name)
                result.onSuccess {
                    _uiState.update {
                        it.copy(authSuccessMessage = "Имя профиля обновлено.")
                    }
                }.onFailure { err ->
                    _uiState.update {
                        it.copy(authErrorMessage = err.message ?: "Не удалось обновить имя.")
                    }
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Throwable) {
                _uiState.update {
                    it.copy(authErrorMessage = e.message ?: "Не удалось обновить имя.")
                }
            } finally {
                _uiState.update { it.copy(isAuthBusy = false) }
            }
        }
    }

    fun triggerManualSync() {
        viewModelScope.launch {
            _uiState.update { it.copy(authErrorMessage = null, authSuccessMessage = null) }
            val result = syncRepository.syncNow()
            result.onSuccess {
                _uiState.update {
                    it.copy(authSuccessMessage = "Синхронизация завершена.")
                }
            }.onFailure { err ->
                _uiState.update {
                    it.copy(authErrorMessage = err.message ?: "Не удалось синхронизироваться.")
                }
            }
        }
    }

    fun setUserRating(movie: CatalogMovie, rating: Int?) {
        val clean = rating?.takeIf { it in 1..10 }
        _uiState.update { state ->
            val updated = if (clean == null) {
                state.userRatings - movie.kpId
            } else {
                state.userRatings + (movie.kpId to clean)
            }
            state.copy(userRatings = updated)
        }
        viewModelScope.launch {
            syncRepository.setUserRating(movie, clean)
        }
    }

    // ========================
    // Appearance: Themes & Accent Colors
    // ========================

    fun setAppearanceSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isAppearanceSheetOpen = open) }
    }

    fun setAppSettingsSheetOpen(open: Boolean) {
        _uiState.update { it.copy(isAppSettingsSheetOpen = open) }
    }

    fun setThemePreset(preset: AppThemePreset, applyRecommendedAccent: Boolean = false) {
        val nextAccent = if (applyRecommendedAccent) preset.recommendedAccent else _uiState.value.accentColor
        _uiState.update {
            it.copy(
                themePreset = preset,
                accentColor = nextAccent
            )
        }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[themePresetKey] = preset.name
                    if (applyRecommendedAccent) {
                        prefs[accentColorKey] = nextAccent.name
                    }
                }
            }
        }
    }

    fun setAccentColor(accent: AppAccentColor) {
        _uiState.update { it.copy(accentColor = accent) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[accentColorKey] = accent.name
                }
            }
        }
    }

    fun setBackgroundTint(tint: AppBackgroundTint) {
        _uiState.update { it.copy(backgroundTint = tint) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[backgroundTintKey] = tint.name
                }
            }
        }
    }

    fun setPerformanceProfile(profile: PerformanceProfile) {
        _uiState.update { it.copy(performanceProfile = profile) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[performanceProfileKey] = profile.name
                }
            }
        }
    }

    fun setWinterModeEnabled(enabled: Boolean) {
        _uiState.update { it.copy(isWinterModeEnabled = enabled) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[winterModeKey] = enabled
                }
            }
        }
    }

    fun toggleWinterMode() {
        setWinterModeEnabled(!_uiState.value.isWinterModeEnabled)
    }

    fun loadMovieDetails(kpId: String) {
        val current = resolveMovieById(kpId)
        val state = _uiState.value
        if (kpId in state.loadingDetailMovieIds) return
        val existing = state.enrichedMovieDetails[kpId]
        if (existing != null && existing.cast.size >= 4) return

        _uiState.update { it.copy(loadingDetailMovieIds = it.loadingDetailMovieIds + kpId) }
        viewModelScope.launch {
            val enriched = catalogRepository.fetchMovieDetails(current)
            _uiState.update { cur ->
                cur.copy(
                    enrichedMovieDetails = cur.enrichedMovieDetails + (kpId to enriched),
                    loadingDetailMovieIds = cur.loadingDetailMovieIds - kpId
                )
            }
        }
    }

    fun computeMovieMatchPercent(movie: CatalogMovie): Int {
        val state = _uiState.value
        val directRec = state.personalizedRecommendations.firstOrNull { it.movie.kpId == movie.kpId }
        if (directRec != null) return directRec.matchPercent

        val likedGenres = (state.likedMovies + state.favoriteMovies + state.watchedItems.map { it.movie })
            .flatMap { it.genres }
            .groupingBy { it.lowercase() }
            .eachCount()

        val genreOverlap = movie.genres.count { likedGenres.containsKey(it.lowercase()) }
        val ratingBonus = ((movie.ratingKp.takeIf { it > 0.0 } ?: 7.5) * 4.2).toInt()
        val overlapBonus = (genreOverlap * 8).coerceAtMost(24)
        return (56 + ratingBonus + overlapBonus).coerceIn(72, 98)
    }

    // ========================
    // First-Launch Onboarding, Likes & AI Advisor
    // ========================

    fun completeOnboarding(
        basis: RecommendationBasis,
        model: AiModelOption,
        openAccountTab: Int? = null
    ) {
        _uiState.update {
            it.copy(
                showOnboarding = false,
                recommendationBasis = basis,
                selectedAiModel = model,
                isAccountSheetOpen = openAccountTab != null,
                accountSheetInitialTab = openAccountTab ?: it.accountSheetInitialTab,
                authErrorMessage = null,
                authSuccessMessage = null
            )
        }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[onboardingDoneKey] = true
                    prefs[recBasisKey] = basis.name
                    prefs[aiModelKey] = model.name
                }
            }
        }
    }

    fun reopenOnboarding() {
        _uiState.update { it.copy(showOnboarding = true) }
    }

    fun setRecommendationBasis(basis: RecommendationBasis) {
        _uiState.update { it.copy(recommendationBasis = basis) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[recBasisKey] = basis.name
                }
            }
        }
        scheduleLiveRecommendationsRefresh(forceRotate = false)
    }

    fun refreshLiveRecommendations(forceRotate: Boolean = true) {
        scheduleLiveRecommendationsRefresh(forceRotate = forceRotate)
    }

    private fun scheduleLiveRecommendationsRefresh(forceRotate: Boolean) {
        val state = _uiState.value
        val seeds = computeCurrentRecommendationSeeds(state)
        if (seeds.isEmpty()) {
            liveRecommendationsJob?.cancel()
            lastLiveRecSeedSignature = ""
            if (state.liveRecommendationCandidates.isNotEmpty() || state.isLoadingLiveRecommendations) {
                _uiState.update {
                    it.copy(
                        liveRecommendationCandidates = emptyList(),
                        liveRecommendationReasons = emptyMap(),
                        isLoadingLiveRecommendations = false
                    )
                }
            }
            return
        }

        val nextSalt = if (forceRotate) state.recommendationRefreshSeed + 1 else state.recommendationRefreshSeed
        val signature = "${state.recommendationBasis.name}|${seeds.take(5).joinToString(",") { it.kpId }}|$nextSalt"
        if (!forceRotate && signature == lastLiveRecSeedSignature && state.liveRecommendationCandidates.isNotEmpty()) {
            return
        }
        lastLiveRecSeedSignature = signature

        liveRecommendationsJob?.cancel()
        liveRecommendationsJob = viewModelScope.launch {
            if (!forceRotate) delay(280L)
            _uiState.update {
                it.copy(
                    isLoadingLiveRecommendations = true,
                    recommendationRefreshSeed = nextSalt
                )
            }
            val current = _uiState.value
            val excludeIds = buildSet {
                current.watchedItems.forEach { add(it.movie.kpId) }
                current.likedMovies.forEach { add(it.kpId) }
                current.favoriteMovies.forEach { add(it.kpId) }
                current.userRatings.filterValues { it in 1..4 }.keys.forEach { add(it) }
            }
            val payload = catalogRepository.fetchLiveRecommendationCandidates(
                seeds = seeds,
                excludeIds = excludeIds,
                refreshSalt = nextSalt
            )
            _uiState.update { cur ->
                cur.copy(
                    liveRecommendationCandidates = payload.candidates.ifEmpty { cur.liveRecommendationCandidates },
                    liveRecommendationReasons = if (payload.reasonHints.isNotEmpty()) {
                        cur.liveRecommendationReasons + payload.reasonHints
                    } else {
                        cur.liveRecommendationReasons
                    },
                    isLoadingLiveRecommendations = false
                )
            }
        }
    }

    private fun computeCurrentRecommendationSeeds(state: KinopoiskUiState): List<CatalogMovie> {
        val movieById = buildMap {
            state.allCatalogMovies.forEach { put(it.kpId, it) }
            state.watchedItems.forEach { put(it.movie.kpId, it.movie) }
            state.likedMovies.forEach { put(it.kpId, it) }
            state.favoriteMovies.forEach { put(it.kpId, it) }
        }
        val highRated = state.userRatings
            .filterValues { it >= 8 }
            .entries
            .sortedByDescending { it.value }
            .mapNotNull { movieById[it.key] }
        val likedAndFav = LinkedHashMap<String, CatalogMovie>().apply {
            state.likedMovies.forEach { put(it.kpId, it) }
            state.favoriteMovies.forEach { putIfAbsent(it.kpId, it) }
        }.values.toList()
        val base = when (state.recommendationBasis) {
            RecommendationBasis.WATCHED -> state.watchedItems.map { it.movie }.ifEmpty { likedAndFav }
            RecommendationBasis.LIKED -> likedAndFav.ifEmpty { state.watchedItems.map { it.movie } }
        }
        val merged = LinkedHashMap<String, CatalogMovie>()
        highRated.forEach { merged[it.kpId] = it }
        base.forEach { merged.putIfAbsent(it.kpId, it) }
        return merged.values.toList()
    }

    fun toggleLikedMovie(movie: CatalogMovie) {
        val current = _uiState.value.likedMovies
        val exists = current.any { it.kpId == movie.kpId }
        val updated = if (exists) {
            current.filterNot { it.kpId == movie.kpId }
        } else {
            listOf(movie) + current
        }
        _uiState.update { it.copy(likedMovies = updated) }
        viewModelScope.launch {
            syncRepository.toggleLiked(movie)
        }
    }

    fun setAiAdvisorOpen(open: Boolean) {
        _uiState.update { it.copy(isAiAdvisorOpen = open) }
    }

    fun setAiAdvisorMode(mode: AiAdvisorMode) {
        _uiState.update { it.copy(aiAdvisorMode = mode) }
    }

    fun updateAiPrompt(prompt: String) {
        _uiState.update { it.copy(aiPrompt = prompt) }
    }

    fun updateAiPartnerPrompt(prompt: String) {
        _uiState.update { it.copy(aiPartnerPrompt = prompt) }
    }

    fun clearAiChat() {
        _uiState.update {
            it.copy(
                aiChatHistory = emptyList(),
                aiResult = null,
                aiPrompt = "",
                aiPartnerPrompt = ""
            )
        }
    }

    fun selectAiModel(model: AiModelOption) {
        _uiState.update { it.copy(selectedAiModel = model) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[aiModelKey] = model.name
                }
            }
        }
    }

    fun updateGeminiApiKey(key: String) {
        _uiState.update { it.copy(geminiApiKey = key) }
        viewModelScope.launch {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[geminiApiKeyPref] = key.trim()
                }
            }
        }
    }

    fun runAiRecommendation(customPrompt: String? = null) {
        val current = _uiState.value
        val mode = current.aiAdvisorMode
        val promptToUse = if (customPrompt != null) {
            customPrompt.trim()
        } else if (mode == AiAdvisorMode.MOVIE_FOR_TWO && current.aiPartnerPrompt.isNotBlank()) {
            "${current.aiPrompt.trim()} + ${current.aiPartnerPrompt.trim()}".trim(' ', '+')
        } else {
            current.aiPrompt.trim()
        }
        if (promptToUse.isEmpty()) return

        val previousHistory = current.aiChatHistory
        val previousSuggestedIds = if (customPrompt != null &&
            (customPrompt.contains("ещё", ignoreCase = true) ||
                customPrompt.contains("друг", ignoreCase = true) ||
                previousHistory.isNotEmpty())
        ) {
            previousHistory.flatMap { it.result?.recommendations.orEmpty() }.mapTo(HashSet()) { it.movie.kpId }
        } else {
            emptySet()
        }

        val userTurn = AiChatTurn(
            id = "u_${UUID.randomUUID()}",
            isUser = true,
            text = promptToUse,
            mode = mode
        )

        _uiState.update {
            it.copy(
                aiPrompt = if (customPrompt == null && mode == AiAdvisorMode.CHAT) "" else promptToUse,
                aiChatHistory = (it.aiChatHistory + userTurn).takeLast(12),
                isAiThinking = true
            )
        }

        viewModelScope.launch {
            val state = _uiState.value
            val result = aiAdvisorService.recommendConversational(
                prompt = promptToUse,
                mode = mode,
                history = previousHistory,
                excludedIds = previousSuggestedIds,
                model = state.selectedAiModel,
                geminiApiKey = state.geminiApiKey,
                watchedMovies = if (state.isIncognitoMode) emptyList() else state.watchedItems.map { it.movie },
                likedMovies = if (state.isIncognitoMode) emptyList() else (state.likedMovies + state.favoriteMovies).distinctBy { it.kpId }
            )
            val assistantTurn = AiChatTurn(
                id = "a_${UUID.randomUUID()}",
                isUser = false,
                text = result.summary,
                mode = mode,
                result = result
            )
            _uiState.update {
                it.copy(
                    isAiThinking = false,
                    aiResult = result,
                    aiChatHistory = (it.aiChatHistory + assistantTurn).takeLast(14)
                )
            }
        }
    }

    // ========================
    // Per-Episode Series Tracker SxxExx (#23)
    // ========================

    fun toggleSeriesEpisode(kpId: String, season: Int, episode: Int) {
        if (kpId.isBlank()) return
        val code = SeriesProgressState.episodeCode(season, episode)
        _uiState.update { state ->
            val current = state.seriesProgressMap[kpId] ?: SeriesProgressState(kpId = kpId)
            val updatedSet = if (code in current.watchedEpisodes) {
                current.watchedEpisodes - code
            } else {
                current.watchedEpisodes + code
            }
            val updatedState = current.copy(
                seasonCount = maxOf(current.seasonCount, season),
                episodesPerSeason = maxOf(current.episodesPerSeason, episode),
                currentSeason = season,
                watchedEpisodes = updatedSet
            )
            val nextMap = state.seriesProgressMap + (kpId to updatedState)
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveSeriesProgress(nextMap) }
            state.copy(seriesProgressMap = nextMap)
        }
    }

    fun markNextSeriesEpisodeWatched(kpId: String) {
        val current = _uiState.value.seriesProgressMap[kpId] ?: SeriesProgressState(kpId = kpId)
        val (s, e) = current.nextUnwatched ?: return
        toggleSeriesEpisode(kpId, s, e)
    }

    fun selectSeriesSeason(kpId: String, season: Int) {
        if (kpId.isBlank() || season < 1) return
        _uiState.update { state ->
            val current = state.seriesProgressMap[kpId] ?: SeriesProgressState(kpId = kpId)
            val updated = current.copy(
                seasonCount = maxOf(current.seasonCount, season),
                currentSeason = season
            )
            val nextMap = state.seriesProgressMap + (kpId to updated)
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveSeriesProgress(nextMap) }
            state.copy(seriesProgressMap = nextMap)
        }
    }

    fun addSeriesSeason(kpId: String) {
        val current = _uiState.value.seriesProgressMap[kpId] ?: SeriesProgressState(kpId = kpId)
        val nextSeason = (current.seasonCount + 1).coerceAtMost(30)
        selectSeriesSeason(kpId, nextSeason)
    }

    fun addSeriesEpisodeSlot(kpId: String) {
        if (kpId.isBlank()) return
        _uiState.update { state ->
            val current = state.seriesProgressMap[kpId] ?: SeriesProgressState(kpId = kpId)
            val updated = current.copy(
                episodesPerSeason = (current.episodesPerSeason + 2).coerceAtMost(60)
            )
            val nextMap = state.seriesProgressMap + (kpId to updated)
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveSeriesProgress(nextMap) }
            state.copy(seriesProgressMap = nextMap)
        }
    }

    // ========================
    // Personal Timecode Notes with Spoiler Shield (#24)
    // ========================

    fun addTimecodeNote(kpId: String, positionSeconds: Long, text: String, isSpoiler: Boolean) {
        val clean = text.trim()
        if (kpId.isBlank() || clean.isEmpty()) return
        val note = MovieTimecodeNote(
            id = "note_${UUID.randomUUID()}",
            kpId = kpId,
            positionSeconds = positionSeconds.coerceAtLeast(0L),
            text = clean,
            isSpoiler = isSpoiler
        )
        _uiState.update { state ->
            val list = (state.timecodeNotesMap[kpId].orEmpty() + note).sortedBy { it.positionSeconds }
            val nextMap = state.timecodeNotesMap + (kpId to list)
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveTimecodeNotes(nextMap) }
            state.copy(timecodeNotesMap = nextMap)
        }
    }

    fun deleteTimecodeNote(kpId: String, noteId: String) {
        _uiState.update { state ->
            val list = state.timecodeNotesMap[kpId].orEmpty().filterNot { it.id == noteId }
            val nextMap = if (list.isEmpty()) {
                state.timecodeNotesMap - kpId
            } else {
                state.timecodeNotesMap + (kpId to list)
            }
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveTimecodeNotes(nextMap) }
            state.copy(timecodeNotesMap = nextMap)
        }
    }

    fun openMovieAtTimecode(movie: CatalogMovie, positionSeconds: Long) {
        playMovie(movie, resumeImmediately = true)
        _uiState.update {
            it.copy(
                pendingResumeMovieId = null,
                pendingSeekSeconds = positionSeconds.coerceAtLeast(0L)
            )
        }
    }

    // ========================
    // Seamless LAN Handoff (Android <-> Windows PC / iPad, #14 / #84)
    // ========================

    fun setHandoffSheetOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                isHandoffSheetOpen = open,
                handoffStatusMessage = if (open) it.handoffStatusMessage else null
            )
        }
    }

    fun clearHandoffStatus() {
        _uiState.update { it.copy(handoffStatusMessage = null) }
    }

    fun saveHandoffConfig(host: String, pin: String) {
        val cfg = HandoffConfig(host = host.trim(), pin = pin.trim())
        _uiState.update { it.copy(handoffConfig = cfg) }
        viewModelScope.launch(Dispatchers.IO) {
            seriesNotesStore.saveHandoffConfig(cfg)
        }
    }

    fun testHandoffConnection(host: String, pin: String) {
        saveHandoffConfig(host, pin)
        val cfg = HandoffConfig(host = host.trim(), pin = pin.trim())
        _uiState.update { it.copy(isHandoffBusy = true, handoffStatusMessage = "Проверяем связь с ПК...") }
        viewModelScope.launch {
            handoffClient.ping(cfg)
                .onSuccess { info ->
                    _uiState.update {
                        it.copy(isHandoffBusy = false, handoffStatusMessage = "Подключено: $info")
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isHandoffBusy = false, handoffStatusMessage = err.message ?: "Не удалось подключиться")
                    }
                }
        }
    }

    fun sendMovieToPc(movie: CatalogMovie, positionSeconds: Long? = null) {
        val st = _uiState.value
        val cfg = st.handoffConfig
        if (!cfg.isConfigured) {
            _uiState.update {
                it.copy(
                    isHandoffSheetOpen = true,
                    handoffStatusMessage = "Укажите IP компьютера и 6-значный PIN с экрана Mauve PC"
                )
            }
            return
        }
        val pos = positionSeconds ?: st.playbackProgressMap[movie.kpId]?.positionSeconds ?: 0L
        val seriesState = st.seriesProgressMap[movie.kpId]
        val nextEp = seriesState?.nextUnwatched
        val payload = HandoffPayload(
            kpId = movie.kpId,
            title = movie.title,
            mediaType = movie.mediaType,
            positionSeconds = pos,
            season = nextEp?.first ?: 0,
            episode = nextEp?.second ?: 0,
            posterUrl = movie.posterUrl,
            fromDevice = "Android · ${android.os.Build.MODEL}"
        )
        _uiState.update { it.copy(isHandoffBusy = true, handoffStatusMessage = "Отправляем «${movie.title}» на ПК...") }
        viewModelScope.launch {
            handoffClient.pushToPc(cfg, payload)
                .onSuccess {
                    val timeHint = if (pos > 0L) " (${com.example.kinopoisk.data.formatPlaybackTime(pos)})" else ""
                    _uiState.update {
                        it.copy(
                            isHandoffBusy = false,
                            handoffStatusMessage = "Отправлено на ПК: «${movie.title}»$timeHint"
                        )
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(
                            isHandoffBusy = false,
                            isHandoffSheetOpen = true,
                            handoffStatusMessage = err.message ?: "Ошибка отправки на ПК"
                        )
                    }
                }
        }
    }

    fun pullLatestFromPc(onMovieReady: (CatalogMovie, Long) -> Unit) {
        val cfg = _uiState.value.handoffConfig
        if (!cfg.isConfigured) {
            _uiState.update {
                it.copy(
                    isHandoffSheetOpen = true,
                    handoffStatusMessage = "Сначала укажите IP и PIN Mauve PC"
                )
            }
            return
        }
        _uiState.update { it.copy(isHandoffBusy = true, handoffStatusMessage = "Запрашиваем плеер с ПК...") }
        viewModelScope.launch {
            handoffClient.pullLatestFromPc(cfg)
                .onSuccess { payload ->
                    if (payload == null) {
                        _uiState.update {
                            it.copy(isHandoffBusy = false, handoffStatusMessage = "На ПК сейчас ничего не передано")
                        }
                    } else {
                        val base = resolveMovieById(payload.kpId)
                        val movie = if (base.title.startsWith("Фильм #")) {
                            base.copy(
                                title = payload.title,
                                mediaType = payload.mediaType,
                                posterUrl = payload.posterUrl.ifBlank { base.posterUrl }
                            )
                        } else {
                            base
                        }
                        _uiState.update {
                            it.copy(
                                isHandoffBusy = false,
                                isHandoffSheetOpen = false,
                                handoffStatusMessage = "Подхвачено с ${payload.fromDevice}: «${movie.title}»"
                            )
                        }
                        onMovieReady(movie, payload.positionSeconds)
                    }
                }
                .onFailure { err ->
                    _uiState.update {
                        it.copy(isHandoffBusy = false, handoffStatusMessage = err.message ?: "Не удалось связаться с ПК")
                    }
                }
        }
    }

    // ========================
    // Custom Collections (#28) & Adaptive Mirror Health Ranker (#8)
    // ========================

    fun createCollection(name: String, emoji: String = "🎬", initialKpId: String? = null) {
        val clean = name.trim()
        if (clean.isEmpty()) return
        val newCol = MovieCollection(
            id = "col_${UUID.randomUUID()}",
            name = clean.take(40),
            emoji = emoji.ifBlank { "🎬" },
            kpIds = listOfNotNull(initialKpId?.takeIf(String::isNotBlank))
        )
        _uiState.update { state ->
            val updated = listOf(newCol) + state.collections
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveCollections(updated) }
            state.copy(collections = updated)
        }
    }

    fun deleteCollection(collectionId: String) {
        _uiState.update { state ->
            val updated = state.collections.filterNot { it.id == collectionId }
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveCollections(updated) }
            state.copy(collections = updated)
        }
    }

    fun toggleMovieInCollection(collectionId: String, kpId: String) {
        if (kpId.isBlank()) return
        _uiState.update { state ->
            val updated = state.collections.map { col ->
                if (col.id != collectionId) {
                    col
                } else {
                    val nextIds = if (kpId in col.kpIds) {
                        col.kpIds.filterNot { it == kpId }
                    } else {
                        listOf(kpId) + col.kpIds
                    }
                    col.copy(kpIds = nextIds)
                }
            }
            viewModelScope.launch(Dispatchers.IO) { seriesNotesStore.saveCollections(updated) }
            state.copy(collections = updated)
        }
    }

    fun reportMirrorSuccess(mirror: PlayerMirror, latencyMs: Long) {
        val map = mirrorHealthRanker.recordSuccess(mirror, latencyMs)
        _uiState.update { it.copy(mirrorHealthMap = map) }
    }

    fun reportMirrorFailure(mirror: PlayerMirror) {
        val map = mirrorHealthRanker.recordFailure(mirror)
        val shouldAutoFallback = _uiState.value.playerSettings.sourceSelectionMode == SourceSelectionMode.AUTO
        val next = if (shouldAutoFallback) mirrorHealthRanker.nextBestMirror(mirror) else _uiState.value.activePlayerMirror
        _uiState.update {
            it.copy(
                mirrorHealthMap = map,
                activePlayerMirror = next
            )
        }
    }

    fun switchToNextHealthyMirror() {
        val next = mirrorHealthRanker.nextBestMirror(_uiState.value.activePlayerMirror)
        selectPlayerMirror(next, switchToManual = true)
    }

    fun setSourceSelectionMode(mode: SourceSelectionMode) {
        val chosenMirror = if (mode == SourceSelectionMode.AUTO) {
            mirrorHealthRanker.rankedMirrors().first()
        } else {
            _uiState.value.activePlayerMirror
        }
        _uiState.update {
            it.copy(
                activePlayerMirror = chosenMirror,
                playerSettings = it.playerSettings.copy(sourceSelectionMode = mode)
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[sourceSelectionModeKey] = mode.name }
            }
        }
    }

    // ========================
    // Offline Movie Downloads
    // ========================

    fun startMovieDownload(movie: CatalogMovie, quality: Int = 720) {
        offlineDownloadManager.startDownload(movie, quality)
    }

    fun cancelMovieDownload(id: String) {
        offlineDownloadManager.cancelDownload(id)
    }

    fun deleteMovieDownload(id: String) {
        val curOffline = _uiState.value.activeOfflineFilePath
        val victim = _uiState.value.offlineDownloads.firstOrNull { it.id == id }
        offlineDownloadManager.deleteDownload(id)
        if (victim != null && victim.filePath == curOffline) {
            _uiState.update { it.copy(activeOfflineFilePath = null) }
        }
    }

    fun playOfflineDownload(item: OfflineDownloadItem) {
        val movie = resolveMovieById(item.kpId).let { base ->
            if (base.title.startsWith("Фильм #") && item.title.isNotBlank()) {
                base.copy(title = item.title, posterUrl = item.posterUrl.ifBlank { base.posterUrl })
            } else base
        }
        val saved = _uiState.value.playbackProgressMap[movie.kpId]
        val resumeSec = saved?.takeIf { it.canResume }?.positionSeconds
        _uiState.update {
            it.copy(
                activePlayerMovie = movie,
                activeOfflineFilePath = item.filePath,
                isMiniPlayerVisible = false,
                isPlayerFullscreen = false,
                pendingResumeMovieId = null,
                pendingSeekSeconds = resumeSec
            )
        }
    }

    // ========================
    // Incognito Mode (#87) & Portable JSON/CSV Backup (#11)
    // ========================

    fun toggleIncognitoMode() {
        _uiState.update { it.copy(isIncognitoMode = !it.isIncognitoMode) }
    }

    fun clearBackupStatusMessage() {
        _uiState.update { it.copy(backupStatusMessage = null) }
    }

    fun exportLibraryBackupJson(): String {
        val st = _uiState.value
        return LibraryBackupCodec.encodeJson(
            favorites = st.favoriteMovies,
            liked = st.likedMovies,
            watched = st.watchedItems,
            userRatings = st.userRatings,
            wishlist = st.wishlistItems,
            progressMap = st.playbackProgressMap,
            seriesProgress = st.seriesProgressMap,
            timecodeNotes = st.timecodeNotesMap,
            collections = st.collections
        )
    }

    fun exportLibraryCsv(): String {
        val st = _uiState.value
        return LibraryBackupCodec.encodeCsv(
            favorites = st.favoriteMovies,
            liked = st.likedMovies,
            watched = st.watchedItems,
            userRatings = st.userRatings,
            wishlist = st.wishlistItems
        )
    }

    fun importLibraryBackupJson(rawJson: String) {
        viewModelScope.launch {
            val parsed = withContext(Dispatchers.Default) {
                LibraryBackupCodec.decodeJson(rawJson)
            }
            parsed.onFailure { err ->
                _uiState.update {
                    it.copy(backupStatusMessage = "Ошибка импорта: ${err.message ?: "неверный формат JSON"}")
                }
            }.onSuccess { backup ->
                val cur = _uiState.value
                val favIds = cur.favoriteMovies.mapTo(HashSet()) { it.kpId }
                val likedIds = cur.likedMovies.mapTo(HashSet()) { it.kpId }
                val watchedIds = cur.watchedItems.mapTo(HashSet()) { it.movie.kpId }

                var mergedCount = 0
                backup.favorites.forEach { m ->
                    if (m.kpId !in favIds) {
                        syncRepository.toggleFavorite(m)
                        mergedCount++
                    }
                }
                backup.liked.forEach { m ->
                    if (m.kpId !in likedIds) {
                        syncRepository.toggleLiked(m)
                        mergedCount++
                    }
                }
                val dateLabel = watchedDateFormatter.format(LocalDate.now())
                backup.watched.forEach { m ->
                    if (m.kpId !in watchedIds) {
                        syncRepository.markWatched(m, watchedAtLabel = dateLabel)
                        mergedCount++
                    }
                }
                backup.userRatings.forEach { (kpId, score) ->
                    val movie = backup.watched.firstOrNull { it.kpId == kpId }
                        ?: backup.favorites.firstOrNull { it.kpId == kpId }
                        ?: backup.liked.firstOrNull { it.kpId == kpId }
                        ?: resolveMovieById(kpId)
                    syncRepository.setUserRating(movie, score)
                    mergedCount++
                }
                backup.progressMap.forEach { (kpId, p) ->
                    val existing = cur.playbackProgressMap[kpId]
                    if (existing == null || p.positionSeconds > existing.positionSeconds) {
                        syncRepository.savePlaybackProgress(
                            kpId = kpId,
                            positionSeconds = p.positionSeconds,
                            durationSeconds = p.durationSeconds
                        )
                        mergedCount++
                    }
                }
                if (backup.wishlistTitles.isNotEmpty()) {
                    val existingTitles = cur.wishlistItems.mapTo(HashSet()) { it.rawTitle.lowercase() }
                    val newTitles = backup.wishlistTitles
                        .map { it.first }
                        .filter { it.lowercase() !in existingTitles }
                    if (newTitles.isNotEmpty()) {
                        importWishlistFromRawText(newTitles.joinToString("\n"))
                        mergedCount += newTitles.size
                    }
                }
                if (backup.seriesProgress.isNotEmpty() || backup.timecodeNotes.isNotEmpty() || backup.collections.isNotEmpty()) {
                    val mergedSeries = cur.seriesProgressMap.toMutableMap()
                    backup.seriesProgress.forEach { (kpId, incoming) ->
                        val ex = mergedSeries[kpId]
                        mergedSeries[kpId] = if (ex == null) incoming else ex.copy(
                            seasonCount = maxOf(ex.seasonCount, incoming.seasonCount),
                            episodesPerSeason = maxOf(ex.episodesPerSeason, incoming.episodesPerSeason),
                            watchedEpisodes = ex.watchedEpisodes + incoming.watchedEpisodes
                        )
                        mergedCount++
                    }
                    val mergedNotes = cur.timecodeNotesMap.toMutableMap()
                    backup.timecodeNotes.forEach { (kpId, incomingList) ->
                        val existingIds = mergedNotes[kpId].orEmpty().mapTo(HashSet()) { it.id }
                        val added = incomingList.filterNot { it.id in existingIds }
                        if (added.isNotEmpty()) {
                            mergedNotes[kpId] = (mergedNotes[kpId].orEmpty() + added).sortedBy { it.positionSeconds }
                            mergedCount += added.size
                        }
                    }
                    val mergedCols = cur.collections.toMutableList()
                    val existingColIds = mergedCols.mapTo(HashSet()) { it.id }
                    backup.collections.forEach { col ->
                        if (col.id !in existingColIds) {
                            mergedCols.add(col)
                            existingColIds.add(col.id)
                            mergedCount++
                        }
                    }
                    withContext(Dispatchers.IO) {
                        seriesNotesStore.saveSeriesProgress(mergedSeries)
                        seriesNotesStore.saveTimecodeNotes(mergedNotes)
                        seriesNotesStore.saveCollections(mergedCols)
                    }
                    _uiState.update {
                        it.copy(
                            seriesProgressMap = mergedSeries,
                            timecodeNotesMap = mergedNotes,
                            collections = mergedCols
                        )
                    }
                }
                triggerManualSync()
                _uiState.update {
                    it.copy(backupStatusMessage = "Импорт завершён · обновлено записей: $mergedCount")
                }
            }
        }
    }

    // ========================
    // Catalog & Live Search
    // ========================

    fun onCatalogSearchQueryChanged(query: String) {
        val currentState = _uiState.value
        val filteredLocal = catalogRepository.filterCatalog(
            movies = currentState.allCatalogMovies,
            filter = currentState.selectedFilter,
            query = query
        )
        val directMatch = catalogRepository.parseDirectMediaInput(query)

        _uiState.update {
            it.copy(
                catalogSearchQuery = query,
                filteredLocalMovies = filteredLocal,
                onlineSearchResults = if (directMatch != null) {
                    listOf(directMatch)
                } else if (query.trim().length < 2) {
                    emptyList()
                } else {
                    it.onlineSearchResults
                },
                isSearchingOnline = query.trim().length >= 2 && directMatch == null
            )
        }

        onlineSearchJob?.cancel()
        if (query.trim().length < 2 || directMatch != null) return

        onlineSearchJob = viewModelScope.launch {
            delay(320L)
            val results = catalogRepository.searchOnline(query)
            _uiState.update { state ->
                if (state.catalogSearchQuery == query) {
                    state.copy(
                        onlineSearchResults = results,
                        isSearchingOnline = false
                    )
                } else {
                    state
                }
            }
        }
    }

    fun selectCatalogFilter(filter: CatalogFilter) {
        _uiState.update { state ->
            val filtered = catalogRepository.filterCatalog(
                movies = state.allCatalogMovies,
                filter = filter,
                query = state.catalogSearchQuery
            )
            state.copy(
                selectedFilter = filter,
                filteredLocalMovies = filtered
            )
        }
    }

    // ========================
    // Built-in Player, Mini-Player & Resume Progress
    // ========================

    private fun flushActivePlaybackProgress(movie: CatalogMovie?, forceCloudPush: Boolean = true) {
        if (movie == null) return
        val currentProgress = _uiState.value.playbackProgressMap[movie.kpId] ?: return
        if (currentProgress.positionSeconds < 5L) return
        lastPersistedProgressSeconds[movie.kpId] = currentProgress.positionSeconds
        viewModelScope.launch {
            syncRepository.savePlaybackProgress(
                kpId = movie.kpId,
                positionSeconds = currentProgress.positionSeconds,
                durationSeconds = currentProgress.durationSeconds,
                forceCloudPush = forceCloudPush
            )
        }
    }

    fun playMovie(movie: CatalogMovie, resumeImmediately: Boolean = false) {
        val state = _uiState.value
        val isSameActive = state.activePlayerMovie?.kpId == movie.kpId
        if (!isSameActive && !state.isIncognitoMode) {
            flushActivePlaybackProgress(state.activePlayerMovie, forceCloudPush = true)
        }
        val updatedRecent = if (state.isIncognitoMode) {
            state.recentlyWatched
        } else {
            buildList {
                add(movie)
                addAll(state.recentlyWatched.filterNot { it.kpId == movie.kpId })
            }.take(12)
        }

        val savedProgress = if (state.isIncognitoMode) null else state.playbackProgressMap[movie.kpId]
        val shouldPromptResume = !state.isIncognitoMode && !isSameActive && !resumeImmediately && (savedProgress?.canResume == true)
        val immediateSeek = if (!state.isIncognitoMode && resumeImmediately && savedProgress?.canResume == true) {
            savedProgress.positionSeconds
        } else {
            null
        }

        val chosenMirror = if (state.playerSettings.sourceSelectionMode == SourceSelectionMode.AUTO) {
            mirrorHealthRanker.rankedMirrors().first()
        } else {
            state.activePlayerMirror
        }

        _uiState.update {
            it.copy(
                activePlayerMovie = movie,
                activePlayerMirror = chosenMirror,
                activeOfflineFilePath = null,
                isMiniPlayerVisible = false,
                isPlayerFullscreen = false,
                recentlyWatched = updatedRecent,
                pendingResumeMovieId = if (shouldPromptResume) movie.kpId else null,
                pendingSeekSeconds = immediateSeek,
                playerSettings = if (isSameActive) {
                    it.playerSettings
                } else {
                    it.playerSettings.copy(
                        detectedTracks = emptyList(),
                        selectedTrackIndex = null
                    )
                }
            )
        }
        if (!state.isIncognitoMode) {
            viewModelScope.launch {
                syncRepository.recordMovieOpened(movie)
            }
        }
    }

    fun minimizePlayer() {
        flushActivePlaybackProgress(_uiState.value.activePlayerMovie, forceCloudPush = true)
        _uiState.update {
            it.copy(
                isPlayerFullscreen = false,
                isMiniPlayerVisible = it.activePlayerMovie != null
            )
        }
    }

    fun closePlayerWithoutMiniPlayer() {
        flushActivePlaybackProgress(_uiState.value.activePlayerMovie, forceCloudPush = true)
        _uiState.update {
            it.copy(
                isPlayerFullscreen = false,
                isMiniPlayerVisible = false,
                activePlayerMovie = null,
                activeOfflineFilePath = null,
                pendingResumeMovieId = null,
                pendingSeekSeconds = null
            )
        }
    }

    fun dismissMiniPlayerIfVisible() {
        if (_uiState.value.isMiniPlayerVisible) {
            closeMiniPlayer()
        }
    }

    fun closeMiniPlayer() {
        flushActivePlaybackProgress(_uiState.value.activePlayerMovie, forceCloudPush = true)
        _uiState.update {
            it.copy(
                isMiniPlayerVisible = false,
                activePlayerMovie = null,
                pendingResumeMovieId = null,
                pendingSeekSeconds = null
            )
        }
    }

    fun recordPlaybackProgress(kpId: String, positionSeconds: Long, durationSeconds: Long) {
        if (positionSeconds < 5L) return
        val snapshot = _uiState.value
        if (snapshot.isIncognitoMode) return
        // Do not overwrite saved resume position while prompt is open or pending seek hasn't settled
        if (snapshot.pendingResumeMovieId == kpId) return
        if (snapshot.pendingSeekSeconds != null && snapshot.activePlayerMovie?.kpId == kpId) return
        val ignoreUntil = restartIgnoreUntilMs[kpId] ?: 0L
        if (System.currentTimeMillis() < ignoreUntil && positionSeconds > 20L) return

        // Auto-mark watched if user reached >= 95% of known movie duration
        if (durationSeconds > 120L && positionSeconds.toFloat() / durationSeconds.toFloat() >= 0.95f) {
            val movie = resolveMovieById(kpId)
            markMovieAsWatched(movie)
            return
        }

        val existing = snapshot.playbackProgressMap[kpId]
        val safeDuration = if (durationSeconds > 0L) durationSeconds else existing?.durationSeconds ?: 0L
        val updatedEntry = PlaybackProgress(
            kpId = kpId,
            positionSeconds = positionSeconds,
            durationSeconds = safeDuration,
            updatedAtEpochMs = System.currentTimeMillis()
        )
        _uiState.update { it.copy(playbackProgressMap = it.playbackProgressMap + (kpId to updatedEntry)) }

        val lastSaved = lastPersistedProgressSeconds[kpId] ?: -100L
        if (abs(positionSeconds - lastSaved) >= 8L) {
            lastPersistedProgressSeconds[kpId] = positionSeconds
            viewModelScope.launch {
                syncRepository.savePlaybackProgress(
                    kpId = kpId,
                    positionSeconds = positionSeconds,
                    durationSeconds = safeDuration,
                    forceCloudPush = false
                )
            }
        }
    }

    fun triggerResumeSavedPosition(kpId: String) {
        val saved = _uiState.value.playbackProgressMap[kpId]?.positionSeconds ?: return
        _uiState.update {
            it.copy(
                pendingResumeMovieId = null,
                pendingSeekSeconds = saved
            )
        }
    }

    fun startMovieFromBeginning(kpId: String) {
        restartIgnoreUntilMs[kpId] = System.currentTimeMillis() + 3500L
        lastPersistedProgressSeconds.remove(kpId)
        _uiState.update {
            it.copy(
                playbackProgressMap = it.playbackProgressMap - kpId,
                pendingResumeMovieId = null,
                pendingSeekSeconds = 0L
            )
        }
        viewModelScope.launch {
            syncRepository.clearPlaybackProgress(kpId)
        }
    }

    fun dismissResumePrompt() {
        _uiState.update { it.copy(pendingResumeMovieId = null) }
    }

    fun consumePendingSeek() {
        _uiState.update { it.copy(pendingSeekSeconds = null) }
    }

    fun pickRandomUnwatchedMovie(): CatalogMovie? {
        val state = _uiState.value
        val watchedIds = state.watchedItems.map { it.movie.kpId }.toSet()

        val wishlistCandidates = state.wishlistItems
            .filter { !it.isCompleted }
            .mapNotNull { it.matchedMovie }
            .filter { it.kpId !in watchedIds }
        if (wishlistCandidates.isNotEmpty()) {
            return wishlistCandidates.random()
        }

        val catalogCandidates = state.allCatalogMovies.filter { it.kpId !in watchedIds }
        return (catalogCandidates.ifEmpty { state.allCatalogMovies }).randomOrNull()
    }

    fun clearPlaybackHistory() {
        lastPersistedProgressSeconds.clear()
        _uiState.update {
            it.copy(
                recentlyWatched = emptyList(),
                playbackProgressMap = emptyMap(),
                pendingResumeMovieId = null,
                isMiniPlayerVisible = false,
                activePlayerMovie = null
            )
        }
        viewModelScope.launch {
            syncRepository.clearPlaybackHistory()
        }
    }

    fun resolveMovieById(kpId: String): CatalogMovie {
        val state = _uiState.value
        val found = state.enrichedMovieDetails[kpId]
            ?: state.activePlayerMovie?.takeIf { it.kpId == kpId }
            ?: state.liveRecommendationCandidates.firstOrNull { it.kpId == kpId }
            ?: state.aiResult?.recommendations?.map { it.movie }?.firstOrNull { it.kpId == kpId }
            ?: state.onlineSearchResults.firstOrNull { it.kpId == kpId }
            ?: state.wishlistItems.mapNotNull { it.matchedMovie }.firstOrNull { it.kpId == kpId }
            ?: state.watchedItems.map { it.movie }.firstOrNull { it.kpId == kpId }
            ?: state.likedMovies.firstOrNull { it.kpId == kpId }
            ?: state.favoriteMovies.firstOrNull { it.kpId == kpId }
            ?: state.recentlyWatched.firstOrNull { it.kpId == kpId }
            ?: catalogRepository.findById(kpId)
            ?: CatalogMovie(
                kpId = kpId,
                title = "Фильм #$kpId",
                mediaType = MediaType.FILM
            )
        return catalogRepository.withCuratedCast(found)
    }

    fun getRelatedMovies(movie: CatalogMovie): List<CatalogMovie> {
        return catalogRepository.getRelatedMovies(movie)
    }

    fun toggleFavoriteMovie(movie: CatalogMovie) {
        val current = _uiState.value.favoriteMovies
        val exists = current.any { it.kpId == movie.kpId }
        val updated = if (exists) {
            current.filterNot { it.kpId == movie.kpId }
        } else {
            listOf(movie) + current
        }
        _uiState.update { it.copy(favoriteMovies = updated) }
        viewModelScope.launch {
            syncRepository.toggleFavorite(movie)
        }
    }

    fun selectPlayerMirror(mirror: PlayerMirror, switchToManual: Boolean = false) {
        _uiState.update {
            it.copy(
                activePlayerMirror = mirror,
                activeOfflineFilePath = null,
                playerSettings = it.playerSettings.copy(
                    detectedTracks = emptyList(),
                    selectedTrackIndex = null,
                    sourceSelectionMode = if (switchToManual) SourceSelectionMode.MANUAL else it.playerSettings.sourceSelectionMode
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { prefs ->
                    prefs[defaultMirrorKey] = mirror.name
                    if (switchToManual) prefs[sourceSelectionModeKey] = SourceSelectionMode.MANUAL.name
                }
            }
        }
    }

    fun selectVideoQuality(quality: VideoQuality) {
        _uiState.update {
            it.copy(playerSettings = it.playerSettings.copy(quality = quality))
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[defaultQualityKey] = quality.name }
            }
        }
    }

    fun selectPlaybackSpeed(speed: PlaybackSpeed) {
        _uiState.update {
            it.copy(playerSettings = it.playerSettings.copy(speed = speed))
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[defaultSpeedKey] = speed.name }
            }
        }
    }

    fun selectAudioPreset(preset: AudioTrackPreset) {
        _uiState.update {
            it.copy(
                playerSettings = it.playerSettings.copy(
                    audioPreset = preset,
                    selectedTrackIndex = null
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[defaultAudioPresetKey] = preset.name }
            }
        }
    }

    fun setCustomVoiceover(voiceover: String) {
        val clean = voiceover.take(48)
        _uiState.update {
            it.copy(
                playerSettings = it.playerSettings.copy(
                    customVoiceover = clean,
                    selectedTrackIndex = null
                )
            )
        }
        viewModelScope.launch(Dispatchers.IO) {
            runCatching {
                getApplication<Application>().kinoDataStore.edit { it[defaultCustomVoiceoverKey] = clean }
            }
        }
    }

    fun selectDetectedTrack(index: Int) {
        _uiState.update { state ->
            val updatedTracks = state.playerSettings.detectedTracks.map { track ->
                track.copy(isActive = track.index == index)
            }
            state.copy(
                playerSettings = state.playerSettings.copy(
                    selectedTrackIndex = index,
                    detectedTracks = updatedTracks
                )
            )
        }
    }

    fun updateDetectedTracks(tracks: List<DetectedPlayerTrack>) {
        _uiState.update { state ->
            val activeIndex = tracks.firstOrNull { it.isActive }?.index
                ?: state.playerSettings.selectedTrackIndex
            state.copy(
                playerSettings = state.playerSettings.copy(
                    detectedTracks = tracks,
                    selectedTrackIndex = activeIndex
                )
            )
        }
    }

    fun setPlayerFullscreen(fullscreen: Boolean) {
        _uiState.update { it.copy(isPlayerFullscreen = fullscreen) }
    }

    // ========================
    // Wishlist (Text + Screenshot OCR + Auto Movie Matching)
    // ========================

    fun selectWishlistFilter(filter: WishlistFilter) {
        _uiState.update { it.copy(selectedWishlistFilter = filter) }
    }

    fun setImportWishlistSheetOpen(open: Boolean) {
        _uiState.update {
            it.copy(
                isImportWishlistSheetOpen = open,
                screenshotOcrError = if (!open) null else it.screenshotOcrError
            )
        }
    }

    fun updateImportWishlistDraft(text: String) {
        _uiState.update { it.copy(importWishlistDraft = text, screenshotOcrError = null) }
    }

    fun recognizeWishlistScreenshot(uri: Uri) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(isRecognizingScreenshot = true, screenshotOcrError = null)
            }
            val result = ocrService.extractTextFromImage(getApplication(), uri)
            result.onSuccess { extracted ->
                val cleanedLines = WishlistTextParser.parseEntries(extracted)
                val formatted = if (cleanedLines.isNotEmpty()) {
                    cleanedLines.joinToString("\n")
                } else {
                    extracted
                }
                _uiState.update { state ->
                    val merged = if (state.importWishlistDraft.isBlank()) {
                        formatted
                    } else {
                        "${state.importWishlistDraft.trim()}\n$formatted"
                    }
                    state.copy(
                        isRecognizingScreenshot = false,
                        importWishlistDraft = merged,
                        screenshotOcrError = null
                    )
                }
            }.onFailure { error ->
                _uiState.update {
                    it.copy(
                        isRecognizingScreenshot = false,
                        screenshotOcrError = error.message
                            ?: "Не удалось распознать скриншот. Проверьте интернет или вставьте текст вручную."
                    )
                }
            }
        }
    }

    fun addSingleWishlistTitle(rawTitle: String) {
        importWishlistFromRawText(rawTitle)
    }

    fun importWishlistFromRawText(rawText: String) {
        val titles = WishlistTextParser.parseEntries(rawText)
        if (titles.isEmpty()) return

        val existingTitles = _uiState.value.wishlistItems
            .map { it.rawTitle.lowercase() }
            .toMutableSet()

        val watchedIds = _uiState.value.watchedItems.map { it.movie.kpId }.toSet()
        val newlyCreated = mutableListOf<WishlistItem>()

        for (title in titles) {
            if (!existingTitles.add(title.lowercase())) continue
            val instantLocal = findInstantLocalMatch(title)
            val isAlreadyWatched = instantLocal != null && instantLocal.kpId in watchedIds
            newlyCreated.add(
                WishlistItem(
                    id = "wl_${UUID.randomUUID().toString().take(8)}",
                    rawTitle = title,
                    isCompleted = isAlreadyWatched,
                    isSearching = instantLocal == null,
                    matchedMovie = instantLocal
                )
            )
        }

        if (newlyCreated.isEmpty()) {
            _uiState.update { it.copy(importWishlistDraft = "") }
            return
        }

        val pendingSearch = newlyCreated.filter { it.matchedMovie == null }
        if (pendingSearch.isNotEmpty()) {
            searchingWishlistIds.update { it + pendingSearch.map { item -> item.id } }
        }

        val updatedList = newlyCreated + _uiState.value.wishlistItems
        _uiState.update {
            it.copy(
                wishlistItems = updatedList,
                isImportWishlistSheetOpen = false,
                importWishlistDraft = "",
                screenshotOcrError = null
            )
        }

        viewModelScope.launch {
            syncRepository.upsertWishlistItems(newlyCreated)
            if (pendingSearch.isNotEmpty()) {
                pendingSearch.forEach { item ->
                    resolveWishlistItemOnline(item.id, item.rawTitle)
                    delay(120L)
                }
            }
        }
    }

    fun retryWishlistMatch(itemId: String) {
        val target = _uiState.value.wishlistItems.firstOrNull { it.id == itemId } ?: return
        searchingWishlistIds.update { it + itemId }
        _uiState.update { state ->
            state.copy(
                wishlistItems = state.wishlistItems.map {
                    if (it.id == itemId) it.copy(isSearching = true) else it
                }
            )
        }
        viewModelScope.launch {
            resolveWishlistItemOnline(target.id, target.rawTitle)
        }
    }

    fun retryAllUnmatchedWishlistItems() {
        val unmatched = _uiState.value.wishlistItems.filter { it.matchedMovie == null && !it.isSearching }
        if (unmatched.isEmpty()) return
        val unmatchedIds = unmatched.map { it.id }.toSet()
        searchingWishlistIds.update { it + unmatchedIds }
        _uiState.update { state ->
            state.copy(
                wishlistItems = state.wishlistItems.map {
                    if (it.id in unmatchedIds) it.copy(isSearching = true) else it
                }
            )
        }
        viewModelScope.launch {
            unmatched.forEach { item ->
                resolveWishlistItemOnline(item.id, item.rawTitle)
            }
        }
    }

    fun toggleWishlistCompleted(itemId: String) {
        val dateLabel = LocalDate.now().format(watchedDateFormatter)
        viewModelScope.launch {
            syncRepository.toggleWishlistCompleted(itemId, dateLabel)
        }
    }

    fun removeWishlistItem(itemId: String) {
        searchingWishlistIds.update { it - itemId }
        _uiState.update { state ->
            state.copy(wishlistItems = state.wishlistItems.filterNot { it.id == itemId })
        }
        viewModelScope.launch {
            syncRepository.deleteWishlistItem(itemId)
        }
    }

    fun toggleMovieInWishlist(movie: CatalogMovie) {
        val existing = _uiState.value.wishlistItems.firstOrNull {
            it.matchedMovie?.kpId == movie.kpId || it.rawTitle.equals(movie.title, ignoreCase = true)
        }
        if (existing != null) {
            removeWishlistItem(existing.id)
        } else {
            val isAlreadyWatched = _uiState.value.watchedItems.any { it.movie.kpId == movie.kpId }
            val newItem = WishlistItem(
                id = "wl_${movie.kpId}",
                rawTitle = movie.title,
                isCompleted = isAlreadyWatched,
                matchedMovie = movie
            )
            _uiState.update { it.copy(wishlistItems = listOf(newItem) + it.wishlistItems) }
            viewModelScope.launch {
                syncRepository.upsertWishlistItems(listOf(newItem))
            }
        }
    }

    // ========================
    // Watched Tab & Full Sync
    // ========================

    fun toggleMovieWatched(movie: CatalogMovie) {
        val currentlyWatched = _uiState.value.watchedItems.any { it.movie.kpId == movie.kpId }
        if (currentlyWatched) {
            removeWatchedMovie(movie.kpId)
        } else {
            markMovieAsWatched(movie)
        }
    }

    fun markMovieAsWatched(movie: CatalogMovie) {
        val dateLabel = LocalDate.now().format(watchedDateFormatter)
        lastPersistedProgressSeconds.remove(movie.kpId)
        _uiState.update {
            it.copy(
                pendingResumeMovieId = if (it.pendingResumeMovieId == movie.kpId) null else it.pendingResumeMovieId
            )
        }
        viewModelScope.launch {
            syncRepository.markWatched(movie, dateLabel)
        }
    }

    fun removeWatchedMovie(kpId: String) {
        viewModelScope.launch {
            syncRepository.removeWatched(kpId)
        }
    }

    // ========================
    // Internal Helpers & Legacy Decoders (for one-time migration)
    // ========================

    private fun findInstantLocalMatch(rawTitle: String): CatalogMovie? {
        catalogRepository.parseDirectMediaInput(rawTitle)?.let { return it }
        val normalized = WishlistTextParser.normalizeForSearch(rawTitle).lowercase()
        if (normalized.length < 2) return null

        val all = catalogRepository.getAllCuratedMovies()
        return all.firstOrNull {
            it.title.equals(normalized, ignoreCase = true) ||
                it.originalTitle.equals(normalized, ignoreCase = true)
        } ?: all.firstOrNull {
            val t = it.title.lowercase()
            normalized.length >= 4 &&
                (t == normalized || (t.contains(normalized) && abs(t.length - normalized.length) <= 5))
        }
    }

    private suspend fun resolveWishlistItemOnline(itemId: String, rawTitle: String) {
        val match = findInstantLocalMatch(rawTitle)
            ?: catalogRepository.searchBestMatch(rawTitle)

        searchingWishlistIds.update { it - itemId }
        val watchedIds = _uiState.value.watchedItems.map { it.movie.kpId }.toSet()
        val existing = _uiState.value.wishlistItems.firstOrNull { it.id == itemId } ?: return
        val resolvedItem = existing.copy(
            isSearching = false,
            matchedMovie = match,
            isCompleted = existing.isCompleted || (match != null && match.kpId in watchedIds)
        )
        syncRepository.updateWishlistItemMatch(resolvedItem)
    }

    private fun decodeMovieFields(parts: List<String>, offset: Int = 0): CatalogMovie? {
        if (parts.size < offset + 6) return null
        val kpId = parts[offset]
        if (kpId.isBlank()) return null
        return catalogRepository.findById(kpId) ?: CatalogMovie(
            kpId = kpId,
            title = parts[offset + 1],
            originalTitle = parts[offset + 2],
            year = parts[offset + 3].toIntOrNull() ?: 0,
            ratingKp = parts[offset + 4].toDoubleOrNull() ?: 0.0,
            mediaType = runCatching { MediaType.valueOf(parts[offset + 5]) }.getOrDefault(MediaType.FILM),
            genres = parts.getOrNull(offset + 6)?.split(",")?.filter { it.isNotBlank() }.orEmpty()
        )
    }

    private fun decodeMovies(raw: String): List<CatalogMovie> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line -> decodeMovieFields(line.split("|")) }
    }

    private fun decodeWishlist(raw: String): List<WishlistItem> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 3) return@mapNotNull null
            val id = parts[0]
            val rawTitle = parts[1]
            val completed = parts[2].toBooleanStrictOrNull() ?: false
            val matched = if (parts.size >= 9) decodeMovieFields(parts, offset = 3) else null
            WishlistItem(
                id = id,
                rawTitle = rawTitle,
                isCompleted = completed,
                isSearching = false,
                matchedMovie = matched
            )
        }
    }

    private fun decodeWatched(raw: String): List<WatchedItem> {
        if (raw.isBlank()) return emptyList()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 7) return@mapNotNull null
            val label = parts[0]
            val movie = decodeMovieFields(parts, offset = 1) ?: return@mapNotNull null
            WatchedItem(movie = movie, watchedAtLabel = label)
        }
    }

    private fun decodeProgressMap(raw: String): Map<String, PlaybackProgress> {
        if (raw.isBlank()) return emptyMap()
        return raw.lines().mapNotNull { line ->
            val parts = line.split("|")
            if (parts.size < 3) return@mapNotNull null
            val kpId = parts[0]
            val pos = parts[1].toLongOrNull() ?: return@mapNotNull null
            val dur = parts[2].toLongOrNull() ?: 0L
            val ts = parts.getOrNull(3)?.toLongOrNull() ?: System.currentTimeMillis()
            kpId to PlaybackProgress(kpId = kpId, positionSeconds = pos, durationSeconds = dur, updatedAtEpochMs = ts)
        }.toMap()
    }
}
