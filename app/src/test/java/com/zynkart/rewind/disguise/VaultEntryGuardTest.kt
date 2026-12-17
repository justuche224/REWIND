package com.zynkart.rewind.disguise

import android.content.Intent
import android.os.Bundle
import android.os.Looper
import android.view.WindowManager
import androidx.compose.ui.test.junit4.v2.createEmptyComposeRule
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.ViewModelProvider
import androidx.test.core.app.ActivityScenario
import androidx.test.core.app.ApplicationProvider
import androidx.work.Configuration
import androidx.work.WorkManager
import com.zynkart.rewind.EchoVaultApp
import com.zynkart.rewind.VaultActivity
import com.zynkart.rewind.puzzles.PuzzlesActivity
import com.zynkart.rewind.service.VaultAlertNotifier
import com.zynkart.rewind.ui.EchoVaultViewModel
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config

/**
 * The real EchoVaultApp only crashes under Robolectric because WorkManager is not initialized;
 * this subclass initializes it first so VaultActivity and its ViewModel run unmodified.
 */
class VaultTestApp : EchoVaultApp() {
    override fun onCreate() {
        if (!WorkManager.isInitialized()) {
            WorkManager.initialize(this, Configuration.Builder().setExecutor { it.run() }.build())
        }
        super.onCreate()
    }
}

class VaultEntryGuardTest {
    @Test fun guardDecisions() {
        assertTrue(VaultEntryGuard.allow(disguised = false, alreadyGranted = false, tokenValid = false))
        assertFalse(VaultEntryGuard.allow(true, false, false))
        assertTrue(VaultEntryGuard.allow(true, false, true))
        assertTrue(VaultEntryGuard.allow(true, true, false))
        assertTrue(VaultEntryGuard.finishOnStop(true, changingConfig = false, externalLaunchPending = false))
        assertFalse(VaultEntryGuard.finishOnStop(true, true, false))
        assertFalse(VaultEntryGuard.finishOnStop(true, false, true))
        assertFalse(VaultEntryGuard.finishOnStop(false, false, false))
    }
}

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = VaultTestApp::class)
class VaultEntryGuardActivityTest {
    // Drives Compose with a test clock and pauses the vault UI's infinite animations,
    // which would otherwise keep the Robolectric main looper busy forever.
    @get:Rule val composeRule = createEmptyComposeRule()

    private val app: EchoVaultApp get() = ApplicationProvider.getApplicationContext()

    @Before fun setUp() = runBlocking {
        app.disguisePreferences.clear()
        EntryToken.consume(EntryToken.issue()) // no live token
        drainStartedActivities()
    }

    @After fun tearDown() = runBlocking { app.disguisePreferences.clear() }

    private fun disguise() = runBlocking { app.disguisePreferences.setCode("2468") }

    private fun drainStartedActivities() {
        while (shadowOf(app).nextStartedActivity != null) Unit
    }

    private fun vaultIntent() = Intent(app, VaultActivity::class.java)

    private fun tokenIntent() = vaultIntent().putExtra(EXTRA_ENTRY_TOKEN, EntryToken.issue())

    /** DataStore resolves on a background thread, so pump the main looper until [condition] holds. */
    private fun awaitUntil(condition: () -> Boolean) {
        val deadline = System.currentTimeMillis() + 10_000
        while (true) {
            composeRule.waitForIdle()
            shadowOf(Looper.getMainLooper()).idle()
            if (condition()) return
            check(System.currentTimeMillis() < deadline) { "Timed out waiting for condition" }
            Thread.sleep(10)
        }
    }

    private fun VaultActivity.vm() = ViewModelProvider(this)[EchoVaultViewModel::class.java]

    private fun VaultActivity.isSecure() =
        window.attributes.flags and WindowManager.LayoutParams.FLAG_SECURE != 0

    private fun ActivityScenario<VaultActivity>.gate(): EntryGate? {
        var gate: EntryGate? = null
        if (state != Lifecycle.State.DESTROYED) onActivity { gate = it.vm().entryGate.value }
        return gate
    }

    private fun ActivityScenario<VaultActivity>.disguisedLoaded(): Boolean {
        var loaded = false
        onActivity { loaded = it.vm().isDisguised.value == true }
        return loaded
    }

