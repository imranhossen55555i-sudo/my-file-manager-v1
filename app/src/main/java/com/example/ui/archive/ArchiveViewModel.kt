package com.example.ui.archive

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.SettingsDataStore
import com.example.data.repository.FileRepository
import com.example.domain.archive.ArchiveCompressionLevel
import com.example.domain.archive.ArchiveCreateRequest
import com.example.domain.archive.ArchiveCreationFormat
import com.example.domain.archive.ArchiveEngine
import com.example.domain.archive.ArchiveEntryInfo
import com.example.domain.model.FileCategory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.io.File

data class ArchiveUiState(
    val selectedSourcePaths: List<String> = emptyList(),
    val archiveName: String = "matrix_bundle_${System.currentTimeMillis() % 10000}",
    val format: ArchiveCreationFormat = ArchiveCreationFormat.ZIP,
    val compressionLevel: ArchiveCompressionLevel = ArchiveCompressionLevel.NORMAL,
    val password: String = "",
    val destinationCategory: FileCategory = FileCategory.ARCHIVES,
    val splitEnabled: Boolean = false,
    val splitSizeMb: String = "10",
    val activeArchivePath: String? = null,
    val browsePassword: String = "",
    val entries: List<ArchiveEntryInfo> = emptyList(),
    val isWorking: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class ArchiveViewModel(
    private val archiveEngine: ArchiveEngine,
    private val fileRepository: FileRepository,
    settingsStore: SettingsDataStore
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    private val _uiState = MutableStateFlow(ArchiveUiState())
    val uiState: StateFlow<ArchiveUiState> = _uiState.asStateFlow()

    fun setSourcePaths(paths: List<String>) {
        _uiState.update { it.copy(selectedSourcePaths = paths, errorMessage = null, statusMessage = null) }
    }

    fun updateArchiveName(v: String) = _uiState.update { it.copy(archiveName = v) }
    fun updateFormat(f: ArchiveCreationFormat) = _uiState.update {
        it.copy(format = f, splitEnabled = if (f == ArchiveCreationFormat.ZIP) it.splitEnabled else false)
    }
    fun updateCompressionLevel(c: ArchiveCompressionLevel) = _uiState.update { it.copy(compressionLevel = c) }
    fun updatePassword(p: String) = _uiState.update { it.copy(password = p) }
    fun updateDestinationCategory(cat: FileCategory) = _uiState.update { it.copy(destinationCategory = cat) }
    fun updateSplitEnabled(enabled: Boolean) = _uiState.update { it.copy(splitEnabled = enabled) }
    fun updateSplitSizeMb(v: String) = _uiState.update { it.copy(splitSizeMb = v.filter { ch -> ch.isDigit() }) }
    fun updateBrowsePassword(v: String) = _uiState.update { it.copy(browsePassword = v) }

    fun createArchive() {
        val s = _uiState.value
        if (s.selectedSourcePaths.isEmpty()) {
            _uiState.update { it.copy(errorMessage = "Select at least one file or folder first.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            val destDir = File(fileRepository.resolveCategoryRootPath(s.destinationCategory))
            val splitMb = s.splitSizeMb.toIntOrNull()?.coerceAtLeast(1) ?: 10
            val res = archiveEngine.createArchive(
                ArchiveCreateRequest(
                    sourcePaths = s.selectedSourcePaths,
                    archiveName = s.archiveName,
                    format = s.format,
                    compressionLevel = s.compressionLevel,
                    password = s.password,
                    destinationDir = destDir,
                    splitEnabled = s.splitEnabled,
                    splitSizeMb = splitMb
                )
            )
            res.fold(
                onSuccess = { outFile ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            activeArchivePath = outFile.absolutePath,
                            statusMessage = "Archive created: ${outFile.name}"
                        )
                    }
                    openArchiveForBrowsing(outFile.absolutePath)
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isWorking = false, errorMessage = err.message ?: "Archive creation failed")
                    }
                }
            )
        }
    }

    fun openArchiveForBrowsing(path: String) {
        viewModelScope.launch {
            _uiState.update {
                it.copy(activeArchivePath = path, isWorking = true, errorMessage = null)
            }
            val file = File(path)
            val pass = _uiState.value.browsePassword.ifBlank { null }
            archiveEngine.listEntries(file, pass).fold(
                onSuccess = { list ->
                    _uiState.update { it.copy(isWorking = false, entries = list) }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            entries = emptyList(),
                            errorMessage = err.message ?: "Unable to read archive"
                        )
                    }
                }
            )
        }
    }

    fun extractActiveArchive() {
        val path = _uiState.value.activeArchivePath ?: return
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            val archiveFile = File(path)
            val folderName = archiveFile.nameWithoutExtension.ifBlank { "extracted" }
            val baseDest = File(fileRepository.resolveCategoryRootPath(_uiState.value.destinationCategory), folderName)
            val pass = _uiState.value.browsePassword.ifBlank { null }
            archiveEngine.extractArchive(archiveFile, baseDest, pass).fold(
                onSuccess = { count ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            statusMessage = "Extracted $count item(s) to ${baseDest.name}/"
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update {
                        it.copy(isWorking = false, errorMessage = err.message ?: "Extraction failed")
                    }
                }
            )
        }
    }
}
