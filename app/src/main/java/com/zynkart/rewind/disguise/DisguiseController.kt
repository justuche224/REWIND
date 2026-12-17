package com.zynkart.rewind.disguise

import android.content.Context
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Turns the puzzle-game disguise on and off. Runs on the caller's coroutine and never starts
 * activities: after [turnOn] the caller opens the game and closes Rewind.
 */
class DisguiseController(
    context: Context,
    private val prefs: DisguisePreferences,
    private val applyLauncher: (Context, Boolean) -> Unit = LauncherSwitcher::apply,
) {
    private val context = context.applicationContext

    /**
     * Throws [IllegalArgumentException] for an invalid code, before anything changes. If a later step
     * fails, everything is rolled back (the stored code first) and the error is rethrown, so a user told
     * "it failed" is never left with a code they didn't confirm.
     */
    suspend fun turnOn(code: String) {
        prefs.setCode(code)
        try {
            // Alerts posted before the disguise must not open (or show) the real app afterwards.
            DisguiseAlerts.cancelAllAlerts(context)
            DisguiseAlerts.applyChannels(context, disguised = true)
            applyLauncher(context, true)
        } catch (e: Exception) {
            // Each step on its own, and even if the caller was cancelled.
            withContext(NonCancellable) {
                runCatching { prefs.clear() }
                runCatching { DisguiseAlerts.applyChannels(context, disguised = false) }
                runCatching { applyLauncher(context, false) }
            }
            throw e
        }
    }

    suspend fun turnOff() {
        DisguiseAlerts.applyChannels(context, disguised = false)
        applyLauncher(context, false)
        // Last, so a failure above leaves the disguise on and the app's start-up reconcile repairs the launcher.
        prefs.clear()
    }

    suspend fun changeCode(code: String) {
        prefs.setCode(code)
    }
}
