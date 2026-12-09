package com.example.ui.settings

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.AppPreferences
import com.example.data.local.AuthSession
import com.example.data.local.AutoBackupFrequency
import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.db.AppDatabase
import com.example.data.local.db.PendingSyncEntity
import com.example.data.repository.AuthRepository
import com.example.data.repository.BackupRepository
import com.example.worker.SyncAndBackupWorker
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class SettingsUiState(
    val message: String? = null,
    val error: String? = null,
    val isBusy: Boolean = false
)

class SettingsViewModel(
    private val appContext: Context,
    private val settingsStore: SettingsDataStore,
    private val tokenStore: EncryptedTokenStore,
    private val authRepository: AuthRepository,
    private val backupRepository: BackupRepository,
    private val db: AppDatabase
) : ViewModel() {

    val preferences: StateFlow<AppPreferences> = settingsStore.preferencesFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AppPreferences())

    val session: StateFlow<AuthSession> = tokenStore.sessionFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), AuthSession())

    private val _uiState = MutableStateFlow(SettingsUiState())
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    fun toggleDarkTheme(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setDarkTheme(enabled)
            enqueueSettingsSync()
        }
    }

    fun toggleMatrixAnimation(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setMatrixAnimationEnabled(enabled)
            enqueueSettingsSync()
        }
    }

    fun setAnimationSpeed(speed: Float) {
        viewModelScope.launch {
            settingsStore.setAnimationSpeed(speed)
            enqueueSettingsSync()
        }
    }

    fun setAnimationBrightness(brightness: Float) {
        viewModelScope.launch {
            settingsStore.setAnimationBrightness(brightness)
            enqueueSettingsSync()
        }
    }

    fun toggleAutoSync(enabled: Boolean) {
        viewModelScope.launch {
            settingsStore.setAutoSyncEnabled(enabled)
            enqueueSettingsSync()
        }
    }

    fun setAutoBackupFrequency(freq: AutoBackupFrequency) {
        viewModelScope.launch {
            settingsStore.setAutoBackupFrequency(freq)
            SyncAndBackupWorker.scheduleAutomaticBackup(appContext, freq)
            enqueueSettingsSync()
        }
    }

    fun syncNow() {
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, message = null, error = null) }
            val count = backupRepository.flushPendingSyncQueue()
            backupRepository.refreshBackupHistory()
            _uiState.update { it.copy(isBusy = false, message = "Cloud Sync complete ($count item(s) synced).") }
        }
    }

    fun changePassword(currentPass: String, newPass: String, confirmPass: String) {
        if (newPass.length < 8) {
            _uiState.update { it.copy(error = "New password must be at least 8 characters.") }
            return
        }
        if (newPass != confirmPass) {
            _uiState.update { it.copy(error = "New passwords do not match.") }
            return
        }
        viewModelScope.launch {
            _uiState.update { it.copy(isBusy = true, error = null, message = null) }
            authRepository.changePassword(currentPass, newPass).fold(
                onSuccess = { msg -> _uiState.update { it.copy(isBusy = false, message = msg) } },
                onFailure = { err -> _uiState.update { it.copy(isBusy = false, error = err.message) } }
            )
        }
    }

    fun saveServerUrl(url: String) {
        viewModelScope.launch {
            settingsStore.setServerBaseUrl(url)
            val health = authRepository.testServerHealth(url)
            _uiState.update {
                if (health.isSuccess) it.copy(message = "Connected: ${health.getOrNull()?.status}", error = null)
                else it.copy(error = health.exceptionOrNull()?.message)
            }
        }
    }

    fun logout(onLoggedOut: () -> Unit) {
        viewModelScope.launch {
            authRepository.logout()
            onLoggedOut()
        }
    }

    fun clearBanner() {
        _uiState.update { it.copy(message = null, error = null) }
    }

    private suspend fun enqueueSettingsSync() {
        val userId = tokenStore.currentSession().userId
        if (userId.isBlank()) return
        db.pendingSyncDao().insert(
            PendingSyncEntity(
                userId = userId,
                actionType = "SETTINGS_SYNC",
                filePath = "settings",
                payloadJson = "{}"
            )
        )
        SyncAndBackupWorker.triggerImmediateSync(appContext)
    }
}
