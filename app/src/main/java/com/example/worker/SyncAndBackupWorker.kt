package com.example.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import com.example.MatrixFileManagerApp
import com.example.data.local.AutoBackupFrequency
import java.util.concurrent.TimeUnit

class SyncAndBackupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    override suspend fun doWork(): Result {
        val app = applicationContext as? MatrixFileManagerApp ?: return Result.failure()
        val mode = inputData.getString(KEY_MODE) ?: MODE_SYNC

        app.backupRepository.flushPendingSyncQueue()

        if (mode == MODE_AUTO_BACKUP) {
            val freqName = inputData.getString(KEY_BACKUP_TYPE) ?: "DAILY"
            val name = "auto_${freqName.lowercase()}_${System.currentTimeMillis() % 100000}"
            app.backupRepository.createAndUploadBackup(
                sourcePaths = emptyList(),
                backupName = name,
                backupType = freqName,
                encryptArchive = true
            )
        }
        return Result.success()
    }

    companion object {
        const val KEY_MODE = "mode"
        const val KEY_BACKUP_TYPE = "backup_type"
        const val MODE_SYNC = "SYNC"
        const val MODE_AUTO_BACKUP = "AUTO_BACKUP"

        private const val UNIQUE_SYNC_WORK = "matrix_offline_sync_work"
        private const val UNIQUE_AUTO_BACKUP_WORK = "matrix_auto_backup_work"

        fun triggerImmediateSync(context: Context) {
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()
            val req = OneTimeWorkRequestBuilder<SyncAndBackupWorker>()
                .setConstraints(constraints)
                .setInputData(workDataOf(KEY_MODE to MODE_SYNC))
                .build()
            WorkManager.getInstance(context).enqueueUniqueWork(
                UNIQUE_SYNC_WORK,
                ExistingWorkPolicy.REPLACE,
                req
            )
        }

        fun scheduleAutomaticBackup(context: Context, frequency: AutoBackupFrequency) {
            val wm = WorkManager.getInstance(context)
            if (frequency == AutoBackupFrequency.OFF) {
                wm.cancelUniqueWork(UNIQUE_AUTO_BACKUP_WORK)
                return
            }
            val repeatHours = if (frequency == AutoBackupFrequency.DAILY) 24L else 24L * 7L
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .setRequiresBatteryNotLow(true)
                .build()
            val req = PeriodicWorkRequestBuilder<SyncAndBackupWorker>(repeatHours, TimeUnit.HOURS)
                .setConstraints(constraints)
                .setInputData(
                    workDataOf(
                        KEY_MODE to MODE_AUTO_BACKUP,
                        KEY_BACKUP_TYPE to frequency.name
                    )
                )
                .build()
            wm.enqueueUniquePeriodicWork(
                UNIQUE_AUTO_BACKUP_WORK,
                ExistingPeriodicWorkPolicy.UPDATE,
                req
            )
        }
    }
}
