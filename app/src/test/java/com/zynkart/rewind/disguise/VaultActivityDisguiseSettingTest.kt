package com.zynkart.rewind.disguise

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.EchoVaultApp
import com.zynkart.rewind.VaultActivity
import com.zynkart.rewind.puzzles.PuzzlesActivity
import com.zynkart.rewind.ui.EchoVaultViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.android.controller.ActivityController
import org.robolectric.annotation.Config
import org.robolectric.shadows.ShadowSystemClock
import java.time.Duration

/** VaultActivity's part of the disguise setting: opening the game after turn-on, and lock-guarded prompts. */
abstract class VaultActivityDisguiseHarness {
    @get:Rule val composeRule = createEmptyComposeRule()

    protected val app: EchoVaultApp get() = ApplicationProvider.getApplicationContext()

    private fun resetAliases() {
        for (alias in listOf("com.zynkart.rewind.MainActivity", "com.zynkart.rewind.PuzzlesLauncher")) {
            app.packageManager.setComponentEnabledSetting(
                ComponentName(app, alias), PackageManager.COMPONENT_ENABLED_STATE_DEFAULT, PackageManager.DONT_KILL_APP
            )
        }
    }

    @Before fun setUp() = runBlocking {
        resetAliases()
        app.disguisePreferences.clear()
        EntryToken.consume(EntryToken.issue()) // no live token
        while (shadowOf(app).nextStartedActivity != null) Unit
    }

    @After fun tearDown() = runBlocking {
        resetAliases()
        app.disguisePreferences.clear()
    }

    protected fun VaultActivity.vm() = ViewModelProvider(this)[EchoVaultViewModel::class.java]

    /** DataStore resolves on a background thread, so pump the main looper until [condition] holds. */
    protected fun awaitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            composeRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            check(System.currentTimeMillis() < deadline) { "Timed out waiting for condition" }
            Thread.sleep(10)
        }
    }

    protected fun grantedController(disguised: Boolean): ActivityController<VaultActivity> {
        val intent = Intent(app, VaultActivity::class.java)
        if (disguised) {
            runBlocking { app.disguisePreferences.setCode("2468") }
            intent.putExtra(EXTRA_ENTRY_TOKEN, EntryToken.issue())
        }
        return Robolectric.buildActivity(VaultActivity::class.java, intent).setup().also { c ->
            awaitUntil {
                c.get().vm().entryGate.value == EntryGate.Allowed && c.get().vm().isDisguised.value == disguised
            }
        }
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = VaultTestApp::class)
class VaultActivityTurnOnTest : VaultActivityDisguiseHarness() {
    @Test fun turnOnOpensPuzzlesAsTaskRootAndFinishes() {
        val controller = grantedController(disguised = false)

        controller.get().vm().turnOnDisguise("2580")
        awaitUntil { shadowOf(app).peekNextStartedActivity() != null }

        val next = shadowOf(app).nextStartedActivity
        assertNotNull(next)
        assertEquals(PuzzlesActivity::class.java.name, next.component?.className)
        assertTrue(next.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
        assertTrue(next.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertTrue(controller.get().isFinishing)
        assertTrue(runBlocking { app.disguisePreferences.isEnabled() })
    }
}

/** Below API 30 the prompt's PIN fallback is a separate activity that stops VaultActivity. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [29], application = VaultTestApp::class)
class VaultActivityGuardedPromptTest : VaultActivityDisguiseHarness() {
    private var onSuccess: (() -> Unit)? = null
    private var onFailure: ((String?) -> Unit)? = null

    private fun ActivityController<VaultActivity>.startGuardedPrompt() {
        get().guardedAuthenticator = { _, _, _, ok, fail ->
            onSuccess = ok
            onFailure = fail
        }
        get().launchGuardedBiometric("Turn Off Disguise", "Confirm", onSuccess = {}, onFailure = {})
    }

    @Test fun credentialScreenKeepsDisguisedSession() {
        val controller = grantedController(disguised = true)
        controller.startGuardedPrompt()

        // Opening the PIN screen delivers the leave hint, then stops us.
        controller.userLeaving().pause().stop()

        assertFalse(controller.get().isFinishing)
    }

    @Test fun flagDoesNotOutliveAFailedPrompt() {
        val controller = grantedController(disguised = true)
        controller.startGuardedPrompt()
        onFailure!!.invoke("Cancelled")

        controller.userLeaving().pause().stop()

        assertTrue(controller.get().isFinishing)
    }

    @Test fun flagDoesNotOutliveASuccessfulPrompt() {
        val controller = grantedController(disguised = true)
        controller.startGuardedPrompt()
        onSuccess!!.invoke()

        controller.userLeaving().pause().stop()

        assertTrue(controller.get().isFinishing)
    }

    @Test fun flagDoesNotOutliveAPromptThatFailsToLaunch() {
        val controller = grantedController(disguised = true)
        controller.get().guardedAuthenticator = { _, _, _, _, _ -> throw IllegalStateException("no prompt") }
        var failed = 0
        controller.get().launchGuardedBiometric("Turn Off Disguise", "Confirm", onSuccess = {}, onFailure = { failed++ })
        assertEquals(1, failed)

        controller.userLeaving().pause().stop()

        assertTrue(controller.get().isFinishing)
    }

    @Test fun credentialScreenStillExpiresAfterTheReturnWindow() {
        val controller = grantedController(disguised = true)
        controller.startGuardedPrompt()
        controller.userLeaving().pause().stop()
        assertFalse(controller.get().isFinishing)

        ShadowSystemClock.advanceBy(Duration.ofSeconds(121))
        controller.restart()

        assertTrue(controller.get().isFinishing)
        assertEquals(PuzzlesActivity::class.java.name, shadowOf(app).nextStartedActivity?.component?.className)
    }
}
