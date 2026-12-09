package com.example.data.repository

import android.content.Context
import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.BackupRecordEntity
import com.example.data.local.db.PendingSyncEntity
import com.example.data.remote.ApiClient
import com.example.data.remote.AppSettingsDto
import com.example.data.remote.FavoriteDto
import com.example.data.remote.FileMetadataDto
import com.example.data.remote.FileMetadataSyncRequest
import com.example.domain.archive.ArchiveCompressionLevel
import com.example.domain.archive.ArchiveCreateRequest
import com.example.domain.archive.ArchiveCreationFormat
import com.example.domain.archive.ArchiveEngine
import com.example.domain.file.FileManagerEngine
import com.example.domain.model.FileCategory
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.asRequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import org.json.JSONObject
import java.io.File
import java.util.UUID

class BackupRepository(
    private val context: Context,
    private val db: AppDatabase,
    private val fileEngine: FileManagerEngine,
    private val archiveEngine: ArchiveEngine,
    private val tokenStore: EncryptedTokenStore,
    private val settingsStore: SettingsDataStore,
    private val apiClient: ApiClient
) {
    private val backupDao = db.backupRecordDao()
    private val pendingSyncDao = db.pendingSyncDao()

    suspend fun observeBackups(): Flow<List<BackupRecordEntity>> {
        val userId = tokenStore.currentSession().userId.ifBlank { "local" }
        return backupDao.observeBackups(userId)
    }

    suspend fun observePendingCount(): Flow<Int> {
        val userId = tokenStore.currentSession().userId.ifBlank { "local" }
        return pendingSyncDao.observePendingCount(userId)
    }

    suspend fun refreshBackupHistory(): Result<Unit> {
        val session = tokenStore.currentSession()
        if (!session.isAuthenticated) return Result.failure(Exception("Not authenticated"))
        return try {
            val url = settingsStore.preferencesFlow.first().serverBaseUrl
            val resp = apiClient.getService(url).getBackupHistory()
            if (resp.isSuccessful && resp.body() != null) {
                val entities = resp.body()!!.backups.map { dto ->
                    BackupRecordEntity(
                        id = dto.id,
                        userId = session.userId,
                        backupName = dto.backupName,
                        archiveFormat = dto.archiveFormat,
                        sizeBytes = dto.sizeBytes,
                        fileCount = dto.fileCount,
                        s3ObjectKey = dto.s3ObjectKey,
                        status = dto.status,
                        backupType = dto.backupType,
                        encrypted = dto.encrypted,
                        createdAt = dto.createdAtMs ?: System.currentTimeMillis()
                    )
                }
                backupDao.upsertAll(entities)
                Result.success(Unit)
            } else {
                Result.failure(Exception(apiClient.parseError(resp.errorBody()?.string())))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun createAndUploadBackup(
        sourcePaths: List<String>,
        backupName: String,
        backupType: String = "MANUAL",
        encryptArchive: Boolean = true
    ): Result<BackupRecordEntity> = withContext(Dispatchers.IO) {
        val session = tokenStore.currentSession()
        val userId = session.userId.ifBlank { "local" }

        val effectiveSources = sourcePaths.ifEmpty {
            listOf(
                FileCategory.DOCUMENTS,
                FileCategory.DOWNLOADS,
                FileCategory.PICTURES,
                FileCategory.MUSIC,
                FileCategory.VIDEOS,
                FileCategory.APK_FILES,
                FileCategory.INTERNAL_STORAGE
            ).map { fileEngine.resolveCategoryRoot(it).absolutePath }
        }

        val snapshotDir = File(context.filesDir, "backup_staging").apply { mkdirs() }
        val cleanName = backupName.trim().ifBlank { "vault_backup_${System.currentTimeMillis() % 100000}" }
        val archiveRes = archiveEngine.createArchive(
            ArchiveCreateRequest(
                sourcePaths = effectiveSources,
                archiveName = cleanName,
                format = ArchiveCreationFormat.ZIP,
                compressionLevel = ArchiveCompressionLevel.NORMAL,
                password = "",
                destinationDir = snapshotDir,
                splitEnabled = false,
                splitSizeMb = 50
            )
        )

        val archiveFile = archiveRes.getOrElse { return@withContext Result.failure(it) }
        val fileCount = effectiveSources.sumOf { p ->
            val f = File(p)
            if (f.isDirectory) f.walkTopDown().count { it.isFile } else if (f.exists()) 1 else 0
        }.coerceAtLeast(1)

        val localId = UUID.randomUUID().toString()
        val pendingEntity = BackupRecordEntity(
            id = localId,
            userId = userId,
            backupName = cleanName,
            archiveFormat = "zip",
            sizeBytes = archiveFile.length(),
            fileCount = fileCount,
            status = "PENDING_UPLOAD",
            backupType = backupType,
            encrypted = encryptArchive,
            localSnapshotPath = archiveFile.absolutePath
        )

        if (session.isAuthenticated) {
            val uploaded = uploadBackupArchive(archiveFile, cleanName, fileCount, backupType, encryptArchive)
            if (uploaded.isSuccess) {
                val dto = uploaded.getOrThrow()
                val syncedEntity = pendingEntity.copy(
                    id = dto.id,
                    s3ObjectKey = dto.s3ObjectKey,
                    status = dto.status,
                    sizeBytes = if (dto.sizeBytes > 0) dto.sizeBytes else archiveFile.length()
                )
                backupDao.upsert(syncedEntity)
                settingsStore.updateLastSyncTime(System.currentTimeMillis())
                return@withContext Result.success(syncedEntity)
            }
        }

        // Offline or server temporarily unreachable -> save locally and enqueue for automatic upload
        backupDao.upsert(pendingEntity)
        val payload = JSONObject()
            .put("local_id", localId)
            .put("backup_name", cleanName)
            .put("file_count", fileCount)
            .put("backup_type", backupType)
            .put("encrypted", encryptArchive)
            .toString()
        pendingSyncDao.insert(
            PendingSyncEntity(
                userId = userId,
                actionType = "BACKUP_UPLOAD",
                filePath = archiveFile.absolutePath,
                payloadJson = payload
            )
        )
        Result.success(pendingEntity)
    }

    private suspend fun uploadBackupArchive(
        archiveFile: File,
        backupName: String,
        fileCount: Int,
        backupType: String,
        encrypted: Boolean
    ) = runCatching {
        val url = settingsStore.preferencesFlow.first().serverBaseUrl
        val part = MultipartBody.Part.createFormData(
            "file",
            archiveFile.name,
            archiveFile.asRequestBody("application/zip".toMediaType())
        )
        val textPlain = "text/plain".toMediaType()
        val resp = apiClient.getService(url).uploadBackup(
            file = part,
            backupName = backupName.toRequestBody(textPlain),
            archiveFormat = "zip".toRequestBody(textPlain),
            fileCount = fileCount.toString().toRequestBody(textPlain),
            backupType = backupType.toRequestBody(textPlain),
            encrypted = encrypted.toString().toRequestBody(textPlain)
        )
        if (resp.isSuccessful && resp.body() != null) {
            resp.body()!!
        } else {
            throw Exception(apiClient.parseError(resp.errorBody()?.string()))
        }
    }

    suspend fun restoreBackup(record: BackupRecordEntity): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val localFile = record.localSnapshotPath.takeIf { it.isNotBlank() }?.let { File(it) }
            val archiveToExtract: File = if (localFile != null && localFile.exists()) {
                localFile
            } else {
                val url = settingsStore.preferencesFlow.first().serverBaseUrl
                val resp = apiClient.getService(url).downloadBackup(record.id)
                if (!resp.isSuccessful || resp.body() == null) {
                    throw Exception("Failed to download backup from cloud (HTTP ${resp.code()})")
                }
                val temp = File(context.cacheDir, "restore_${record.id}.zip")
                resp.body()!!.byteStream().use { input ->
                    temp.outputStream().use { output -> input.copyTo(output) }
                }
                temp
            }

            val destDir = File(
                fileEngine.vaultRoot,
                "Restored/${record.backupName}_${System.currentTimeMillis() % 10000}"
            )
            archiveEngine.extractArchive(archiveToExtract, destDir).getOrThrow()
        }
    }

    suspend fun deleteBackup(record: BackupRecordEntity): Result<Unit> {
        val session = tokenStore.currentSession()
        if (session.isAuthenticated && record.status != "PENDING_UPLOAD") {
            runCatching {
                val url = settingsStore.preferencesFlow.first().serverBaseUrl
                apiClient.getService(url).deleteBackup(record.id)
            }
        }
        if (record.localSnapshotPath.isNotBlank()) {
            runCatching { File(record.localSnapshotPath).delete() }
        }
        backupDao.deleteById(record.id, session.userId.ifBlank { "local" })
        return Result.success(Unit)
    }

    suspend fun flushPendingSyncQueue(): Int {
        val session = tokenStore.currentSession()
        if (!session.isAuthenticated) return 0
        val prefs = settingsStore.preferencesFlow.first()
        val service = apiClient.getService(prefs.serverBaseUrl)
        val deviceId = settingsStore.getOrCreateDeviceId()
        val queue = pendingSyncDao.getAllPending(session.userId)
        var syncedCount = 0

        for (item in queue) {
            val ok = runCatching {
                val json = JSONObject(item.payloadJson)
                when (item.actionType) {
                    "UPLOAD_META" -> {
                        val dto = FileMetadataDto(
                            filePath = json.getString("file_path"),
                            fileName = json.getString("file_name"),
                            parentPath = json.optString("parent_path", ""),
                            mimeType = json.optString("mime_type", "application/octet-stream"),
                            sizeBytes = json.optLong("size_bytes", 0L),
                            isDirectory = json.optBoolean("is_directory", false),
                            modifiedAt = json.optLong("modified_at", System.currentTimeMillis())
                        )
                        service.syncFileMetadata(FileMetadataSyncRequest(deviceId, listOf(dto))).isSuccessful
                    }
                    "DELETE_META" -> {
                        service.deleteFileMetadata(json.getString("file_path")).isSuccessful
                    }
                    "FAVORITE_ADD" -> {
                        val dto = FavoriteDto(
                            filePath = json.getString("file_path"),
                            fileName = json.getString("file_name"),
                            isDirectory = json.optBoolean("is_directory", false),
                            sizeBytes = json.optLong("size_bytes", 0L)
                        )
                        service.addFavorite(dto).isSuccessful
                    }
                    "FAVORITE_REMOVE" -> {
                        service.removeFavorite(json.getString("file_path")).isSuccessful
                    }
                    "BACKUP_UPLOAD" -> {
                        val file = File(item.filePath)
                        if (!file.exists()) true else {
                            val res = uploadBackupArchive(
                                archiveFile = file,
                                backupName = json.optString("backup_name", file.nameWithoutExtension),
                                fileCount = json.optInt("file_count", 1),
                                backupType = json.optString("backup_type", "MANUAL"),
                                encrypted = json.optBoolean("encrypted", true)
                            )
                            res.onSuccess { dto ->
                                val localId = json.optString("local_id")
                                if (localId.isNotBlank()) backupDao.deleteById(localId, session.userId)
                                backupDao.upsert(
                                    BackupRecordEntity(
                                        id = dto.id,
                                        userId = session.userId,
                                        backupName = dto.backupName,
                                        archiveFormat = dto.archiveFormat,
                                        sizeBytes = dto.sizeBytes,
                                        fileCount = dto.fileCount,
                                        s3ObjectKey = dto.s3ObjectKey,
                                        status = dto.status,
                                        backupType = dto.backupType,
                                        encrypted = dto.encrypted,
                                        localSnapshotPath = file.absolutePath
                                    )
                                )
                            }.isSuccess
                        }
                    }
                    "SETTINGS_SYNC" -> {
                        service.updateSettings(
                            AppSettingsDto(
                                darkTheme = prefs.darkTheme,
                                matrixAnimationEnabled = prefs.matrixAnimationEnabled,
                                animationSpeed = prefs.animationSpeed,
                                animationBrightness = prefs.animationBrightness,
                                autoBackupFrequency = prefs.autoBackupFrequency.name,
                                autoSyncEnabled = prefs.autoSyncEnabled
                            )
                        ).isSuccessful
                    }
                    else -> true
                }
            }.getOrElse { err ->
                pendingSyncDao.markFailed(item.id, err.localizedMessage ?: "Sync error")
                false
            }

            if (ok) {
                pendingSyncDao.deleteById(item.id)
                syncedCount++
            }
        }
        if (syncedCount > 0) {
            settingsStore.updateLastSyncTime(System.currentTimeMillis())
        }
        return syncedCount
    }
}
