package com.example.kinopoisk.data.local

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface MauveDao {

    // ========================
    // User Profiles
    // ========================

    @Query("SELECT * FROM user_profiles WHERE uid = :uid LIMIT 1")
    fun observeProfile(uid: String): Flow<UserProfileEntity?>

    @Query("SELECT * FROM user_profiles WHERE uid = :uid LIMIT 1")
    suspend fun getProfile(uid: String): UserProfileEntity?

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProfile(profile: UserProfileEntity)

    @Query("UPDATE user_profiles SET syncPending = 0, lastSyncedAtEpochMs = :syncedAtMs WHERE uid = :uid AND updatedAtEpochMs <= :expectedUpdatedAtMs")
    suspend fun markProfileSyncedIfNotNewer(uid: String, syncedAtMs: Long, expectedUpdatedAtMs: Long)

    @Query("UPDATE user_profiles SET lastSyncedAtEpochMs = :syncedAtMs WHERE uid = :uid")
    suspend fun updateProfileLastSyncedAt(uid: String, syncedAtMs: Long)

    // ========================
    // Movie Records (Favorites, Likes, Watched, Ratings, History)
    // ========================

    @Query("SELECT * FROM user_movie_records WHERE ownerUid = :ownerUid AND isDeleted = 0 ORDER BY updatedAtEpochMs DESC")
    fun observeActiveMovieRecords(ownerUid: String): Flow<List<UserMovieRecordEntity>>

    @Query("SELECT * FROM user_movie_records WHERE ownerUid = :ownerUid")
    suspend fun getAllMovieRecords(ownerUid: String): List<UserMovieRecordEntity>

    @Query("SELECT * FROM user_movie_records WHERE ownerUid = :ownerUid AND kpId = :kpId LIMIT 1")
    suspend fun getMovieRecord(ownerUid: String, kpId: String): UserMovieRecordEntity?

    @Query("SELECT * FROM user_movie_records WHERE ownerUid = :ownerUid AND syncPending = 1")
    suspend fun getPendingMovieRecords(ownerUid: String): List<UserMovieRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovieRecord(record: UserMovieRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertMovieRecords(records: List<UserMovieRecordEntity>)

    @Query("UPDATE user_movie_records SET syncPending = 0 WHERE ownerUid = :ownerUid AND kpId = :kpId AND updatedAtEpochMs <= :expectedUpdatedAtMs")
    suspend fun markMovieRecordSyncedIfNotNewer(ownerUid: String, kpId: String, expectedUpdatedAtMs: Long)

    @Query("DELETE FROM user_movie_records WHERE ownerUid = :ownerUid")
    suspend fun deleteAllMovieRecordsForOwner(ownerUid: String)

    // ========================
    // Wishlist Records
    // ========================

    @Query("SELECT * FROM wishlist_records WHERE ownerUid = :ownerUid AND isDeleted = 0 ORDER BY updatedAtEpochMs DESC")
    fun observeActiveWishlist(ownerUid: String): Flow<List<WishlistRecordEntity>>

    @Query("SELECT * FROM wishlist_records WHERE ownerUid = :ownerUid")
    suspend fun getAllWishlistRecords(ownerUid: String): List<WishlistRecordEntity>

    @Query("SELECT * FROM wishlist_records WHERE ownerUid = :ownerUid AND itemId = :itemId LIMIT 1")
    suspend fun getWishlistRecord(ownerUid: String, itemId: String): WishlistRecordEntity?

    @Query("SELECT * FROM wishlist_records WHERE ownerUid = :ownerUid AND syncPending = 1")
    suspend fun getPendingWishlistRecords(ownerUid: String): List<WishlistRecordEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWishlistRecord(record: WishlistRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertWishlistRecords(records: List<WishlistRecordEntity>)

    @Query("UPDATE wishlist_records SET syncPending = 0 WHERE ownerUid = :ownerUid AND itemId = :itemId AND updatedAtEpochMs <= :expectedUpdatedAtMs")
    suspend fun markWishlistRecordSyncedIfNotNewer(ownerUid: String, itemId: String, expectedUpdatedAtMs: Long)

    @Query("DELETE FROM wishlist_records WHERE ownerUid = :ownerUid")
    suspend fun deleteAllWishlistForOwner(ownerUid: String)

    // ========================
    // Playback Progress
    // ========================

    @Query("SELECT * FROM playback_progress WHERE ownerUid = :ownerUid AND isDeleted = 0")
    fun observeActiveProgress(ownerUid: String): Flow<List<PlaybackProgressEntity>>

    @Query("SELECT * FROM playback_progress WHERE ownerUid = :ownerUid")
    suspend fun getAllProgress(ownerUid: String): List<PlaybackProgressEntity>

    @Query("SELECT * FROM playback_progress WHERE ownerUid = :ownerUid AND kpId = :kpId LIMIT 1")
    suspend fun getProgress(ownerUid: String, kpId: String): PlaybackProgressEntity?

    @Query("SELECT * FROM playback_progress WHERE ownerUid = :ownerUid AND syncPending = 1")
    suspend fun getPendingProgress(ownerUid: String): List<PlaybackProgressEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgress(record: PlaybackProgressEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertProgressBatch(records: List<PlaybackProgressEntity>)

    @Query("UPDATE playback_progress SET syncPending = 0 WHERE ownerUid = :ownerUid AND kpId = :kpId AND updatedAtEpochMs <= :expectedUpdatedAtMs")
    suspend fun markProgressSyncedIfNotNewer(ownerUid: String, kpId: String, expectedUpdatedAtMs: Long)

    @Query("DELETE FROM playback_progress WHERE ownerUid = :ownerUid")
    suspend fun deleteAllProgressForOwner(ownerUid: String)

    @Query(
        "SELECT (" +
            "(SELECT COUNT(*) FROM user_movie_records WHERE ownerUid = :ownerUid AND syncPending = 1) + " +
            "(SELECT COUNT(*) FROM wishlist_records WHERE ownerUid = :ownerUid AND syncPending = 1) + " +
            "(SELECT COUNT(*) FROM playback_progress WHERE ownerUid = :ownerUid AND syncPending = 1)" +
            ")"
    )
    fun observePendingSyncCount(ownerUid: String): Flow<Int>
}
