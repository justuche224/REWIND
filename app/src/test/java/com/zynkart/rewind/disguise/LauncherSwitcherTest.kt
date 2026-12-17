package com.zynkart.rewind.disguise

import android.content.ComponentName
import android.content.Context
import android.content.pm.PackageManager
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class LauncherSwitcherTest {
    private val ctx: Context = ApplicationProvider.getApplicationContext()
    private val prefs = DisguisePreferences(ctx)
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

    @Before fun setUp() = runBlocking { resetAliases(); prefs.clear() }

    @After fun tearDown() = runBlocking { resetAliases(); prefs.clear() }

    @Test fun defaultIsRewind() {
        assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
    }

    @Test fun applyTogglesBothAliases() {
        LauncherSwitcher.apply(ctx, true)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(puzzles))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(rewind))
        assertTrue(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))

        LauncherSwitcher.apply(ctx, false)
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(puzzles))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(rewind))
        assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
    }

    @Test fun reconcileRevertsWhenNoCodeStored() = runBlocking {
        LauncherSwitcher.apply(ctx, true)
        LauncherSwitcher.reconcile(ctx, prefs)
        assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_ENABLED, state(rewind))
    }

    @Test fun reconcileEnablesWhenCodeStored() = runBlocking {
        prefs.setCode("2580")
        LauncherSwitcher.reconcile(ctx, prefs)
        assertTrue(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx))
        assertEquals(PackageManager.COMPONENT_ENABLED_STATE_DISABLED, state(rewind))
    }
}
