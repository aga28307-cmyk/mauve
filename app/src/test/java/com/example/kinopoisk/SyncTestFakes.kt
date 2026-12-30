package com.example.kinopoisk

import com.example.kinopoisk.data.auth.AuthService
import com.example.kinopoisk.data.auth.AuthUser
import com.example.kinopoisk.data.auth.FirebaseAuthService
import com.example.kinopoisk.data.local.LocalUserStore
import com.example.kinopoisk.data.local.PlaybackProgressEntity
import com.example.kinopoisk.data.local.UserMovieRecordEntity
import com.example.kinopoisk.data.local.UserProfileEntity
import com.example.kinopoisk.data.local.WishlistRecordEntity
import com.example.kinopoisk.data.sync.CloudRemoteDelta
import com.example.kinopoisk.data.sync.CloudSyncRemote
import com.example.kinopoisk.data.sync.CloudUserSnapshot
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update

/**
 * Faithful in-memory implementation of [LocalUserStore] for deterministic JVM tests
 * of Room-backed offline-first storage, reinstalls, and account switching.
 */
class InMemoryLocalUserStore : LocalUserStore {

    private val profiles = MutableStateFlow<Map<String, UserProfileEntity>>(emptyMap())
    private val movies = MutableStateFlow<Map<Pair<String, String>, UserMovieRecordEntity>>(emptyMap())
    private val wishlist = MutableStateFlow<Map<Pair<String, String>, WishlistRecordEntity>>(emptyMap())
    private val progress = MutableStateFlow<Map<Pair<String, String>, PlaybackProgressEntity>>(emptyMap())

    override fun observeProfile(uid: String): Flow<UserProfileEntity?> =
        profiles.map { it[uid] }

    override suspend fun getProfile(uid: String): UserProfileEntity? = profiles.value[uid]

    override suspend fun upsertProfile(profile: UserProfileEntity) {
        profiles.update { it + (profile.uid to profile) }
    }

    override suspend fun markProfileSynced(uid: String, syncedAtMs: Long, expectedUpdatedAtMs: Long) {
        profiles.update { map ->
            val cur = map[uid] ?: return@update map
            if (cur.updatedAtEpochMs <= expectedUpdatedAtMs) {
                map + (uid to cur.copy(syncPending = false, lastSyncedAtEpochMs = syncedAtMs))
            } else {
                map
            }
        }
    }

    override suspend fun updateProfileLastSyncedAt(uid: String, syncedAtMs: Long) {
        profiles.update { map ->
            val cur = map[uid] ?: return@update map
            map + (uid to cur.copy(lastSyncedAtEpochMs = syncedAtMs))
        }
    }

    override fun observeActiveMovieRecords(ownerUid: String): Flow<List<UserMovieRecordEntity>> =
        movies.map { map ->
            map.values
                .filter { it.ownerUid == ownerUid && !it.isDeleted }
                .sortedByDescending { it.updatedAtEpochMs }
        }

    override suspend fun getAllMovieRecords(ownerUid: String): List<UserMovieRecordEntity> =
        movies.value.values.filter { it.ownerUid == ownerUid }

    override suspend fun getMovieRecord(ownerUid: String, kpId: String): UserMovieRecordEntity? =
        movies.value[ownerUid to kpId]

    override suspend fun getPendingMovieRecords(ownerUid: String): List<UserMovieRecordEntity> =
        movies.value.values.filter { it.ownerUid == ownerUid && it.syncPending }

    override suspend fun upsertMovieRecord(record: UserMovieRecordEntity) {
        movies.update { it + ((record.ownerUid to record.kpId) to record) }
    }

    override suspend fun upsertMovieRecords(records: List<UserMovieRecordEntity>) {
        if (records.isEmpty()) return
        movies.update { map ->
            map + records.associateBy { it.ownerUid to it.kpId }
        }
    }

    override suspend fun markMovieRecordsSynced(ownerUid: String, syncedTimestampsByKpId: Map<String, Long>) {
        movies.update { map ->
            map.mapValues { (key, value) ->
                val expected = syncedTimestampsByKpId[key.second]
                if (key.first == ownerUid && expected != null && value.updatedAtEpochMs <= expected) {
                    value.copy(syncPending = false)
                } else {
                    value
                }
            }
        }
    }

