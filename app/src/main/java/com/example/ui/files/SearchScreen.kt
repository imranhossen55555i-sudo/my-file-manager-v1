package com.example.ui.files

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
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.domain.model.ClipboardMode
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.domain.model.SizeFilter
import com.example.ui.components.MatrixEmptyState
import com.example.ui.components.MatrixRainBackground
import com.example.ui.components.MatrixTextField
import com.example.ui.theme.MatrixBlack
import com.example.ui.theme.MatrixSurface
import com.example.ui.theme.NeonGreen

@Composable
fun SearchScreen(
    viewModel: FileManagerViewModel,
    onBack: () -> Unit,
    onOpenFile: (ManagedFile) -> Unit,
    onCreateArchiveFromPaths: (List<String>) -> Unit,
    onBackupPaths: (List<String>) -> Unit
) {
    val state by viewModel.searchState.collectAsStateWithLifecycle()
    val prefs by viewModel.preferences.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(Unit) {
        viewModel.loadSearchIndex()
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
                Text(
                    text = "MATRIX FILE SEARCH",
                    style = MaterialTheme.typography.titleLarge,
                    color = NeonGreen
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                MatrixTextField(
                    value = state.query,
                    onValueChange = viewModel::updateSearchQuery,
                    label = "File Name",
                    placeholder = "Search name...",
                    leadingIcon = Icons.Default.Search,
                    modifier = Modifier.weight(1.7f),
                    testTag = "search_name_input"
                )
                MatrixTextField(
                    value = state.extensionFilter,
                    onValueChange = viewModel::updateExtensionFilter,
                    label = "Ext",
                    placeholder = "zip, apk",
                    modifier = Modifier.weight(1f),
                    testTag = "search_ext_input"
                )
            }

            Spacer(modifier = Modifier.height(10.dp))

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(FileTypeFilter.entries) { filter ->
                    val selected = state.typeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateTypeFilter(filter) },
                        label = { Text(filter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonGreen,
                            selectedLabelColor = MatrixBlack,
                            containerColor = MatrixSurface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                items(SizeFilter.entries) { sizeFilter ->
                    val selected = state.sizeFilter == sizeFilter
                    FilterChip(
                        selected = selected,
                        onClick = { viewModel.updateSizeFilter(sizeFilter) },
                        label = { Text(sizeFilter.label) },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = NeonGreen,
                            selectedLabelColor = MatrixBlack,
                            containerColor = MatrixSurface,
                            labelColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            }

            if (state.isScanning) {
                LinearProgressIndicator(color = NeonGreen, modifier = Modifier.fillMaxWidth())
            }

            Text(
                text = "${state.results.size} match(es) found",
                style = MaterialTheme.typography.bodySmall,
                color = NeonGreen,
                modifier = Modifier.padding(vertical = 6.dp)
            )

            if (state.results.isEmpty() && !state.isScanning) {
                MatrixEmptyState(
                    icon = Icons.Default.Search,
                    title = "No Matching Files",
                    subtitle = "Try adjusting the file name, extension, type, or size filter."
                )
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(bottom = 24.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    items(state.results, key = { it.path }) { file ->
                        FileItemRow(
                            file = file,
                            isSelected = false,
                            isMultiSelectMode = false,
                            onClick = {
                                if (file.isDirectory) {
                                    viewModel.openDirectoryPath(file.path, file.name)
                                } else {
                                    onOpenFile(file)
                                }
                            },
                            onLongClick = {},
                            onCopy = { viewModel.stageClipboard(ClipboardMode.COPY, listOf(file.path)) },
                            onCut = { viewModel.stageClipboard(ClipboardMode.CUT, listOf(file.path)) },
                            onMove = {},
                            onRename = {},
                            onDelete = { viewModel.deletePaths(listOf(file.path)) },
                            onShare = {
                                viewModel.buildShareIntent(file)?.let { intent ->
                                    context.startActivity(android.content.Intent.createChooser(intent, "Share ${file.name}"))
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
