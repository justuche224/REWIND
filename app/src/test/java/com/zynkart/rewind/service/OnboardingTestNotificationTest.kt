package com.zynkart.rewind.service

import android.Manifest
import android.app.Application
import android.app.NotificationManager
import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.disguise.LauncherSwitcher
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

class OnboardingTestNotificationTest {
    @Test
    fun recognisesOwnTestNotificationOnly() {
        assertTrue(
            OnboardingTestNotification.isTestNotification(
                "com.zynkart.rewind", "com.zynkart.rewind", "rewind_onboarding_test"
            )
        )
        assertFalse(
            OnboardingTestNotification.isTestNotification(
                "com.zynkart.rewind", "com.zynkart.rewind", null
            )
        )
        assertFalse(
            OnboardingTestNotification.isTestNotification(
                "com.whatsapp", "com.zynkart.rewind", "rewind_onboarding_test"
            )
        )
    }

    @Test
    fun awaitPingTimesOut() = runTest {
        assertFalse(awaitTestPing(postedAt = 1_000, ping = MutableStateFlow(null), timeoutMs = 10_000))
    }

    @Test
    fun awaitPingIgnoresStalePing() = runTest {
        val ping = MutableStateFlow<Long?>(500)
        assertFalse(awaitTestPing(1_000, ping, 10_000))
    }

    @Test
    fun awaitPingSucceeds() = runTest {
        val ping = MutableStateFlow<Long?>(null)
        launch {
            delay(200)
            ping.value = 1_500
        }
        assertTrue(awaitTestPing(1_000, ping, 10_000))
    }
}

/** The test notification names the real app, so it must never be posted while the disguise is on. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class OnboardingTestNotificationDisguiseTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val nm = ctx.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

    @Before fun setUp() {
        shadowOf(ctx as Application).grantPermissions(Manifest.permission.POST_NOTIFICATIONS)
    }

    @After fun tearDown() {
        ctx.packageManager.setComponentEnabledSetting(
            ComponentName(ctx, "com.zynkart.rewind.PuzzlesLauncher"),
            PackageManager.COMPONENT_ENABLED_STATE_DEFAULT,
            PackageManager.DONT_KILL_APP
        )
    }

    @Test fun postsWhenNotDisguised() {
        assertTrue(OnboardingTestNotification.post(ctx))
        assertEquals(1, nm.activeNotifications.size)
    }

    @Test fun refusesWhileDisguised() {
        LauncherSwitcher.apply(ctx, disguised = true)

        assertFalse(OnboardingTestNotification.post(ctx))
        assertEquals(0, nm.activeNotifications.size)
        assertNull(nm.getNotificationChannel(OnboardingTestNotification.CHANNEL_ID))
    }
}
