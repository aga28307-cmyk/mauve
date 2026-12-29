package com.example.kinopoisk.data.local

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import com.example.kinopoisk.data.CatalogMovie
import com.example.kinopoisk.data.PlaybackProgress
import com.example.kinopoisk.data.WatchedItem
import com.example.kinopoisk.data.WishlistItem
import com.example.kinopoisk.data.repairLegacyCuratedMovie
import com.example.kinopoisk.domain.MediaType

const val GUEST_OWNER_UID = "guest"

@Entity(tableName = "user_profiles")
data class UserProfileEntity(
    @PrimaryKey val uid: String,
    val email: String,
    val displayName: String,
    val createdAtEpochMs: Long,
    val updatedAtEpochMs: Long,
    val lastSyncedAtEpochMs: Long = 0L,
    val syncPending: Boolean = true
)

@Entity(
    tableName = "user_movie_records",
    primaryKeys = ["ownerUid", "kpId"],
    indices = [
        Index(value = ["ownerUid", "syncPending"]),
        Index(value = ["ownerUid", "updatedAtEpochMs"])
    ]
)
data class UserMovieRecordEntity(
    val ownerUid: String,
    val kpId: String,
    val title: String,
    val originalTitle: String = "",
    val year: Int = 0,
    val ratingKp: Double = 0.0,
    val mediaType: String = MediaType.FILM.name,
    val genresCsv: String = "",
    val country: String = "",
    val duration: String = "",
    val synopsis: String = "",
    val posterUrl: String = "",
    val backdropUrl: String = "",
    val isFavorite: Boolean = false,
    val isLiked: Boolean = false,
    val isWatched: Boolean = false,
    val watchedAtLabel: String = "",
    /** Null or 0 means unrated; 1..10 is user rating */
    val userRating: Int? = null,
    /** Timestamp when movie was last opened in player (drives watch history / recently watched) */
    val lastPlayedAtEpochMs: Long = 0L,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncPending: Boolean = true
) {
    val hasAnyUserSignal: Boolean
        get() = isFavorite || isLiked || isWatched || (userRating != null && userRating in 1..10) || lastPlayedAtEpochMs > 0L

    fun toCatalogMovie(resolver: (String) -> CatalogMovie? = { null }): CatalogMovie {
        repairLegacyCuratedMovie(kpId, title)?.let { return it }
        val curated = resolver(kpId)
        if (curated != null) return curated
        val parsedMediaType = runCatching { MediaType.valueOf(mediaType) }.getOrDefault(MediaType.FILM)
        val genres = genresCsv
            .split(",")
            .map { it.trim() }
            .filter { it.isNotBlank() }
        return CatalogMovie(
            kpId = kpId,
            title = title.ifBlank { "Фильм #$kpId" },
            originalTitle = originalTitle,
            year = year,
            ratingKp = ratingKp,
            mediaType = parsedMediaType,
            genres = genres,
            country = country,
            duration = duration,
            synopsis = synopsis,
            posterUrl = posterUrl.ifBlank { CatalogMovie.defaultPosterUrl(kpId) },
            backdropUrl = backdropUrl
        )
    }

    fun toWatchedItem(resolver: (String) -> CatalogMovie? = { null }): WatchedItem {
        return WatchedItem(
            movie = toCatalogMovie(resolver),
            watchedAtLabel = watchedAtLabel.ifBlank { "Просмотрено" }
        )
    }

    companion object {
        fun fromCatalogMovie(
            ownerUid: String,
            movie: CatalogMovie,
            isFavorite: Boolean = false,
            isLiked: Boolean = false,
            isWatched: Boolean = false,
            watchedAtLabel: String = "",
            userRating: Int? = null,
            lastPlayedAtEpochMs: Long = 0L,
            updatedAtEpochMs: Long = System.currentTimeMillis(),
            isDeleted: Boolean = false,
            syncPending: Boolean = true
        ): UserMovieRecordEntity {
            return UserMovieRecordEntity(
                ownerUid = ownerUid,
                kpId = movie.kpId,
                title = movie.title.take(200),
                originalTitle = movie.originalTitle.take(200),
                year = movie.year.coerceIn(0, 2100),
                ratingKp = movie.ratingKp.coerceIn(0.0, 10.0),
                mediaType = movie.mediaType.name,
                genresCsv = movie.genres.take(10).joinToString(",") { it.take(40) },
                country = movie.country.take(120),
                duration = movie.duration.take(64),
                synopsis = movie.synopsis.take(1000),
                posterUrl = movie.posterUrl.take(500),
                backdropUrl = movie.backdropUrl.take(500),
                isFavorite = isFavorite,
                isLiked = isLiked,
                isWatched = isWatched,
                watchedAtLabel = watchedAtLabel.take(64),
                userRating = userRating?.takeIf { it in 1..10 },
                lastPlayedAtEpochMs = lastPlayedAtEpochMs.coerceAtLeast(0L),
                updatedAtEpochMs = updatedAtEpochMs.coerceAtLeast(1L),
                isDeleted = isDeleted,
                syncPending = syncPending
            )
        }
    }
}

