package com.example.data.repository

import android.net.Uri
import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.FavoriteEntity
import com.example.data.local.db.FileMetadataEntity
import com.example.data.local.db.MountedSafRootEntity
import com.example.data.local.db.PendingSyncEntity
import com.example.data.remote.ApiClient
import com.example.data.remote.FavoriteDto
import com.example.data.remote.FileMetadataDto
import com.example.data.remote.FileMetadataSyncRequest
import com.example.domain.file.FileManagerEngine
import com.example.domain.model.CategorySummary
import com.example.domain.model.FileCategory
import com.example.domain.model.ManagedFile
import com.example.domain.model.StorageStats
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONObject
import java.io.File

class FileRepository(
    private val db: AppDatabase,
    private val engine: FileManagerEngine,
    private val tokenStore: EncryptedTokenStore,
    private val settingsStore: SettingsDataStore,
    private val apiClient: ApiClient
) {
    private val fileMetaDao = db.fileMetadataDao()
    private val favoriteDao = db.favoriteDao()
    private val pendingSyncDao = db.pendingSyncDao()
    private val safRootDao = db.mountedSafRootDao()

    fun observeMountedSafRoots(): Flow<List<MountedSafRootEntity>> = safRootDao.observeRoots()

    suspend fun saveSafRoot(uri: Uri, displayName: String, rootType: String) {
        safRootDao.upsert(
            MountedSafRootEntity(
                uriString = uri.toString(),
                displayName = displayName,
                rootType = rootType
            )
        )
    }

    suspend fun removeSafRoot(uriString: String) {
        safRootDao.delete(uriString)
    }

    suspend fun observeFavoritePaths(): Flow<Set<String>> {
        val userId = tokenStore.currentSession().userId.ifBlank { "local" }
        return favoriteDao.observeFavorites(userId).map { list -> list.map { it.filePath }.toSet() }
    }

    suspend fun listDirectory(path: String): List<ManagedFile> {
        val favs = currentFavoriteSet()
        val files = engine.listDirectory(path, favs)
        cacheMetadataLocally(files)
        return files
    }

    suspend fun getFilesForCategory(category: FileCategory): List<ManagedFile> {
        val favs = currentFavoriteSet()
        if (category == FileCategory.FAVOURITE) {
            val userId = tokenStore.currentSession().userId.ifBlank { "local" }
            val favEntities = favoriteDao.observeFavorites(userId).first()
            return favEntities.mapNotNull { entity ->
                val f = File(entity.filePath)
                if (f.exists()) {
                    ManagedFile(
                        path = f.absolutePath,
                        name = f.name,
                        parentPath = f.parent.orEmpty(),
                        isDirectory = f.isDirectory,
                        sizeBytes = if (f.isDirectory) 0L else f.length(),
                        lastModifiedMs = f.lastModified(),
                        extension = f.extension.lowercase(),
                        mimeType = "*/*",
                        isFavorite = true
                    )
                } else null
            }
        }
        val files = engine.getFilesForCategory(category, favs)
        cacheMetadataLocally(files)
        return files
    }

    suspend fun getAllFiles(): List<ManagedFile> {
        val favs = currentFavoriteSet()
        return engine.scanAllVaultFiles(favs)
    }

    suspend fun getDashboardSummaries(): Pair<StorageStats, List<CategorySummary>> {
        val stats = engine.computeStorageStats()
        val favs = currentFavoriteSet()
        val summaries = FileCategory.entries.map { cat ->
            val items = when (cat) {
                FileCategory.FAVOURITE -> favs.size to 0L
                else -> {
                    val list = engine.getFilesForCategory(cat, favs)
                    val totalSize = list.filter { !it.isDirectory }.sumOf { it.sizeBytes }
                    list.size to totalSize
                }
            }
            CategorySummary(cat, items.first, items.second)
        }
        return stats to summaries
    }

    suspend fun toggleFavorite(file: ManagedFile): Boolean {
        val userId = tokenStore.currentSession().userId.ifBlank { "local" }
        val exists = favoriteDao.isFavorite(file.path, userId)
        if (exists) {
            favoriteDao.remove(file.path, userId)
            enqueueOrPushFavoriteRemove(userId, file.path)
            return false
        } else {
            favoriteDao.upsert(
                FavoriteEntity(
                    filePath = file.path,
                    userId = userId,
                    fileName = file.name,
                    isDirectory = file.isDirectory,
                    sizeBytes = file.sizeBytes
                )
            )
            enqueueOrPushFavoriteAdd(userId, file)
            return true
        }
    }

    suspend fun createFolder(parentPath: String, name: String): Result<File> {
        val res = engine.createFolder(parentPath, name)
        res.onSuccess { folder ->
            val userId = tokenStore.currentSession().userId.ifBlank { "local" }
            queueMetaSync(
                userId = userId,
                filePath = folder.absolutePath,
                fileName = folder.name,
                parentPath = parentPath,
                mimeType = "inode/directory",
                sizeBytes = 0L,
                isDirectory = true,
                modifiedAt = folder.lastModified()
            )
        }
        return res
    }

    suspend fun createTextFile(parentPath: String, name: String, content: String): Result<File> {
        val res = engine.createTextFile(parentPath, name, content)
        res.onSuccess { file ->
            val userId = tokenStore.currentSession().userId.ifBlank { "local" }
            queueMetaSync(
                userId = userId,
                filePath = file.absolutePath,
                fileName = file.name,
                parentPath = parentPath,
                mimeType = "text/plain",
                sizeBytes = file.length(),
                isDirectory = false,
                modifiedAt = file.lastModified()
            )
        }
        return res
    }

    suspend fun renameFile(path: String, newName: String): Result<File> {
        val res = engine.renameFile(path, newName)
        res.onSuccess { updated ->
            val userId = tokenStore.currentSession().userId.ifBlank { "local" }
            fileMetaDao.deleteByPath(path, userId)
            queueMetaSync(
                userId = userId,
                filePath = updated.absolutePath,
                fileName = updated.name,
                parentPath = updated.parent.orEmpty(),
                mimeType = if (updated.isDirectory) "inode/directory" else "application/octet-stream",
                sizeBytes = if (updated.isDirectory) 0L else updated.length(),
                isDirectory = updated.isDirectory,
                modifiedAt = updated.lastModified()
            )
        }
        return res
    }

    suspend fun deleteFiles(paths: List<String>): Result<Int> {
        val res = engine.deletePaths(paths)
        res.onSuccess {
            val userId = tokenStore.currentSession().userId.ifBlank { "local" }
            paths.forEach { p ->
                fileMetaDao.markDeleted(p, userId)
                favoriteDao.remove(p, userId)
                pendingSyncDao.insert(
                    PendingSyncEntity(
                        userId = userId,
                        actionType = "DELETE_META",
                        filePath = p,
                        payloadJson = JSONObject().put("file_path", p).toString()
                    )
                )
            }
        }
        return res
    }

    suspend fun copyOrMove(paths: List<String>, destinationPath: String, move: Boolean): Result<Int> {
        return engine.copyOrMovePaths(paths, destinationPath, move)
    }

    suspend fun importUri(uri: Uri, targetDirPath: String): Result<File> {
        val res = engine.importContentUri(uri, targetDirPath)
        res.onSuccess { imported ->
            val userId = tokenStore.currentSession().userId.ifBlank { "local" }
            queueMetaSync(
                userId = userId,
                filePath = imported.absolutePath,
                fileName = imported.name,
                parentPath = imported.parent.orEmpty(),
                mimeType = "application/octet-stream",
                sizeBytes = imported.length(),
                isDirectory = false,
                modifiedAt = imported.lastModified()
            )
        }
        return res
    }

    suspend fun computeChecksum(path: String): String = engine.computeSha256(path)

    fun resolveCategoryRootPath(category: FileCategory): String = engine.resolveCategoryRoot(category).absolutePath

    fun buildShareIntent(file: ManagedFile) = engine.buildShareIntent(file)

    private suspend fun currentFavoriteSet(): Set<String> {
        val userId = tokenStore.currentSession().userId.ifBlank { "local" }
        return favoriteDao.observeFavorites(userId).first().map { it.filePath }.toSet()
    }

    private suspend fun cacheMetadataLocally(files: List<ManagedFile>) {
        val userId = tokenStore.currentSession().userId.ifBlank { "local" }
        val entities = files.map { f ->
            FileMetadataEntity(
                filePath = f.path,
                userId = userId,
                fileName = f.name,
                parentPath = f.parentPath,
                mimeType = f.mimeType,
                sizeBytes = f.sizeBytes,
                isDirectory = f.isDirectory,
                modifiedAt = f.lastModifiedMs
            )
        }
        fileMetaDao.upsertAll(entities)
    }

    private suspend fun queueMetaSync(
        userId: String,
        filePath: String,
        fileName: String,
        parentPath: String,
        mimeType: String,
        sizeBytes: Long,
        isDirectory: Boolean,
        modifiedAt: Long
    ) {
        val dto = FileMetadataDto(
            filePath = filePath,
            fileName = fileName,
            parentPath = parentPath,
            mimeType = mimeType,
            sizeBytes = sizeBytes,
            isDirectory = isDirectory,
            modifiedAt = modifiedAt
        )
        val pushed = pushSingleMetaIfOnline(dto)
        if (!pushed) {
            val payload = JSONObject()
                .put("file_path", filePath)
                .put("file_name", fileName)
                .put("parent_path", parentPath)
                .put("mime_type", mimeType)
                .put("size_bytes", sizeBytes)
                .put("is_directory", isDirectory)
                .put("modified_at", modifiedAt)
                .toString()
            pendingSyncDao.insert(
                PendingSyncEntity(
                    userId = userId,
                    actionType = "UPLOAD_META",
                    filePath = filePath,
                    payloadJson = payload
                )
            )
        }
    }

    private suspend fun pushSingleMetaIfOnline(dto: FileMetadataDto): Boolean {
        val session = tokenStore.currentSession()
        if (!session.isAuthenticated) return false
        return runCatching {
            val deviceId = settingsStore.getOrCreateDeviceId()
            val url = settingsStore.preferencesFlow.first().serverBaseUrl
            val resp = apiClient.getService(url).syncFileMetadata(
                FileMetadataSyncRequest(deviceId = deviceId, files = listOf(dto))
            )
            resp.isSuccessful
        }.getOrDefault(false)
    }

    private suspend fun enqueueOrPushFavoriteAdd(userId: String, file: ManagedFile) {
        val session = tokenStore.currentSession()
        val pushed = if (session.isAuthenticated) {
            runCatching {
                val url = settingsStore.preferencesFlow.first().serverBaseUrl
                apiClient.getService(url).addFavorite(
                    FavoriteDto(file.path, file.name, file.isDirectory, file.sizeBytes)
                ).isSuccessful
            }.getOrDefault(false)
        } else false

        if (!pushed) {
            val payload = JSONObject()
                .put("file_path", file.path)
                .put("file_name", file.name)
                .put("is_directory", file.isDirectory)
                .put("size_bytes", file.sizeBytes)
                .toString()
            pendingSyncDao.insert(
                PendingSyncEntity(
                    userId = userId,
                    actionType = "FAVORITE_ADD",
                    filePath = file.path,
                    payloadJson = payload
                )
            )
        }
    }

    private suspend fun enqueueOrPushFavoriteRemove(userId: String, filePath: String) {
        val session = tokenStore.currentSession()
        val pushed = if (session.isAuthenticated) {
            runCatching {
                val url = settingsStore.preferencesFlow.first().serverBaseUrl
                apiClient.getService(url).removeFavorite(filePath).isSuccessful
            }.getOrDefault(false)
        } else false

        if (!pushed) {
            pendingSyncDao.insert(
                PendingSyncEntity(
                    userId = userId,
                    actionType = "FAVORITE_REMOVE",
                    filePath = filePath,
                    payloadJson = JSONObject().put("file_path", filePath).toString()
                )
            )
        }
    }
}
