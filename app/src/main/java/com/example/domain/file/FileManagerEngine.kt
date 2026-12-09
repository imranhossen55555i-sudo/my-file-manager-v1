package com.example.domain.file

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.StatFs
import android.provider.OpenableColumns
import android.webkit.MimeTypeMap
import androidx.core.content.FileProvider
import androidx.documentfile.provider.DocumentFile
import com.example.domain.model.FileCategory
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.domain.model.StorageStats
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.security.MessageDigest
import java.util.Locale

class FileManagerEngine(private val context: Context) {

    val vaultRoot: File by lazy {
        File(context.filesDir, "MatrixVault").apply { mkdirs() }
    }

    val sdCardAppRoot: File? by lazy {
        val dirs = context.getExternalFilesDirs(null)
        dirs.drop(1).firstOrNull()?.let { File(it, "SDVault").apply { mkdirs() } }
            ?: dirs.firstOrNull()?.let { File(it, "ExternalVault").apply { mkdirs() } }
    }

    fun ensureDefaultDirectoryStructure() {
        listOf(
            "Internal Storage",
            "Downloads",
            "Documents",
            "Pictures",
            "Videos",
            "Music",
            "APK Files",
            "Archives",
            "Restored"
        ).forEach { name ->
            File(vaultRoot, name).mkdirs()
        }
    }

    fun resolveCategoryRoot(category: FileCategory): File {
        ensureDefaultDirectoryStructure()
        return when (category) {
            FileCategory.INTERNAL_STORAGE -> File(vaultRoot, "Internal Storage")
            FileCategory.SD_CARD -> sdCardAppRoot ?: File(vaultRoot, "Internal Storage")
            FileCategory.DOWNLOADS -> File(vaultRoot, "Downloads")
            FileCategory.DOCUMENTS -> File(vaultRoot, "Documents")
            FileCategory.PICTURES -> File(vaultRoot, "Pictures")
            FileCategory.VIDEOS -> File(vaultRoot, "Videos")
            FileCategory.MUSIC -> File(vaultRoot, "Music")
            FileCategory.APK_FILES -> File(vaultRoot, "APK Files")
            FileCategory.ARCHIVES -> File(vaultRoot, "Archives")
            else -> vaultRoot
        }.apply { mkdirs() }
    }

