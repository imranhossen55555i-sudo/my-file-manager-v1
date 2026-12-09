package com.example.data.local.db

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

@Dao
interface FileMetadataDao {
    @Query("SELECT * FROM file_metadata WHERE userId = :userId AND isDeleted = 0 ORDER BY modifiedAt DESC")
    fun observeAllForUser(userId: String): Flow<List<FileMetadataEntity>>

    @Query("SELECT * FROM file_metadata WHERE userId = :userId AND isDeleted = 0 AND isDirectory = 0 ORDER BY modifiedAt DESC LIMIT 40")
    fun observeRecentFiles(userId: String): Flow<List<FileMetadataEntity>>

    @Query("SELECT * FROM file_metadata WHERE userId = :userId AND isDeleted = 0 AND isDirectory = 0 AND sizeBytes >= :minBytes ORDER BY sizeBytes DESC")
    fun observeLargeFiles(userId: String, minBytes: Long = 5L * 1024L * 1024L): Flow<List<FileMetadataEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(items: List<FileMetadataEntity>)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(item: FileMetadataEntity)

    @Query("UPDATE file_metadata SET isDeleted = 1 WHERE filePath = :path AND userId = :userId")
    suspend fun markDeleted(path: String, userId: String)

    @Query("DELETE FROM file_metadata WHERE filePath = :path AND userId = :userId")
    suspend fun deleteByPath(path: String, userId: String)
}

@Dao
interface FavoriteDao {
    @Query("SELECT * FROM favorites WHERE userId = :userId ORDER BY addedAt DESC")
    fun observeFavorites(userId: String): Flow<List<FavoriteEntity>>

    @Query("SELECT EXISTS(SELECT 1 FROM favorites WHERE filePath = :path AND userId = :userId)")
    suspend fun isFavorite(path: String, userId: String): Boolean

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(favorite: FavoriteEntity)

    @Query("DELETE FROM favorites WHERE filePath = :path AND userId = :userId")
    suspend fun remove(path: String, userId: String)
}

@Dao
interface BackupRecordDao {
    @Query("SELECT * FROM backup_history WHERE userId = :userId ORDER BY createdAt DESC")
    fun observeBackups(userId: String): Flow<List<BackupRecordEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(record: BackupRecordEntity)

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsertAll(records: List<BackupRecordEntity>)

    @Query("DELETE FROM backup_history WHERE id = :id AND userId = :userId")
    suspend fun deleteById(id: String, userId: String)
}

@Dao
interface PendingSyncDao {
    @Query("SELECT * FROM pending_sync WHERE userId = :userId ORDER BY createdAt ASC")
    fun observePending(userId: String): Flow<List<PendingSyncEntity>>

    @Query("SELECT COUNT(*) FROM pending_sync WHERE userId = :userId")
    fun observePendingCount(userId: String): Flow<Int>

    @Query("SELECT * FROM pending_sync WHERE userId = :userId ORDER BY createdAt ASC")
    suspend fun getAllPending(userId: String): List<PendingSyncEntity>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun insert(item: PendingSyncEntity): Long

    @Query("DELETE FROM pending_sync WHERE id = :id")
    suspend fun deleteById(id: Long)

    @Query("UPDATE pending_sync SET retryCount = retryCount + 1, lastError = :error, status = 'FAILED' WHERE id = :id")
    suspend fun markFailed(id: Long, error: String)
}

@Dao
interface MountedSafRootDao {
    @Query("SELECT * FROM mounted_saf_roots ORDER BY addedAt DESC")
    fun observeRoots(): Flow<List<MountedSafRootEntity>>

    @Insert(onConflict = OnConflictStrategy.REPLACE)
    suspend fun upsert(root: MountedSafRootEntity)

    @Query("DELETE FROM mounted_saf_roots WHERE uriString = :uriString")
    suspend fun delete(uriString: String)
}
