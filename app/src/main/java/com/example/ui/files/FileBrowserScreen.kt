package com.example.ui.files

import android.widget.Toast
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.DriveFileMove
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CheckBox
import androidx.compose.material.icons.filled.CheckBoxOutlineBlank
import androidx.compose.material.icons.filled.Clear
import androidx.compose.material.icons.filled.CloudUpload
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.ContentCut
import androidx.compose.material.icons.filled.ContentPaste
import androidx.compose.material.icons.filled.CreateNewFolder
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DoneAll
import androidx.compose.material.icons.filled.DriveFileRenameOutline
import androidx.compose.material.icons.filled.FolderOpen
import androidx.compose.material.icons.filled.FolderZip
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.NoteAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.StarBorder
import androidx.compose.material.icons.filled.UploadFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ClipboardMode
import com.example.domain.model.FileCategory
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.ui.components.MatrixEmptyState
import com.example.ui.components.MatrixGlassCard
import com.example.ui.components.MatrixNeonButton
import com.example.ui.components.MatrixOutlinedButton
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixTextField
import com.example.ui.components.formatBytes
import com.example.ui.components.formatTimestamp
import com.example.ui.components.iconAndTint
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixErrorRed
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileBrowserScreen(
    viewModel: FileManagerViewModel,
    onBack: () -> Unit,
    onOpenFile: (ManagedFile) -> Unit,
    onCreateArchiveFromPaths: (List<String>) -> Unit,
    onBackupPaths: (List<String>) -> Unit
) {
    val state by viewModel.browserState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val snackbarHostState = remember { SnackbarHostState() }

    var showCreateMenu by remember { mutableStateOf(false) }
    var showNewFolderDialog by remember { mutableStateOf(false) }
    var showNewNoteDialog by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<ManagedFile?>(null) }
    var moveTargetPaths by remember { mutableStateOf<List<String>?>(null) }
    var deleteConfirmPaths by remember { mutableStateOf<List<String>?>(null) }

    val mediaPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickMultipleVisualMedia(20)
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importPickedUris(uris)
    }

    val docPickerLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenMultipleDocuments()
    ) { uris ->
        if (uris.isNotEmpty()) viewModel.importPickedUris(uris)
    }

    LaunchedEffect(state.message) {
        val msg = state.message
        if (!msg.isNullOrBlank()) {
            snackbarHostState.showSnackbar(msg)
            viewModel.clearBrowserMessage()
        }
    }

    BackHandler {
        if (state.isMultiSelectMode) {
            viewModel.clearSelection()
        } else if (!viewModel.navigateUpDirectory()) {
            onBack()
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        MatrixRainBackground(
            enabled = prefs.matrixAnimationEnabled,
            speedMultiplier = prefs.animationSpeed,
            brightness = prefs.animationBrightness
        )

        Scaffold(
            containerColor = MatrixBlack.copy(alpha = 0f),
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            floatingActionButton = {
                if (!state.currentPath.startsWith("content://")) {
                    Box {
                        FloatingActionButton(
                            onClick = { showCreateMenu = true },
                            containerColor = NeonGreen,
                            contentColor = MatrixBlack,
                            modifier = Modifier.testTag("browser_fab_add")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = "Create or Import")
                        }
                        DropdownMenu(
                            expanded = showCreateMenu,
                            onDismissRequest = { showCreateMenu = false },
                            modifier = Modifier.background(MatrixSurface)
                        ) {
                            DropdownMenuItem(
                                text = { Text("New Folder") },
                                leadingIcon = { Icon(Icons.Default.CreateNewFolder, null, tint = NeonGreen) },
                                onClick = {
                                    showCreateMenu = false
                                    showNewFolderDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("New Text / Note File") },
                                leadingIcon = { Icon(Icons.Default.NoteAdd, null, tint = NeonGreen) },
                                onClick = {
                                    showCreateMenu = false
                                    showNewNoteDialog = true
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import Photos / Videos") },
                                leadingIcon = { Icon(Icons.Default.PhotoLibrary, null, tint = NeonGreen) },
                                onClick = {
                                    showCreateMenu = false
                                    mediaPickerLauncher.launch(
                                        PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)
                                    )
                                }
                            )
                            DropdownMenuItem(
                                text = { Text("Import Documents / Files") },
                                leadingIcon = { Icon(Icons.Default.UploadFile, null, tint = NeonGreen) },
                                onClick = {
                                    showCreateMenu = false
                                    docPickerLauncher.launch(arrayOf("*/*"))
                                }
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
                    .padding(horizontal = 16.dp)
            ) {
                Spacer(modifier = Modifier.height(8.dp))

                // Top Bar
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    IconButton(
                        onClick = {
                            if (state.isMultiSelectMode) viewModel.clearSelection()
                            else if (!viewModel.navigateUpDirectory()) onBack()
                        },
                        modifier = Modifier.testTag("browser_back_button")
                    ) {
                        Icon(
                            imageVector = if (state.isMultiSelectMode) Icons.Default.Clear else Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = NeonGreen
                        )
                    }
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = if (state.isMultiSelectMode) "${state.selectedPaths.size} SELECTED" else state.title,
                            style = MaterialTheme.typography.titleLarge,
                            color = NeonGreen,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        Text(
                            text = state.currentPath.ifBlank { "Vault" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    if (state.isMultiSelectMode) {
                        IconButton(onClick = viewModel::selectAll) {
                            Icon(Icons.Default.DoneAll, contentDescription = "Select All", tint = NeonGreen)
                        }
                    }
                }

                // Multi-select action bar
                if (state.isMultiSelectMode) {
                    val selectedList = state.selectedPaths.toList()
                    MatrixGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceEvenly
                        ) {
                            IconButton(onClick = { viewModel.stageClipboard(ClipboardMode.COPY, selectedList) }) {
                                Icon(Icons.Default.ContentCopy, contentDescription = "Copy", tint = NeonGreen)
                            }
                            IconButton(onClick = { viewModel.stageClipboard(ClipboardMode.CUT, selectedList) }) {
                                Icon(Icons.Default.ContentCut, contentDescription = "Cut", tint = NeonGreen)
                            }
                            IconButton(onClick = { moveTargetPaths = selectedList }) {
                                Icon(Icons.AutoMirrored.Filled.DriveFileMove, contentDescription = "Move", tint = NeonGreen)
                            }
                            IconButton(onClick = { onCreateArchiveFromPaths(selectedList) }) {
                                Icon(Icons.Default.FolderZip, contentDescription = "Archive", tint = NeonGreen)
                            }
                            IconButton(onClick = { onBackupPaths(selectedList) }) {
                                Icon(Icons.Default.CloudUpload, contentDescription = "Backup", tint = NeonGreen)
                            }
                            IconButton(onClick = { deleteConfirmPaths = selectedList }) {
                                Icon(Icons.Default.Delete, contentDescription = "Delete", tint = MatrixErrorRed)
                            }
                        }
                    }
                }

                // Clipboard Paste Banner
                if (state.clipboard != null) {
                    val clip = state.clipboard!!
                    MatrixGlassCard(
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp),
                        contentPadding = PaddingValues(12.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "${clip.paths.size} item(s) (${clip.mode.name})",
                                style = MaterialTheme.typography.bodySmall,
                                color = NeonGreen
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(onClick = { viewModel.stageClipboard(ClipboardMode.COPY, emptyList()) }) {
                                    Text("Cancel", color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                MatrixNeonButton(
                                    text = "Paste Here",
                                    icon = Icons.Default.ContentPaste,
                                    onClick = viewModel::pasteClipboard,
                                    testTag = "paste_here_button"
                                )
                            }
                        }
                    }
                }

                if (state.isLoading) {
                    LinearProgressIndicator(
                        color = NeonGreen,
                        modifier = Modifier.fillMaxWidth().padding(vertical = 6.dp)
                    )
                }

                if (!state.isLoading && state.files.isEmpty()) {
                    Box(
                        modifier = Modifier.fillMaxSize().padding(top = 24.dp),
                        contentAlignment = Alignment.TopCenter
                    ) {
                        MatrixEmptyState(
                            icon = Icons.Default.FolderOpen,
                            title = "Directory Empty",
                            subtitle = "Use the + button to create a folder, write a note, or import files from your device.",
                            actionLabel = if (!state.currentPath.startsWith("content://")) "New Folder" else null,
                            onAction = if (!state.currentPath.startsWith("content://")) ({ showNewFolderDialog = true }) else null
                        )
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(top = 8.dp, bottom = 88.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(state.files, key = { it.path }) { file ->
                            val isSelected = state.selectedPaths.contains(file.path)
                            FileItemRow(
                                file = file,
                                isSelected = isSelected,
                                isMultiSelectMode = state.isMultiSelectMode,
                                onClick = {
                                    if (state.isMultiSelectMode) {
                                        viewModel.toggleSelection(file.path)
                                    } else if (file.isDirectory) {
                                        viewModel.openDirectoryPath(file.path, file.name)
                                    } else {
                                        onOpenFile(file)
                                    }
                                },
                                onLongClick = { viewModel.toggleSelection(file.path) },
                                onCopy = { viewModel.stageClipboard(ClipboardMode.COPY, listOf(file.path)) },
                                onCut = { viewModel.stageClipboard(ClipboardMode.CUT, listOf(file.path)) },
                                onMove = { moveTargetPaths = listOf(file.path) },
                                onRename = { renameTarget = file },
                                onDelete = { deleteConfirmPaths = listOf(file.path) },
                                onShare = {
                                    val intent = viewModel.buildShareIntent(file)
                                    if (intent != null) {
                                        context.startActivity(android.content.Intent.createChooser(intent, "Share ${file.name}"))
                                    } else {
                                        Toast.makeText(context, "Cannot share folders directly; create an archive first.", Toast.LENGTH_SHORT).show()
                                    }
                                },
                                onToggleFavorite = { viewModel.toggleFavorite(file) },
                                onProperties = { viewModel.showProperties(file) },
                                onArchive = { onCreateArchiveFromPaths(listOf(file.path)) },
                                onBackup = { onBackupPaths(listOf(file.path)) }
                            )
                        }
                    }
                }
            }
        }
    }

    if (showNewFolderDialog) {
        InputNameDialog(
            title = "Create New Folder",
            label = "Folder Name",
            initial = "",
            confirmLabel = "Create",
            onConfirm = { name ->
                showNewFolderDialog = false
                viewModel.createFolder(name)
            },
            onDismiss = { showNewFolderDialog = false }
        )
    }

    if (showNewNoteDialog) {
        NewTextFileDialog(
            onConfirm = { name, content ->
                showNewNoteDialog = false
                viewModel.createTextFile(name, content)
            },
            onDismiss = { showNewNoteDialog = false }
        )
    }

    renameTarget?.let { target ->
        InputNameDialog(
            title = "Rename File",
            label = "New Name",
            initial = target.name,
            confirmLabel = "Rename",
            onConfirm = { newName ->
                renameTarget = null
                viewModel.renameFile(target.path, newName)
            },
            onDismiss = { renameTarget = null }
        )
    }

    moveTargetPaths?.let { paths ->
        MoveDestinationDialog(
            onSelectDestination = { cat ->
                moveTargetPaths = null
                val destPath = when (cat) {
                    FileCategory.INTERNAL_STORAGE -> FileCategory.INTERNAL_STORAGE
                    else -> cat
                }
                // Resolve via current category folders
                val targetDir = context.filesDir.resolve("MatrixVault/${destPath.title}").absolutePath
                viewModel.movePathsTo(paths, targetDir)
            },
            onDismiss = { moveTargetPaths = null }
        )
    }

    deleteConfirmPaths?.let { paths ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPaths = null },
            containerColor = MatrixSurface,
            title = { Text("Confirm Deletion", color = MatrixErrorRed) },
            text = { Text("Delete ${paths.size} selected item(s) permanently from storage?") },
            confirmButton = {
                MatrixNeonButton(
                    text = "Delete",
                    onClick = {
                        deleteConfirmPaths = null
                        viewModel.deletePaths(paths)
                    }
                )
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmPaths = null }) {
                    Text("Cancel")
                }
            }
        )
    }

    state.propertiesTarget?.let { prop ->
        AlertDialog(
            onDismissRequest = viewModel::dismissProperties,
            containerColor = MatrixSurface,
            title = { Text("File Properties", color = NeonGreen) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    Text("Name: ${prop.name}", style = MaterialTheme.typography.bodyMedium)
                    Text("Type: ${if (prop.isDirectory) "Directory" else prop.mimeType}", style = MaterialTheme.typography.bodySmall)
                    Text("Size: ${if (prop.isDirectory) "${prop.childCount} items" else "${formatBytes(prop.sizeBytes)} (${prop.sizeBytes} B)"}", style = MaterialTheme.typography.bodySmall)
                    Text("Modified: ${formatTimestamp(prop.lastModifiedMs)}", style = MaterialTheme.typography.bodySmall)
                    Text("Path: ${prop.path}", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    Text("SHA-256: ${state.propertiesChecksum}", style = MaterialTheme.typography.bodySmall, color = NeonGreen)
                }
            },
            confirmButton = {
                MatrixOutlinedButton(text = "Close", onClick = viewModel::dismissProperties)
            }
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun FileItemRow(
    file: ManagedFile,
    isSelected: Boolean,
    isMultiSelectMode: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit,
    onCopy: () -> Unit,
    onCut: () -> Unit,
    onMove: () -> Unit,
    onRename: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit,
    onToggleFavorite: () -> Unit,
    onProperties: () -> Unit,
    onArchive: () -> Unit,
    onBackup: () -> Unit
) {
    var menuExpanded by remember { mutableStateOf(false) }
    val (icon, tint) = file.iconAndTint()

    Surface(
        color = if (isSelected) NeonGreen.copy(alpha = 0.14f) else MatrixSurface.copy(alpha = 0.88f),
        shape = RoundedCornerShape(14.dp),
        modifier = Modifier
            .fillMaxWidth()
            .border(
                width = 1.dp,
                color = if (isSelected) NeonGreen else NeonGreen.copy(alpha = 0.3f),
                shape = RoundedCornerShape(14.dp)
            )
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (isMultiSelectMode) {
                Icon(
                    imageVector = if (isSelected) Icons.Default.CheckBox else Icons.Default.CheckBoxOutlineBlank,
                    contentDescription = "Select",
                    tint = NeonGreen,
                    modifier = Modifier.size(24.dp)
                )
                Spacer(modifier = Modifier.width(10.dp))
            }
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = tint,
                modifier = Modifier.size(30.dp)
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = file.name,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = buildString {
                        if (file.isDirectory) {
                            append("${file.childCount} items")
                        } else {
                            append(formatBytes(file.sizeBytes))
                        }
                        append(" • ")
                        append(formatTimestamp(file.lastModifiedMs))
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
            }
            IconButton(onClick = onToggleFavorite) {
                Icon(
                    imageVector = if (file.isFavorite) Icons.Default.Star else Icons.Default.StarBorder,
                    contentDescription = "Favourite",
                    tint = if (file.isFavorite) NeonGreen else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Box {
                IconButton(onClick = { menuExpanded = true }) {
                    Icon(
                        imageVector = Icons.Default.MoreVert,
                        contentDescription = "File Actions",
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                DropdownMenu(
                    expanded = menuExpanded,
                    onDismissRequest = { menuExpanded = false },
                    modifier = Modifier.background(MatrixSurface)
                ) {
                    DropdownMenuItem(
                        text = { Text(if (file.typeCategory == FileTypeFilter.ARCHIVE) "Open / Extract Archive" else "Open") },
                        onClick = { menuExpanded = false; onClick() }
                    )
                    DropdownMenuItem(
                        text = { Text("Copy") },
                        leadingIcon = { Icon(Icons.Default.ContentCopy, null, tint = NeonGreen) },
                        onClick = { menuExpanded = false; onCopy() }
                    )
                    DropdownMenuItem(
                        text = { Text("Cut") },
                        leadingIcon = { Icon(Icons.Default.ContentCut, null, tint = NeonGreen) },
                        onClick = { menuExpanded = false; onCut() }
                    )
                    DropdownMenuItem(
                        text = { Text("Move") },
                        leadingIcon = { Icon(Icons.AutoMirrored.Filled.DriveFileMove, null, tint = NeonGreen) },
                        onClick = { menuExpanded = false; onMove() }
                    )
                    DropdownMenuItem(
                        text = { Text("Rename") },
                        leadingIcon = { Icon(Icons.Default.DriveFileRenameOutline, null, tint = NeonGreen) },
                        onClick = { menuExpanded = false; onRename() }
                    )
                    if (!file.isDirectory) {
                        DropdownMenuItem(
                            text = { Text("Share") },
                            leadingIcon = { Icon(Icons.Default.Share, null, tint = NeonGreen) },
                            onClick = { menuExpanded = false; onShare() }
                        )
                        DropdownMenuItem(
                            text = { Text("Backup to Cloud") },
                            leadingIcon = { Icon(Icons.Default.CloudUpload, null, tint = NeonGreen) },
                            onClick = { menuExpanded = false; onBackup() }
                        )
                    }
                    DropdownMenuItem(
                        text = { Text("Compress to Archive") },
                        leadingIcon = { Icon(Icons.Default.FolderZip, null, tint = NeonGreen) },
                        onClick = { menuExpanded = false; onArchive() }
                    )
                    DropdownMenuItem(
                        text = { Text("Properties") },
                        leadingIcon = { Icon(Icons.Default.Info, null, tint = NeonGreen) },
                        onClick = { menuExpanded = false; onProperties() }
                    )
                    DropdownMenuItem(
                        text = { Text("Delete", color = MatrixErrorRed) },
                        leadingIcon = { Icon(Icons.Default.Delete, null, tint = MatrixErrorRed) },
                        onClick = { menuExpanded = false; onDelete() }
                    )
                }
            }
        }
    }
}

@Composable
private fun InputNameDialog(
    title: String,
    label: String,
    initial: String,
    confirmLabel: String,
    onConfirm: (String) -> Unit,
    onDismiss: () -> Unit
) {
    var input by remember(initial) { mutableStateOf(initial) }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatrixSurface,
        title = { Text(title, color = NeonGreen) },
        text = {
            MatrixTextField(
                value = input,
                onValueChange = { input = it },
                label = label
            )
        },
        confirmButton = {
            MatrixNeonButton(
                text = confirmLabel,
                enabled = input.isNotBlank(),
                onClick = { onConfirm(input) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun NewTextFileDialog(
    onConfirm: (String, String) -> Unit,
    onDismiss: () -> Unit
) {
    var fileName by remember { mutableStateOf("note_${System.currentTimeMillis() % 10000}.txt") }
    var content by remember { mutableStateOf("") }
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatrixSurface,
        title = { Text("New Text File", color = NeonGreen) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                MatrixTextField(value = fileName, onValueChange = { fileName = it }, label = "File Name (.txt, .md, .json)")
                MatrixTextField(
                    value = content,
                    onValueChange = { content = it },
                    label = "Content",
                    singleLine = false
                )
            }
        },
        confirmButton = {
            MatrixNeonButton(
                text = "Save File",
                enabled = fileName.isNotBlank(),
                onClick = { onConfirm(fileName, content) }
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}

@Composable
private fun MoveDestinationDialog(
    onSelectDestination: (FileCategory) -> Unit,
    onDismiss: () -> Unit
) {
    val folders = listOf(
        FileCategory.INTERNAL_STORAGE,
        FileCategory.DOWNLOADS,
        FileCategory.DOCUMENTS,
        FileCategory.PICTURES,
        FileCategory.VIDEOS,
        FileCategory.MUSIC,
        FileCategory.APK_FILES,
        FileCategory.ARCHIVES
    )
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = MatrixSurface,
        title = { Text("Move To Folder", color = NeonGreen) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                folders.forEach { cat ->
                    MatrixOutlinedButton(
                        text = cat.title,
                        onClick = { onSelectDestination(cat) },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {},
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel") }
        }
    )
}
