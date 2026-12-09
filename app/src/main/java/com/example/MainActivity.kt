package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.archive.ArchiveViewModel
import com.example.ui.auth.AuthViewModel
import com.example.ui.backup.BackupViewModel
import com.example.ui.files.FileManagerViewModel
import com.example.ui.navigation.AppNavigation
import com.example.ui.settings.SettingsViewModel
import com.example.ui.theme.MatrixFileManagerTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        val app = application as MatrixFileManagerApp

        setContent {
            val prefs by app.settingsStore.preferencesFlow.collectAsStateWithLifecycle(
                initialValue = com.example.data.local.AppPreferences()
            )

            val factory = object : ViewModelProvider.Factory {
                @Suppress("UNCHECKED_CAST")
                override fun <T : ViewModel> create(modelClass: Class<T>): T {
                    return when (modelClass) {
                        AuthViewModel::class.java -> AuthViewModel(app.authRepository, app.settingsStore)
                        FileManagerViewModel::class.java -> FileManagerViewModel(
                            app.fileRepository,
                            app.tokenStore,
                            app.settingsStore
                        )
                        ArchiveViewModel::class.java -> ArchiveViewModel(
                            app.archiveEngine,
                            app.fileRepository,
                            app.settingsStore
                        )
                        BackupViewModel::class.java -> BackupViewModel(
                            app,
                            app.backupRepository,
                            app.settingsStore
                        )
                        SettingsViewModel::class.java -> SettingsViewModel(
                            app,
                            app.settingsStore,
                            app.tokenStore,
                            app.authRepository,
                            app.backupRepository,
                            app.database
                        )
                        else -> throw IllegalArgumentException("Unknown ViewModel: ${modelClass.name}")
                    } as T
                }
            }

            val authViewModel: AuthViewModel = viewModel(factory = factory)
            val fileManagerViewModel: FileManagerViewModel = viewModel(factory = factory)
            val archiveViewModel: ArchiveViewModel = viewModel(factory = factory)
            val backupViewModel: BackupViewModel = viewModel(factory = factory)
            val settingsViewModel: SettingsViewModel = viewModel(factory = factory)

            MatrixFileManagerTheme(darkTheme = prefs.darkTheme) {
                AppNavigation(
                    authViewModel = authViewModel,
                    fileManagerViewModel = fileManagerViewModel,
                    archiveViewModel = archiveViewModel,
                    backupViewModel = backupViewModel,
                    settingsViewModel = settingsViewModel
                )
            }
        }
    }
}