    suspend fun listDirectory(
        dirPath: String,
        favoritePaths: Set<String>
    ): List<ManagedFile> = withContext(Dispatchers.IO) {
        if (dirPath.startsWith("content://")) {
            return@withContext listSafDirectory(Uri.parse(dirPath), favoritePaths)
        }
        val dir = File(dirPath)
        if (!dir.exists() || !dir.isDirectory) return@withContext emptyList()
        val children = dir.listFiles() ?: return@withContext emptyList()
        children
            .map { file -> file.toManagedFile(favoritePaths.contains(file.absolutePath)) }
            .sortedWith(compareByDescending<ManagedFile> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
    }

    private fun listSafDirectory(uri: Uri, favoritePaths: Set<String>): List<ManagedFile> {
        val docDir = DocumentFile.fromTreeUri(context, uri) ?: DocumentFile.fromSingleUri(context, uri) ?: return emptyList()
        return docDir.listFiles()
            .map { doc ->
                val name = doc.name ?: "Unnamed"
                val ext = name.substringAfterLast('.', "").lowercase(Locale.US)
                ManagedFile(
                    path = doc.uri.toString(),
                    name = name,
                    parentPath = uri.toString(),
                    isDirectory = doc.isDirectory,
                    sizeBytes = doc.length(),
                    lastModifiedMs = doc.lastModified(),
                    extension = if (doc.isDirectory) "" else ext,
                    mimeType = doc.type ?: guessMimeType(ext, doc.isDirectory),
                    isFavorite = favoritePaths.contains(doc.uri.toString()),
                    isSafUri = true,
                    childCount = 0
                )
            }
            .sortedWith(compareByDescending<ManagedFile> { it.isDirectory }.thenBy { it.name.lowercase(Locale.US) })
    }

    suspend fun scanAllVaultFiles(favoritePaths: Set<String>): List<ManagedFile> = withContext(Dispatchers.IO) {
        ensureDefaultDirectoryStructure()
        val result = mutableListOf<ManagedFile>()
        val roots = listOfNotNull(vaultRoot, sdCardAppRoot)
        roots.forEach { root ->
            root.walkTopDown().forEach { f ->
                if (f != root) {
                    result.add(f.toManagedFile(favoritePaths.contains(f.absolutePath)))
                }
            }
        }
        result
    }

    suspend fun getFilesForCategory(
        category: FileCategory,
        favoritePaths: Set<String>
    ): List<ManagedFile> = withContext(Dispatchers.IO) {
        ensureDefaultDirectoryStructure()
        val all = scanAllVaultFiles(favoritePaths)
        when (category) {
            FileCategory.INTERNAL_STORAGE -> listDirectory(resolveCategoryRoot(category).absolutePath, favoritePaths)
            FileCategory.SD_CARD -> listDirectory(resolveCategoryRoot(category).absolutePath, favoritePaths)
            FileCategory.DOWNLOADS,
            FileCategory.DOCUMENTS,
            FileCategory.PICTURES,
            FileCategory.VIDEOS,
            FileCategory.MUSIC,
            FileCategory.APK_FILES,
            FileCategory.ARCHIVES -> {
                val rootList = listDirectory(resolveCategoryRoot(category).absolutePath, favoritePaths)
                val typedMatches = all.filter { file ->
                    !file.isDirectory && when (category) {
                        FileCategory.PICTURES -> file.typeCategory == FileTypeFilter.IMAGE
                        FileCategory.VIDEOS -> file.typeCategory == FileTypeFilter.VIDEO
                        FileCategory.MUSIC -> file.typeCategory == FileTypeFilter.AUDIO
                        FileCategory.APK_FILES -> file.typeCategory == FileTypeFilter.APK
                        FileCategory.ARCHIVES -> file.typeCategory == FileTypeFilter.ARCHIVE
                        FileCategory.DOCUMENTS -> file.typeCategory == FileTypeFilter.DOCUMENT
                        else -> false
                    }
                }
                (rootList + typedMatches).distinctBy { it.path }
                    .sortedWith(compareByDescending<ManagedFile> { it.isDirectory }.thenByDescending { it.lastModifiedMs })
            }
            FileCategory.RECENT_FILES -> all.filter { !it.isDirectory }.sortedByDescending { it.lastModifiedMs }.take(50)
            FileCategory.FAVOURITE -> all.filter { it.isFavorite }
            FileCategory.LARGE_FILES -> all.filter { !it.isDirectory && it.sizeBytes >= 1024L * 1024L }.sortedByDescending { it.sizeBytes }
        }
    }

    suspend fun computeStorageStats(): StorageStats = withContext(Dispatchers.IO) {
        ensureDefaultDirectoryStructure()
        val statFs = StatFs(vaultRoot.absolutePath)
        val total = statFs.totalBytes
        val free = statFs.availableBytes
        var used = 0L
        var count = 0
        vaultRoot.walkTopDown().forEach { f ->
            if (f.isFile) {
                used += f.length()
                count++
            }
        }
        StorageStats(
            totalBytes = total,
            freeBytes = free,
            vaultUsedBytes = used,
            totalFileCount = count
        )
    }

    suspend fun createFolder(parentPath: String, folderName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = sanitizeFileName(folderName)
            require(clean.isNotBlank()) { "Invalid folder name" }
            val target = File(parentPath, clean)
            if (target.exists()) throw IllegalStateException("Folder already exists")
            if (!target.mkdirs()) throw IllegalStateException("Could not create folder")
            target
        }
    }

