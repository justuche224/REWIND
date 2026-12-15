package com.zynkart.rewind.onboarding

import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.testing.TestLifecycleOwner
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedLaunchTracker
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedLaunchTracker
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedPhase
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.performClick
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
        val owner = showStep(launched = true)
        composeRule.mainClock.autoAdvance = false
        resume(owner)
        composeRule.mainClock.advanceTimeBy(1_900)
        composeRule.onNodeWithText("Checking…").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
        composeRule.mainClock.advanceTimeBy(200)
        composeRule.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test fun returningSatisfiedShowsContinue() {
        val owner = showStep(launched = true, isSatisfied = { true })
        resume(owner)
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun launchMarkedJustBeforeResumeIsVerified() {
        val tracker = GuidedLaunchTracker()
        var satisfied = false
        val owner = showStep(tracker = tracker, isSatisfied = { satisfied })
        composeRule.mainClock.autoAdvance = false
        composeRule.runOnIdle {
            tracker.launched = true
            owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME)
        }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("Checking…").assertIsDisplayed()
        composeRule.runOnIdle { satisfied = true }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun resumeWithoutLaunchStaysPreview() {
        val owner = showStep()
        resume(owner)
        composeRule.mainClock.advanceTimeBy(2_000)
        composeRule.onNodeWithText("Open settings").assertIsDisplayed()
        composeRule.onNodeWithText("Checking…").assertDoesNotExist()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
    }

    @Test fun satisfiedDuringPollingShowsContinue() {
        var satisfied = false
        val owner = showStep(launched = true, isSatisfied = { satisfied })
        composeRule.mainClock.autoAdvance = false
        resume(owner)
        composeRule.mainClock.advanceTimeBy(500)
        composeRule.onNodeWithText("Checking…").assertIsDisplayed()
        composeRule.runOnIdle { satisfied = true }
        composeRule.mainClock.advanceTimeBy(100)
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
    }

    @Test fun enteringAlreadySatisfiedShowsSuccess() {
        showStep(isSatisfied = { true })
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").assertIsDisplayed()
        composeRule.onNodeWithText("Open settings").assertDoesNotExist()
    }

    @Test fun launchSurvivesRecreationAndIsVerifiedOnResume() {
        var satisfied = false
        val owner = TestLifecycleOwner(Lifecycle.State.STARTED)
        val restorer = StateRestorationTester(composeRule)
        restorer.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                RewindTheme {
                    val tracker = rememberGuidedLaunchTracker()
                    val phase = rememberGuidedPhase({ satisfied }, tracker, {})
                    GuidedSystemStep(
                        stepLabel = "Step 1",
                        title = "Turn on access",
                        body = "Let Rewind read your notifications.",
                        previewCaption = "tap here, then come back",
                        preview = { Text("Rewind") },
                        primaryLabel = "Open settings",
                        secondaryLabel = "Not now",
                        phase = phase.value,
                        successContent = { Text("Access is on") },
                        failureTitle = "Access is still off",
                        onPrimary = { tracker.launched = true },
                        onSecondary = {},
                        onContinue = {},
                    )
                }
            }
        }
        composeRule.onNodeWithText("Open settings").performClick()
        restorer.emulateSavedInstanceStateRestore()
        satisfied = true
        resume(owner)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Access is on").assertIsDisplayed()
    }

    private fun resume(owner: TestLifecycleOwner) {
        composeRule.runOnIdle { owner.handleLifecycleEvent(Lifecycle.Event.ON_RESUME) }
    }

    private fun showStep(
        launched: Boolean = false,
        tracker: GuidedLaunchTracker = GuidedLaunchTracker().also { it.launched = launched },
        isSatisfied: () -> Boolean = { false },
    ): TestLifecycleOwner {
        val owner = TestLifecycleOwner(Lifecycle.State.STARTED)
        composeRule.setContent {
            CompositionLocalProvider(LocalLifecycleOwner provides owner) {
                RewindTheme {
                    val phase = rememberGuidedPhase(isSatisfied, tracker, {})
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
