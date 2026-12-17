package com.zynkart.rewind.service

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationCompat
import com.zynkart.rewind.R
import com.zynkart.rewind.disguise.LauncherSwitcher
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

object OnboardingTestNotification {
    const val CHANNEL_ID = "rewind_setup_test"
    const val TAG = "rewind_onboarding_test"
    const val NOTIFICATION_ID = 4711

    /** Never posts while disguised: the notification and its channel name the real app. */
    fun post(context: Context): Boolean {
        if (LauncherSwitcher.isPuzzlesLauncherEnabled(context)) return false
        if (!VaultAlertNotifier.hasNotificationPermission(context)) return false
        val manager = context.getSystemService(NotificationManager::class.java) ?: return false
        if (!manager.areNotificationsEnabled()) return false

        val title = "Rewind test"
        val text = "If you can read this in Rewind, it's saving your messages."
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = manager.getNotificationChannel(CHANNEL_ID)
            if (channel?.importance == NotificationManager.IMPORTANCE_NONE) return false
            if (channel == null) {
                manager.createNotificationChannel(
                    NotificationChannel(CHANNEL_ID, title, NotificationManager.IMPORTANCE_LOW)
                )
            }
        }

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(text)
            .setStyle(NotificationCompat.BigTextStyle().bigText(text))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .build()

        return try {
            manager.notify(TAG, NOTIFICATION_ID, notification)
            true
        } catch (_: SecurityException) {
            false
        }
    }

    fun cancel(context: Context) {
        context.getSystemService(NotificationManager::class.java)?.cancel(TAG, NOTIFICATION_ID)
    }

    fun isTestNotification(pkg: String, ownPackage: String, tag: String?): Boolean =
        pkg == ownPackage && tag == TAG
}

suspend fun awaitTestPing(
    postedAt: Long,
    ping: StateFlow<Long?>,
    timeoutMs: Long = 10_000
): Boolean = withTimeoutOrNull(timeoutMs) {
    ping.first { it != null && it >= postedAt }
} != null
