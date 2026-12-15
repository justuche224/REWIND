package com.zynkart.rewind.onboarding

import android.content.ActivityNotFoundException
import android.content.ComponentName
import android.provider.Settings
import com.zynkart.rewind.service.EchoNotificationListenerService
import com.zynkart.rewind.ui.screens.onboarding.flow.SystemSetupIntents
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SystemSetupIntentsTest {
    private val context = RuntimeEnvironment.getApplication()

    @Test
    fun notificationAccessOpensOwnListenerDetailsOnSdk36() {
        val intent = SystemSetupIntents.notificationAccess(context)

        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS, intent.action)
        assertEquals(
            ComponentName(context, EchoNotificationListenerService::class.java).flattenToString(),
            intent.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME)
        )
        assertNull(intent.data)
    }

    @Test
    fun notificationAccessOpensListenerListOnSdk29() {
        val intent = SystemSetupIntents.notificationAccess(context, sdkInt = 29)

        assertEquals(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS, intent.action)
        assertNull(intent.getStringExtra(Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME))
        assertNull(intent.data)
    }

    @Test
    fun batteryRequestsExemptionWithDialog() {
        val intent = SystemSetupIntents.battery(context, hasBatteryDialog = true)

        assertEquals(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, intent.action)
        assertEquals("package:${context.packageName}", intent.dataString)
    }

    @Test
    fun batteryOpensOptimizationListWithoutDialog() {
        val intent = SystemSetupIntents.battery(context, hasBatteryDialog = false)

        assertEquals(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS, intent.action)
        assertNull(intent.data)
    }

    @Test
    fun accessFallsBackToListWhenDetailScreenIsMissing() {
        val tried = mutableListOf<String?>()
        val opened = SystemSetupIntents.openNotificationAccess(context) { intent ->
            tried += intent.action
            if (intent.action == Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS) {
                throw ActivityNotFoundException()
            }
        }
        assertTrue(opened)
        assertEquals(
            listOf(
                Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS,
                Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS,
            ),
            tried
        )
    }

    @Test
    fun accessUsesDetailScreenWhenItExists() {
        val tried = mutableListOf<String?>()
        assertTrue(SystemSetupIntents.openNotificationAccess(context) { tried += it.action })
        assertEquals(listOf(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS), tried)
    }

    @Test
    fun accessReportsFailureWhenNothingOpens() {
        assertFalse(SystemSetupIntents.openNotificationAccess(context) { throw ActivityNotFoundException() })
    }

    @Test
    fun batteryFallsBackToAppDetails() {
        val tried = mutableListOf<String?>()
        val opened = SystemSetupIntents.openBattery(context, hasBatteryDialog = true) { intent ->
            tried += intent.action
            if (intent.action == Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS) throw ActivityNotFoundException()
        }
        assertTrue(opened)
        assertEquals(
            listOf(Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS, Settings.ACTION_APPLICATION_DETAILS_SETTINGS),
            tried
        )
    }
}
