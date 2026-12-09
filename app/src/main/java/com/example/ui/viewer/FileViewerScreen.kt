package com.example.ui.viewer

import android.content.pm.PackageManager
import android.media.MediaPlayer
import android.net.Uri
import android.os.Build
import android.widget.Toast
import android.widget.VideoView
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Replay
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Security
import androidx.compose.material.icons.filled.ZoomOutMap
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.graphics.drawable.toBitmap
import coil.compose.AsyncImage
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixTextField
import com.example.ui.components.formatBytes
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen
import kotlinx.coroutines.delay
import java.io.File
import java.util.Locale

@Composable
fun FileViewerScreen(
    filePath: String,
    onBack: () -> Unit
) {
    val file = remember(filePath) { File(filePath) }
    val ext = remember(filePath) { file.extension.lowercase(Locale.US) }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .windowInsetsPadding(WindowInsets.safeDrawing)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MatrixSurface)
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NeonGreen)
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = NeonGreen,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = "${ext.uppercase()} • ${formatBytes(file.length())}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        when {
            ext in ManagedFile.IMAGE_EXTS -> ImageViewerPane(filePath)
            ext in ManagedFile.AUDIO_EXTS -> AudioPlayerPane(file)
            ext in ManagedFile.VIDEO_EXTS -> VideoPlayerPane(file)
            ext == "apk" -> ApkInfoViewerPane(file)
            else -> TextViewerPane(file)
        }
    }
}

@Composable
private fun ImageViewerPane(filePath: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offset by remember { mutableStateOf(Offset.Zero) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(MatrixBlack)
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scale = (scale * zoom).coerceIn(1f, 5f)
                    offset = if (scale > 1f) offset + pan else Offset.Zero
                }
            },
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = if (filePath.startsWith("content://")) Uri.parse(filePath) else File(filePath),
            contentDescription = "Image Preview",
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )

        IconButton(
            onClick = { scale = 1f; offset = Offset.Zero },
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
                .background(MatrixSurface.copy(alpha = 0.85f), CircleShape)
                .border(1.dp, NeonGreen, CircleShape)
        ) {
            Icon(Icons.Default.ZoomOutMap, contentDescription = "Reset Zoom", tint = NeonGreen)
        }
    }
}

