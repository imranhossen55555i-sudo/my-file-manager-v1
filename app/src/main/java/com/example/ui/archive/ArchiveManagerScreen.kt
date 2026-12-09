package com.example.ui.archive

import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Archive
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Folder
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Unarchive
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.archive.ArchiveCompressionLevel
import com.example.domain.archive.ArchiveCreationFormat
import com.example.domain.model.FileCategory
import com.example.domain.model.ManagedFile
import com.example.ui.components.MatrixEmptyState
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixTextField
import com.example.ui.components.formatBytes
import com.example.ui.files.FileManagerViewModel
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen
import java.io.File

@Composable
fun ArchiveManagerScreen(
    archiveViewModel: ArchiveViewModel,
    fileManagerViewModel: FileManagerViewModel,
    initialModeBrowse: Boolean = false,
    onBack: () -> Unit
) {
    val state by archiveViewModel.uiState.collectAsStateWithLifecycle()
    val prefs by archiveViewModel.preferences.collectAsStateWithLifecycle()
    var activeTab by remember(initialModeBrowse) { mutableIntStateOf(if (initialModeBrowse) 1 else 0) }
    var availableVaultFiles by remember { mutableStateOf<List<ManagedFile>>(emptyList()) }

    LaunchedEffect(activeTab) {
        val all = fileManagerViewModel.dashboardState.value
        fileManagerViewModel.openCategory(FileCategory.ARCHIVES)
        // Load all vault files for picking when creating archive
        availableVaultFiles = emptyList()
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MatrixRainBackground(
            enabled = prefs.matrixAnimationEnabled,
            speedMultiplier = prefs.animationSpeed,
            brightness = prefs.animationBrightness
        )

        Column(
            modifier = Modifier
                .fillMaxSize()
                .windowInsetsPadding(WindowInsets.safeDrawing)
                .padding(horizontal = 16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back", tint = NeonGreen)
                }
                Column {
                    Text(
                        text = "ARCHIVE MANAGER",
                        style = MaterialTheme.typography.titleLarge,
                        color = NeonGreen
                    )
                    Text(
                        text = "ZIP • RAR • 7Z • TAR • GZIP • BZIP2 • XZ • ISO",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            TabRow(
                selectedTabIndex = activeTab,
                containerColor = MatrixSurface,
                contentColor = NeonGreen
            ) {
                Tab(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    text = { Text("Create Archive") }
                )
                Tab(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    text = { Text("Browse & Extract") }
                )
            }

            if (state.isWorking) {
                LinearProgressIndicator(color = NeonGreen, modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp))
            }

            if (!state.errorMessage.isNullOrBlank()) {
                Surface(
                    color = MatrixErrorRed.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .border(1.dp, MatrixErrorRed, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = state.errorMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = MatrixErrorRed,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (!state.statusMessage.isNullOrBlank()) {
                Surface(
                    color = NeonGreen.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp)
                        .border(1.dp, NeonGreen, RoundedCornerShape(10.dp))
                ) {
                    Text(
                        text = state.statusMessage!!,
                        style = MaterialTheme.typography.bodySmall,
                        color = NeonGreen,
                        modifier = Modifier.padding(10.dp)
                    )
                }
            }

            if (activeTab == 0) {
                CreateArchivePane(
                    state = state,
                    archiveViewModel = archiveViewModel,
                    fileManagerViewModel = fileManagerViewModel,
                    onArchiveCreated = { activeTab = 1 }
                )
            } else {
                BrowseExtractArchivePane(
                    state = state,
                    archiveViewModel = archiveViewModel,
                    fileManagerViewModel = fileManagerViewModel
                )
            }
        }
    }
}

@Composable
private fun CreateArchivePane(
    state: ArchiveUiState,
    archiveViewModel: ArchiveViewModel,
    fileManagerViewModel: FileManagerViewModel,
    onArchiveCreated: () -> Unit
) {
    val browserFiles by fileManagerViewModel.browserState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        fileManagerViewModel.openCategory(FileCategory.RECENT_FILES)
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item {
            MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "ARCHIVE CONFIGURATION",
                    style = MaterialTheme.typography.labelLarge,
                    color = NeonGreen
                )
                Spacer(modifier = Modifier.height(10.dp))

                MatrixTextField(
                    value = state.archiveName,
                    onValueChange = archiveViewModel::updateArchiveName,
                    label = "Archive Name",
                    testTag = "archive_name_input"
                )

                Spacer(modifier = Modifier.height(10.dp))
                Text("Archive Format", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ArchiveCreationFormat.entries) { fmt ->
                        FilterChip(
                            selected = state.format == fmt,
                            onClick = { archiveViewModel.updateFormat(fmt) },
                            label = { Text(fmt.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGreen,
                                selectedLabelColor = MatrixBlack
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text("Compression Level", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(ArchiveCompressionLevel.entries) { lvl ->
                        FilterChip(
                            selected = state.compressionLevel == lvl,
                            onClick = { archiveViewModel.updateCompressionLevel(lvl) },
                            label = { Text(lvl.label) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGreen,
                                selectedLabelColor = MatrixBlack
                            )
                        )
                    }
                }

                if (state.format == ArchiveCreationFormat.ZIP) {
                    Spacer(modifier = Modifier.height(8.dp))
                    MatrixTextField(
                        value = state.password,
                        onValueChange = archiveViewModel::updatePassword,
                        label = "AES-256 Password (Optional)",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation()
                    )

                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.clickable { archiveViewModel.updateSplitEnabled(!state.splitEnabled) }
                    ) {
                        Checkbox(
                            checked = state.splitEnabled,
                            onCheckedChange = archiveViewModel::updateSplitEnabled,
                            colors = CheckboxDefaults.colors(checkedColor = NeonGreen, checkmarkColor = MatrixBlack)
                        )
                        Text("Split Archive", style = MaterialTheme.typography.bodyMedium)
                    }

                    if (state.splitEnabled) {
                        MatrixTextField(
                            value = state.splitSizeMb,
                            onValueChange = archiveViewModel::updateSplitSizeMb,
                            label = "Split Volume Size (MB)",
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))
                Text("Destination Folder", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                val destChoices = listOf(FileCategory.ARCHIVES, FileCategory.DOWNLOADS, FileCategory.DOCUMENTS, FileCategory.INTERNAL_STORAGE)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    items(destChoices) { cat ->
                        FilterChip(
                            selected = state.destinationCategory == cat,
                            onClick = { archiveViewModel.updateDestinationCategory(cat) },
                            label = { Text(cat.title) },
                            colors = FilterChipDefaults.filterChipColors(
                                selectedContainerColor = NeonGreen,
                                selectedLabelColor = MatrixBlack
                            )
                        )
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Selected Sources: ${state.selectedSourcePaths.size} item(s)",
                    style = MaterialTheme.typography.bodySmall,
                    color = NeonGreen
                )

                Spacer(modifier = Modifier.height(12.dp))
                MatrixNeonButton(
                    text = "CREATE ARCHIVE",
                    icon = Icons.Default.Archive,
                    isLoading = state.isWorking,
                    onClick = { archiveViewModel.createArchive() },
                    modifier = Modifier.fillMaxWidth(),
                    testTag = "create_archive_submit_button"
                )
            }
        }

        item {
            Text(
                text = "> Pick files from Vault to include:",
                style = MaterialTheme.typography.titleMedium,
                color = NeonGreen
            )
        }

        if (browserFiles.files.isEmpty()) {
            item {
                MatrixEmptyState(
                    icon = Icons.Default.FolderZip,
                    title = "No Vault Files Found",
                    subtitle = "Create or import files in the File Browser first, then compress them here."
                )
            }
        } else {
            items(browserFiles.files.filter { !it.isSafUri }, key = { it.path }) { f ->
                val checked = state.selectedSourcePaths.contains(f.path)
                Surface(
                    color = if (checked) NeonGreen.copy(alpha = 0.14f) else MatrixSurface,
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, if (checked) NeonGreen else NeonGreen.copy(alpha = 0.3f), RoundedCornerShape(10.dp))
                        .clickable {
                            val updated = state.selectedSourcePaths.toMutableList()
                            if (checked) updated.remove(f.path) else updated.add(f.path)
                            archiveViewModel.setSourcePaths(updated)
                        }
                ) {
                    Row(
                        modifier = Modifier.padding(10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Checkbox(
                            checked = checked,
                            onCheckedChange = null,
                            colors = CheckboxDefaults.colors(checkedColor = NeonGreen, checkmarkColor = MatrixBlack)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(f.name, style = MaterialTheme.typography.bodyMedium, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            Text(formatBytes(f.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun BrowseExtractArchivePane(
    state: ArchiveUiState,
    archiveViewModel: ArchiveViewModel,
    fileManagerViewModel: FileManagerViewModel
) {
    val browserFiles by fileManagerViewModel.browserState.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        if (state.activeArchivePath == null) {
            fileManagerViewModel.openCategory(FileCategory.ARCHIVES)
        }
    }

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        if (state.activeArchivePath == null) {
            item {
                Text(
                    text = "> Select an archive (.zip, .rar, .7z, .tar, .gz, .bz2, .xz, .iso):",
                    style = MaterialTheme.typography.bodyMedium,
                    color = NeonGreen
                )
            }
            val archives = browserFiles.files.filter { !it.isDirectory }
            if (archives.isEmpty()) {
                item {
                    MatrixEmptyState(
                        icon = Icons.Default.FolderZip,
                        title = "No Archives Found",
                        subtitle = "Create an archive in the first tab or import one into Vault/Archives."
                    )
                }
            } else {
                items(archives, key = { it.path }) { arc ->
                    MatrixGlassCard(
                        onClick = { archiveViewModel.openArchiveForBrowsing(arc.path) },
                        borderColor = NeonGreen.copy(alpha = 0.5f)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.FolderZip, contentDescription = null, tint = NeonGreen)
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(arc.name, style = MaterialTheme.typography.titleMedium)
                                Text(formatBytes(arc.sizeBytes), style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                }
            }
        } else {
            item {
                MatrixGlassCard(modifier = Modifier.fillMaxWidth()) {
                    Text(
                        text = File(state.activeArchivePath).name,
                        style = MaterialTheme.typography.titleMedium,
                        color = NeonGreen
                    )
                    Text(
                        text = "${state.entries.size} entries inside archive",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    MatrixTextField(
                        value = state.browsePassword,
                        onValueChange = archiveViewModel::updateBrowsePassword,
                        label = "Archive Password (if encrypted)",
                        leadingIcon = Icons.Default.Lock,
                        visualTransformation = PasswordVisualTransformation()
                    )
                    Spacer(modifier = Modifier.height(10.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        MatrixOutlinedButton(
                            text = "Reload",
                            onClick = { archiveViewModel.openArchiveForBrowsing(state.activeArchivePath) },
                            modifier = Modifier.weight(1f)
                        )
                        MatrixNeonButton(
                            text = "Extract All",
                            icon = Icons.Default.Unarchive,
                            isLoading = state.isWorking,
                            onClick = archiveViewModel::extractActiveArchive,
                            modifier = Modifier.weight(1f),
                            testTag = "extract_archive_button"
                        )
                    }
                }
            }

            items(state.entries) { entry ->
                Surface(
                    color = MatrixSurface.copy(alpha = 0.85f),
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.dp, NeonGreen.copy(alpha = 0.28f), RoundedCornerShape(10.dp))
                ) {
                    Row(
                        modifier = Modifier.padding(12.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (entry.isDirectory) Icons.Default.Folder else Icons.Default.Description,
                            contentDescription = null,
                            tint = NeonGreen,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = entry.name,
                                style = MaterialTheme.typography.bodyMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            Text(
                                text = if (entry.isDirectory) "Directory" else formatBytes(entry.sizeBytes),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                        if (entry.encrypted) {
                            Icon(Icons.Default.Lock, contentDescription = "Encrypted", tint = NeonGreen, modifier = Modifier.size(16.dp))
                        }
                    }
                }
            }
        }
    }
}
