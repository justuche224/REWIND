package com.zynkart.rewind.worker

import android.content.Context
import androidx.work.Constraints
import androidx.work.CoroutineWorker
import androidx.work.ExistingPeriodicWorkPolicy
import androidx.work.ExistingWorkPolicy
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.PeriodicWorkRequestBuilder
import androidx.work.WorkManager
import androidx.work.WorkerParameters
import com.zynkart.rewind.EchoVaultApp
import kotlinx.coroutines.CancellationException
import java.util.concurrent.TimeUnit

class HistoryCleanupWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? EchoVaultApp ?: return Result.failure()
        return try {
            app.repository.runCleanupNow()
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}

class SafMediaSyncWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {
    override suspend fun doWork(): Result {
        val app = applicationContext as? EchoVaultApp ?: return Result.failure()
        return try {
            app.safSyncEngine.syncAllEnabledFolders()
            Result.success()
        } catch (ce: CancellationException) {
            throw ce
        } catch (_: Throwable) {
            Result.retry()
        }
    }
}

object WorkScheduler {
    private const val WORK_PERIODIC_CLEANUP = "echovault_periodic_cleanup"
    private const val WORK_PERIODIC_SAF_SYNC = "echovault_periodic_saf_sync"
    private const val WORK_IMMEDIATE_SAF_SYNC = "echovault_immediate_saf_sync"
    private const val WORK_DELAYED_SAF_SYNC = "echovault_delayed_saf_sync"

    fun schedulePeriodicCleanup(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<HistoryCleanupWorker>(24, TimeUnit.HOURS)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_PERIODIC_CLEANUP,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun syncPeriodicSafSchedule(context: Context, hasEnabledFolders: Boolean) {
        if (hasEnabledFolders) {
            schedulePeriodicSafSync(context)
        } else {
            cancelPeriodicSafSync(context)
        }
    }

    fun schedulePeriodicSafSync(context: Context) {
        val constraints = Constraints.Builder()
            .setRequiresBatteryNotLow(true)
            .build()
        val request = PeriodicWorkRequestBuilder<SafMediaSyncWorker>(15, TimeUnit.MINUTES)
            .setConstraints(constraints)
            .build()
        WorkManager.getInstance(context).enqueueUniquePeriodicWork(
            WORK_PERIODIC_SAF_SYNC,
            ExistingPeriodicWorkPolicy.KEEP,
            request
        )
    }

    fun cancelPeriodicSafSync(context: Context) {
        WorkManager.getInstance(context).cancelUniqueWork(WORK_PERIODIC_SAF_SYNC)
    }

    fun enqueueImmediateSafScan(context: Context) {
        val request = OneTimeWorkRequestBuilder<SafMediaSyncWorker>().build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_IMMEDIATE_SAF_SYNC,
            ExistingWorkPolicy.KEEP,
            request
        )
    }

    fun enqueueDelayedSafScan(context: Context, delaySeconds: Long = 45L) {
        val request = OneTimeWorkRequestBuilder<SafMediaSyncWorker>()
            .setInitialDelay(delaySeconds.coerceAtLeast(1L), TimeUnit.SECONDS)
            .build()
        WorkManager.getInstance(context).enqueueUniqueWork(
            WORK_DELAYED_SAF_SYNC,
            ExistingWorkPolicy.REPLACE,
            request
        )
    }
}
