package com.example.kinopoisk.data.sync

import androidx.compose.runtime.Immutable
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.data.auth.AuthService
import com.example.kinopoisk.data.auth.AuthUser
import com.example.kinopoisk.data.local.GUEST_OWNER_UID
import com.example.kinopoisk.data.local.LocalUserStore
import com.example.kinopoisk.data.local.PlaybackProgressEntity
import com.example.kinopoisk.data.local.UserMovieRecordEntity
import com.example.kinopoisk.data.local.UserProfileEntity
import com.example.kinopoisk.data.local.WishlistRecordEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import java.util.concurrent.ConcurrentHashMap
import kotlin.math.abs

enum class SyncStatusMode {
    GUEST_LOCAL,
    IDLE,
    SYNCING,
    SYNCED,
    OFFLINE_PENDING,
    ERROR
}

@Immutable
data class CloudSyncState(
    val mode: SyncStatusMode = SyncStatusMode.GUEST_LOCAL,
    val pendingChangesCount: Int = 0,
    val lastSyncedAtEpochMs: Long = 0L,
    val message: String? = null
)

/**
 * Offline-first repository combining Room local storage, Firebase Auth,
 * Cloud Firestore multi-device sync, and deterministic conflict resolution.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class MauveUserSyncRepository(
    private val localStore: LocalUserStore,
    private val authService: AuthService,
    private val cloudRemote: CloudSyncRemote,
    private val scope: CoroutineScope,
    private val clock: () -> Long = { System.currentTimeMillis() }
) {

    private val syncMutex = Mutex()
    private val writeMutex = Mutex()
    private val lastCloudProgressPushed = ConcurrentHashMap<String, Long>()
    private var realtimeJob: Job? = null
    private var pendingPushJob: Job? = null

    val currentUser: StateFlow<AuthUser?> = authService.currentUser

    private val _activeOwnerUid = MutableStateFlow(authService.currentUser.value?.uid ?: GUEST_OWNER_UID)
    val activeOwnerUid: StateFlow<String> = _activeOwnerUid.asStateFlow()

    private val _syncState = MutableStateFlow(
        if (authService.currentUser.value != null) {
            CloudSyncState(mode = SyncStatusMode.IDLE)
        } else {
            CloudSyncState(mode = SyncStatusMode.GUEST_LOCAL)
        }
    )
    val syncState: StateFlow<CloudSyncState> = _syncState.asStateFlow()

    fun observeActiveProfile(): Flow<UserProfileEntity?> =
        _activeOwnerUid.flatMapLatest { uid -> localStore.observeProfile(uid) }

    fun observeActiveMovies(): Flow<List<UserMovieRecordEntity>> =
        _activeOwnerUid.flatMapLatest { uid -> localStore.observeActiveMovieRecords(uid) }

    fun observeActiveWishlist(): Flow<List<WishlistRecordEntity>> =
        _activeOwnerUid.flatMapLatest { uid -> localStore.observeActiveWishlist(uid) }

    fun observeActiveProgress(): Flow<List<PlaybackProgressEntity>> =
        _activeOwnerUid.flatMapLatest { uid -> localStore.observeActiveProgress(uid) }

    fun observePendingSyncCount(): Flow<Int> =
        _activeOwnerUid.flatMapLatest { uid -> localStore.observePendingSyncCount(uid) }

    init {
        scope.launch {
            observePendingSyncCount().collect { count ->
                _syncState.update { state ->
                    state.copy(pendingChangesCount = count)
                }
            }
        }
    }

    suspend fun attachSessionIfSignedIn() {
        syncMutex.withLock {
            val user = authService.currentUser.value ?: return
            _activeOwnerUid.value = user.uid
            writeMutex.withLock { ensureLocalProfile(user) }
            startRealtimeListener(user.uid)
            syncNowLocked(user.uid)
        }
    }

    // ========================
    // Authentication & Account Switching
    // ========================

    suspend fun register(
        email: String,
        password: String,
        displayName: String,
        migrateGuestData: Boolean = true
    ): Result<AuthUser> {
        val result = authService.register(email, password, displayName)
        result.onSuccess { user ->
            onSignedIn(user, migrateGuestData = migrateGuestData)
        }
        return result
    }

    suspend fun signIn(
        email: String,
        password: String,
        migrateGuestData: Boolean = true
    ): Result<AuthUser> {
        val result = authService.signIn(email, password)
        result.onSuccess { user ->
            onSignedIn(user, migrateGuestData = migrateGuestData)
        }
        return result
    }

    suspend fun signInWithGoogleIdToken(
        idToken: String,
        migrateGuestData: Boolean = true
    ): Result<AuthUser> {
        val result = authService.signInWithGoogleIdToken(idToken)
        result.onSuccess { user ->
            onSignedIn(user, migrateGuestData = migrateGuestData)
        }
        return result
    }

    suspend fun signOut(): Result<Unit> {
        return syncMutex.withLock {
            stopRealtimeListenerAndJoin()
            val pushJob = pendingPushJob
            pendingPushJob = null
            pushJob?.cancelAndJoin()
            lastCloudProgressPushed.clear()
            val result = authService.signOut()
            _activeOwnerUid.value = GUEST_OWNER_UID
            _syncState.update {
                CloudSyncState(
                    mode = SyncStatusMode.GUEST_LOCAL,
                    pendingChangesCount = 0,
                    lastSyncedAtEpochMs = 0L,
                    message = null
                )
            }
            result
        }
    }

    suspend fun sendPasswordReset(email: String): Result<Unit> {
        return authService.sendPasswordReset(email)
    }

    suspend fun updateDisplayName(newName: String): Result<AuthUser> {
        val result = authService.updateDisplayName(newName)
        result.onSuccess { user ->
            val now = clock()
            writeMutex.withLock {
                val existing = localStore.getProfile(user.uid)
                localStore.upsertProfile(
                    UserProfileEntity(
                        uid = user.uid,
                        email = user.email,
                        displayName = user.displayName,
                        createdAtEpochMs = existing?.createdAtEpochMs ?: now,
                        updatedAtEpochMs = now,
                        lastSyncedAtEpochMs = existing?.lastSyncedAtEpochMs ?: 0L,
                        syncPending = true
                    )
                )
            }
            syncNow(user.uid)
        }
        return result
    }

    private suspend fun onSignedIn(user: AuthUser, migrateGuestData: Boolean) {
        syncMutex.withLock {
            stopRealtimeListenerAndJoin()
            val pushJob = pendingPushJob
            pendingPushJob = null
            pushJob?.cancelAndJoin()
            lastCloudProgressPushed.clear()

            writeMutex.withLock {
                ensureLocalProfile(user)
                if (migrateGuestData) {
                    migrateGuestRecordsToUser(user.uid)
                }
            }

            _activeOwnerUid.value = user.uid
            startRealtimeListener(user.uid)
            syncNowLocked(user.uid)
        }
    }

    private suspend fun ensureLocalProfile(user: AuthUser) {
        val existing = localStore.getProfile(user.uid)
        val now = clock()
        if (existing == null) {
            localStore.upsertProfile(
                UserProfileEntity(
                    uid = user.uid,
                    email = user.email,
                    displayName = user.displayName,
                    createdAtEpochMs = now,
                    updatedAtEpochMs = now,
                    syncPending = true
                )
            )
        } else if (existing.email != user.email || (user.displayName.isNotBlank() && existing.displayName.isBlank())) {
            localStore.upsertProfile(
                existing.copy(
                    email = user.email,
                    displayName = existing.displayName.ifBlank { user.displayName },
                    updatedAtEpochMs = now,
                    syncPending = true
                )
            )
        }
    }

    /**
     * Merges offline guest items into the newly authenticated user's local space
     * using ConflictResolver so existing account records are never clobbered.
     */
    private suspend fun migrateGuestRecordsToUser(targetUid: String) {
        val guestMovies = localStore.getAllMovieRecords(GUEST_OWNER_UID)
        if (guestMovies.isNotEmpty()) {
            val targetMovies = localStore.getAllMovieRecords(targetUid).associateBy { it.kpId }
            val mergedMovies = guestMovies.mapNotNull { g ->
                val guestForTarget = g.copy(ownerUid = targetUid, syncPending = true)
                val existing = targetMovies[g.kpId]
                ConflictResolver.resolveMovieRecord(local = guestForTarget, remote = existing).merged
                    ?.copy(ownerUid = targetUid, syncPending = true)
            }
            localStore.upsertMovieRecords(mergedMovies)
        }

        val guestWishlist = localStore.getAllWishlistRecords(GUEST_OWNER_UID)
        if (guestWishlist.isNotEmpty()) {
            val targetWishlist = localStore.getAllWishlistRecords(targetUid).associateBy { it.itemId }
            val mergedWishlist = guestWishlist.mapNotNull { g ->
                val guestForTarget = g.copy(ownerUid = targetUid, syncPending = true)
                val existing = targetWishlist[g.itemId]
                ConflictResolver.resolveWishlistRecord(local = guestForTarget, remote = existing).merged
                    ?.copy(ownerUid = targetUid, syncPending = true)
            }
            localStore.upsertWishlistRecords(mergedWishlist)
        }

        val guestProgress = localStore.getAllProgress(GUEST_OWNER_UID)
        if (guestProgress.isNotEmpty()) {
            val targetProgress = localStore.getAllProgress(targetUid).associateBy { it.kpId }
            val mergedProgress = guestProgress.mapNotNull { g ->
                val guestForTarget = g.copy(ownerUid = targetUid, syncPending = true)
                val existing = targetProgress[g.kpId]
                ConflictResolver.resolvePlaybackProgress(local = guestForTarget, remote = existing).merged
                    ?.copy(ownerUid = targetUid, syncPending = true)
            }
            localStore.upsertProgressBatch(mergedProgress)
        }

        // Clear guest bucket once migrated so another account signing in later does not inherit it
        if (guestMovies.isNotEmpty() || guestWishlist.isNotEmpty() || guestProgress.isNotEmpty()) {
            localStore.clearOwnerData(GUEST_OWNER_UID)
        }
    }

    // ========================
    // One-Time Legacy DataStore -> Room Migration
    // ========================

    suspend fun importLegacyDataIfEmpty(
        favorites: List<CatalogMovie>,
        liked: List<CatalogMovie>,
        recent: List<CatalogMovie>,
        wishlist: List<WishlistItem>,
        watched: List<WatchedItem>,
        progressMap: Map<String, PlaybackProgress>
    ) {
        val owner = _activeOwnerUid.value
        val existingMovies = localStore.getAllMovieRecords(owner)
        val existingWishlist = localStore.getAllWishlistRecords(owner)
        val existingProgress = localStore.getAllProgress(owner)
        if (existingMovies.isNotEmpty() || existingWishlist.isNotEmpty() || existingProgress.isNotEmpty()) {
            return
        }

        val now = clock()
        val movieMap = LinkedHashMap<String, UserMovieRecordEntity>()

        fun getOrCreate(movie: CatalogMovie): UserMovieRecordEntity {
            return movieMap[movie.kpId] ?: UserMovieRecordEntity.fromCatalogMovie(
                ownerUid = owner,
                movie = movie,
                updatedAtEpochMs = now,
                syncPending = owner != GUEST_OWNER_UID
            )
        }

        favorites.forEach { m ->
            movieMap[m.kpId] = getOrCreate(m).copy(isFavorite = true)
        }
        liked.forEach { m ->
            movieMap[m.kpId] = getOrCreate(m).copy(isLiked = true)
        }
        watched.forEach { w ->
            movieMap[w.movie.kpId] = getOrCreate(w.movie).copy(
                isWatched = true,
                watchedAtLabel = w.watchedAtLabel
            )
        }
        recent.forEachIndexed { idx, m ->
            val playedTs = (now - idx * 60_000L).coerceAtLeast(1L)
            movieMap[m.kpId] = getOrCreate(m).copy(lastPlayedAtEpochMs = playedTs)
        }

        if (movieMap.isNotEmpty()) {
            localStore.upsertMovieRecords(movieMap.values.toList())
        }

        if (wishlist.isNotEmpty()) {
            val entities = wishlist.mapIndexed { idx, item ->
                WishlistRecordEntity.fromWishlistItem(
                    ownerUid = owner,
                    item = item,
                    updatedAtEpochMs = (now - idx * 1000L).coerceAtLeast(1L),
                    syncPending = owner != GUEST_OWNER_UID
                )
            }
            localStore.upsertWishlistRecords(entities)
        }

        if (progressMap.isNotEmpty()) {
            val progressEntities = progressMap.values.map { p ->
                PlaybackProgressEntity.fromPlaybackProgress(
                    ownerUid = owner,
                    progress = p,
                    syncPending = owner != GUEST_OWNER_UID
                )
            }
            localStore.upsertProgressBatch(progressEntities)
        }
    }

    // ========================
    // Offline-First Local Mutations (Auto-Push to Cloud When Signed In)
    // ========================

    suspend fun toggleFavorite(movie: CatalogMovie) {
        mutateMovieRecord(movie) { current ->
            current.copy(isFavorite = !current.isFavorite)
        }
    }

    suspend fun toggleLiked(movie: CatalogMovie) {
        mutateMovieRecord(movie) { current ->
            current.copy(isLiked = !current.isLiked)
        }
    }

    suspend fun setUserRating(movie: CatalogMovie, rating: Int?) {
        val cleanRating = rating?.takeIf { it in 1..10 }
        mutateMovieRecord(movie) { current ->
            current.copy(userRating = cleanRating)
        }
    }

    suspend fun markWatched(movie: CatalogMovie, watchedAtLabel: String) {
        val owner = _activeOwnerUid.value
        val now = clock()
        val existing = localStore.getMovieRecord(owner, movie.kpId)
            ?: UserMovieRecordEntity.fromCatalogMovie(owner, movie, updatedAtEpochMs = now)
        localStore.upsertMovieRecord(
            existing.copy(
                title = movie.title.take(200),
                originalTitle = movie.originalTitle.take(200),
                year = if (movie.year > 0) movie.year else existing.year,
                ratingKp = if (movie.ratingKp > 0.0) movie.ratingKp else existing.ratingKp,
                posterUrl = movie.posterUrl.ifBlank { existing.posterUrl }.take(500),
                isWatched = true,
                watchedAtLabel = watchedAtLabel.take(64),
                updatedAtEpochMs = now,
                isDeleted = false,
                syncPending = true
            )
        )

        // Synchronize matching wishlist items as completed
        val wishlist = localStore.getAllWishlistRecords(owner)
        val updatedWishlist = wishlist.filter {
            !it.isDeleted && (it.matchedKpId == movie.kpId || it.rawTitle.equals(movie.title, ignoreCase = true))
        }.map { item ->
            item.copy(
                isCompleted = true,
                matchedKpId = item.matchedKpId ?: movie.kpId,
                matchedTitle = item.matchedTitle ?: movie.title,
                matchedYear = if (item.matchedYear > 0) item.matchedYear else movie.year,
                matchedRatingKp = if (item.matchedRatingKp > 0.0) item.matchedRatingKp else movie.ratingKp,
                matchedPosterUrl = item.matchedPosterUrl.ifBlank { movie.posterUrl },
                updatedAtEpochMs = now,
                syncPending = true
            )
        }
        if (updatedWishlist.isNotEmpty()) {
            localStore.upsertWishlistRecords(updatedWishlist)
        }

        // Clear saved playback progress for completed movie (with tombstone for multi-device sync)
        clearPlaybackProgressInternal(owner, movie.kpId, now)
        triggerBackgroundPushIfAuthenticated()
    }

    suspend fun removeWatched(kpId: String) {
        val owner = _activeOwnerUid.value
        val now = clock()
        val existing = localStore.getMovieRecord(owner, kpId)
        if (existing != null) {
            val next = existing.copy(
                isWatched = false,
                watchedAtLabel = "",
                updatedAtEpochMs = now,
                syncPending = true
            )
            localStore.upsertMovieRecord(next.copy(isDeleted = !next.hasAnyUserSignal))
        }

        val wishlist = localStore.getAllWishlistRecords(owner)
        val updatedWishlist = wishlist.filter { !it.isDeleted && it.matchedKpId == kpId }.map {
            it.copy(isCompleted = false, updatedAtEpochMs = now, syncPending = true)
        }
        if (updatedWishlist.isNotEmpty()) {
            localStore.upsertWishlistRecords(updatedWishlist)
        }
        triggerBackgroundPushIfAuthenticated()
    }

    suspend fun recordMovieOpened(movie: CatalogMovie) {
        val now = clock()
        mutateMovieRecord(movie) { current ->
            current.copy(lastPlayedAtEpochMs = now)
        }
    }

    suspend fun savePlaybackProgress(
        kpId: String,
        positionSeconds: Long,
        durationSeconds: Long,
        forceCloudPush: Boolean = false
    ) {
        val now = clock()
        writeMutex.withLock {
            val owner = _activeOwnerUid.value
            val existing = localStore.getProgress(owner, kpId)
            val safeDuration = if (durationSeconds > 0L) durationSeconds else existing?.durationSeconds ?: 0L
            val record = PlaybackProgressEntity(
                ownerUid = owner,
                kpId = kpId.take(32),
                positionSeconds = positionSeconds.coerceIn(0L, 86400L),
                durationSeconds = safeDuration.coerceIn(0L, 86400L),
                updatedAtEpochMs = now,
                isDeleted = false,
                syncPending = true
            )
            localStore.upsertProgress(record)
        }

        // Throttle Firestore progress writes (every >= 15s delta or explicit force push) to stay comfortably within Spark free tier
        val lastPushed = lastCloudProgressPushed[kpId] ?: -100L
        if (forceCloudPush || abs(positionSeconds - lastPushed) >= 15L) {
            lastCloudProgressPushed[kpId] = positionSeconds
            triggerBackgroundPushIfAuthenticated()
        }
    }

    suspend fun clearPlaybackProgress(kpId: String) {
        val owner = _activeOwnerUid.value
        clearPlaybackProgressInternal(owner, kpId, clock())
        triggerBackgroundPushIfAuthenticated()
    }

    private suspend fun clearPlaybackProgressInternal(owner: String, kpId: String, now: Long) {
        lastCloudProgressPushed.remove(kpId)
        val existing = localStore.getProgress(owner, kpId)
        if (existing != null) {
            localStore.upsertProgress(
                existing.copy(
                    positionSeconds = 0L,
                    updatedAtEpochMs = now,
                    isDeleted = true,
                    syncPending = true
                )
            )
        }
    }

    suspend fun clearPlaybackHistory() {
        val owner = _activeOwnerUid.value
        val now = clock()
        lastCloudProgressPushed.clear()

        val movies = localStore.getAllMovieRecords(owner)
        val updatedMovies = movies.filter { !it.isDeleted && it.lastPlayedAtEpochMs > 0L }.map { m ->
            val next = m.copy(lastPlayedAtEpochMs = 0L, updatedAtEpochMs = now, syncPending = true)
            next.copy(isDeleted = !next.hasAnyUserSignal)
        }
        if (updatedMovies.isNotEmpty()) {
            localStore.upsertMovieRecords(updatedMovies)
        }

        val progress = localStore.getAllProgress(owner)
        val clearedProgress = progress.filter { !it.isDeleted }.map { p ->
            p.copy(positionSeconds = 0L, updatedAtEpochMs = now, isDeleted = true, syncPending = true)
        }
        if (clearedProgress.isNotEmpty()) {
            localStore.upsertProgressBatch(clearedProgress)
        }

        triggerBackgroundPushIfAuthenticated()
    }

    suspend fun upsertWishlistItems(items: List<WishlistItem>) {
        if (items.isEmpty()) return
        val owner = _activeOwnerUid.value
        val now = clock()
        val entities = items.mapIndexed { idx, item ->
            WishlistRecordEntity.fromWishlistItem(
                ownerUid = owner,
                item = item,
                updatedAtEpochMs = now + idx,
                isDeleted = false,
                syncPending = true
            )
        }
        localStore.upsertWishlistRecords(entities)
        triggerBackgroundPushIfAuthenticated()
    }

    suspend fun updateWishlistItemMatch(item: WishlistItem) {
        val owner = _activeOwnerUid.value
        val now = clock()
        localStore.upsertWishlistRecord(
            WishlistRecordEntity.fromWishlistItem(
                ownerUid = owner,
                item = item,
                updatedAtEpochMs = now,
                isDeleted = false,
                syncPending = true
            )
        )
        triggerBackgroundPushIfAuthenticated()
    }

    suspend fun toggleWishlistCompleted(itemId: String, watchedAtLabel: String) {
        val owner = _activeOwnerUid.value
        val now = clock()
        val current = localStore.getWishlistRecord(owner, itemId) ?: return
        val newCompleted = !current.isCompleted
        localStore.upsertWishlistRecord(
            current.copy(
                isCompleted = newCompleted,
                updatedAtEpochMs = now,
                syncPending = true
            )
        )
        val kpId = current.matchedKpId
        if (!kpId.isNullOrBlank()) {
            val movie = current.toWishlistItem().matchedMovie
            if (movie != null) {
                if (newCompleted) {
                    markWatched(movie, watchedAtLabel)
                    return
                } else {
                    removeWatched(kpId)
                    return
                }
            }
        }
        triggerBackgroundPushIfAuthenticated()
    }

    suspend fun deleteWishlistItem(itemId: String) {
        val owner = _activeOwnerUid.value
        val now = clock()
        val existing = localStore.getWishlistRecord(owner, itemId) ?: return
        localStore.upsertWishlistRecord(
            existing.copy(
                isDeleted = true,
                updatedAtEpochMs = now,
                syncPending = true
            )
        )
        triggerBackgroundPushIfAuthenticated()
    }

    private suspend fun mutateMovieRecord(
        movie: CatalogMovie,
        transform: (UserMovieRecordEntity) -> UserMovieRecordEntity
    ) {
        val now = clock()
        writeMutex.withLock {
            val owner = _activeOwnerUid.value
            val base = localStore.getMovieRecord(owner, movie.kpId)
                ?: UserMovieRecordEntity.fromCatalogMovie(ownerUid = owner, movie = movie, updatedAtEpochMs = now)

            val refreshedMeta = base.copy(
                title = movie.title.ifBlank { base.title }.take(200),
                originalTitle = movie.originalTitle.ifBlank { base.originalTitle }.take(200),
                year = if (movie.year > 0) movie.year else base.year,
                ratingKp = if (movie.ratingKp > 0.0) movie.ratingKp else base.ratingKp,
                genresCsv = movie.genres.takeIf { it.isNotEmpty() }?.take(10)?.joinToString(",") ?: base.genresCsv,
                posterUrl = movie.posterUrl.ifBlank { base.posterUrl }.take(500)
            )
            val mutated = transform(refreshedMeta)
            val finalRecord = mutated.copy(
                updatedAtEpochMs = now,
                isDeleted = !mutated.hasAnyUserSignal,
                syncPending = true
            )
            localStore.upsertMovieRecord(finalRecord)
        }
        triggerBackgroundPushIfAuthenticated()
    }

    // ========================
    // Full Bidirectional Cloud Synchronization
    // ========================

    private fun triggerBackgroundPushIfAuthenticated() {
        val uid = authService.currentUser.value?.uid ?: return
        if (pendingPushJob?.isActive == true) return
        pendingPushJob = scope.launch {
            do {
                val res = pushPendingOnly(uid)
                if (res.isFailure) break
            } while (_activeOwnerUid.value == uid && hasPendingChanges(uid))
        }
    }

    private suspend fun hasPendingChanges(uid: String): Boolean {
        if (localStore.getProfile(uid)?.syncPending == true) return true
        if (localStore.getPendingMovieRecords(uid).isNotEmpty()) return true
        if (localStore.getPendingWishlistRecords(uid).isNotEmpty()) return true
        if (localStore.getPendingProgress(uid).isNotEmpty()) return true
        return false
    }

    /**
     * Pushes locally queued changes to Firestore without needing a full pull.
     * Ideal for Spark quota efficiency during normal mutations.
     */
    suspend fun pushPendingOnly(uid: String = _activeOwnerUid.value): Result<Unit> {
        if (uid == GUEST_OWNER_UID) return Result.success(Unit)
        return syncMutex.withLock {
            val (profile, pendingMovies, pendingWishlist, pendingProgress) = writeMutex.withLock {
                Quadruple(
                    localStore.getProfile(uid)?.takeIf { it.syncPending },
                    localStore.getPendingMovieRecords(uid),
                    localStore.getPendingWishlistRecords(uid),
                    localStore.getPendingProgress(uid)
                )
            }

            if (profile == null && pendingMovies.isEmpty() && pendingWishlist.isEmpty() && pendingProgress.isEmpty()) {
                return@withLock Result.success(Unit)
            }

            _syncState.update { it.copy(mode = SyncStatusMode.SYNCING, message = null) }

            val pushResult = cloudRemote.pushChanges(
                uid = uid,
                profile = profile,
                movies = pendingMovies,
                wishlist = pendingWishlist,
                progress = pendingProgress
            )

            pushResult.onSuccess {
                val now = clock()
                val stillPending = writeMutex.withLock {
                    if (profile != null) {
                        localStore.markProfileSynced(uid, now, expectedUpdatedAtMs = profile.updatedAtEpochMs)
                    }
                    if (pendingMovies.isNotEmpty()) {
                        localStore.markMovieRecordsSynced(uid, pendingMovies.associate { it.kpId to it.updatedAtEpochMs })
                    }
                    if (pendingWishlist.isNotEmpty()) {
                        localStore.markWishlistRecordsSynced(uid, pendingWishlist.associate { it.itemId to it.updatedAtEpochMs })
                    }
                    if (pendingProgress.isNotEmpty()) {
                        localStore.markProgressSynced(uid, pendingProgress.associate { it.kpId to it.updatedAtEpochMs })
                    }
                    hasPendingChanges(uid)
                }
                _syncState.update {
                    it.copy(
                        mode = if (stillPending) SyncStatusMode.SYNCING else SyncStatusMode.SYNCED,
                        lastSyncedAtEpochMs = now,
                        message = null
                    )
                }
            }.onFailure { err ->
                _syncState.update {
                    it.copy(
                        mode = SyncStatusMode.OFFLINE_PENDING,
                        message = err.message
                    )
                }
            }
            pushResult
        }
    }

    /**
     * Full bidirectional sync:
     * 1. Pull cloud snapshot for [uid]
     * 2. Resolve every record with fresh local Room state via ConflictResolver under writeMutex
     * 3. Persist merged records into Room
     * 4. Push any locally-winning / pending records to Firestore and mark synced conditionally by timestamp
     */
    suspend fun syncNow(uid: String = _activeOwnerUid.value): Result<Unit> {
        if (uid == GUEST_OWNER_UID) {
            _syncState.update { it.copy(mode = SyncStatusMode.GUEST_LOCAL, message = null) }
            return Result.success(Unit)
        }
        return syncMutex.withLock {
            syncNowLocked(uid)
        }
    }

    private suspend fun syncNowLocked(uid: String): Result<Unit> {
        _syncState.update { it.copy(mode = SyncStatusMode.SYNCING, message = null) }

        val snapshotResult = cloudRemote.pullSnapshot(uid)
        if (snapshotResult.isFailure) {
            val err = snapshotResult.exceptionOrNull()
            _syncState.update {
                it.copy(
                    mode = SyncStatusMode.OFFLINE_PENDING,
                    message = err?.message ?: "Нет подключения к сети"
                )
            }
            return Result.failure(err ?: IllegalStateException("Sync failed"))
        }

        val remote = snapshotResult.getOrThrow()

        // Merge with fresh local state atomically under writeMutex so concurrent local edits are never clobbered
        val toPush = writeMutex.withLock {
            // 1. Resolve Profile
            val localProfile = localStore.getProfile(uid)
            val profileRes = ConflictResolver.resolveProfile(localProfile, remote.profile)
            val mergedProfile = profileRes.merged
            if (mergedProfile != null) {
                localStore.upsertProfile(mergedProfile)
            }
            val profileToPush = mergedProfile?.takeIf { profileRes.needsPushToCloud || it.syncPending }

            // 2. Resolve Movies
            val localMovies = localStore.getAllMovieRecords(uid).associateBy { it.kpId }
            val remoteMovies = remote.movies.associateBy { it.kpId }
            val allMovieIds = localMovies.keys + remoteMovies.keys
            val mergedMovies = mutableListOf<UserMovieRecordEntity>()
            val moviesToPush = mutableListOf<UserMovieRecordEntity>()

            allMovieIds.forEach { kpId ->
                val res = ConflictResolver.resolveMovieRecord(localMovies[kpId], remoteMovies[kpId])
                val merged = res.merged ?: return@forEach
                mergedMovies.add(merged)
                if (res.needsPushToCloud || merged.syncPending) {
                    moviesToPush.add(merged)
                }
            }
            if (mergedMovies.isNotEmpty()) {
                localStore.upsertMovieRecords(mergedMovies)
            }

            // 3. Resolve Wishlist
            val localWishlist = localStore.getAllWishlistRecords(uid).associateBy { it.itemId }
            val remoteWishlist = remote.wishlist.associateBy { it.itemId }
            val allWishlistIds = localWishlist.keys + remoteWishlist.keys
            val mergedWishlist = mutableListOf<WishlistRecordEntity>()
            val wishlistToPush = mutableListOf<WishlistRecordEntity>()

            allWishlistIds.forEach { itemId ->
                val res = ConflictResolver.resolveWishlistRecord(localWishlist[itemId], remoteWishlist[itemId])
                val merged = res.merged ?: return@forEach
                mergedWishlist.add(merged)
                if (res.needsPushToCloud || merged.syncPending) {
                    wishlistToPush.add(merged)
                }
            }
            if (mergedWishlist.isNotEmpty()) {
                localStore.upsertWishlistRecords(mergedWishlist)
            }

            // 4. Resolve Playback Progress
            val localProgress = localStore.getAllProgress(uid).associateBy { it.kpId }
            val remoteProgress = remote.progress.associateBy { it.kpId }
            val allProgressIds = localProgress.keys + remoteProgress.keys
            val mergedProgress = mutableListOf<PlaybackProgressEntity>()
            val progressToPush = mutableListOf<PlaybackProgressEntity>()

            allProgressIds.forEach { kpId ->
                val res = ConflictResolver.resolvePlaybackProgress(localProgress[kpId], remoteProgress[kpId])
                val merged = res.merged ?: return@forEach
                mergedProgress.add(merged)
                if (res.needsPushToCloud || merged.syncPending) {
                    progressToPush.add(merged)
                }
            }
            if (mergedProgress.isNotEmpty()) {
                localStore.upsertProgressBatch(mergedProgress)
            }

            Quadruple(profileToPush, moviesToPush, wishlistToPush, progressToPush)
        }

        val (profileToPush, moviesToPush, wishlistToPush, progressToPush) = toPush

        // 5. Push locally-winning & pending records to Firestore
        if (profileToPush != null || moviesToPush.isNotEmpty() || wishlistToPush.isNotEmpty() || progressToPush.isNotEmpty()) {
            val pushRes = cloudRemote.pushChanges(
                uid = uid,
                profile = profileToPush,
                movies = moviesToPush,
                wishlist = wishlistToPush,
                progress = progressToPush
            )
            if (pushRes.isFailure) {
                val err = pushRes.exceptionOrNull()
                _syncState.update {
                    it.copy(
                        mode = SyncStatusMode.OFFLINE_PENDING,
                        message = err?.message
                    )
                }
                return pushRes
            }

            val now = clock()
            writeMutex.withLock {
                if (profileToPush != null) {
                    localStore.markProfileSynced(uid, now, expectedUpdatedAtMs = profileToPush.updatedAtEpochMs)
                }
                if (moviesToPush.isNotEmpty()) {
                    localStore.markMovieRecordsSynced(uid, moviesToPush.associate { it.kpId to it.updatedAtEpochMs })
                }
                if (wishlistToPush.isNotEmpty()) {
                    localStore.markWishlistRecordsSynced(uid, wishlistToPush.associate { it.itemId to it.updatedAtEpochMs })
                }
                if (progressToPush.isNotEmpty()) {
                    localStore.markProgressSynced(uid, progressToPush.associate { it.kpId to it.updatedAtEpochMs })
                }
            }
        }

        val syncedAt = clock()
        val hasMorePending = writeMutex.withLock {
            localStore.updateProfileLastSyncedAt(uid, syncedAt)
            hasPendingChanges(uid)
        }
        _syncState.update {
            it.copy(
                mode = if (hasMorePending) SyncStatusMode.OFFLINE_PENDING else SyncStatusMode.SYNCED,
                lastSyncedAtEpochMs = syncedAt,
                message = null
            )
        }
        if (hasMorePending) {
            triggerBackgroundPushIfAuthenticated()
        }
        return Result.success(Unit)
    }

    private fun startRealtimeListener(uid: String) {
        realtimeJob?.cancel()
        realtimeJob = scope.launch {
            cloudRemote.observeRemoteChanges(uid).collect { delta ->
                if (_activeOwnerUid.value != uid) return@collect
                applyRemoteDelta(uid, delta)
            }
        }
    }

    private suspend fun stopRealtimeListenerAndJoin() {
        val job = realtimeJob
        realtimeJob = null
        job?.cancelAndJoin()
    }

    suspend fun applyRemoteDelta(uid: String, delta: CloudRemoteDelta) {
        var needsFollowUpPush = false
        syncMutex.withLock {
            if (_activeOwnerUid.value != uid) return@withLock
            val stillPending = writeMutex.withLock {
                when (delta) {
                    is CloudRemoteDelta.ProfileUpdated -> {
                        val local = localStore.getProfile(uid)
                        val res = ConflictResolver.resolveProfile(local, delta.profile)
                        res.merged?.let { localStore.upsertProfile(it) }
                        if (res.needsPushToCloud) needsFollowUpPush = true
                    }
                    is CloudRemoteDelta.MoviesUpdated -> {
                        val toSave = delta.movies.mapNotNull { remoteRec ->
                            val localRec = localStore.getMovieRecord(uid, remoteRec.kpId)
                            val res = ConflictResolver.resolveMovieRecord(localRec, remoteRec)
                            if (res.needsPushToCloud) needsFollowUpPush = true
                            res.merged
                        }
                        if (toSave.isNotEmpty()) localStore.upsertMovieRecords(toSave)
                    }
                    is CloudRemoteDelta.WishlistUpdated -> {
                        val toSave = delta.items.mapNotNull { remoteItem ->
                            val localItem = localStore.getWishlistRecord(uid, remoteItem.itemId)
                            val res = ConflictResolver.resolveWishlistRecord(localItem, remoteItem)
                            if (res.needsPushToCloud) needsFollowUpPush = true
                            res.merged
                        }
                        if (toSave.isNotEmpty()) localStore.upsertWishlistRecords(toSave)
                    }
                    is CloudRemoteDelta.ProgressUpdated -> {
                        val toSave = delta.items.mapNotNull { remoteProg ->
                            val localProg = localStore.getProgress(uid, remoteProg.kpId)
                            val res = ConflictResolver.resolvePlaybackProgress(localProg, remoteProg)
                            if (res.needsPushToCloud) needsFollowUpPush = true
                            res.merged
                        }
                        if (toSave.isNotEmpty()) localStore.upsertProgressBatch(toSave)
                    }
                }
                hasPendingChanges(uid)
            }
            _syncState.update {
                if (it.mode != SyncStatusMode.SYNCING) {
                    it.copy(
                        mode = if (stillPending) SyncStatusMode.OFFLINE_PENDING else SyncStatusMode.SYNCED,
                        lastSyncedAtEpochMs = clock(),
                        message = null
                    )
                } else {
                    it
                }
            }
        }
        if (needsFollowUpPush) {
            triggerBackgroundPushIfAuthenticated()
        }
    }

    private data class Quadruple<A, B, C, D>(
        val first: A,
        val second: B,
        val third: C,
        val fourth: D
    )
}