    private fun assertRedirectedToPuzzles() {
        val next = shadowOf(app).nextStartedActivity
        assertEquals(PuzzlesActivity::class.java.name, next?.component?.className)
    }

    @Test fun disguisedLaunchWithoutTokenRedirectsToPuzzles() {
        disguise()
        // e.g. an alert posted before the disguise was turned on, tapped afterwards
        val intent = vaultIntent().putExtra(VaultAlertNotifier.EXTRA_CONVERSATION_ID, 42L)
        ActivityScenario.launch<VaultActivity>(intent).use { scenario ->
            awaitUntil { shadowOf(app).peekNextStartedActivity() != null }
            assertRedirectedToPuzzles()
            // Robolectric doesn't always carry finish() through to DESTROYED within the test, so accept either.
            if (scenario.state != Lifecycle.State.DESTROYED) {
                scenario.onActivity { assertTrue(it.isFinishing) }
            }
        }
    }

    @Test fun disguisedLaunchWithTokenStays() {
        disguise()
        ActivityScenario.launch<VaultActivity>(tokenIntent()).use { scenario ->
            awaitUntil { scenario.gate() == EntryGate.Allowed }
            scenario.onActivity {
                assertFalse(it.isFinishing)
                assertTrue(it.vm().disguiseEntryGranted)
                assertTrue(it.isSecure())
                assertFalse(it.intent.hasExtra(EXTRA_ENTRY_TOKEN))
            }
            assertNull(shadowOf(app).nextStartedActivity)
        }
    }

    @Test fun rotationKeepsUserInside() {
        disguise()
        ActivityScenario.launch<VaultActivity>(tokenIntent()).use { scenario ->
            awaitUntil { scenario.gate() == EntryGate.Allowed && scenario.disguisedLoaded() }
            scenario.recreate()
            awaitUntil { scenario.gate() == EntryGate.Allowed }
            assertEquals(Lifecycle.State.RESUMED, scenario.state)
            scenario.onActivity {
                assertFalse(it.isFinishing)
                assertTrue(it.vm().disguiseEntryGranted)
            }
            assertNull(shadowOf(app).nextStartedActivity)
        }
    }

    @Test fun processDeathRecreationRedirects() {
        disguise()
        val original = tokenIntent()
        val first = Robolectric.buildActivity(VaultActivity::class.java, Intent(original)).setup()
        awaitUntil { first.get().vm().entryGate.value == EntryGate.Allowed }
        val saved = Bundle()
        first.saveInstanceState(saved)
        drainStartedActivities()

        // Fresh process: the system replays the original intent and saved state, but the
        // in-memory token is gone (already consumed) and the ViewModel is new.
        val restored = Robolectric.buildActivity(VaultActivity::class.java, Intent(original)).setup(saved)
        awaitUntil { restored.get().isFinishing }
        assertFalse(restored.get().vm().disguiseEntryGranted)
        assertRedirectedToPuzzles()
    }

    @Test fun newIntentWithoutTokenWhileGrantedStays() {
        disguise()
        val controller = Robolectric.buildActivity(VaultActivity::class.java, tokenIntent()).setup()
        awaitUntil { controller.get().vm().entryGate.value == EntryGate.Allowed }
        controller.newIntent(vaultIntent())
        composeRule.waitForIdle()
        assertFalse(controller.get().isFinishing)
        assertNull(shadowOf(app).nextStartedActivity)
    }

    @Test fun leavingADisguisedSessionFinishesIt() {
        disguise()
        val controller = Robolectric.buildActivity(VaultActivity::class.java, tokenIntent()).setup()
        awaitUntil { controller.get().vm().entryGate.value == EntryGate.Allowed && controller.get().vm().isDisguised.value == true }
        controller.pause().stop()
        assertTrue(controller.get().isFinishing)
    }

    @Test fun notDisguisedNeedsNoToken() {
        ActivityScenario.launch<VaultActivity>(vaultIntent()).use { scenario ->
            awaitUntil { scenario.gate() == EntryGate.Allowed }
            scenario.onActivity {
                assertFalse(it.isFinishing)
                assertFalse(it.isSecure())
            }
            assertNull(shadowOf(app).nextStartedActivity)
            scenario.moveToState(Lifecycle.State.CREATED)
            scenario.onActivity { assertFalse(it.isFinishing) }
        }
    }
}