@Entity(
    tableName = "wishlist_records",
    primaryKeys = ["ownerUid", "itemId"],
    indices = [
        Index(value = ["ownerUid", "syncPending"]),
        Index(value = ["ownerUid", "updatedAtEpochMs"])
    ]
)
data class WishlistRecordEntity(
    val ownerUid: String,
    val itemId: String,
    val rawTitle: String,
    val isCompleted: Boolean = false,
    val matchedKpId: String? = null,
    val matchedTitle: String? = null,
    val matchedOriginalTitle: String? = null,
    val matchedYear: Int = 0,
    val matchedRatingKp: Double = 0.0,
    val matchedMediaType: String = MediaType.FILM.name,
    val matchedGenresCsv: String = "",
    val matchedPosterUrl: String = "",
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncPending: Boolean = true
) {
    fun toWishlistItem(resolver: (String) -> CatalogMovie? = { null }): WishlistItem {
        val matched = matchedKpId?.takeIf { it.isNotBlank() }?.let { kpId ->
            val candidateTitle = matchedTitle?.ifBlank { rawTitle } ?: rawTitle
            repairLegacyCuratedMovie(kpId, candidateTitle)
                ?: resolver(kpId)
                ?: CatalogMovie(
                    kpId = kpId,
                    title = candidateTitle,
                    originalTitle = matchedOriginalTitle.orEmpty(),
                    year = matchedYear,
                    ratingKp = matchedRatingKp,
                    mediaType = runCatching { MediaType.valueOf(matchedMediaType) }.getOrDefault(MediaType.FILM),
                    genres = matchedGenresCsv.split(",").map { it.trim() }.filter { it.isNotBlank() },
                    posterUrl = matchedPosterUrl.ifBlank { CatalogMovie.defaultPosterUrl(kpId) }
                )
        }
        return WishlistItem(
            id = itemId,
            rawTitle = rawTitle,
            isCompleted = isCompleted,
            isSearching = false,
            matchedMovie = matched
        )
    }

    companion object {
        fun fromWishlistItem(
            ownerUid: String,
            item: WishlistItem,
            updatedAtEpochMs: Long = System.currentTimeMillis(),
            isDeleted: Boolean = false,
            syncPending: Boolean = true
        ): WishlistRecordEntity {
            val matched = item.matchedMovie
            return WishlistRecordEntity(
                ownerUid = ownerUid,
                itemId = item.id.take(64),
                rawTitle = item.rawTitle.take(200),
                isCompleted = item.isCompleted,
                matchedKpId = matched?.kpId?.take(32),
                matchedTitle = matched?.title?.take(200),
                matchedOriginalTitle = matched?.originalTitle?.take(200),
                matchedYear = (matched?.year ?: 0).coerceIn(0, 2100),
                matchedRatingKp = (matched?.ratingKp ?: 0.0).coerceIn(0.0, 10.0),
                matchedMediaType = (matched?.mediaType ?: MediaType.FILM).name,
                matchedGenresCsv = matched?.genres?.take(10)?.joinToString(",") { it.take(40) }.orEmpty(),
                matchedPosterUrl = matched?.posterUrl?.take(500).orEmpty(),
                updatedAtEpochMs = updatedAtEpochMs.coerceAtLeast(1L),
                isDeleted = isDeleted,
                syncPending = syncPending
            )
        }
    }
}

@Entity(
    tableName = "playback_progress",
    primaryKeys = ["ownerUid", "kpId"],
    indices = [
        Index(value = ["ownerUid", "syncPending"])
    ]
)
data class PlaybackProgressEntity(
    val ownerUid: String,
    val kpId: String,
    val positionSeconds: Long,
    val durationSeconds: Long = 0L,
    val updatedAtEpochMs: Long = System.currentTimeMillis(),
    val isDeleted: Boolean = false,
    val syncPending: Boolean = true
) {
    fun toPlaybackProgress(): PlaybackProgress {
        return PlaybackProgress(
            kpId = kpId,
            positionSeconds = positionSeconds,
            durationSeconds = durationSeconds,
            updatedAtEpochMs = updatedAtEpochMs
        )
    }

    companion object {
        fun fromPlaybackProgress(
            ownerUid: String,
            progress: PlaybackProgress,
            isDeleted: Boolean = false,
            syncPending: Boolean = true
        ): PlaybackProgressEntity {
            return PlaybackProgressEntity(
                ownerUid = ownerUid,
                kpId = progress.kpId.take(32),
                positionSeconds = progress.positionSeconds.coerceIn(0L, 86400L),
                durationSeconds = progress.durationSeconds.coerceIn(0L, 86400L),
                updatedAtEpochMs = progress.updatedAtEpochMs.coerceAtLeast(1L),
                isDeleted = isDeleted,
                syncPending = syncPending
            )
        }
    }
}
