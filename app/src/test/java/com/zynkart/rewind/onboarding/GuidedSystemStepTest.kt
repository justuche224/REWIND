package com.zynkart.rewind.onboarding

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedPhase
import com.zynkart.rewind.ui.theme.RewindTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GuidedSystemStepTest {
    @get:Rule val composeRule = createComposeRule()

    @Test fun previewShowsPrimaryAndNotNow() {
        showStep()
        composeRule.onNodeWithText("Open settings").assertIsDisplayed()
        composeRule.onNodeWithText("Not now").assertIsDisplayed()
    }

    @Test fun returningUnchangedEndsInFailedWithTryAgain() {
        val owner = showStep(launchedAway = true)
        composeRule.mainClock.autoAdvance = false
        resume(owner)
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("Checking…").assertIsDisplayed()
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test fun returningSatisfiedShowsContinue() {
        val owner = showStep(launchedAway = true, satisfied = true)
        resume(owner)
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun cancelledPickerStaysInPreview() {
        val owner = showStep()
        resume(owner)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.onNodeWithText("Open settings").assertIsDisplayed()
        composeRule.onNodeWithText("Checking…").assertDoesNotExist()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
    }

    private fun resume(owner: TestLifecycleOwner) {
        composeRule.runOnIdle { owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
    }

    private fun showStep(
        launchedAway: Boolean = false,
        satisfied: Boolean = false,
    ): TestLifecycleOwner {
        val owner = TestLifecycleOwner(Lifecycle.State.STARTED)
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                RewindTheme {
                    val phase = rememberGuidedPhase({ satisfied }, launchedAway, {})
                    GuidedSystemStep(
                        stepLabel = "Step 1",
                        title = "Turn on access",
                        body = "Let Rewind read your notifications.",
                        previewCaption = "↑ tap here, then come back",
                        preview = { Text("Rewind") },
                        primaryLabel = "Open settings",
                        secondaryLabel = "Not now",
                        phase = phase.value,
                        successContent = { Text("Access is on") },
                        failureTitle = "Access is still off",
                        onPrimary = {},
                        onSecondary = {},
                        onContinue = {},
                    )
                }
            }
        }
        composeRule.waitForIdle()
        return owner
    }
}
