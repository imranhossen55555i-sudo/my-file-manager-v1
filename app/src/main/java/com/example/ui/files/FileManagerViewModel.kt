package com.example.ui.files

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.AuthSession
import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.db.MountedSafRootEntity
import com.example.data.repository.FileRepository
import com.example.domain.model.CategorySummary
import com.example.domain.model.ClipboardMode
import com.example.domain.model.ClipboardState
import com.example.domain.model.FileCategory
import com.example.domain.model.FileTypeFilter
import com.example.domain.model.ManagedFile
import com.example.domain.model.SizeFilter
import com.example.domain.model.StorageStats
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class DashboardUiState(
    val storageStats: StorageStats = StorageStats(),
    val categorySummaries: List<CategorySummary> = emptyList(),
    val isLoading: Boolean = false,
    val statusBanner: String? = null
)

data class BrowserUiState(
    val title: String = "Files",
    val currentPath: String = "",
    val activeCategory: FileCategory? = null,
    val pathHistory: List<String> = emptyList(),
    val files: List<ManagedFile> = emptyList(),
    val selectedPaths: Set<String> = emptySet(),
    val clipboard: ClipboardState? = null,
    val isLoading: Boolean = false,
    val propertiesTarget: ManagedFile? = null,
    val propertiesChecksum: String = "",
    val message: String? = null
) {
    val isMultiSelectMode: Boolean get() = selectedPaths.isNotEmpty()
    val canNavigateUp: Boolean get() = pathHistory.size > 1
}

data class SearchUiState(
    val query: String = "",
    val extensionFilter: String = "",
    val typeFilter: FileTypeFilter = FileTypeFilter.ALL,
    val sizeFilter: SizeFilter = SizeFilter.ANY,
    val allIndexedFiles: List<ManagedFile> = emptyList(),
    val results: List<ManagedFile> = emptyList(),
    val isScanning: Boolean = false
)

