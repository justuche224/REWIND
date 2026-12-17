package com.zynkart.rewind.disguise

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.puzzles.PuzzlesActivity
import com.zynkart.rewind.service.VaultAlertEvent
import com.zynkart.rewind.service.VaultAlertNotifier
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class DisguiseAlertsTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val event = VaultAlertEvent(
        conversationId = 42L,
        appName = "WhatsApp",
        conversationTitle = "Mum",
        senderName = "Ada",
        previewText = "secret",
        isDeleted = true
    )

    @Before
    fun setUp() {
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @Test
    fun disguisedAlertHasNoEventDetails() {
        VaultAlertNotifier.postQuietEventAlert(ctx, event, disguised = true)

        val active = nm.activeNotifications
        assertEquals(1, active.size)
        val sbn = active[0]
        assertEquals(DisguiseAlerts.NOTIFICATION_ID, sbn.id)
        assertEquals(DisguiseAlerts.CHANNEL_ID, sbn.notification.channelId)
        val extras = sbn.notification.extras
        assertEquals("Puzzles", extras.getCharSequence("android.title").toString())
        // Only user-visible text: other extras (appInfo, package) legitimately hold the package name.
        val everything = listOf("android.title", "android.text", "android.bigText", "android.subText", "android.infoText")
            .joinToString(" ") { extras.getCharSequence(it)?.toString().orEmpty() }
        for (word in listOf("Mum", "Ada", "secret", "WhatsApp", "deleted", "edited", "Rewind")) {
            assertFalse("leaked $word", everything.contains(word, ignoreCase = true))
        }
    }

    @Test
    fun disguisedAlertOpensPuzzles() {
        VaultAlertNotifier.postQuietEventAlert(ctx, event, disguised = true)

        val pending = nm.activeNotifications[0].notification.contentIntent
        val intent = shadowOf(pending).savedIntent
        assertEquals(PuzzlesActivity::class.java.name, intent.component?.className)
        assertNull(intent.extras?.keySet()?.firstOrNull())
    }

    @Test
    fun burstCollapsesToOne() {
        repeat(5) { VaultAlertNotifier.postQuietEventAlert(ctx, event.copy(conversationId = it + 1L), true) }
        assertEquals(1, nm.activeNotifications.size)
    }

    @Test
    fun channelSwap() {
        nm.createNotificationChannel(
            NotificationChannel("rewind_quiet_alerts", "Quiet", NotificationManager.IMPORTANCE_LOW)
        )

        DisguiseAlerts.applyChannels(ctx, disguised = true)
        assertNull(nm.getNotificationChannel("rewind_quiet_alerts"))
        val game = nm.getNotificationChannel("puzzles_daily")
        assertNotNull(game)
        assertEquals("Daily challenges", game.name.toString())

        DisguiseAlerts.applyChannels(ctx, disguised = false)
        assertNull(nm.getNotificationChannel("puzzles_daily"))
    }

    @Test
    fun undisguisedAlertUnchanged() {
        VaultAlertNotifier.postQuietEventAlert(ctx, event, disguised = false)

        val sbn = nm.activeNotifications.single()
        assertEquals("rewind_quiet_alerts", sbn.notification.channelId)
        assertTrue(
            sbn.notification.extras.getCharSequence("android.title").toString()
                .startsWith("Deleted message saved")
        )
    }

    @Test
    fun contentWrapsAndStaysNeutral() {
        val texts = (0..5).map { DisguiseAlerts.content(it).second }
        assertEquals(texts.take(3), texts.drop(3))
        assertEquals(3, texts.toSet().size)
        assertEquals("Puzzles", DisguiseAlerts.content(-1).first)
    }

    @Test
    fun cancelAllAlertsClearsPosted() {
        VaultAlertNotifier.postQuietEventAlert(ctx, event, disguised = true)
        DisguiseAlerts.cancelAllAlerts(ctx)
        assertEquals(0, nm.activeNotifications.size)
    }

    @Test
    fun disguisedChannelsNameNothingReal() {
        nm.createNotificationChannel(
            NotificationChannel("rewind_quiet_alerts", "Quiet", NotificationManager.IMPORTANCE_LOW)
        )
        nm.createNotificationChannel(
            NotificationChannel("rewind_setup_test", "Rewind test", NotificationManager.IMPORTANCE_LOW)
        )

        DisguiseAlerts.applyChannels(ctx, disguised = true)

        assertNull(nm.getNotificationChannel("rewind_setup_test"))
        val banned = Regex("rewind|deleted|edited|message|archive|vault", RegexOption.IGNORE_CASE)
        val names = nm.notificationChannels.map { it.name.toString() }
        assertTrue(names.isNotEmpty())
        assertFalse("found: $names", names.any { banned.containsMatchIn(it) })
    }
}
