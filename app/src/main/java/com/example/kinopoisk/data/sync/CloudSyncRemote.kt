package com.example.kinopoisk.data.sync

import com.example.kinopoisk.data.local.PlaybackProgressEntity
import com.example.kinopoisk.data.local.UserMovieRecordEntity
import com.example.kinopoisk.data.local.UserProfileEntity
import com.example.kinopoisk.data.local.WishlistRecordEntity
import com.example.kinopoisk.domain.MediaType
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.FirebaseFirestoreSettings
import com.google.firebase.firestore.ListenerRegistration
import com.google.firebase.firestore.PersistentCacheSettings
import com.google.firebase.firestore.SetOptions
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.tasks.await

data class CloudUserSnapshot(
    val profile: UserProfileEntity? = null,
    val movies: List<UserMovieRecordEntity> = emptyList(),
    val wishlist: List<WishlistRecordEntity> = emptyList(),
    val progress: List<PlaybackProgressEntity> = emptyList()
)

sealed interface CloudRemoteDelta {
    data class ProfileUpdated(val profile: UserProfileEntity) : CloudRemoteDelta
    data class MoviesUpdated(val movies: List<UserMovieRecordEntity>) : CloudRemoteDelta
    data class WishlistUpdated(val items: List<WishlistRecordEntity>) : CloudRemoteDelta
    data class ProgressUpdated(val items: List<PlaybackProgressEntity>) : CloudRemoteDelta
}

interface CloudSyncRemote {
    suspend fun pullSnapshot(uid: String): Result<CloudUserSnapshot>
    suspend fun pushChanges(
        uid: String,
        profile: UserProfileEntity?,
        movies: List<UserMovieRecordEntity>,
        wishlist: List<WishlistRecordEntity>,
        progress: List<PlaybackProgressEntity>
    ): Result<Unit>
    fun observeRemoteChanges(uid: String): Flow<CloudRemoteDelta>
}

class FirestoreCloudSyncRemote : CloudSyncRemote {

    private val db: FirebaseFirestore? = runCatching {
        FirebaseFirestore.getInstance().apply {
            runCatching {
                firestoreSettings = FirebaseFirestoreSettings.Builder()
                    .setLocalCacheSettings(
                        PersistentCacheSettings.newBuilder()
                            .setSizeBytes(40L * 1024L * 1024L) // 40 MB Spark-friendly local cache
                            .build()
                    )
                    .build()
            }
        }
    }.getOrNull()

