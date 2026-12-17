package com.zynkart.rewind.disguise

import android.content.Context

/**
 * Turns the puzzle-game disguise on and off. Runs on the caller's coroutine and never starts
 * activities: after [turnOn] the caller opens the game and closes Rewind.
 */
class DisguiseController(context: Context, private val prefs: DisguisePreferences) {
    private val context = context.applicationContext

    /** Throws [IllegalArgumentException] for an invalid code, before anything changes. */
    suspend fun turnOn(code: String) {
        prefs.setCode(code)
        // Alerts posted before the disguise must not open (or show) the real app afterwards.
        DisguiseAlerts.cancelAllAlerts(context)
        DisguiseAlerts.applyChannels(context, disguised = true)
        LauncherSwitcher.apply(context, disguised = true)
    }

    suspend fun turnOff() {
        DisguiseAlerts.applyChannels(context, disguised = false)
        LauncherSwitcher.apply(context, disguised = false)
        // Last, so a failure above leaves the disguise on and the app's start-up reconcile repairs the launcher.
        prefs.clear()
    }

    suspend fun changeCode(code: String) {
        prefs.setCode(code)
    }
}
