package com.zynkart.rewind.service

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingTestNotificationTest {
    @Test
    fun recognisesOwnTestNotificationOnly() {
        assertTrue(
            OnboardingTestNotification.isTestNotification(
                "com.zynkart.rewind", "com.zynkart.rewind", "rewind_onboarding_test"
            )
        )
        assertFalse(
            OnboardingTestNotification.isTestNotification(
                "com.zynkart.rewind", "com.zynkart.rewind", null
            )
        )
        assertFalse(
            OnboardingTestNotification.isTestNotification(
                "com.whatsapp", "com.zynkart.rewind", "rewind_onboarding_test"
            )
        )
    }

    @Test
    fun awaitPingTimesOut() = runTest {
        assertFalse(awaitTestPing(postedAt = 1_000, ping = MutableStateFlow(null), timeoutMs = 10_000))
    }

    @Test
    fun awaitPingIgnoresStalePing() = runTest {
        val ping = MutableStateFlow<Long?>(500)
        assertFalse(awaitTestPing(1_000, ping, 10_000))
    }

    @Test
    fun awaitPingSucceeds() = runTest {
        val ping = MutableStateFlow<Long?>(null)
        launch {
            delay(200)
            ping.value = 1_500
        }
        assertTrue(awaitTestPing(1_000, ping, 10_000))
    }
}