    override suspend fun pullSnapshot(uid: String): Result<CloudUserSnapshot> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Cloud Firestore не инициализирован."))
        return runCatching {
            val userRef = firestore.collection("users").document(uid)
            val profileDoc = userRef.get().await()
            val librarySnap = userRef.collection("library").get().await()
            val wishlistSnap = userRef.collection("wishlist").get().await()
            val progressSnap = userRef.collection("progress").get().await()

            CloudUserSnapshot(
                profile = profileDoc.toProfileEntity(uid),
                movies = librarySnap.documents.mapNotNull { it.toMovieEntity(uid) },
                wishlist = wishlistSnap.documents.mapNotNull { it.toWishlistEntity(uid) },
                progress = progressSnap.documents.mapNotNull { it.toProgressEntity(uid) }
            )
        }.recoverCatching { throw mapFirestoreError(it) }
    }

    override suspend fun pushChanges(
        uid: String,
        profile: UserProfileEntity?,
        movies: List<UserMovieRecordEntity>,
        wishlist: List<WishlistRecordEntity>,
        progress: List<PlaybackProgressEntity>
    ): Result<Unit> {
        val firestore = db
            ?: return Result.failure(IllegalStateException("Cloud Firestore не инициализирован."))

        return runCatching {
            val userRef = firestore.collection("users").document(uid)
            val operations = mutableListOf<Pair<com.google.firebase.firestore.DocumentReference, Map<String, Any>>>()

            if (profile != null) {
                operations.add(userRef to profile.toFirestoreMap())
            }
            movies.forEach { rec ->
                if (isValidDocId(rec.kpId, maxLen = 32)) {
                    operations.add(userRef.collection("library").document(rec.kpId) to rec.toFirestoreMap())
                }
            }
            wishlist.forEach { item ->
                if (isValidDocId(item.itemId, maxLen = 64)) {
                    operations.add(userRef.collection("wishlist").document(item.itemId) to item.toFirestoreMap())
                }
            }
            progress.forEach { prog ->
                if (isValidDocId(prog.kpId, maxLen = 32)) {
                    operations.add(userRef.collection("progress").document(prog.kpId) to prog.toFirestoreMap())
                }
            }

            // Firestore batch limit is 500 writes; chunk safely at 400
            operations.chunked(400).forEach { chunk ->
                val batch = firestore.batch()
                chunk.forEach { (docRef, payload) ->
                    batch.set(docRef, payload, SetOptions.merge())
                }
                batch.commit().await()
            }
        }.recoverCatching { throw mapFirestoreError(it) }
    }

    override fun observeRemoteChanges(uid: String): Flow<CloudRemoteDelta> {
        val firestore = db ?: return emptyFlow()
        return callbackFlow {
            val userRef = firestore.collection("users").document(uid)
            val registrations = mutableListOf<ListenerRegistration>()

            registrations += userRef.addSnapshotListener { snap, error ->
                if (error != null || snap == null || !snap.exists()) return@addSnapshotListener
                snap.toProfileEntity(uid)?.let { trySend(CloudRemoteDelta.ProfileUpdated(it)) }
            }

            registrations += userRef.collection("library").addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { it.toMovieEntity(uid) }
                if (items.isNotEmpty()) {
                    trySend(CloudRemoteDelta.MoviesUpdated(items))
                }
            }

            registrations += userRef.collection("wishlist").addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { it.toWishlistEntity(uid) }
                if (items.isNotEmpty()) {
                    trySend(CloudRemoteDelta.WishlistUpdated(items))
                }
            }

            registrations += userRef.collection("progress").addSnapshotListener { snap, error ->
                if (error != null || snap == null) return@addSnapshotListener
                val items = snap.documents.mapNotNull { it.toProgressEntity(uid) }
                if (items.isNotEmpty()) {
                    trySend(CloudRemoteDelta.ProgressUpdated(items))
                }
            }

            awaitClose {
                registrations.forEach { runCatching { it.remove() } }
            }
        }
    }

    companion object {
        private fun sanitizeOptionalUrl(url: String): String {
            val trimmed = url.trim().take(500)
            return if (trimmed.startsWith("https://") || trimmed.startsWith("http://")) trimmed else ""
        }

        private fun sanitizeMediaType(raw: String): String {
            return if (raw == MediaType.SERIES.name) MediaType.SERIES.name else MediaType.FILM.name
        }

        internal fun UserProfileEntity.toFirestoreMap(): Map<String, Any> = mapOf(
            "uid" to uid.take(128),
            "email" to email.trim().take(254),
            "displayName" to displayName.trim().take(80),
            "createdAtMs" to createdAtEpochMs.coerceAtLeast(1L),
            "updatedAtMs" to updatedAtEpochMs.coerceAtLeast(0L)
        )

        internal fun UserMovieRecordEntity.toFirestoreMap(): Map<String, Any> {
            val genresList = genresCsv
                .split(",")
                .map { it.trim().take(40) }
                .filter { it.isNotBlank() }
                .take(10)
            return mapOf(
                "kpId" to kpId.take(32),
                "title" to title.ifBlank { "Фильм #$kpId" }.take(200),
                "originalTitle" to originalTitle.take(200),
                "year" to year.coerceIn(0, 2100),
                "ratingKp" to ratingKp.coerceIn(0.0, 10.0),
                "mediaType" to sanitizeMediaType(mediaType),
                "genres" to genresList,
                "posterUrl" to sanitizeOptionalUrl(posterUrl),
                "isFavorite" to isFavorite,
                "isLiked" to isLiked,
                "isWatched" to isWatched,
                "watchedAtLabel" to watchedAtLabel.take(64),
                "userRating" to (userRating?.coerceIn(1, 10) ?: 0),
                "lastPlayedAtMs" to lastPlayedAtEpochMs.coerceAtLeast(0L),
                "updatedAtMs" to updatedAtEpochMs.coerceAtLeast(1L),
                "isDeleted" to isDeleted
            )
        }

        internal fun WishlistRecordEntity.toFirestoreMap(): Map<String, Any> = mapOf(
            "itemId" to itemId.take(64),
            "rawTitle" to rawTitle.ifBlank { "Фильм" }.take(200),
            "isCompleted" to isCompleted,
            "matchedKpId" to matchedKpId.orEmpty().take(32),
            "matchedTitle" to matchedTitle.orEmpty().take(200),
            "matchedYear" to matchedYear.coerceIn(0, 2100),
            "matchedRatingKp" to matchedRatingKp.coerceIn(0.0, 10.0),
            "matchedMediaType" to sanitizeMediaType(matchedMediaType),
            "matchedPosterUrl" to sanitizeOptionalUrl(matchedPosterUrl),
            "updatedAtMs" to updatedAtEpochMs.coerceAtLeast(1L),
            "isDeleted" to isDeleted
        )

        internal fun PlaybackProgressEntity.toFirestoreMap(): Map<String, Any> = mapOf(
            "kpId" to kpId.take(32),
            "positionSeconds" to positionSeconds.coerceIn(0L, 86400L),
            "durationSeconds" to durationSeconds.coerceIn(0L, 86400L),
            "updatedAtMs" to updatedAtEpochMs.coerceAtLeast(1L),
            "isDeleted" to isDeleted
        )

        private fun isValidDocId(id: String, maxLen: Int): Boolean {
            return id.isNotBlank() &&
                id.length <= maxLen &&
                !id.contains('/') &&
                id != "." &&
                id != ".."
        }

        private fun DocumentSnapshot.safeDouble(field: String): Double {
            return when (val raw = get(field)) {
                is Number -> raw.toDouble().takeIf { it.isFinite() } ?: 0.0
                is String -> raw.toDoubleOrNull()?.takeIf { it.isFinite() } ?: 0.0
                else -> 0.0
            }
        }

        private fun DocumentSnapshot.safeLong(field: String, defaultValue: Long = 0L): Long {
            return when (val raw = get(field)) {
                is Number -> raw.toLong()
                is String -> raw.toLongOrNull() ?: defaultValue
                else -> defaultValue
            }
        }

        private fun DocumentSnapshot.toProfileEntity(uid: String): UserProfileEntity? = runCatching {
            if (!exists()) return null
            val email = getString("email") ?: return null
            if (email.isBlank()) return null
            UserProfileEntity(
                uid = getString("uid") ?: uid,
                email = email,
                displayName = getString("displayName").orEmpty(),
                createdAtEpochMs = safeLong("createdAtMs", System.currentTimeMillis()),
                updatedAtEpochMs = safeLong("updatedAtMs", System.currentTimeMillis()),
                lastSyncedAtEpochMs = System.currentTimeMillis(),
                syncPending = false
            )
        }.getOrNull()

        private fun DocumentSnapshot.toMovieEntity(ownerUid: String): UserMovieRecordEntity? = runCatching {
            val kpId = getString("kpId") ?: id
            if (kpId.isBlank()) return null
            val genresRaw = (get("genres") as? List<*>)
                ?.mapNotNull { it as? String }
                ?.filter { it.isNotBlank() }
                .orEmpty()
            val rawUserRating = safeLong("userRating", 0L).toInt()
            UserMovieRecordEntity(
                ownerUid = ownerUid,
                kpId = kpId,
                title = getString("title").orEmpty().ifBlank { "Фильм #$kpId" },
                originalTitle = getString("originalTitle").orEmpty(),
                year = safeLong("year", 0L).toInt(),
                ratingKp = safeDouble("ratingKp"),
                mediaType = getString("mediaType") ?: MediaType.FILM.name,
                genresCsv = genresRaw.joinToString(","),
                posterUrl = getString("posterUrl").orEmpty(),
                isFavorite = getBoolean("isFavorite") ?: false,
                isLiked = getBoolean("isLiked") ?: false,
                isWatched = getBoolean("isWatched") ?: false,
                watchedAtLabel = getString("watchedAtLabel").orEmpty(),
                userRating = rawUserRating.takeIf { it in 1..10 },
                lastPlayedAtEpochMs = safeLong("lastPlayedAtMs", 0L),
                updatedAtEpochMs = safeLong("updatedAtMs", 1L).coerceAtLeast(1L),
                isDeleted = getBoolean("isDeleted") ?: false,
                syncPending = false
            )
        }.getOrNull()

        private fun DocumentSnapshot.toWishlistEntity(ownerUid: String): WishlistRecordEntity? = runCatching {
            val itemId = getString("itemId") ?: id
            if (itemId.isBlank()) return null
            val matchedKpId = getString("matchedKpId")?.takeIf { it.isNotBlank() }
            WishlistRecordEntity(
                ownerUid = ownerUid,
                itemId = itemId,
                rawTitle = getString("rawTitle").orEmpty().ifBlank { "Фильм" },
                isCompleted = getBoolean("isCompleted") ?: false,
                matchedKpId = matchedKpId,
                matchedTitle = getString("matchedTitle")?.takeIf { it.isNotBlank() },
                matchedYear = safeLong("matchedYear", 0L).toInt(),
                matchedRatingKp = safeDouble("matchedRatingKp"),
                matchedMediaType = getString("matchedMediaType") ?: MediaType.FILM.name,
                matchedPosterUrl = getString("matchedPosterUrl").orEmpty(),
                updatedAtEpochMs = safeLong("updatedAtMs", 1L).coerceAtLeast(1L),
                isDeleted = getBoolean("isDeleted") ?: false,
                syncPending = false
            )
        }.getOrNull()

        private fun DocumentSnapshot.toProgressEntity(ownerUid: String): PlaybackProgressEntity? = runCatching {
            val kpId = getString("kpId") ?: id
            if (kpId.isBlank()) return null
            PlaybackProgressEntity(
                ownerUid = ownerUid,
                kpId = kpId,
                positionSeconds = safeLong("positionSeconds", 0L),
                durationSeconds = safeLong("durationSeconds", 0L),
                updatedAtEpochMs = safeLong("updatedAtMs", 1L).coerceAtLeast(1L),
                isDeleted = getBoolean("isDeleted") ?: false,
                syncPending = false
            )
        }.getOrNull()

        private fun mapFirestoreError(error: Throwable): IllegalStateException {
            val msg = when (error) {
                is FirebaseFirestoreException -> when (error.code) {
                    FirebaseFirestoreException.Code.UNAVAILABLE ->
                        "Офлайн-режим: данные сохранены локально и синхронизируются при появлении сети."
                    FirebaseFirestoreException.Code.PERMISSION_DENIED ->
                        "Нет прав доступа в Firestore. Проверьте правила безопасности firestore.rules."
                    FirebaseFirestoreException.Code.NOT_FOUND ->
                        "База Cloud Firestore ещё не создана в Firebase Console (тариф Spark)."
                    else -> error.localizedMessage ?: "Ошибка синхронизации Firestore (${error.code})."
                }
                else -> error.localizedMessage ?: "Ошибка облачной синхронизации."
            }
            return IllegalStateException(msg, error)
        }
    }
}
