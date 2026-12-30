package com.example.kinopoisk.data.sync

import com.example.kinopoisk.data.local.PlaybackProgressEntity
import com.example.kinopoisk.data.local.UserMovieRecordEntity
import com.example.kinopoisk.data.local.UserProfileEntity
import com.example.kinopoisk.data.local.WishlistRecordEntity
import kotlin.math.abs

/**
 * Deterministic, pure conflict resolver shared by offline-to-online sync,
 * real-time multi-device listeners, and guest-to-account migration.
 */
object ConflictResolver {

    /**
     * Two playback progress updates within 15 seconds are treated as concurrent
     * across devices with potential clock skew: keep the further playback position.
     */
    const val PROGRESS_CLOCK_SKEW_WINDOW_MS: Long = 15_000L

    data class Resolution<T>(
        val merged: T,
        /** True if local data won or contributed fields that must be pushed back to cloud */
        val needsPushToCloud: Boolean
    )

    fun resolveProfile(
        local: UserProfileEntity?,
        remote: UserProfileEntity?
    ): Resolution<UserProfileEntity?> {
        if (local == null && remote == null) return Resolution(null, false)
        if (local == null) return Resolution(remote!!.copy(syncPending = false), false)
        if (remote == null) return Resolution(local.copy(syncPending = true), true)

        return when {
            local.updatedAtEpochMs > remote.updatedAtEpochMs -> {
                Resolution(
                    merged = local.copy(
                        createdAtEpochMs = minOf(local.createdAtEpochMs, remote.createdAtEpochMs),
                        syncPending = true
                    ),
                    needsPushToCloud = true
                )
            }
            remote.updatedAtEpochMs > local.updatedAtEpochMs -> {
                Resolution(
                    merged = remote.copy(
                        createdAtEpochMs = minOf(local.createdAtEpochMs, remote.createdAtEpochMs),
                        syncPending = false
                    ),
                    needsPushToCloud = false
                )
            }
            else -> {
                val chosenName = local.displayName.ifBlank { remote.displayName }
                val merged = remote.copy(
                    displayName = chosenName,
                    createdAtEpochMs = minOf(local.createdAtEpochMs, remote.createdAtEpochMs),
                    syncPending = chosenName != remote.displayName
                )
                Resolution(merged, merged.syncPending)
            }
        }
    }

    fun resolveMovieRecord(
        local: UserMovieRecordEntity?,
        remote: UserMovieRecordEntity?
    ): Resolution<UserMovieRecordEntity?> {
        if (local == null && remote == null) return Resolution(null, false)
        if (local == null) return Resolution(remote!!.copy(syncPending = false), false)
        if (remote == null) return Resolution(local.copy(syncPending = true), true)

        return when {
            local.updatedAtEpochMs > remote.updatedAtEpochMs -> {
                val enriched = mergeMetadata(primary = local, fallback = remote)
                Resolution(enriched.copy(syncPending = true), needsPushToCloud = true)
            }
            remote.updatedAtEpochMs > local.updatedAtEpochMs -> {
                val enriched = mergeMetadata(primary = remote, fallback = local)
                Resolution(enriched.copy(syncPending = false), needsPushToCloud = false)
            }
            else -> {
                // Exact timestamp tie: prefer non-deleted and union positive signals deterministically
                val isDeleted = local.isDeleted && remote.isDeleted
                val mergedRating = listOfNotNull(local.userRating, remote.userRating).maxOrNull()
                val merged = mergeMetadata(primary = remote, fallback = local).copy(
                    isFavorite = local.isFavorite || remote.isFavorite,
                    isLiked = local.isLiked || remote.isLiked,
                    isWatched = local.isWatched || remote.isWatched,
                    watchedAtLabel = local.watchedAtLabel.ifBlank { remote.watchedAtLabel },
                    userRating = mergedRating,
                    lastPlayedAtEpochMs = maxOf(local.lastPlayedAtEpochMs, remote.lastPlayedAtEpochMs),
                    isDeleted = isDeleted,
                    syncPending = false
                )
                val differsFromRemote = merged.isFavorite != remote.isFavorite ||
                    merged.isLiked != remote.isLiked ||
                    merged.isWatched != remote.isWatched ||
                    merged.userRating != remote.userRating ||
                    merged.lastPlayedAtEpochMs != remote.lastPlayedAtEpochMs ||
                    merged.isDeleted != remote.isDeleted
                Resolution(merged.copy(syncPending = differsFromRemote), needsPushToCloud = differsFromRemote)
            }
        }
    }

    fun resolveWishlistRecord(
        local: WishlistRecordEntity?,
        remote: WishlistRecordEntity?
    ): Resolution<WishlistRecordEntity?> {
        if (local == null && remote == null) return Resolution(null, false)
        if (local == null) return Resolution(remote!!.copy(syncPending = false), false)
        if (remote == null) return Resolution(local.copy(syncPending = true), true)

        return when {
            local.updatedAtEpochMs > remote.updatedAtEpochMs -> {
                val enriched = mergeWishlistMetadata(primary = local, fallback = remote)
                Resolution(enriched.copy(syncPending = true), needsPushToCloud = true)
            }
            remote.updatedAtEpochMs > local.updatedAtEpochMs -> {
                val enriched = mergeWishlistMetadata(primary = remote, fallback = local)
                Resolution(enriched.copy(syncPending = false), needsPushToCloud = false)
            }
            else -> {
                val isDeleted = local.isDeleted && remote.isDeleted
                val merged = mergeWishlistMetadata(primary = remote, fallback = local).copy(
                    isCompleted = local.isCompleted || remote.isCompleted,
                    isDeleted = isDeleted
                )
                val differsFromRemote = merged.isCompleted != remote.isCompleted ||
                    merged.matchedKpId != remote.matchedKpId ||
                    merged.isDeleted != remote.isDeleted
                Resolution(merged.copy(syncPending = differsFromRemote), needsPushToCloud = differsFromRemote)
            }
        }
    }

