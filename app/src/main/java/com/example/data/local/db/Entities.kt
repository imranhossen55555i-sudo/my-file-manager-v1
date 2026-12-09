package com.example.data.local.db

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "file_metadata")
data class FileMetadataEntity(
    @PrimaryKey val filePath: String,
    val userId: String,
    val remoteId: String? = null,
    val fileName: String,
    val parentPath: String,
    val mimeType: String,
    val sizeBytes: Long,
    val isDirectory: Boolean,
    val checksumSha256: String = "",
    val modifiedAt: Long,
    val syncedAt: Long = 0L,
    val isDeleted: Boolean = false
)

@Entity(tableName = "favorites")
data class FavoriteEntity(
    @PrimaryKey val filePath: String,
    val userId: String,
    val fileName: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val addedAt: Long = System.currentTimeMillis(),
    val synced: Boolean = false
)

@Entity(tableName = "backup_history")
data class BackupRecordEntity(
    @PrimaryKey val id: String,
    val userId: String,
    val backupName: String,
    val archiveFormat: String,
    val sizeBytes: Long,
    val fileCount: Int,
    val s3ObjectKey: String = "",
    val status: String, // COMPLETED, PENDING_UPLOAD, FAILED
    val backupType: String, // MANUAL, DAILY, WEEKLY
    val encrypted: Boolean = true,
    val localSnapshotPath: String = "",
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "pending_sync")
data class PendingSyncEntity(
    @PrimaryKey(autoGenerate = true) val id: Long = 0L,
    val userId: String,
    val actionType: String, // UPLOAD_META, DELETE_META, FAVORITE_ADD, FAVORITE_REMOVE, BACKUP_UPLOAD, SETTINGS_SYNC
    val filePath: String,
    val payloadJson: String,
    val retryCount: Int = 0,
    val lastError: String? = null,
    val status: String = "PENDING", // PENDING, IN_PROGRESS, FAILED
    val createdAt: Long = System.currentTimeMillis()
)

@Entity(tableName = "mounted_saf_roots")
data class MountedSafRootEntity(
    @PrimaryKey val uriString: String,
    val displayName: String,
    val rootType: String, // SD_CARD, INTERNAL_FOLDER, DOWNLOADS
    val addedAt: Long = System.currentTimeMillis()
)
