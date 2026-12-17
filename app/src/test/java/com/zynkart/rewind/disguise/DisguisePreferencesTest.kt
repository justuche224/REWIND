package com.zynkart.rewind.disguise

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class DisguisePreferencesTest {
    private val context: Context = ApplicationProvider.getApplicationContext()
    private var now = 1_000_000L
    private val prefs = DisguisePreferences(context) { now }

    @Before fun reset() = runBlocking { prefs.clear() }

    private suspend fun failTimes(n: Int) = repeat(n) { assertEquals(CodeCheck.Wrong, prefs.check("0000")) }

    @Test fun disabledUntilCodeSetAndAfterClear() = runBlocking {
        assertFalse(prefs.isEnabled())
        assertFalse(prefs.isEnabledFlow.first())
        prefs.setCode("2580")
        assertTrue(prefs.isEnabled())
        assertTrue(prefs.isEnabledFlow.first())
        prefs.clear()
        assertFalse(prefs.isEnabled())
    }

    @Test fun setCodeRejectsInvalidCode() {
        assertThrows(IllegalArgumentException::class.java) { runBlocking { prefs.setCode("12") } }
        assertFalse(runBlocking { prefs.isEnabled() })
    }

    @Test fun correctCodeResetsFailures() = runBlocking {
        prefs.setCode("2580")
        failTimes(4)
        assertEquals(CodeCheck.Correct, prefs.check("2580"))
        failTimes(4)
        assertEquals(CodeCheck.Correct, prefs.check("2580"))
    }

    @Test fun fifthWrongCodeLocksOutEvenForCorrectCode() = runBlocking {
        prefs.setCode("2580")
        failTimes(5)
        assertEquals(CodeCheck.LockedOut(now + 30_000), prefs.check("2580"))
    }

    @Test fun lockoutSurvivesNewInstance() = runBlocking {
        prefs.setCode("2580")
        failTimes(5)
        val other = DisguisePreferences(context) { now }
        assertEquals(CodeCheck.LockedOut(now + 30_000), other.check("2580"))
    }

    @Test fun lockoutExpires() = runBlocking {
        prefs.setCode("2580")
        failTimes(5)
        now += 30_001
        assertEquals(CodeCheck.Correct, prefs.check("2580"))
    }

    @Test fun setCodeResetsFailuresAndLockout() = runBlocking {
        prefs.setCode("2580")
        failTimes(5)
        prefs.setCode("1357")
        assertEquals(CodeCheck.Correct, prefs.check("1357"))
    }

    @Test fun clearRemovesFailuresAndLockout() = runBlocking {
        prefs.setCode("2580")
        failTimes(5)
        prefs.clear()
        prefs.setCode("2580")
        assertEquals(CodeCheck.Correct, prefs.check("2580"))
    }

    @Test fun checkWithoutCodeIsWrong() = runBlocking {
        assertEquals(CodeCheck.Wrong, prefs.check("2580"))
    }

    @Test fun concurrentWrongAttemptsAllCount() = runBlocking {
        prefs.setCode("2580")
        (1..5).map { async(Dispatchers.Default) { prefs.check("0000") } }.awaitAll()
        assertEquals(CodeCheck.LockedOut(now + 30_000), prefs.check("2580"))
    }

    @Test fun lockoutFromAFutureClockDoesNotStrandTheUser() = runBlocking {
        prefs.setCode("2580")
        val realNow = now
        now += 10L * 365 * 24 * 60 * 60 * 1000 // clock set ten years ahead
        failTimes(5)
        now = realNow // clock corrected
        assertEquals(CodeCheck.Correct, prefs.check("2580"))
    }

    @Test fun lockoutWithinTheMaximumStillHolds() = runBlocking {
        prefs.setCode("2580")
        failTimes(5)
        now += 29_000
        assertEquals(CodeCheck.LockedOut(now + 1_000), prefs.check("2580"))
    }
}
