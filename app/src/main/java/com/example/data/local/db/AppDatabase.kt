package com.example.data.local.db

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase

@Database(
    entities = [
        FileMetadataEntity::class,
        FavoriteEntity::class,
        BackupRecordEntity::class,
        PendingSyncEntity::class,
        MountedSafRootEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun fileMetadataDao(): FileMetadataDao
    abstract fun favoriteDao(): FavoriteDao
    abstract fun backupRecordDao(): BackupRecordDao
    abstract fun pendingSyncDao(): PendingSyncDao
    abstract fun mountedSafRootDao(): MountedSafRootDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getInstance(context: Context): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                INSTANCE ?: Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "matrix_file_manager.db"
                ).build().also { INSTANCE = it }
            }
        }
    }
}
