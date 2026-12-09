package com.example.ui.components

import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.InsertDriveFile
import androidx.compose.material.icons.filled.VideoFile
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.ui.theme.MatrixAmber
import com.example.ui.theme.MatrixCyan
import com.example.ui.theme.NeonGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.log10
import kotlin.math.pow

fun formatBytes(bytes: Long): String {
    if (bytes <= 0L) return "0 B"
    val units = arrayOf("B", "KB", "MB", "GB", "TB")
    val digitGroups = (log10(bytes.toDouble()) / log10(1024.0)).toInt().coerceIn(0, units.lastIndex)
    val value = bytes / 1024.0.pow(digitGroups.toDouble())
    return String.format(Locale.US, "%.1f %s", value, units[digitGroups])
}

fun formatTimestamp(epochMs: Long): String {
    if (epochMs <= 0L) return "Unknown"
    val fmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.US)
    return fmt.format(Date(epochMs))
}

fun ManagedFile.iconAndTint(): Pair<ImageVector, Color> {
    return when (typeCategory) {
        FileTypeFilter.FOLDER -> Icons.Default.Folder to NeonGreen
        FileTypeFilter.IMAGE -> Icons.Default.Image to MatrixCyan
        FileTypeFilter.VIDEO -> Icons.Default.VideoFile to MatrixAmber
        FileTypeFilter.AUDIO -> Icons.Default.AudioFile to NeonGreen
        FileTypeFilter.ARCHIVE -> Icons.Default.FolderZip to MatrixAmber
        FileTypeFilter.APK -> Icons.Default.Android to NeonGreen
        FileTypeFilter.DOCUMENT -> {
            if (extension in ManagedFile.TEXT_EXTS) Icons.Default.Description to Color.White
            else Icons.Default.InsertDriveFile to Color(0xFFA7D7AD)
        }
        else -> Icons.Default.InsertDriveFile to Color.White
    }
}
