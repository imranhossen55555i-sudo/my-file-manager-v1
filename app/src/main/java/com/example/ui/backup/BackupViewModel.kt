package com.example.ui.backup

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.AutoBackupFrequency
import com.example.data.local.SettingsDataStore
import com.example.data.local.db.BackupRecordEntity
import com.example.data.repository.BackupRepository
import com.example.worker.SyncAndBackupWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BackupUiState(
    val backups: List<BackupRecordEntity> = emptyList(),
    val pendingSyncCount: Int = 0,
    val stagedPaths: List<String> = emptyList(),
    val backupName: String = "vault_backup_${System.currentTimeMillis() % 10000}",
    val encryptBackup: Boolean = true,
    val isWorking: Boolean = false,
    val statusMessage: String? = null,
    val errorMessage: String? = null
)

class BackupViewModel(
    private val appContext: Context,
    private val backupRepository: BackupRepository,
    private val settingsStore: SettingsDataStore
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    private val _uiState = MutableStateFlow(BackupUiState())
    val uiState: StateFlow<BackupUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch {
            backupRepository.observeBackups().collect { list ->
                _uiState.update { it.copy(backups = list) }
            }
        }
        viewModelScope.launch {
            backupRepository.observePendingCount().collect { count ->
                _uiState.update { it.copy(pendingSyncCount = count) }
            }
        }
    }

    fun setStagedPaths(paths: List<String>) {
        _uiState.update { it.copy(stagedPaths = paths) }
    }

    fun updateBackupName(name: String) = _uiState.update { it.copy(backupName = name) }
    fun updateEncryptBackup(enabled: Boolean) = _uiState.update { it.copy(encryptBackup = enabled) }

    fun refreshFromCloud() {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null) }
            backupRepository.flushPendingSyncQueue()
            val res = backupRepository.refreshBackupHistory()
            _uiState.update {
                it.copy(
                    isWorking = false,
                    statusMessage = if (res.isSuccess) "Synced with Railway Cloud" else null,
                    errorMessage = res.exceptionOrNull()?.message
                )
            }
        }
    }

    fun startManualBackup() {
        val s = _uiState.value
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            backupRepository.createAndUploadBackup(
                sourcePaths = s.stagedPaths,
                backupName = s.backupName,
                backupType = "MANUAL",
                encryptArchive = s.encryptBackup
            ).fold(
                onSuccess = { rec ->
                    _uiState.update {
                        it.copy(
                            isWorking = false,
                            stagedPaths = emptyList(),
                            statusMessage = if (rec.status == "PENDING_UPLOAD") {
                                "Offline snapshot saved. Queued for auto-upload when online."
                            } else {
                                "Backup uploaded to S3 & logged in Railway PostgreSQL."
                            }
                        )
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun restoreBackup(record: BackupRecordEntity) {
        viewModelScope.launch {
            _uiState.update { it.copy(isWorking = true, errorMessage = null, statusMessage = null) }
            backupRepository.restoreBackup(record).fold(
                onSuccess = { count ->
                    _uiState.update {
                        it.copy(isWorking = false, statusMessage = "Restored $count file(s) to Vault/Restored/")
                    }
                },
                onFailure = { err ->
                    _uiState.update { it.copy(isWorking = false, errorMessage = err.message) }
                }
            )
        }
    }

    fun deleteBackup(record: BackupRecordEntity) {
        viewModelScope.launch {
            backupRepository.deleteBackup(record)
            _uiState.update { it.copy(statusMessage = "Deleted backup: ${record.backupName}") }
        }
    }

    fun setBackupSchedule(freq: AutoBackupFrequency) {
        viewModelScope.launch {
            settingsStore.setAutoBackupFrequency(freq)
            SyncAndBackupWorker.scheduleAutomaticBackup(appContext, freq)
            _uiState.update { it.copy(statusMessage = "Auto backup schedule: ${freq.label}") }
        }
    }
}
