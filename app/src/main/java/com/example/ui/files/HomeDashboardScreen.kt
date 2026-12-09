package com.example.ui.files

import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Android
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.PhoneAndroid
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.SdCard
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storage
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material.icons.filled.VideoLibrary
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.documentfile.provider.DocumentFile
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.CategorySummary
import com.example.domain.model.FileCategory
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixSectionHeader
import com.example.ui.components.MatrixStatusChip
import com.example.ui.components.formatBytes
import com.example.ui.theme.DarkGreen
import com.example.ui.theme.MatrixAmber
import com.example.ui.theme.MatrixCyan
import com.example.ui.theme.NeonGreen

@Composable
fun HomeDashboardScreen(
    viewModel: FileManagerViewModel,
    onOpenCategory: (FileCategory) -> Unit,
    onOpenSafRoot: (String, String) -> Unit,
    onOpenSearch: () -> Unit,
    onOpenArchiveCreator: () -> Unit,
    onOpenBackup: () -> Unit,
    contentPadding: PaddingValues = PaddingValues(0.dp)
) {
    val state by viewModel.dashboardState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val session by viewModel.session.collectAsStateWithLifecycle()
    val safRoots by viewModel.mountedSafRoots.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.refreshDashboard()
    }

    val mountFolderLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocumentTree()
    ) { uri ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(
                    uri,
                    Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
                )
            }
            val label = DocumentFile.fromTreeUri(context, uri)?.name ?: "Mounted Folder"
            viewModel.mountSafRoot(uri, label, "SD_CARD")
        }
    }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importPickedUris(uris, FileCategory.PICTURES)
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importPickedUris(uris, FileCategory.DOCUMENTS)
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MatrixRainBackground(
            enabled = prefs.matrixAnimationEnabled,
            speedMultiplier = prefs.animationSpeed,
            brightness = prefs.animationBrightness
        )

        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(contentPadding)
                .padding(horizontal = 16.dp),
            contentPadding = PaddingValues(top = 12.dp, bottom = 24.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "MY FILE MANAGER",
                            style = MaterialTheme.typography.headlineMedium,
                            color = NeonGreen,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "OPERATOR: ${session.username.ifBlank { "VAULT USER" }.uppercase()}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    IconButton(
                        onClick = onOpenSearch,
                        modifier = Modifier.testTag("dashboard_search_button")
                    ) {
                        Icon(
                            imageVector = Icons.Default.Search,
                            contentDescription = "Search Files",
                            tint = NeonGreen
                        )
                    }
                }
            }

            item {
                val stats = state.storageStats
                val usedFraction = if (stats.totalBytes > 0L) {
                    ((stats.totalBytes - stats.freeBytes).toFloat() / stats.totalBytes.toFloat()).coerceIn(0f, 1f)
                } else 0f

                MatrixGlassCard(
                    modifier = Modifier.fillMaxWidth(),
                    borderColor = NeonGreen.copy(alpha = 0.7f)
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Column {
                            Text(
                                text = "STORAGE TELEMETRY",
                                style = MaterialTheme.typography.labelLarge,
                                color = NeonGreen
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = "Vault: ${formatBytes(stats.vaultUsedBytes)} (${stats.totalFileCount} files)",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Device Free: ${formatBytes(stats.freeBytes)} / ${formatBytes(stats.totalBytes)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        MatrixStatusChip(
                            label = if (session.isAuthenticated) "CLOUD LINKED" else "LOCAL",
                            color = if (session.isAuthenticated) NeonGreen else MatrixAmber
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))

                    LinearProgressIndicator(
                        progress = { usedFraction },
                        color = NeonGreen,
                        trackColor = DarkGreen.copy(alpha = 0.35f),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(6.dp)
                            .clip(RoundedCornerShape(4.dp))
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MatrixNeonButton(
                        text = "Import Media",
                        icon = Icons.Default.PhotoLibrary,
                        onClick = {
                            mediaPickerLauncher.launch(
                                PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                            )
                        },
                        modifier = Modifier.weight(1f),
                        testTag = "import_media_button"
                    )
                    MatrixOutlinedButton(
                        text = "Import Files",
                        icon = Icons.Default.UploadFile,
                        onClick = { docPickerLauncher.launch(arrayOf("*/*")) },
                        modifier = Modifier.weight(1f),
                        testTag = "import_files_button"
                    )
                }
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    MatrixOutlinedButton(
                        text = "New Archive",
                        icon = Icons.Default.FolderZip,
                        borderColor = MatrixAmber,
                        contentColor = MatrixAmber,
                        onClick = onOpenArchiveCreator,
                        modifier = Modifier.weight(1f),
                        testTag = "dashboard_archive_button"
                    )
                    MatrixOutlinedButton(
                        text = "Cloud Backup",
                        icon = Icons.Default.CloudUpload,
                        borderColor = MatrixCyan,
                        contentColor = MatrixCyan,
                        onClick = onOpenBackup,
                        modifier = Modifier.weight(1f),
                        testTag = "dashboard_backup_button"
                    )
                }
            }

            item {
                MatrixSectionHeader(
                    title = "STORAGE CATEGORIES",
                    subtitle = "Tap any sector to explore & manage files"
                )
            }

            val summaryMap = state.categorySummaries.associateBy { it.category }
            val pairs = FileCategory.entries.chunked(2)
            items(pairs) { rowCats ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    rowCats.forEach { category ->
                        val summary = summaryMap[category] ?: CategorySummary(category, 0, 0L)
                        CategoryGridCard(
                            category = category,
                            summary = summary,
                            onClick = { onOpenCategory(category) },
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowCats.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }

            item {
                MatrixSectionHeader(
                    title = "EXTERNAL & SAF VOLUMES",
                    subtitle = "Grant real access to device folders or SD Card",
                    trailing = {
                        MatrixOutlinedButton(
                            text = "Mount",
                            icon = Icons.Default.CreateNewFolder,
                            onClick = { mountFolderLauncher.launch(null) },
                            testTag = "mount_saf_folder_button"
                        )
                    }
                )
            }

            if (safRoots.isEmpty()) {
                item {
                    MatrixGlassCard(
                        borderColor = DarkGreen.copy(alpha = 0.55f),
                        onClick = { mountFolderLauncher.launch(null) }
                    ) {
                        Text(
                            text = "No external device folder mounted yet. Tap 'Mount' to grant access to SD Card, Downloads, or any device directory.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                items(safRoots, key = { it.uriString }) { root ->
                    MatrixGlassCard(
                        onClick = { onOpenSafRoot(root.uriString, root.displayName) },
                        borderColor = NeonGreen.copy(alpha = 0.5f)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(
                                    imageVector = Icons.Default.SdCard,
                                    contentDescription = null,
                                    tint = NeonGreen
                                )
                                Spacer(modifier = Modifier.width(10.dp))
                                Column {
                                    Text(
                                        text = root.displayName,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = "Mounted Device Storage",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                            Surface(
                                color = NeonGreen.copy(alpha = 0.14f),
                                border = BorderStroke(1.dp, NeonGreen.copy(alpha = 0.5f)),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.clickable { viewModel.unmountSafRoot(root.uriString) }
                            ) {
                                Text(
                                    text = "UNMOUNT",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = NeonGreen,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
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
private fun CategoryGridCard(
    category: FileCategory,
    summary: CategorySummary,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val icon: ImageVector = when (category) {
        FileCategory.INTERNAL_STORAGE -> Icons.Default.PhoneAndroid
        FileCategory.SD_CARD -> Icons.Default.SdCard
        FileCategory.DOWNLOADS -> Icons.Default.Download
        FileCategory.DOCUMENTS -> Icons.Default.Description
        FileCategory.PICTURES -> Icons.Default.Image
        FileCategory.VIDEOS -> Icons.Default.VideoLibrary
        FileCategory.MUSIC -> Icons.Default.AudioFile
        FileCategory.APK_FILES -> Icons.Default.Android
        FileCategory.ARCHIVES -> Icons.Default.FolderZip
        FileCategory.RECENT_FILES -> Icons.Default.History
        FileCategory.FAVOURITE -> Icons.Default.Star
        FileCategory.LARGE_FILES -> Icons.Default.Storage
    }

    MatrixGlassCard(
        modifier = modifier.testTag("category_${category.name.lowercase()}"),
        onClick = onClick,
        borderColor = NeonGreen.copy(alpha = 0.45f),
        contentPadding = PaddingValues(14.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = category.title,
                tint = NeonGreen,
                modifier = Modifier.size(26.dp)
            )
            Text(
                text = "${summary.count}",
                style = MaterialTheme.typography.titleMedium,
                color = NeonGreen
            )
        }
        Spacer(modifier = Modifier.height(10.dp))
        Text(
            text = category.title,
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = if (summary.sizeBytes > 0L) formatBytes(summary.sizeBytes) else "Tap to inspect",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1
        )
    }
}
