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
}
