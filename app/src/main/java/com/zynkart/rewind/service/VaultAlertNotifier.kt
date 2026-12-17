package com.zynkart.rewind.service

import android.Manifest
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import androidx.core.app.NotificationCompat
import androidx.core.app.NotificationManagerCompat
import androidx.core.content.ContextCompat
import com.zynkart.rewind.VaultActivity
import com.zynkart.rewind.R
import com.zynkart.rewind.disguise.DisguiseAlerts
import com.zynkart.rewind.puzzles.PuzzlesActivity

object VaultAlertNotifier {

    const val EXTRA_CONVERSATION_ID = "extra_conversation_id"

    private const val CHANNEL_ID = "rewind_quiet_alerts"
    private const val CHANNEL_NAME = "Quiet Deletion & Edit Alerts"

    fun hasNotificationPermission(context: Context): Boolean {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) return true
        return ContextCompat.checkSelfPermission(
            context,
            Manifest.permission.POST_NOTIFICATIONS
        ) == PackageManager.PERMISSION_GRANTED
    }

    fun postQuietEventAlert(context: Context, event: VaultAlertEvent, disguised: Boolean) {
        if (!hasNotificationPermission(context)) return
        if (disguised) {
            postDisguisedAlert(context)
            return
        }
        ensureChannel(context)

        val launchIntent = Intent(context, VaultActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_SINGLE_TOP or
                Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra(EXTRA_CONVERSATION_ID, event.conversationId)
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            event.conversationId.toInt(),
            launchIntent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        val actionWord = if (event.isDeleted) "Deleted message saved" else "Edited message saved"
        val title = "$actionWord • ${event.conversationTitle}"
        val body = "${event.senderName} (${event.appName}): ${event.previewText.take(140)}"

        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_launcher_monochrome)
            .setContentTitle(title)
            .setContentText(body)
            .setStyle(NotificationCompat.BigTextStyle().bigText(body))
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setCategory(NotificationCompat.CATEGORY_STATUS)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()

        runCatching {
            val notifId = ((event.conversationId * 31L) + if (event.isDeleted) 1L else 2L).toInt()
            NotificationManagerCompat.from(context).notify(notifId, notification)
        }
    }

    /** Reads nothing from the event: the alert must reveal nothing. */
    private fun postDisguisedAlert(context: Context) {
        DisguiseAlerts.ensureChannel(context)
        val launchIntent = Intent(context, PuzzlesActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or
                Intent.FLAG_ACTIVITY_CLEAR_TOP or
                Intent.FLAG_ACTIVITY_SINGLE_TOP
        }
        val pendingIntent = PendingIntent.getActivity(
            context,
            DisguiseAlerts.NOTIFICATION_ID,
            launchIntent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
        val (title, text) = DisguiseAlerts.content(DisguiseAlerts.todaysIndex())
        val notification = NotificationCompat.Builder(context, DisguiseAlerts.CHANNEL_ID)
            .setSmallIcon(R.drawable.ic_stat_puzzles)
            .setContentTitle(title)
            .setContentText(text)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .setSilent(true)
            .setAutoCancel(true)
            .setContentIntent(pendingIntent)
            .build()
        runCatching {
            NotificationManagerCompat.from(context).notify(DisguiseAlerts.NOTIFICATION_ID, notification)
        }
    }

    private fun ensureChannel(context: Context) {
        if (Build.VERSION.SDK_INT < Build.VERSION_CODES.O) return
        val manager = context.getSystemService(Context.NOTIFICATION_SERVICE) as? NotificationManager ?: return
        if (manager.getNotificationChannel(CHANNEL_ID) != null) return

        val channel = NotificationChannel(
            CHANNEL_ID,
            CHANNEL_NAME,
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = "Silent local alerts when a monitored message is deleted or edited."
            setShowBadge(false)
            enableLights(false)
            enableVibration(false)
            setSound(null, null)
        }
        manager.createNotificationChannel(channel)
    }
}
