package com.zynkart.rewind.ui.screens.onboarding.flow

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import android.provider.Settings
import com.zynkart.rewind.BuildConfig
import com.zynkart.rewind.service.EchoNotificationListenerService

object SystemSetupIntents {
    fun notificationAccess(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Intent {
        return if (sdkInt >= Build.VERSION_CODES.R) {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS).putExtra(
                Settings.EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME,
                ComponentName(context, EchoNotificationListenerService::class.java).flattenToString()
            )
        } else {
            Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)
        }
    }

    fun battery(context: Context, hasBatteryDialog: Boolean = BuildConfig.HAS_BATTERY_DIALOG): Intent {
        return if (hasBatteryDialog) {
            Intent(
                Settings.ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS,
                Uri.fromParts("package", context.packageName, null)
            )
        } else {
            Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        }
    }

    fun batteryFallback(context: Context): Intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
        Uri.fromParts("package", context.packageName, null)
    )

    /** The full listener list; it exists almost everywhere, unlike the per-app detail screen. */
    fun notificationAccessFallback(): Intent = Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)

    /** Opens access settings, falling back to the list. Returns false if nothing opened. */
    fun openNotificationAccess(
        context: Context,
        sdkInt: Int = Build.VERSION.SDK_INT,
        start: (Intent) -> Unit = context::startActivity,
    ): Boolean = startFirst(start, notificationAccess(context, sdkInt), notificationAccessFallback())

    /** Opens battery settings, falling back to the app's details. Returns false if nothing opened. */
    fun openBattery(
        context: Context,
        hasBatteryDialog: Boolean = BuildConfig.HAS_BATTERY_DIALOG,
        start: (Intent) -> Unit = context::startActivity,
    ): Boolean = startFirst(start, battery(context, hasBatteryDialog), batteryFallback(context))

    private fun startFirst(start: (Intent) -> Unit, vararg intents: Intent): Boolean =
        intents.any { intent ->
            intent.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            runCatching { start(intent) }.isSuccess
        }
}
