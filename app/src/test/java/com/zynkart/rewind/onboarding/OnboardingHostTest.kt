package com.zynkart.rewind.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import com.zynkart.rewind.data.local.MonitoredAppEntity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasAnyDescendant
import androidx.compose.ui.test.hasScrollAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.zynkart.rewind.ui.screens.onboarding.OnboardingActions
import com.zynkart.rewind.ui.screens.onboarding.OnboardingHost
import com.zynkart.rewind.ui.screens.onboarding.OnboardingUiState
import com.zynkart.rewind.ui.screens.onboarding.flow.OnboardingStep
import com.zynkart.rewind.ui.theme.RewindTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class OnboardingHostTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var exited = false
    private var finished = false
    private val saved = mutableListOf<String>()
    private var accessOpened = 0

    private fun show(
        isReplay: Boolean = false,
        savedStepId: String? = null,
        state: OnboardingUiState = OnboardingUiState(),
    ) {
        composeRule.setContent {
            RewindTheme {
                OnboardingHost(
                    isReplay = isReplay,
                    savedStepId = savedStepId,
                    state = state,
                    actions = OnboardingActions(saveStep = { saved += it.id }, openAccess = { accessOpened++ }),
                    onExitApp = { exited = true },
                    onFinished = { finished = true },
                )
            }
        }
    }

    private fun pressBack() {
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
    }

    @Test fun welcomeScrollsSoLargeTextDoesNotClip() {
        show()
        composeRule.onNode(hasScrollAction() and hasAnyDescendant(hasText("Never miss what they unsent.")))
            .assertExists()
    }

    @Test fun firstRunBackOnWelcomeExitsApp() {
        show()
        composeRule.onNodeWithText("Never miss what they unsent.").assertIsDisplayed()
        pressBack()
        assertTrue(exited)
        assertTrue(!finished)
    }

    @Test fun replayBackOnWelcomeFinishes() {
        show(isReplay = true)
        pressBack()
        assertTrue(finished)
        assertTrue(!exited)
    }

    @Test fun resumesSavedStep() {
        show(savedStepId = "apps")
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
    }

    @Test fun getStartedAdvancesAndPersistsStep() {
        show()
        composeRule.onNodeWithText("Get started").performClick()
        composeRule.onNodeWithText("Turn on access").assertIsDisplayed()
        assertEquals(listOf(OnboardingStep.Welcome.id, OnboardingStep.Access.id), saved)
    }

    @Test fun backFromLaterStepGoesToPreviousStep() {
        show(savedStepId = "access")
        pressBack()
        composeRule.onNodeWithText("Never miss what they unsent.").assertIsDisplayed()
        assertTrue(!exited)
    }

    @Test fun doneWithAccessOffShowsPausedLine() {
        show(savedStepId = "done", state = OnboardingUiState(hasNotificationAccess = false))
        composeRule.onNodeWithText("Almost there").assertIsDisplayed()
        composeRule.onNodeWithText("Rewind is paused until you turn on access.").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on access").assertIsDisplayed()
    }

    @Test fun doneTurnOnAccessOpensTheGuidedAccessStep() {
        show(savedStepId = "done", state = OnboardingUiState(hasNotificationAccess = false))
        composeRule.onNodeWithText("Turn on access").performClick()
        composeRule.onNodeWithText("Let Rewind see your chat notifications").assertIsDisplayed()
        assertEquals(0, accessOpened)
        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText("Almost there").assertIsDisplayed()
    }

    @Test fun doneWithNoAppsSaysSoAndOpensPickApps() {
        show(
            savedStepId = "done",
            state = OnboardingUiState(hasNotificationAccess = true, isBatteryUnrestricted = true),
        )
        composeRule.onNodeWithText("Almost there").assertIsDisplayed()
        composeRule.onNodeWithText("Choose which chats to save").performClick()
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
        pressBack()
        composeRule.onNodeWithText("Almost there").assertIsDisplayed()
        assertTrue(!exited)
    }

    @Test fun doneWhenAllSetFinishes() {
        show(
            savedStepId = "done",
            state = OnboardingUiState(
                hasNotificationAccess = true,
                isBatteryUnrestricted = true,
                monitoredApps = listOf(MonitoredAppEntity("com.example.chat", "Chat", isEnabled = true)),
            ),
        )
        composeRule.onNodeWithText("You're all set").assertIsDisplayed()
        composeRule.onNodeWithText("Start using Rewind").performClick()
        assertTrue(finished)
    }

    @Test fun resumesMediaStepAfterAppsLoad() {
        var state by mutableStateOf(OnboardingUiState(isMonitoredAppsLoading = true))
        composeRule.setContent {
            RewindTheme {
                OnboardingHost(
                    isReplay = false,
                    savedStepId = "media:whatsapp",
                    state = state,
                    actions = OnboardingActions(saveStep = { saved += it.id }, openAccess = { accessOpened++ }),
                    onExitApp = { exited = true },
                    onFinished = { finished = true },
                )
            }
        }
        composeRule.waitForIdle()
        assertTrue(saved.isEmpty())
        state = OnboardingUiState(
            hasNotificationAccess = true,
            monitoredApps = listOf(MonitoredAppEntity("com.whatsapp", "WhatsApp", isEnabled = true)),
        )
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Back up WhatsApp photos and videos").assertIsDisplayed()
        assertEquals(listOf("media:whatsapp"), saved)
    }

    @Test fun replayIgnoresSavedStepAndDoesNotPersist() {
        show(isReplay = true, savedStepId = "apps")
        composeRule.onNodeWithText("Never miss what they unsent.").assertIsDisplayed()
        composeRule.onNodeWithText("Get started").performClick()
        assertTrue(saved.isEmpty())
    }

    @Test fun hostDoesNotBlankAfterLoad() {
        var state by mutableStateOf(OnboardingUiState(isMonitoredAppsLoading = false))
        composeRule.setContent {
            RewindTheme {
                OnboardingHost(
                    isReplay = false,
                    savedStepId = "apps",
                    state = state,
                    actions = OnboardingActions(),
                    onExitApp = {},
                    onFinished = {},
                )
            }
        }
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
        state = OnboardingUiState(isMonitoredAppsLoading = true)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
    }

    @Test fun loadingGateIsNotSkippedAfterRestore() {
        var state by mutableStateOf(OnboardingUiState(isMonitoredAppsLoading = false))
        val restorer = StateRestorationTester(composeRule)
        restorer.setContent {
            RewindTheme {
                OnboardingHost(
                    isReplay = false,
                    savedStepId = "apps",
                    state = state,
                    actions = OnboardingActions(),
                    onExitApp = {},
                    onFinished = {},
                )
            }
        }
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
        // After process death the app list is loading again; restore must wait for it.
        state = OnboardingUiState(isMonitoredAppsLoading = true)
        restorer.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("Which chats should Rewind save?").assertDoesNotExist()
    }
}
