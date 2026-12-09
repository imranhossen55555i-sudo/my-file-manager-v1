package com.example

import android.app.Application
import com.example.data.local.EncryptedTokenStore
import com.example.data.local.SettingsDataStore
import com.example.data.local.db.AppDatabase
import com.example.data.remote.ApiClient
import com.example.data.repository.AuthRepository
import com.example.data.repository.BackupRepository
import com.example.data.repository.FileRepository
import com.example.domain.archive.ArchiveEngine
import com.example.domain.file.FileManagerEngine
import com.example.worker.SyncAndBackupWorker

class MatrixFileManagerApp : Application() {
    lateinit var database: AppDatabase
        private set
    lateinit var tokenStore: EncryptedTokenStore
        private set
    lateinit var settingsStore: SettingsDataStore
        private set
    lateinit var apiClient: ApiClient
        private set
    lateinit var fileEngine: FileManagerEngine
        private set
    lateinit var archiveEngine: ArchiveEngine
        private set
    lateinit var authRepository: AuthRepository
        private set
    lateinit var fileRepository: FileRepository
        private set
    lateinit var backupRepository: BackupRepository
        private set

    override fun onCreate() {
        super.onCreate()
        database = AppDatabase.getInstance(this)
        tokenStore = EncryptedTokenStore(this)
        settingsStore = SettingsDataStore(this)
        apiClient = ApiClient(tokenStore)
        fileEngine = FileManagerEngine(this).apply { ensureDefaultDirectoryStructure() }
        archiveEngine = ArchiveEngine()
        authRepository = AuthRepository(tokenStore, settingsStore, apiClient)
        fileRepository = FileRepository(database, fileEngine, tokenStore, settingsStore, apiClient)
        backupRepository = BackupRepository(
            context = this,
            db = database,
            fileEngine = fileEngine,
            archiveEngine = archiveEngine,
            tokenStore = tokenStore,
            settingsStore = settingsStore,
            apiClient = apiClient
        )
        SyncAndBackupWorker.triggerImmediateSync(this)
    }
}