    fun resolvePlaybackProgress(
        local: PlaybackProgressEntity?,
        remote: PlaybackProgressEntity?
    ): Resolution<PlaybackProgressEntity?> {
        if (local == null && remote == null) return Resolution(null, false)
        if (local == null) return Resolution(remote!!.copy(syncPending = false), false)
        if (remote == null) return Resolution(local.copy(syncPending = true), true)

        val deltaMs = abs(local.updatedAtEpochMs - remote.updatedAtEpochMs)

        // Explicit deletion (e.g., movie completed or reset to start) respects strict LWW;
        // on exact timestamp tie, prefer non-deleted deterministically to prevent ping-pong.
        if (local.isDeleted != remote.isDeleted) {
            return when {
                local.updatedAtEpochMs > remote.updatedAtEpochMs ->
                    Resolution(local.copy(syncPending = true), needsPushToCloud = true)
                remote.updatedAtEpochMs > local.updatedAtEpochMs ->
                    Resolution(remote.copy(syncPending = false), needsPushToCloud = false)
                !local.isDeleted ->
                    Resolution(local.copy(syncPending = true), needsPushToCloud = true)
                else ->
                    Resolution(remote.copy(syncPending = false), needsPushToCloud = false)
            }
        }

        val maxDuration = maxOf(local.durationSeconds, remote.durationSeconds)

        // Within clock-skew window while both active -> keep the further playback position
        if (!local.isDeleted && deltaMs <= PROGRESS_CLOCK_SKEW_WINDOW_MS) {
            return if (local.positionSeconds > remote.positionSeconds) {
                Resolution(
                    merged = local.copy(
                        durationSeconds = maxDuration,
                        updatedAtEpochMs = maxOf(local.updatedAtEpochMs, remote.updatedAtEpochMs),
                        syncPending = true
                    ),
                    needsPushToCloud = true
                )
            } else {
                val needsPush = maxDuration > remote.durationSeconds
                Resolution(
                    merged = remote.copy(
                        durationSeconds = maxDuration,
                        updatedAtEpochMs = maxOf(local.updatedAtEpochMs, remote.updatedAtEpochMs),
                        syncPending = needsPush
                    ),
                    needsPushToCloud = needsPush
                )
            }
        }

        // Outside clock-skew window -> strict Last-Write-Wins (preserving intentional rewind & duration)
        return if (local.updatedAtEpochMs > remote.updatedAtEpochMs) {
            Resolution(
                merged = local.copy(
                    durationSeconds = maxDuration,
                    syncPending = true
                ),
                needsPushToCloud = true
            )
        } else {
            val needsPush = maxDuration > remote.durationSeconds
            Resolution(
                merged = remote.copy(
                    durationSeconds = maxDuration,
                    syncPending = needsPush
                ),
                needsPushToCloud = needsPush
            )
        }
    }

    private fun mergeMetadata(
        primary: UserMovieRecordEntity,
        fallback: UserMovieRecordEntity
    ): UserMovieRecordEntity {
        return primary.copy(
            title = primary.title.ifBlank { fallback.title },
            originalTitle = primary.originalTitle.ifBlank { fallback.originalTitle },
            year = if (primary.year > 0) primary.year else fallback.year,
            ratingKp = if (primary.ratingKp > 0.0) primary.ratingKp else fallback.ratingKp,
            genresCsv = primary.genresCsv.ifBlank { fallback.genresCsv },
            country = primary.country.ifBlank { fallback.country },
            duration = primary.duration.ifBlank { fallback.duration },
            synopsis = primary.synopsis.ifBlank { fallback.synopsis },
            posterUrl = primary.posterUrl.ifBlank { fallback.posterUrl },
            backdropUrl = primary.backdropUrl.ifBlank { fallback.backdropUrl }
        )
    }

    private fun mergeWishlistMetadata(
        primary: WishlistRecordEntity,
        fallback: WishlistRecordEntity
    ): WishlistRecordEntity {
        return if (primary.matchedKpId.isNullOrBlank() && !fallback.matchedKpId.isNullOrBlank()) {
            primary.copy(
                matchedKpId = fallback.matchedKpId,
                matchedTitle = fallback.matchedTitle,
                matchedOriginalTitle = fallback.matchedOriginalTitle,
                matchedYear = fallback.matchedYear,
                matchedRatingKp = fallback.matchedRatingKp,
                matchedMediaType = fallback.matchedMediaType,
                matchedGenresCsv = fallback.matchedGenresCsv,
                matchedPosterUrl = fallback.matchedPosterUrl
            )
        } else {
            primary
        }
    }
}
