package com.example.kinopoisk.data.local

import kotlinx.coroutines.flow.Flow

/**
 * Abstraction over local offline-first persistence (backed by Room in production
 * and an in-memory implementation in unit tests).
 */
interface LocalUserStore {
    fun observeProfile(uid: String): Flow<UserProfileEntity?>
    suspend fun getProfile(uid: String): UserProfileEntity?
    suspend fun upsertProfile(profile: UserProfileEntity)
    suspend fun markProfileSynced(uid: String, syncedAtMs: Long)

    fun observeActiveMovieRecords(ownerUid: String): Flow<List<UserMovieRecordEntity>>
    suspend fun getAllMovieRecords(ownerUid: String): List<UserMovieRecordEntity>
    suspend fun getMovieRecord(ownerUid: String, kpId: String): UserMovieRecordEntity?
    suspend fun getPendingMovieRecords(ownerUid: String): List<UserMovieRecordEntity>
    suspend fun upsertMovieRecord(record: UserMovieRecordEntity)
    suspend fun upsertMovieRecords(records: List<UserMovieRecordEntity>)
    suspend fun markMovieRecordsSynced(ownerUid: String, kpIds: List<String>)

    fun observeActiveWishlist(ownerUid: String): Flow<List<WishlistRecordEntity>>
    suspend fun getAllWishlistRecords(ownerUid: String): List<WishlistRecordEntity>
    suspend fun getWishlistRecord(ownerUid: String, itemId: String): WishlistRecordEntity?
    suspend fun getPendingWishlistRecords(ownerUid: String): List<WishlistRecordEntity>
    suspend fun upsertWishlistRecord(record: WishlistRecordEntity)
    suspend fun upsertWishlistRecords(records: List<WishlistRecordEntity>)
    suspend fun markWishlistRecordsSynced(ownerUid: String, itemIds: List<String>)

    fun observeActiveProgress(ownerUid: String): Flow<List<PlaybackProgressEntity>>
    suspend fun getAllProgress(ownerUid: String): List<PlaybackProgressEntity>
    suspend fun getProgress(ownerUid: String, kpId: String): PlaybackProgressEntity?
    suspend fun getPendingProgress(ownerUid: String): List<PlaybackProgressEntity>
    suspend fun upsertProgress(record: PlaybackProgressEntity)
    suspend fun upsertProgressBatch(records: List<PlaybackProgressEntity>)
    suspend fun markProgressSynced(ownerUid: String, kpIds: List<String>)

    fun observePendingSyncCount(ownerUid: String): Flow<Int>
    suspend fun clearOwnerData(ownerUid: String)
}

class RoomLocalUserStore(
    private val dao: MauveDao
) : LocalUserStore {
    override fun observeProfile(uid: String): Flow<UserProfileEntity?> = dao.observeProfile(uid)
    override suspend fun getProfile(uid: String): UserProfileEntity? = dao.getProfile(uid)
    override suspend fun upsertProfile(profile: UserProfileEntity) = dao.upsertProfile(profile)
    override suspend fun markProfileSynced(uid: String, syncedAtMs: Long) = dao.markProfileSynced(uid, syncedAtMs)

    override fun observeActiveMovieRecords(ownerUid: String): Flow<List<UserMovieRecordEntity>> =
        dao.observeActiveMovieRecords(ownerUid)
    override suspend fun getAllMovieRecords(ownerUid: String): List<UserMovieRecordEntity> =
        dao.getAllMovieRecords(ownerUid)
    override suspend fun getMovieRecord(ownerUid: String, kpId: String): UserMovieRecordEntity? =
        dao.getMovieRecord(ownerUid, kpId)
    override suspend fun getPendingMovieRecords(ownerUid: String): List<UserMovieRecordEntity> =
        dao.getPendingMovieRecords(ownerUid)
    override suspend fun upsertMovieRecord(record: UserMovieRecordEntity) = dao.upsertMovieRecord(record)
    override suspend fun upsertMovieRecords(records: List<UserMovieRecordEntity>) {
        if (records.isNotEmpty()) dao.upsertMovieRecords(records)
    }
    override suspend fun markMovieRecordsSynced(ownerUid: String, kpIds: List<String>) {
        if (kpIds.isNotEmpty()) dao.markMovieRecordsSynced(ownerUid, kpIds)
    }

    override fun observeActiveWishlist(ownerUid: String): Flow<List<WishlistRecordEntity>> =
        dao.observeActiveWishlist(ownerUid)
    override suspend fun getAllWishlistRecords(ownerUid: String): List<WishlistRecordEntity> =
        dao.getAllWishlistRecords(ownerUid)
    override suspend fun getWishlistRecord(ownerUid: String, itemId: String): WishlistRecordEntity? =
        dao.getWishlistRecord(ownerUid, itemId)
    override suspend fun getPendingWishlistRecords(ownerUid: String): List<WishlistRecordEntity> =
        dao.getPendingWishlistRecords(ownerUid)
    override suspend fun upsertWishlistRecord(record: WishlistRecordEntity) = dao.upsertWishlistRecord(record)
    override suspend fun upsertWishlistRecords(records: List<WishlistRecordEntity>) {
        if (records.isNotEmpty()) dao.upsertWishlistRecords(records)
    }
    override suspend fun markWishlistRecordsSynced(ownerUid: String, itemIds: List<String>) {
        if (itemIds.isNotEmpty()) dao.markWishlistRecordsSynced(ownerUid, itemIds)
    }

    override fun observeActiveProgress(ownerUid: String): Flow<List<PlaybackProgressEntity>> =
        dao.observeActiveProgress(ownerUid)
    override suspend fun getAllProgress(ownerUid: String): List<PlaybackProgressEntity> =
        dao.getAllProgress(ownerUid)
    override suspend fun getProgress(ownerUid: String, kpId: String): PlaybackProgressEntity? =
        dao.getProgress(ownerUid, kpId)
    override suspend fun getPendingProgress(ownerUid: String): List<PlaybackProgressEntity> =
        dao.getPendingProgress(ownerUid)
    override suspend fun upsertProgress(record: PlaybackProgressEntity) = dao.upsertProgress(record)
    override suspend fun upsertProgressBatch(records: List<PlaybackProgressEntity>) {
        if (records.isNotEmpty()) dao.upsertProgressBatch(records)
    }
    override suspend fun markProgressSynced(ownerUid: String, kpIds: List<String>) {
        if (kpIds.isNotEmpty()) dao.markProgressSynced(ownerUid, kpIds)
    }

    override fun observePendingSyncCount(ownerUid: String): Flow<Int> = dao.observePendingSyncCount(ownerUid)

    override suspend fun clearOwnerData(ownerUid: String) {
        dao.deleteAllMovieRecordsForOwner(ownerUid)
        dao.deleteAllWishlistForOwner(ownerUid)
        dao.deleteAllProgressForOwner(ownerUid)
    }
}
