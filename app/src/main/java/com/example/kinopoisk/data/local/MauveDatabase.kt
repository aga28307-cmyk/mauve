package com.example.kinopoisk.data.local

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        UserProfileEntity::class,
        UserMovieRecordEntity::class,
        WishlistRecordEntity::class,
        PlaybackProgressEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class MauveDatabase : RoomDatabase() {
    abstract fun mauveDao(): MauveDao

    companion object {
        @Volatile
        private var INSTANCE: MauveDatabase? = null

        fun getInstance(context: Context): MauveDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    MauveDatabase::class.java,
                    "mauve_local.db"
                )
                    // Never drop user tables silently on future schema upgrades; add explicit Migration objects
                    .build()
                    .also { INSTANCE = it }
            }
        }
    }
}
