package com.zynkart.rewind.onboarding

import com.zynkart.rewind.ui.screens.onboarding.flow.OnboardingFlow
import com.zynkart.rewind.ui.screens.onboarding.flow.OnboardingStep
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingFlowTest {
    @Test
    fun fullOrderWithAccessAndWhatsAppTelegram() {
        val steps = OnboardingFlow.steps(setOf("com.whatsapp", "org.telegram.messenger"), accessGranted = true)
        assertEquals(
            listOf("welcome", "access", "test", "apps", "media:whatsapp", "media:telegram", "battery", "done"),
            steps.map { it.id },
        )
    }

    @Test
    fun declinedAccessSkipsTestIt() =
        assertFalse(OnboardingFlow.steps(emptySet(), accessGranted = false).any { it is OnboardingStep.TestIt })

    @Test
    fun appsWithoutFoldersGetNoMediaStep() =
        assertTrue(OnboardingFlow.steps(setOf("com.google.android.apps.messaging"), true).none { it is OnboardingStep.ConnectMedia })

    @Test
    fun restoreDeselectedMediaStepFallsForward() {
        val steps = OnboardingFlow.steps(setOf("org.telegram.messenger"), true)
        assertEquals("media:telegram", OnboardingFlow.restore("media:whatsapp", steps).id)
    }

    @Test
    fun restoreAfterProcessDeath() {
        val steps = OnboardingFlow.steps(setOf("com.whatsapp"), true)
        assertEquals("media:whatsapp", OnboardingFlow.restore("media:whatsapp", steps).id)
        assertEquals("welcome", OnboardingFlow.restore(null, steps).id)
    }

    @Test
    fun previousOfWelcomeIsNull() =
        assertNull(OnboardingFlow.previous(OnboardingStep.Welcome, OnboardingFlow.steps(emptySet(), true)))
}
