package com.example.domain.model

enum class FileCategory(val title: String) {
    INTERNAL_STORAGE("Internal Storage"),
    SD_CARD("SD Card"),
    DOWNLOADS("Downloads"),
    DOCUMENTS("Documents"),
    PICTURES("Pictures"),
    VIDEOS("Videos"),
    MUSIC("Music"),
    APK_FILES("APK Files"),
    ARCHIVES("Archives"),
    RECENT_FILES("Recent Files"),
    FAVOURITE("Favourite"),
    LARGE_FILES("Large Files")
}

enum class FileTypeFilter(val label: String) {
    ALL("All"),
    FOLDER("Folders"),
    IMAGE("Images"),
    VIDEO("Videos"),
    AUDIO("Audio"),
    DOCUMENT("Docs/Text"),
    ARCHIVE("Archives"),
    APK("APK")
}

enum class SizeFilter(val label: String) {
    ANY("Any Size"),
    SMALL("< 1 MB"),
    MEDIUM("1 - 20 MB"),
    LARGE("> 20 MB")
}

enum class ClipboardMode {
    COPY,
    CUT
}

data class ClipboardState(
    val mode: ClipboardMode,
    val paths: List<String>
)

data class ManagedFile(
    val path: String,
    val name: String,
    val parentPath: String,
    val isDirectory: Boolean,
    val sizeBytes: Long,
    val lastModifiedMs: Long,
    val extension: String,
    val mimeType: String,
    val isFavorite: Boolean = false,
    val isSafUri: Boolean = false,
    val childCount: Int = 0
) {
    val typeCategory: FileTypeFilter
        get() = when {
            isDirectory -> FileTypeFilter.FOLDER
            extension in IMAGE_EXTS -> FileTypeFilter.IMAGE
            extension in VIDEO_EXTS -> FileTypeFilter.VIDEO
            extension in AUDIO_EXTS -> FileTypeFilter.AUDIO
            extension in ARCHIVE_EXTS -> FileTypeFilter.ARCHIVE
            extension == "apk" -> FileTypeFilter.APK
            else -> FileTypeFilter.DOCUMENT
        }

    companion object {
        val IMAGE_EXTS = setOf("jpg", "jpeg", "png", "webp", "gif", "bmp", "heic")
        val VIDEO_EXTS = setOf("mp4", "mkv", "webm", "3gp", "mov", "avi")
        val AUDIO_EXTS = setOf("mp3", "wav", "aac", "ogg", "flac", "m4a")
        val ARCHIVE_EXTS = setOf("zip", "rar", "7z", "tar", "gz", "tgz", "bz2", "tbz2", "xz", "txz", "iso")
        val TEXT_EXTS = setOf("txt", "md", "json", "xml", "kt", "java", "js", "ts", "py", "sql", "csv", "log", "sh", "yaml", "yml", "html", "css", "ini", "conf")
    }
}

data class StorageStats(
    val totalBytes: Long = 0L,
    val freeBytes: Long = 0L,
    val vaultUsedBytes: Long = 0L,
    val totalFileCount: Int = 0
)

data class CategorySummary(
    val category: FileCategory,
    val count: Int,
    val sizeBytes: Long
)