class FileManagerViewModel(
    private val fileRepository: FileRepository,
    private val tokenStore: EncryptedTokenStore,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val session: StateFlow<AuthSession> = tokenStore.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthSession())

    val mountedSafRoots: StateFlow<List<MountedSafRootEntity>> = fileRepository.observeMountedSafRoots()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    private val _dashboardState = MutableStateFlow(DashboardUiState())
    val dashboardState: StateFlow<DashboardUiState> = _dashboardState.asStateFlow()

    private val _browserState = MutableStateFlow(BrowserUiState())
    val browserState: StateFlow<BrowserUiState> = _browserState.asStateFlow()

    private val _searchState = MutableStateFlow(SearchUiState())
    val searchState: StateFlow<SearchUiState> = _searchState.asStateFlow()

    fun refreshDashboard() {
        viewModelScope.launch {
            _dashboardState.update { it.copy(isLoading = true) }
            val (stats, summaries) = fileRepository.getDashboardSummaries()
            _dashboardState.update {
                it.copy(
                    storageStats = stats,
                    categorySummaries = summaries,
                    isLoading = false
                )
            }
        }
    }

    fun openCategory(category: FileCategory) {
        viewModelScope.launch {
            val rootPath = fileRepository.resolveCategoryRootPath(category)
            _browserState.update {
                it.copy(
                    title = category.title,
                    currentPath = rootPath,
                    activeCategory = category,
                    pathHistory = listOf(rootPath),
                    selectedPaths = emptySet(),
                    isLoading = true
                )
            }
            val items = fileRepository.getFilesForCategory(category)
            _browserState.update { it.copy(files = items, isLoading = false) }
        }
    }

    fun openDirectoryPath(path: String, title: String? = null) {
        viewModelScope.launch {
            _browserState.update { state ->
                val newHistory = if (state.pathHistory.lastOrNull() == path) state.pathHistory else state.pathHistory + path
                state.copy(
                    title = title ?: path.substringAfterLast('/'),
                    currentPath = path,
                    activeCategory = null,
                    pathHistory = newHistory,
                    selectedPaths = emptySet(),
                    isLoading = true
                )
            }
            val items = fileRepository.listDirectory(path)
            _browserState.update { it.copy(files = items, isLoading = false) }
        }
    }

    fun navigateUpDirectory(): Boolean {
        val hist = _browserState.value.pathHistory
        if (hist.size <= 1) return false
        val previous = hist[hist.size - 2]
        viewModelScope.launch {
            _browserState.update {
                it.copy(
                    currentPath = previous,
                    pathHistory = hist.dropLast(1),
                    selectedPaths = emptySet(),
                    isLoading = true
                )
            }
            val items = fileRepository.listDirectory(previous)
            _browserState.update { it.copy(files = items, isLoading = false) }
        }
        return true
    }

    fun refreshCurrentDirectory() {
        val state = _browserState.value
        viewModelScope.launch {
            _browserState.update { it.copy(isLoading = true) }
            val items = if (state.activeCategory != null) {
                fileRepository.getFilesForCategory(state.activeCategory)
            } else if (state.currentPath.isNotBlank()) {
                fileRepository.listDirectory(state.currentPath)
            } else {
                emptyList()
            }
            _browserState.update { it.copy(files = items, isLoading = false) }
            refreshDashboard()
        }
    }

    fun toggleSelection(path: String) {
        _browserState.update { state ->
            val updated = state.selectedPaths.toMutableSet()
            if (!updated.add(path)) updated.remove(path)
            state.copy(selectedPaths = updated)
        }
    }

    fun selectAll() {
        _browserState.update { state ->
            state.copy(selectedPaths = state.files.map { it.path }.toSet())
        }
    }

    fun clearSelection() {
        _browserState.update { it.copy(selectedPaths = emptySet()) }
    }

    fun stageClipboard(mode: ClipboardMode, paths: List<String>) {
        if (paths.isEmpty()) return
        _browserState.update {
            it.copy(
                clipboard = ClipboardState(mode, paths),
                selectedPaths = emptySet(),
                message = "${paths.size} item(s) ready to ${if (mode == ClipboardMode.COPY) "copy" else "move"}"
            )
        }
    }

    fun pasteClipboard() {
        val clip = _browserState.value.clipboard ?: return
        val dest = _browserState.value.currentPath
        if (dest.isBlank() || dest.startsWith("content://")) {
            _browserState.update { it.copy(message = "Navigate into a local Vault folder to paste.") }
            return
        }
        viewModelScope.launch {
            val res = fileRepository.copyOrMove(clip.paths, dest, move = clip.mode == ClipboardMode.CUT)
            res.fold(
                onSuccess = { count ->
                    _browserState.update {
                        it.copy(
                            clipboard = if (clip.mode == ClipboardMode.CUT) null else clip,
                            message = "${if (clip.mode == ClipboardMode.CUT) "Moved" else "Copied"} $count item(s)"
                        )
                    }
                    refreshCurrentDirectory()
                },
                onFailure = { err ->
                    _browserState.update { it.copy(message = err.message ?: "Paste failed") }
                }
            )
        }
    }

    fun movePathsTo(paths: List<String>, targetFolderPath: String) {
        viewModelScope.launch {
            fileRepository.copyOrMove(paths, targetFolderPath, move = true).fold(
                onSuccess = { count ->
                    _browserState.update { it.copy(selectedPaths = emptySet(), message = "Moved $count item(s)") }
                    refreshCurrentDirectory()
                },
                onFailure = { err ->
                    _browserState.update { it.copy(message = err.message ?: "Move failed") }
                }
            )
        }
    }

    fun createFolder(name: String) {
        val parent = _browserState.value.currentPath.ifBlank {
            fileRepository.resolveCategoryRootPath(FileCategory.INTERNAL_STORAGE)
        }
        viewModelScope.launch {
            fileRepository.createFolder(parent, name).fold(
                onSuccess = {
                    _browserState.update { it.copy(message = "Folder created: $name") }
                    refreshCurrentDirectory()
                },
                onFailure = { err -> _browserState.update { it.copy(message = err.message) } }
            )
        }
    }

    fun createTextFile(name: String, content: String) {
        val parent = _browserState.value.currentPath.ifBlank {
            fileRepository.resolveCategoryRootPath(FileCategory.DOCUMENTS)
        }
        viewModelScope.launch {
            fileRepository.createTextFile(parent, name, content).fold(
                onSuccess = {
                    _browserState.update { it.copy(message = "File created: $name") }
                    refreshCurrentDirectory()
                },
                onFailure = { err -> _browserState.update { it.copy(message = err.message) } }
            )
        }
    }

    fun renameFile(path: String, newName: String) {
        viewModelScope.launch {
            fileRepository.renameFile(path, newName).fold(
                onSuccess = {
                    _browserState.update { it.copy(message = "Renamed to $newName") }
                    refreshCurrentDirectory()
                },
                onFailure = { err -> _browserState.update { it.copy(message = err.message) } }
            )
        }
    }

    fun deletePaths(paths: List<String>) {
        if (paths.isEmpty()) return
        viewModelScope.launch {
            fileRepository.deleteFiles(paths).fold(
                onSuccess = { count ->
                    _browserState.update { it.copy(selectedPaths = emptySet(), message = "Deleted $count item(s)") }
                    refreshCurrentDirectory()
                },
                onFailure = { err -> _browserState.update { it.copy(message = err.message) } }
            )
        }
    }

    fun toggleFavorite(file: ManagedFile) {
        viewModelScope.launch {
            val isNowFav = fileRepository.toggleFavorite(file)
            _browserState.update {
                it.copy(message = if (isNowFav) "Added to Favourite" else "Removed from Favourite")
            }
            refreshCurrentDirectory()
        }
    }

    fun showProperties(file: ManagedFile) {
        _browserState.update { it.copy(propertiesTarget = file, propertiesChecksum = "Calculating SHA-256...") }
        viewModelScope.launch {
            val hash = if (file.isDirectory || file.isSafUri) "N/A" else fileRepository.computeChecksum(file.path)
            _browserState.update { it.copy(propertiesChecksum = hash.ifBlank { "Unavailable" }) }
        }
    }

    fun dismissProperties() {
        _browserState.update { it.copy(propertiesTarget = null, propertiesChecksum = "") }
    }

    fun importPickedUris(uris: List<Uri>, fallbackCategory: FileCategory = FileCategory.DOWNLOADS) {
        if (uris.isEmpty()) return
        val dest = _browserState.value.currentPath.takeIf { it.isNotBlank() && !it.startsWith("content://") }
            ?: fileRepository.resolveCategoryRootPath(fallbackCategory)
        viewModelScope.launch {
            var imported = 0
            uris.forEach { uri ->
                if (fileRepository.importUri(uri, dest).isSuccess) imported++
            }
            _browserState.update { it.copy(message = "Imported $imported file(s) into Vault") }
            refreshCurrentDirectory()
        }
    }

    fun mountSafRoot(uri: Uri, label: String, rootType: String = "SD_CARD") {
        viewModelScope.launch {
            fileRepository.saveSafRoot(uri, label, rootType)
            _dashboardState.update { it.copy(statusBanner = "Mounted storage: $label") }
        }
    }

    fun unmountSafRoot(uriString: String) {
        viewModelScope.launch {
            fileRepository.removeSafRoot(uriString)
        }
    }

    fun buildShareIntent(file: ManagedFile) = fileRepository.buildShareIntent(file)

    fun clearBrowserMessage() {
        _browserState.update { it.copy(message = null) }
    }

    // Search engine
    fun loadSearchIndex() {
        viewModelScope.launch {
            _searchState.update { it.copy(isScanning = true) }
            val all = fileRepository.getAllFiles()
            _searchState.update { state ->
                state.copy(
                    allIndexedFiles = all,
                    results = applySearchFilters(all, state.query, state.extensionFilter, state.typeFilter, state.sizeFilter),
                    isScanning = false
                )
            }
        }
    }

    fun updateSearchQuery(query: String) {
        _searchState.update { state ->
            state.copy(
                query = query,
                results = applySearchFilters(state.allIndexedFiles, query, state.extensionFilter, state.typeFilter, state.sizeFilter)
            )
        }
    }

    fun updateExtensionFilter(ext: String) {
        _searchState.update { state ->
            state.copy(
                extensionFilter = ext,
                results = applySearchFilters(state.allIndexedFiles, state.query, ext, state.typeFilter, state.sizeFilter)
            )
        }
    }

    fun updateTypeFilter(type: FileTypeFilter) {
        _searchState.update { state ->
            state.copy(
                typeFilter = type,
                results = applySearchFilters(state.allIndexedFiles, state.query, state.extensionFilter, type, state.sizeFilter)
            )
        }
    }

    fun updateSizeFilter(size: SizeFilter) {
        _searchState.update { state ->
            state.copy(
                sizeFilter = size,
                results = applySearchFilters(state.allIndexedFiles, state.query, state.extensionFilter, state.typeFilter, size)
            )
        }
    }

    private fun applySearchFilters(
        all: List<ManagedFile>,
        query: String,
        ext: String,
        type: FileTypeFilter,
        size: SizeFilter
    ): List<ManagedFile> {
        val cleanQuery = query.trim().lowercase()
        val cleanExt = ext.trim().removePrefix(".").lowercase()
        return all.filter { f ->
            val matchName = cleanQuery.isBlank() || f.name.lowercase().contains(cleanQuery)
            val matchExt = cleanExt.isBlank() || f.extension == cleanExt
            val matchType = type == FileTypeFilter.ALL || f.typeCategory == type
            val matchSize = when (size) {
                SizeFilter.ANY -> true
                SizeFilter.SMALL -> !f.isDirectory && f.sizeBytes < 1024L * 1024L
                SizeFilter.MEDIUM -> !f.isDirectory && f.sizeBytes in (1024L * 1024L)..(20L * 1024L * 1024L)
                SizeFilter.LARGE -> !f.isDirectory && f.sizeBytes > 20L * 1024L * 1024L
            }
            matchName && matchExt && matchType && matchSize
        }
    }
}