@Composable
private fun TextViewerPane(file: File) {
    val context = LocalContext.current
    var lines by remember(file.absolutePath) { mutableStateOf<List<String>>(emptyList()) }
    var isEditing by remember { mutableStateOf(false) }
    var editableText by remember { mutableStateOf("") }
    var searchTerm by remember { mutableStateOf("") }

    LaunchedEffect(file.absolutePath) {
        val text = runCatching {
            if (file.length() > 1_500_000L) {
                file.inputStream().bufferedReader().use { reader ->
                    CharArray(100_000).let { buf ->
                        val n = reader.read(buf)
                        if (n > 0) String(buf, 0, n) + "\n\n... [TRUNCATED AT 100KB]" else ""
                    }
                }
            } else {
                file.readText()
            }
        }.getOrElse { "Unable to render binary file as text: ${it.message}" }
        editableText = text
        lines = text.lines()
    }

    Column(modifier = Modifier.fillMaxSize().padding(12.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatrixTextField(
                value = searchTerm,
                onValueChange = { searchTerm = it },
                label = "Find in file",
                modifier = Modifier.weight(1f)
            )
            MatrixOutlinedButton(
                text = if (isEditing) "Save" else "Edit",
                icon = if (isEditing) Icons.Default.Save else Icons.Default.Edit,
                onClick = {
                    if (isEditing) {
                        runCatching {
                            file.writeText(editableText)
                            lines = editableText.lines()
                            Toast.makeText(context, "File saved", Toast.LENGTH_SHORT).show()
                        }
                    }
                    isEditing = !isEditing
                }
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        if (isEditing) {
            MatrixTextField(
                value = editableText,
                onValueChange = { editableText = it },
                label = "Terminal Editor",
                singleLine = false,
                modifier = Modifier.weight(1f)
            )
        } else {
            Surface(
                color = MatrixSurface,
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .border(1.dp, NeonGreen.copy(alpha = 0.45f), RoundedCornerShape(12.dp))
            ) {
                LazyColumn(
                    contentPadding = PaddingValues(12.dp),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    itemsIndexed(lines) { index, line ->
                        if (searchTerm.isBlank() || line.contains(searchTerm, ignoreCase = true)) {
                            Row(modifier = Modifier.fillMaxWidth()) {
                                Text(
                                    text = String.format(Locale.US, "%4d | ", index + 1),
                                    style = MaterialTheme.typography.bodySmall,
                                    color = NeonGreen.copy(alpha = 0.65f)
                                )
                                Text(
                                    text = line,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun AudioPlayerPane(file: File) {
    var mediaPlayer by remember { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember { mutableStateOf(false) }
    var durationMs by remember { mutableIntStateOf(1) }
    var positionMs by remember { mutableIntStateOf(0) }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    DisposableEffect(file.absolutePath) {
        val mp = MediaPlayer()
        runCatching {
            mp.setDataSource(file.absolutePath)
            mp.prepare()
            durationMs = mp.duration.coerceAtLeast(1)
            mp.setOnCompletionListener { isPlaying = false }
            mediaPlayer = mp
        }.onFailure {
            errorMsg = "Audio codec error: ${it.message}"
        }
        onDispose {
            runCatching { mp.release() }
            mediaPlayer = null
        }
    }

    LaunchedEffect(isPlaying) {
        while (isPlaying) {
            positionMs = mediaPlayer?.currentPosition ?: 0
            delay(250L)
        }
    }

    Column(
        modifier = Modifier.fillMaxSize().padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
            Column(
                modifier = Modifier.fillMaxWidth(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Icon(Icons.Default.AudioFile, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(64.dp))
                Spacer(modifier = Modifier.height(12.dp))
                Text(file.name, style = MaterialTheme.typography.titleMedium, color = NeonGreen)
                if (errorMsg != null) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(errorMsg!!, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(18.dp))
                Slider(
                    value = positionMs.toFloat(),
                    onValueChange = { v ->
                        positionMs = v.toInt()
                        mediaPlayer?.seekTo(positionMs)
                    },
                    valueRange = 0f..durationMs.toFloat(),
                    colors = SliderDefaults.colors(thumbColor = NeonGreen, activeTrackColor = NeonGreen)
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(formatDuration(positionMs), style = MaterialTheme.typography.bodySmall)
                    Text(formatDuration(durationMs), style = MaterialTheme.typography.bodySmall)
                }
                Spacer(modifier = Modifier.height(16.dp))
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                    MatrixOutlinedButton(
                        text = "Restart",
                        icon = Icons.Default.Replay,
                        onClick = {
                            mediaPlayer?.seekTo(0)
                            positionMs = 0
                        }
                    )
                    MatrixNeonButton(
                        text = if (isPlaying) "Pause" else "Play",
                        icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                        onClick = {
                            val mp = mediaPlayer ?: return@MatrixNeonButton
                            if (mp.isPlaying) {
                                mp.pause()
                                isPlaying = false
                            } else {
                                mp.start()
                                isPlaying = true
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun VideoPlayerPane(file: File) {
    var videoViewRef by remember { mutableStateOf<VideoView?>(null) }
    var isPlaying by remember { mutableStateOf(true) }

    Column(
        modifier = Modifier.fillMaxSize().background(MatrixBlack),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        AndroidView(
            factory = { ctx ->
                VideoView(ctx).apply {
                    setVideoPath(file.absolutePath)
                    setOnPreparedListener { mp ->
                        mp.isLooping = false
                        start()
                        isPlaying = true
                    }
                    setOnCompletionListener { isPlaying = false }
                    videoViewRef = this
                }
            },
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        )

        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MatrixSurface)
                .padding(12.dp),
            horizontalArrangement = Arrangement.Center,
            verticalAlignment = Alignment.CenterVertically
        ) {
            MatrixNeonButton(
                text = if (isPlaying) "Pause" else "Play",
                icon = if (isPlaying) Icons.Default.Pause else Icons.Default.PlayArrow,
                onClick = {
                    val vv = videoViewRef ?: return@MatrixNeonButton
                    if (vv.isPlaying) {
                        vv.pause()
                        isPlaying = false
                    } else {
                        vv.start()
                        isPlaying = true
                    }
                }
            )
            Spacer(modifier = Modifier.width(12.dp))
            MatrixOutlinedButton(
                text = "Replay",
                icon = Icons.Default.Replay,
                onClick = {
                    videoViewRef?.seekTo(0)
                    videoViewRef?.start()
                    isPlaying = true
                }
            )
        }
    }
}

@Composable
private fun ApkInfoViewerPane(file: File) {
    val context = LocalContext.current
    val pm = context.packageManager
    val pkgInfo = remember(file.absolutePath) {
        @Suppress("DEPRECATION")
        pm.getPackageArchiveInfo(
            file.absolutePath,
            PackageManager.GET_PERMISSIONS
        )?.apply {
            applicationInfo?.sourceDir = file.absolutePath
            applicationInfo?.publicSourceDir = file.absolutePath
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        if (pkgInfo == null) {
            item {
                MatrixGlassCard {
                    Text("Unable to parse APK manifest. File may be corrupted.", color = MaterialTheme.colorScheme.error)
                }
            }
        } else {
            val appInfo = pkgInfo.applicationInfo
            val appLabel = appInfo?.loadLabel(pm)?.toString() ?: file.nameWithoutExtension
            val iconBitmap = runCatching { appInfo?.loadIcon(pm)?.toBitmap()?.asImageBitmap() }.getOrNull()
            val versionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) pkgInfo.longVersionCode else @Suppress("DEPRECATION") pkgInfo.versionCode.toLong()
            val permissions = pkgInfo.requestedPermissions?.toList().orEmpty()

            item {
                MatrixGlassCard {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (iconBitmap != null) {
                            Image(
                                bitmap = iconBitmap,
                                contentDescription = "APK Icon",
                                modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Icon(Icons.Default.Android, contentDescription = null, tint = NeonGreen, modifier = Modifier.size(56.dp))
                        }
                        Spacer(modifier = Modifier.width(14.dp))
                        Column {
                            Text(appLabel, style = MaterialTheme.typography.titleLarge, color = NeonGreen, fontWeight = FontWeight.Bold)
                            Text(pkgInfo.packageName, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(modifier = Modifier.height(12.dp))
                    Text("Version: ${pkgInfo.versionName ?: "N/A"} ($versionCode)", style = MaterialTheme.typography.bodyMedium)
                    Text("Min SDK: ${appInfo?.minSdkVersion ?: "N/A"} • Target SDK: ${appInfo?.targetSdkVersion ?: "N/A"}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${formatBytes(file.length())}", style = MaterialTheme.typography.bodySmall)
                }
            }

            item {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Security, contentDescription = null, tint = NeonGreen)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Requested Permissions (${permissions.size})", style = MaterialTheme.typography.titleMedium, color = NeonGreen)
                }
            }

            items(permissions) { perm ->
                Surface(
                    color = MatrixSurface,
                    shape = RoundedCornerShape(8.dp),
                    modifier = Modifier.fillMaxWidth().border(1.dp, NeonGreen.copy(alpha = 0.25f), RoundedCornerShape(8.dp))
                ) {
                    Text(
                        text = perm,
                        style = MaterialTheme.typography.bodySmall,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }
        }
    }
}

private fun formatDuration(ms: Int): String {
    val totalSec = (ms / 1000).coerceAtLeast(0)
    val min = totalSec / 60
    val sec = totalSec % 60
    return String.format(Locale.US, "%02d:%02d", min, sec)
}