    override fun observeActiveWishlist(ownerUid: String): Flow<List<WishlistRecordEntity>> =
        wishlist.map { map ->
            map.values
                .filter { it.ownerUid == ownerUid && !it.isDeleted }
                .sortedByDescending { it.updatedAtEpochMs }
        }

    override suspend fun getAllWishlistRecords(ownerUid: String): List<WishlistRecordEntity> =
        wishlist.value.values.filter { it.ownerUid == ownerUid }

    override suspend fun getWishlistRecord(ownerUid: String, itemId: String): WishlistRecordEntity? =
        wishlist.value[ownerUid to itemId]

    override suspend fun getPendingWishlistRecords(ownerUid: String): List<WishlistRecordEntity> =
        wishlist.value.values.filter { it.ownerUid == ownerUid && it.syncPending }

    override suspend fun upsertWishlistRecord(record: WishlistRecordEntity) {
        wishlist.update { it + ((record.ownerUid to record.itemId) to record) }
    }

    override suspend fun upsertWishlistRecords(records: List<WishlistRecordEntity>) {
        if (records.isEmpty()) return
        wishlist.update { map ->
            map + records.associateBy { it.ownerUid to it.itemId }
        }
    }

    override suspend fun markWishlistRecordsSynced(ownerUid: String, syncedTimestampsByItemId: Map<String, Long>) {
        wishlist.update { map ->
            map.mapValues { (key, value) ->
                val expected = syncedTimestampsByItemId[key.second]
                if (key.first == ownerUid && expected != null && value.updatedAtEpochMs <= expected) {
                    value.copy(syncPending = false)
                } else {
                    value
                }
            }
        }
    }

    override fun observeActiveProgress(ownerUid: String): Flow<List<PlaybackProgressEntity>> =
        progress.map { map ->
            map.values.filter { it.ownerUid == ownerUid && !it.isDeleted }
        }

    override suspend fun getAllProgress(ownerUid: String): List<PlaybackProgressEntity> =
        progress.value.values.filter { it.ownerUid == ownerUid }

    override suspend fun getProgress(ownerUid: String, kpId: String): PlaybackProgressEntity? =
        progress.value[ownerUid to kpId]

    override suspend fun getPendingProgress(ownerUid: String): List<PlaybackProgressEntity> =
        progress.value.values.filter { it.ownerUid == ownerUid && it.syncPending }

    override suspend fun upsertProgress(record: PlaybackProgressEntity) {
        progress.update { it + ((record.ownerUid to record.kpId) to record) }
    }

    override suspend fun upsertProgressBatch(records: List<PlaybackProgressEntity>) {
        if (records.isEmpty()) return
        progress.update { map ->
            map + records.associateBy { it.ownerUid to it.kpId }
        }
    }

    override suspend fun markProgressSynced(ownerUid: String, syncedTimestampsByKpId: Map<String, Long>) {
        progress.update { map ->
            map.mapValues { (key, value) ->
                val expected = syncedTimestampsByKpId[key.second]
                if (key.first == ownerUid && expected != null && value.updatedAtEpochMs <= expected) {
                    value.copy(syncPending = false)
                } else {
                    value
                }
            }
        }
    }

    override fun observePendingSyncCount(ownerUid: String): Flow<Int> =
        combine(movies, wishlist, progress) { m, w, p ->
            val mc = m.values.count { it.ownerUid == ownerUid && it.syncPending }
            val wc = w.values.count { it.ownerUid == ownerUid && it.syncPending }
            val pc = p.values.count { it.ownerUid == ownerUid && it.syncPending }
            mc + wc + pc
        }

    override suspend fun clearOwnerData(ownerUid: String) {
        profiles.update { it - ownerUid }
        movies.update { it.filterKeys { k -> k.first != ownerUid } }
        wishlist.update { it.filterKeys { k -> k.first != ownerUid } }
        progress.update { it.filterKeys { k -> k.first != ownerUid } }
    }
}

/**
 * Shared in-memory authentication backend simulating Firebase Auth across multiple devices.
 */
class FakeAuthBackend {
    data class AccountRecord(
        val uid: String,
        val email: String,
        var password: String,
        var displayName: String
    )

