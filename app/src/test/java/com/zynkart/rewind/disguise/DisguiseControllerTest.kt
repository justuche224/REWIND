package com.zynkart.rewind.disguise

import android.Manifest
import android.app.Application
import android.app.NotificationChannel
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.service.VaultAlertEvent
import com.zynkart.rewind.service.VaultAlertNotifier
import kotlinx.coroutines.runBlocking
import org.junit.After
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
class DisguiseControllerTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
    private val prefs = DisguisePreferences(ctx)
    private val controller = DisguiseController(ctx, prefs)
    private val rewind = ComponentName(ctx, "com.zynkart.rewind.MainActivity")
    private val puzzles = ComponentName(ctx, "com.zynkart.rewind.PuzzlesLauncher")

    private fun state(c: ComponentName) = ctx.packageManager.getComponentEnabledSetting(c)

    private fun resetAliases() {
        for (c in listOf(rewind, puzzles)) {
            ctx.packageManager.setComponentEnabledSetting(
                c, PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP
            )
        }
    }

    @Before fun setUp() = runBlocking {
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
        resetAliases()
        prefs.clear()
    }

    @After fun tearDown() = runBlocking { resetAliases(); prefs.clear() }

    @Test fun turnOnStoresCodeSwapsChannelsAndLauncher() = runBlocking {
        nm.createNotificationChannel(
            NotificationChannel("rewind_quiet_alerts", "Quiet", NotificationManager.IMPORTANCE_LOW)
        )

        controller.turnOn("2580")

        assertTrue(prefs.isEnabled())
        assertEquals(CodeCheck.Correct, prefs.check("2580"))
        assertNull(nm.getNotificationChannel("rewind_quiet_alerts"))
        assertNotNull(nm.getNotificationChannel(DisguiseAlerts.CHANNEL_ID))
        assertTrue(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(rewind))
    }

    @Test fun turnOnCancelsPostedAlerts() = runBlocking {
        val event = VaultAlertEvent(
            conversationId = 42L,
            appName = "WhatsApp",
            conversationTitle = "Mum",
            senderName = "Ada",
            previewText = "secret",
            isDeleted = true
        )
        VaultAlertNotifier.postQuietEventAlert(ctx, event, disguised = false)
        assertEquals(1, nm.activeNotifications.size)

        controller.turnOn("2580")

        assertEquals(0, nm.activeNotifications.size)
    }

    @Test fun turnOnRejectsInvalidCodeAndChangesNothing() = runBlocking {
        val result = runCatching { controller.turnOn("12a4") }
        assertTrue(result.exceptionOrNull() is IllegalArgumentException)
        assertFalse(prefs.isEnabled())
        assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
    }

    @Test fun failedTurnOnRollsBackCodeAndLauncher() = runBlocking {
        // The launcher switch half-happens, then fails.
        val failing = DisguiseController(ctx, prefs) { c, disguised ->
            LauncherSwitcher.apply(c, disguised)
            if (disguised) throw IllegalStateException("launcher refused")
        }

        val result = runCatching { failing.turnOn("2580") }

        assertTrue(result.exceptionOrNull() is IllegalStateException)
        assertFalse(prefs.isEnabled())
        assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(rewind))
        assertNull(nm.getNotificationChannel(DisguiseAlerts.CHANNEL_ID))
    }

    @Test fun turnOffRestoresEverythingAndForgetsCode() = runBlocking {
        controller.turnOn("2580")

        controller.turnOff()

        assertFalse(prefs.isEnabled())
        assertNull(nm.getNotificationChannel(DisguiseAlerts.CHANNEL_ID))
        assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(rewind))
        assertEquals(CodeCheck.Wrong, prefs.check("2580"))
    }

    @Test fun changeCodeReplacesCodeAndKeepsDisguise() = runBlocking {
        controller.turnOn("2580")

        controller.changeCode("13579")

        assertTrue(prefs.isEnabled())
        assertTrue(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
        assertEquals(CodeCheck.Wrong, prefs.check("2580"))
        assertEquals(CodeCheck.Correct, prefs.check("13579"))
    }
}
