package com.zynkart.rewind.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.zynkart.rewind.EchoVaultApp
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.data.repository.VaultRepository
import com.zynkart.rewind.worker.WorkScheduler
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EchoNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val burstLock = Any()
    private var mediaBurstJob: Job? = null

    override fun onListenerConnected() {
        super.onListenerConnected()
        _isConnected.value = true
        // Backfill unread active notifications already sitting in the shade
        serviceScope.launch {
            val active = runCatching { activeNotifications }.getOrNull().orEmpty()
                .sortedBy { it.postTime }
            for (sbn in active) {
                ingestStatusBarNotification(sbn = sbn, allowAutoSafScan = false)
            }
        }
    }

    override fun onListenerDisconnected() {
        super.onListenerDisconnected()
        _isConnected.value = false
    }

    override fun onNotificationPosted(sbn: StatusBarNotification?) {
        val pkg = sbn?.packageName ?: return
        if (OnboardingTestNotification.isTestNotification(pkg, packageName, sbn.tag)) {
            _testPingAt.value = System.currentTimeMillis()
            return
        }
        serviceScope.launch {
            ingestStatusBarNotification(sbn = sbn, allowAutoSafScan = true)
        }
    }

    private suspend fun ingestStatusBarNotification(
        sbn: StatusBarNotification,
        allowAutoSafScan: Boolean
    ) {
        val pkg = sbn.packageName ?: return
        if (pkg == applicationContext.packageName) return

        val app = applicationContext as? EchoVaultApp ?: return
        val dao = app.database.dao()
        var monitored = dao.getMonitoredApp(pkg)
        if (monitored == null) {
            val isMessaging = pkg in VaultRepository.DEFAULT_MESSAGING_PACKAGES
            val label = resolveAppLabel(pkg)
            val candidate = MonitoredAppEntity(
                packageName = pkg,
                appLabel = label,
                isMessagingDefault = isMessaging,
                isEnabled = isMessaging,
                capturedCount = 0
            )
            dao.insertMonitoredApps(listOf(candidate))
            // Re-read after IGNORE insert so any concurrent sync/user toggle is honored
            monitored = dao.getMonitoredApp(pkg) ?: candidate
        }

        if (!monitored.isEnabled) return

        val prefs = app.preferences.getSettings()
        val engine = NotificationIngestionEngine(
            context = applicationContext,
            dao = dao,
            fileManager = app.fileManager,
            database = app.database
        )
        val payload = engine.parseNotification(
            sbn = sbn,
            appLabel = monitored.appLabel,
            skipOtpMessages = prefs.skipOtpMessages
        ) ?: return
        val result = engine.ingest(payload)

        if (allowAutoSafScan && prefs.alertOnDeleteOrEdit) {
            val latestEvent = result.deletedEvents.lastOrNull() ?: result.editedEvents.lastOrNull()
            if (latestEvent != null) {
                // A read error must not crash the listener; the disguised alert is the safe default.
                val disguised = runCatching { app.disguisePreferences.isEnabled() }.getOrDefault(true)
                VaultAlertNotifier.postQuietEventAlert(applicationContext, latestEvent, disguised)
            }
        }

        if (allowAutoSafScan && result.anyChanged && payload.indicatesMediaAttachment) {
            if (prefs.autoScanSafOnNotification && dao.getEnabledWatchedFolders().isNotEmpty()) {
                scheduleAutoDownloadCaptureBurst(app)
            }
        }
    }

    /**
     * Chat apps often post a media notification before auto-download finishes writing the file.
     * Run a debounced staggered burst (+3s, +10s, +25s) right inside the active listener plus a
     * +45s WorkManager sweep so photos, voice notes, and videos are caught as soon as download completes.
     */
    private fun scheduleAutoDownloadCaptureBurst(app: EchoVaultApp) {
        WorkScheduler.enqueueDelayedSafScan(applicationContext, delaySeconds = 45L)
        synchronized(burstLock) {
            mediaBurstJob?.cancel()
            mediaBurstJob = serviceScope.launch {
                val stepDelaysMs = longArrayOf(3_000L, 7_000L, 15_000L) // t = +3s, +10s, +25s
                for (waitMs in stepDelaysMs) {
                    delay(waitMs)
                    try {
                        app.safSyncEngine.syncAllEnabledFolders()
                    } catch (ce: CancellationException) {
                        throw ce
                    } catch (_: Throwable) {
                        // Best-effort staggered capture; next pass or WorkManager will retry
                    }
                }
            }
        }
    }

    override fun onDestroy() {
        _isConnected.value = false
        synchronized(burstLock) {
            mediaBurstJob?.cancel()
            mediaBurstJob = null
        }
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun resolveAppLabel(packageName: String): String {
        return runCatching {
            val pm = applicationContext.packageManager
            val appInfo = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.TIRAMISU) {
                pm.getApplicationInfo(packageName, PackageManager.ApplicationInfoFlags.of(0L))
            } else {
                @Suppress("DEPRECATION")
                pm.getApplicationInfo(packageName, 0)
            }
            pm.getApplicationLabel(appInfo).toString()
        }.getOrDefault(packageName)
    }

    companion object {
        private val _isConnected = MutableStateFlow(false)
        val isConnected: StateFlow<Boolean> = _isConnected.asStateFlow()

        private val _testPingAt = MutableStateFlow<Long?>(null)
        val testPingAt: StateFlow<Long?> = _testPingAt.asStateFlow()

        fun isNotificationAccessGranted(context: Context): Boolean {
            return NotificationManagerCompat
                .getEnabledListenerPackages(context)
                .contains(context.packageName)
        }

        fun requestRebindIfPermitted(context: Context) {
            if (!isNotificationAccessGranted(context)) return
            runCatching {
                requestRebind(ComponentName(context, EchoNotificationListenerService::class.java))
            }
        }
    }
}