    val accounts = linkedMapOf<String, AccountRecord>()
    val passwordResetEmailsSent = mutableListOf<String>()
    private var nextId = 1

    fun createDeviceClient(): FakeAuthService = FakeAuthService(this)

    fun register(email: String, password: String, displayName: String): Result<AuthUser> {
        val cleanEmail = email.trim().lowercase()
        FirebaseAuthService.validateCredentials(cleanEmail, password, requireStrongPassword = true)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        if (accounts.containsKey(cleanEmail)) {
            return Result.failure(IllegalStateException("Аккаунт с таким email уже зарегистрирован."))
        }
        val uid = "uid_${nextId++}"
        val record = AccountRecord(uid, cleanEmail, password, displayName.trim())
        accounts[cleanEmail] = record
        return Result.success(AuthUser(uid, cleanEmail, record.displayName))
    }

    fun signIn(email: String, password: String): Result<AuthUser> {
        val cleanEmail = email.trim().lowercase()
        FirebaseAuthService.validateCredentials(cleanEmail, password, requireStrongPassword = false)?.let {
            return Result.failure(IllegalArgumentException(it))
        }
        val record = accounts[cleanEmail]
            ?: return Result.failure(IllegalStateException("Аккаунт с таким email не найден."))
        if (record.password != password) {
            return Result.failure(IllegalStateException("Неверный email или пароль."))
        }
        return Result.success(AuthUser(record.uid, record.email, record.displayName))
    }

    fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
        val clean = idToken.trim()
        if (!clean.startsWith("google_token:")) {
            return Result.failure(IllegalArgumentException("Неверный токен Google."))
        }
        val parts = clean.removePrefix("google_token:").split("|")
        val email = parts[0].trim().lowercase()
        val displayName = parts.getOrNull(1)?.trim().orEmpty().ifBlank { email.substringBefore("@") }
        val existing = accounts[email]
        if (existing != null) {
            return Result.success(AuthUser(existing.uid, existing.email, existing.displayName, isEmailVerified = true))
        }
        val uid = "uid_${nextId++}"
        val record = AccountRecord(uid, email, password = "", displayName = displayName)
        accounts[email] = record
        return Result.success(AuthUser(uid, email, displayName, isEmailVerified = true))
    }

    fun sendPasswordReset(email: String): Result<Unit> {
        val cleanEmail = email.trim().lowercase()
        if (!FirebaseAuthService.isValidEmailFormat(cleanEmail)) {
            return Result.failure(IllegalArgumentException("Введите корректный адрес электронной почты."))
        }
        if (!accounts.containsKey(cleanEmail)) {
            return Result.failure(IllegalStateException("Аккаунт с таким email не найден."))
        }
        passwordResetEmailsSent.add(cleanEmail)
        return Result.success(Unit)
    }

    fun updateDisplayName(uid: String, newName: String): Result<AuthUser> {
        val clean = newName.trim()
        if (clean.isBlank()) return Result.failure(IllegalArgumentException("Имя не может быть пустым."))
        val record = accounts.values.firstOrNull { it.uid == uid }
            ?: return Result.failure(IllegalStateException("Аккаунт не найден."))
        record.displayName = clean
        return Result.success(AuthUser(record.uid, record.email, record.displayName))
    }
}

class FakeAuthService(
    private val backend: FakeAuthBackend = FakeAuthBackend()
) : AuthService {
    private val _currentUser = MutableStateFlow<AuthUser?>(null)
    override val currentUser: StateFlow<AuthUser?> = _currentUser.asStateFlow()

    override suspend fun register(email: String, password: String, displayName: String): Result<AuthUser> {
        return backend.register(email, password, displayName).onSuccess { _currentUser.value = it }
    }

    override suspend fun signIn(email: String, password: String): Result<AuthUser> {
        return backend.signIn(email, password).onSuccess { _currentUser.value = it }
    }

    override suspend fun signInWithGoogleIdToken(idToken: String): Result<AuthUser> {
        return backend.signInWithGoogleIdToken(idToken).onSuccess { _currentUser.value = it }
    }

    override suspend fun signOut(): Result<Unit> {
        _currentUser.value = null
        return Result.success(Unit)
    }

    override suspend fun sendPasswordReset(email: String): Result<Unit> =
        backend.sendPasswordReset(email)

    override suspend fun updateDisplayName(displayName: String): Result<AuthUser> {
        val user = _currentUser.value ?: return Result.failure(IllegalStateException("Сначала войдите в аккаунт."))
        return backend.updateDisplayName(user.uid, displayName).onSuccess { _currentUser.value = it }
    }
}

