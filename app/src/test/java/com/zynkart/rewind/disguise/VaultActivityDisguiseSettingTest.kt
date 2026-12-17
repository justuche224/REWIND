package com.zynkart.rewind.disguise

import android.content.ComponentName
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Looper
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.EchoVaultApp
import com.zynkart.rewind.VaultActivity
import com.zynkart.rewind.puzzles.PuzzlesActivity
import com.zynkart.rewind.ui.EchoVaultViewModel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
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
import java.io.IOException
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

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = VaultTestApp::class)
class VaultActivityTurnOffTest : VaultActivityDisguiseHarness() {
    /** The game was the task root; after turn-off, Back must not land in the now-hidden game. */
    @Test fun turnOffRestartsTheArchiveAsTaskRoot() {
        val controller = grantedController(disguised = true)

        controller.get().vm().turnOffDisguise()
        awaitUntil { shadowOf(app).peekNextStartedActivity() != null }

        val next = shadowOf(app).nextStartedActivity
        assertEquals(VaultActivity::class.java.name, next.component?.className)
        assertTrue(next.flags and Intent.FLAG_ACTIVITY_CLEAR_TASK != 0)
        assertTrue(next.flags and Intent.FLAG_ACTIVITY_NEW_TASK != 0)
        assertFalse(next.hasExtra(EXTRA_ENTRY_TOKEN))
        assertTrue(controller.get().isFinishing)
        assertFalse(runBlocking { app.disguisePreferences.isEnabled() })
    }
}

/** A disguise state that can't be read must not send a never-disguised user to a game with no code. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = VaultTestApp::class)
class VaultActivityDisguiseReadFailureTest : VaultActivityDisguiseHarness() {
    private lateinit var realPrefs: DisguisePreferences

    private object FailingStore : DataStore<Preferences> {
        override val data: Flow<Preferences> = flow { throw IOException("disk") }
        override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
            throw IOException("disk")
    }

    @Before fun useFailingPrefs() {
        realPrefs = app.disguisePreferences
        app.disguisePreferences = DisguisePreferences(app, store = FailingStore)
    }

    @After fun restorePrefs() {
        app.disguisePreferences = realPrefs
    }

    private fun launch(): ActivityController<VaultActivity> =
        Robolectric.buildActivity(VaultActivity::class.java, Intent(app, VaultActivity::class.java)).setup()

    @Test fun neverDisguisedUserGetsIn() {
        val controller = launch()
        awaitUntil { controller.get().vm().entryGate.value != EntryGate.Unknown }
        assertEquals(EntryGate.Allowed, controller.get().vm().entryGate.value)
        awaitUntil { controller.get().vm().isDisguised.value == false }
        assertFalse(controller.get().isFinishing)
    }

    @Test fun puzzlesLauncherStillCountsAsDisguised() {
        // The code was stored before reads began failing; also keeps the app's start-up reconcile
        // (which may read either store) from switching the launcher back.
        runBlocking { realPrefs.setCode("2468") }
        LauncherSwitcher.apply(app, disguised = true)
        val controller = launch()
        awaitUntil { controller.get().vm().entryGate.value != EntryGate.Unknown }
        assertEquals(EntryGate.Denied, controller.get().vm().entryGate.value)
        awaitUntil { shadowOf(app).peekNextStartedActivity() != null }
        assertEquals(PuzzlesActivity::class.java.name, shadowOf(app).nextStartedActivity.component?.className)
    }
}
