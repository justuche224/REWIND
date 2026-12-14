package com.example.worker

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.example.EchoVaultApp
import java.util.concurrent.TimeUnit

class HistoryCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? EchoVaultApp ?: return Result.failure()
        return runCatching {
            app.repository.runCleanupNow()
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

class SafMediaSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? EchoVaultApp ?: return Result.failure()
        return runCatching {
            app.safSyncEngine.syncAllEnabledFolders()
            Result.success()
        }.getOrElse { Result.retry() }
    }
}

object WorkScheduler {
    private const val WORK_PERIODIC_CLEANUP = "echovault_periodic_cleanup"
    private const val WORK_PERIODIC_SAF_SYNC = "echovault_periodic_saf_sync"
    private const val WORK_IMMEDIATE_SAF_SYNC = "echovault_immediate_saf_sync"

    fun schedulePeriodicCleanup(context: Context) {
        val request = PeriodicWorkRequestBuilder<HistoryCleanupWorker>(24, TimeUnit.HOURS)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_PERIODIC_CLEANUP,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun schedulePeriodicSafSync(context: Context) {
        val request = PeriodicWorkRequestBuilder<SafMediaSyncWorker>(15, TimeUnit.MINUTES)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_PERIODIC_SAF_SYNC,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueImmediateSafScan(context: Context) {
        val request = OneTimeWorkRequestBuilder<SafMediaSyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_IMMEDIATE_SAF_SYNC,
            ExistingWorkPolicy.KEEP,
            request
        )
    }
}