/**
 * Shared in-memory Cloud Firestore backend supporting per-device online/offline simulation
 * and real-time multi-device delta broadcasts.
 */
class FakeCloudBackend {
    private val profiles = mutableMapOf<String, UserProfileEntity>()
    private val movies = mutableMapOf<String, MutableMap<String, UserMovieRecordEntity>>()
    private val wishlist = mutableMapOf<String, MutableMap<String, WishlistRecordEntity>>()
    private val progress = mutableMapOf<String, MutableMap<String, PlaybackProgressEntity>>()
    private val liveEvents = MutableSharedFlow<Pair<String, CloudRemoteDelta>>(extraBufferCapacity = 64)

    fun createDeviceRemote(initiallyOnline: Boolean = true): FakeCloudSyncRemote =
        FakeCloudSyncRemote(this, initiallyOnline)

    internal fun pull(uid: String): CloudUserSnapshot {
        return CloudUserSnapshot(
            profile = profiles[uid],
            movies = movies[uid]?.values?.toList().orEmpty(),
            wishlist = wishlist[uid]?.values?.toList().orEmpty(),
            progress = progress[uid]?.values?.toList().orEmpty()
        )
    }

    internal fun push(
        uid: String,
        profile: UserProfileEntity?,
        movieList: List<UserMovieRecordEntity>,
        wishlistList: List<WishlistRecordEntity>,
        progressList: List<PlaybackProgressEntity>
    ) {
        if (profile != null) {
            val clean = profile.copy(syncPending = false)
            profiles[uid] = clean
            liveEvents.tryEmit(uid to CloudRemoteDelta.ProfileUpdated(clean))
        }
        if (movieList.isNotEmpty()) {
            val bucket = movies.getOrPut(uid) { linkedMapOf() }
            val clean = movieList.map { it.copy(syncPending = false) }
            clean.forEach { bucket[it.kpId] = it }
            liveEvents.tryEmit(uid to CloudRemoteDelta.MoviesUpdated(clean))
        }
        if (wishlistList.isNotEmpty()) {
            val bucket = wishlist.getOrPut(uid) { linkedMapOf() }
            val clean = wishlistList.map { it.copy(syncPending = false) }
            clean.forEach { bucket[it.itemId] = it }
            liveEvents.tryEmit(uid to CloudRemoteDelta.WishlistUpdated(clean))
        }
        if (progressList.isNotEmpty()) {
            val bucket = progress.getOrPut(uid) { linkedMapOf() }
            val clean = progressList.map { it.copy(syncPending = false) }
            clean.forEach { bucket[it.kpId] = it }
            liveEvents.tryEmit(uid to CloudRemoteDelta.ProgressUpdated(clean))
        }
    }

    internal fun observe(uid: String): Flow<CloudRemoteDelta> =
        liveEvents.filter { it.first == uid }.map { it.second }
}

class FakeCloudSyncRemote(
    private val backend: FakeCloudBackend,
    var isOnline: Boolean = true
) : CloudSyncRemote {

    override suspend fun pullSnapshot(uid: String): Result<CloudUserSnapshot> {
        if (!isOnline) {
            return Result.failure(IllegalStateException("Офлайн-режим: нет сети"))
        }
        return Result.success(backend.pull(uid))
    }

    override suspend fun pushChanges(
        uid: String,
        profile: UserProfileEntity?,
        movies: List<UserMovieRecordEntity>,
        wishlist: List<WishlistRecordEntity>,
        progress: List<PlaybackProgressEntity>
    ): Result<Unit> {
        if (!isOnline) {
            return Result.failure(IllegalStateException("Офлайн-режим: изменения в очереди"))
        }
        backend.push(uid, profile, movies, wishlist, progress)
        return Result.success(Unit)
    }

    override fun observeRemoteChanges(uid: String): Flow<CloudRemoteDelta> =
        backend.observe(uid).filter { isOnline }
}
