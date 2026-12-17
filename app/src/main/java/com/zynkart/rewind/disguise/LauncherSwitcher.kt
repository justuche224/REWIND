package com.zynkart.rewind.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager

/** Enables exactly one of the two launcher aliases: Rewind (.MainActivity) or Puzzles (.PuzzlesLauncher). */
object LauncherSwitcher {
    private const val REWIND_ALIAS = "com.zynkart.rewind.MainActivity"
    private const val PUZZLES_ALIAS = "com.zynkart.rewind.PuzzlesLauncher"

    fun apply(context: Context, disguised: Boolean) {
        val pm = context.packageManager
        // Enable the target first so the app never has zero launcher icons.
        if (disguised) {
            set(pm, ComponentName(context, PUZZLES_ALIAS), true)
            set(pm, ComponentName(context, REWIND_ALIAS), false)
        } else {
            set(pm, ComponentName(context, REWIND_ALIAS), true)
            set(pm, ComponentName(context, PUZZLES_ALIAS), false)
        }
    }

    /** The Puzzles alias defaults to disabled in the manifest, so only an explicit ENABLED counts. */
    fun isPuzzlesLauncherEnabled(context: Context): Boolean =
        context.packageManager.getComponentEnabledSetting(ComponentName(context, PUZZLES_ALIAS)) ==
            PackageManager.COMPONENT_ENABLED_STATE_ENABLED

    /** Makes the launcher match the stored code, e.g. after app data was cleared while disguised. */
    suspend fun reconcile(context: Context, prefs: DisguisePreferences) {
        val shouldDisguise = prefs.isEnabled()
        if (shouldDisguise != isPuzzlesLauncherEnabled(context)) apply(context, shouldDisguise)
    }

    private fun set(pm: PackageManager, component: ComponentName, enabled: Boolean) {
        pm.setComponentEnabledSetting(
            component,
            if (enabled) PackageManager.COMPONENT_ENABLED_STATE_ENABLED else PackageManager.COMPONENT_ENABLED_STATE_DISABLED,
            PackageManager.DONT_KILL_APP
        )
    }
}
