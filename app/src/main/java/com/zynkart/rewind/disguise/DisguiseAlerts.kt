package com.zynkart.rewind.disguise

import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import android.os.Build
import androidx.core.app.NotificationManagerCompat
import com.zynkart.rewind.service.OnboardingTestNotification

/**
 * Channel swap and content for alerts posted while the puzzle-game disguise is on.
 * Nothing here may mention what the app really does.
 */
object DisguiseAlerts {
    const val CHANNEL_ID = "puzzles_daily"
    const val NOTIFICATION_ID = 7001

    private const val CHANNEL_NAME = "Daily challenges"
    private const val REAL_CHANNEL_ID = "rewind_quiet_alerts"
    private const val TITLE = "Puzzles"
    private val TEXTS = listOf(
        "New daily challenge",
        "Your daily puzzle is ready",
        "New challenge unlocked"
    )

    /** Title and text for the disguised alert; [index] is any Int and wraps. */
    fun content(index: Int): Pair<String, String> =
        TITLE to TEXTS[Math.floorMod(index, TEXTS.size)]

    /** Text index that stays fixed for a day, so a burst shows the same text. */
    fun todaysIndex(): Int = (System.currentTimeMillis() / 86_400_000L % TEXTS.size).toInt()

    /** Deletes the channel for the other mode and creates the one for this mode. */
    fun applyChannels(context: Context, disguised: Boolean) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (disguised) {
            manager.deleteNotificationChannel(REAL_CHANNEL_ID)
            // Its name says "Rewind"; it is recreated lazily if setup is replayed after turn-off.
            manager.deleteNotificationChannel(OnboardingTestNotification.CHANNEL_ID)
            ensureChannel(context)
        } else {
            manager.deleteNotificationChannel(CHANNEL_ID)
            // The real channel is recreated lazily by VaultAlertNotifier on the next alert.
        }
    }

    /** Creates the disguised channel if it is missing. */
    fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }

    /** Cancels every notification this app has posted. */
    fun cancelAllAlerts(context: Context) {
        NotificationManagerCompat.from(context).cancelAll()
    }
}
