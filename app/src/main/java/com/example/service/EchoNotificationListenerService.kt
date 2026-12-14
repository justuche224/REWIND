package com.example.service

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import android.service.notification.NotificationListenerService
import android.service.notification.StatusBarNotification
import androidx.core.app.NotificationManagerCompat
import com.example.EchoVaultApp
import com.example.data.local.MonitoredAppEntity
import com.example.data.repository.VaultRepository
import com.example.worker.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

class EchoNotificationListenerService : NotificationListenerService() {

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    @Volatile
    private var lastSafTriggerMs: Long = 0L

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
        if (sbn == null) return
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
            monitored = MonitoredAppEntity(
                packageName = pkg,
                appLabel = label,
                isMessagingDefault = isMessaging,
                isEnabled = isMessaging,
                capturedCount = 0
            )
            dao.insertMonitoredApps(listOf(monitored))
        }

        if (!monitored.isEnabled) return

        val prefs = app.preferences.getSettings()
        val engine = NotificationIngestionEngine(
            context = applicationContext,
            dao = dao,
            fileManager = app.fileManager
        )
        val payload = engine.parseNotification(
            sbn = sbn,
            appLabel = monitored.appLabel,
            skipOtpMessages = prefs.skipOtpMessages
        ) ?: return
        val saved = engine.ingest(payload)

        if (allowAutoSafScan && saved && payload.indicatesMediaAttachment) {
            val now = System.currentTimeMillis()
            if (prefs.autoScanSafOnNotification && (now - lastSafTriggerMs) > 20_000L) {
                lastSafTriggerMs = now
                WorkScheduler.enqueueImmediateSafScan(applicationContext)
            }
        }
    }

    override fun onDestroy() {
        _isConnected.value = false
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