    suspend fun createTextFile(parentPath: String, fileName: String, content: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = sanitizeFileName(fileName)
            require(clean.isNotBlank()) { "Invalid file name" }
            val target = uniqueTargetFile(File(parentPath), clean)
            target.writeText(content)
            target
        }
    }

    suspend fun renameFile(path: String, newName: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val clean = sanitizeFileName(newName)
            require(clean.isNotBlank()) { "Invalid file name" }
            val src = File(path)
            if (!src.exists()) throw IllegalStateException("File not found")
            val dest = File(src.parentFile, clean)
            if (dest.exists()) throw IllegalStateException("A file with that name already exists")
            if (!src.renameTo(dest)) throw IllegalStateException("Rename failed")
            dest
        }
    }

    suspend fun deletePaths(paths: List<String>): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            var count = 0
            paths.forEach { p ->
                if (p.startsWith("content://")) {
                    val doc = DocumentFile.fromSingleUri(context, Uri.parse(p))
                    if (doc?.delete() == true) count++
                } else {
                    val f = File(p)
                    if (f.exists() && f.deleteRecursively()) count++
                }
            }
            count
        }
    }

    suspend fun copyOrMovePaths(paths: List<String>, targetDirPath: String, move: Boolean): Result<Int> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(targetDirPath)
            if (!destDir.exists() || !destDir.isDirectory) throw IllegalStateException("Destination is not a folder")
            var count = 0
            paths.forEach { srcPath ->
                val src = File(srcPath)
                if (!src.exists()) return@forEach
                if (src.isDirectory && destDir.canonicalPath.startsWith(src.canonicalPath)) {
                    throw IllegalStateException("Cannot copy/move a folder into itself")
                }
                val target = uniqueTargetFile(destDir, src.name)
                if (move) {
                    if (!src.renameTo(target)) {
                        src.copyRecursively(target, overwrite = false)
                        src.deleteRecursively()
                    }
                } else {
                    src.copyRecursively(target, overwrite = false)
                }
                count++
            }
            count
        }
    }

    suspend fun importContentUri(uri: Uri, targetDirPath: String): Result<File> = withContext(Dispatchers.IO) {
        runCatching {
            val destDir = File(targetDirPath).apply { mkdirs() }
            val displayName = resolveUriDisplayName(uri) ?: "imported_${System.currentTimeMillis()}"
            val target = uniqueTargetFile(destDir, sanitizeFileName(displayName))
            context.contentResolver.openInputStream(uri)?.use { input ->
                target.outputStream().use { output ->
                    input.copyTo(output)
                }
            } ?: throw IllegalStateException("Unable to read selected file")
            target
        }
    }

    suspend fun computeSha256(path: String): String = withContext(Dispatchers.IO) {
        runCatching {
            val file = File(path)
            if (!file.exists() || file.isDirectory) return@runCatching ""
            val digest = MessageDigest.getInstance("SHA-256")
            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    digest.update(buffer, 0, read)
                }
            }
            digest.digest().joinToString("") { "%02x".format(it) }
        }.getOrDefault("")
    }

    fun buildShareIntent(file: ManagedFile): Intent? {
        if (file.isDirectory) return null
        val uri: Uri = if (file.isSafUri) {
            Uri.parse(file.path)
        } else {
            val f = File(file.path)
            if (!f.exists()) return null
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", f)
        }
        return Intent(Intent.ACTION_SEND).apply {
            type = file.mimeType.ifBlank { "*/*" }
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
    }

    fun resolveUriDisplayName(uri: Uri): String? {
        if (uri.scheme == "file") return uri.lastPathSegment
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) {
                val idx = cursor.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (idx >= 0) return cursor.getString(idx)
            }
        }
        return uri.lastPathSegment
    }

    private fun File.toManagedFile(isFav: Boolean): ManagedFile {
        val ext = if (isDirectory) "" else name.substringAfterLast('.', "").lowercase(Locale.US)
        val count = if (isDirectory) (listFiles()?.size ?: 0) else 0
        return ManagedFile(
            path = absolutePath,
            name = name,
            parentPath = parent ?: "",
            isDirectory = isDirectory,
            sizeBytes = if (isDirectory) 0L else length(),
            lastModifiedMs = lastModified(),
            extension = ext,
            mimeType = guessMimeType(ext, isDirectory),
            isFavorite = isFav,
            isSafUri = false,
            childCount = count
        )
    }

    private fun guessMimeType(ext: String, isDir: Boolean): String {
        if (isDir) return "inode/directory"
        if (ext.isBlank()) return "application/octet-stream"
        return MimeTypeMap.getSingleton().getMimeTypeFromExtension(ext) ?: when (ext) {
            "apk" -> "application/vnd.android.package-archive"
            "7z" -> "application/x-7z-compressed"
            "rar" -> "application/vnd.rar"
            "iso" -> "application/x-iso9660-image"
            "xz" -> "application/x-xz"
            "bz2" -> "application/x-bzip2"
            else -> "application/octet-stream"
        }
    }

    private fun sanitizeFileName(raw: String): String {
        return raw.trim().replace(Regex("[/\\\\:*?\"<>|]"), "_")
    }

    private fun uniqueTargetFile(dir: File, name: String): File {
        var candidate = File(dir, name)
        if (!candidate.exists()) return candidate
        val dot = name.lastIndexOf('.')
        val base = if (dot > 0) name.substring(0, dot) else name
        val ext = if (dot > 0) name.substring(dot) else ""
        var index = 1
        while (candidate.exists()) {
            candidate = File(dir, "${base}_($index)$ext")
            index++
        }
        return candidate
    }
}
