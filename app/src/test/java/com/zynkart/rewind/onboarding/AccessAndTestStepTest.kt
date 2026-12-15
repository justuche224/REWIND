package com.zynkart.rewind.onboarding

import androidx.activity.ComponentActivity
import androidx.lifecycle.Lifecycle
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zynkart.rewind.ui.screens.onboarding.OnboardingActions
import com.zynkart.rewind.ui.screens.onboarding.OnboardingHost
import com.zynkart.rewind.ui.screens.onboarding.OnboardingUiState
import com.zynkart.rewind.ui.theme.RewindTheme
import kotlinx.coroutines.flow.MutableStateFlow
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class AccessAndTestStepTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val ping = MutableStateFlow<Long?>(null)
    private var posts = 0
    private var cancels = 0
    private var rebinds = 0
    private var postResult = true
    private var permissionResult = true
    private var accessGranted = false

    private fun show(savedStepId: String, state: OnboardingUiState) {
        composeRule.setContent {
            RewindTheme {
                OnboardingHost(
                    isReplay = false,
                    savedStepId = savedStepId,
                    state = state,
                    actions = OnboardingActions(
                        openAccess = { accessGranted = true },
                        isAccessGranted = { accessGranted },
                        requestPostNotifications = { onResult -> onResult(permissionResult) },
                        postTestNotification = { posts++; postResult },
                        cancelTestNotification = { cancels++ },
                        requestRebind = { rebinds++ },
                    ),
                    onExitApp = {},
                    onFinished = {},
                    testPing = ping,
                )
            }
        }
    }

    @Test fun accessCaptionGuidesThroughTheList() {
        show("access", OnboardingUiState(hasNotificationAccess = false))
        composeRule.onNodeWithText("Find Rewind in the list, turn it on, then come back.").assertExists()
    }

    @Test fun notNowSkipsTestIt() {
        show("access", OnboardingUiState(hasNotificationAccess = false))
        composeRule.onNodeWithText("Let Rewind see your chat notifications").assertIsDisplayed()
        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
    }

    @Test fun deniedPostPermissionStillContinues() {
        permissionResult = false
        show("test", OnboardingUiState(hasNotificationAccess = true, hasPostNotificationPermission = false))
        composeRule.onNodeWithText("Rewind needs to show notifications to send you a test and quiet alerts.").assertIsDisplayed()
        composeRule.onNodeWithText("Send a test").performClick()
        composeRule.onNodeWithText(
            "Notifications are off for Rewind, so we can't send a test. Rewind will still save your chats.",
        ).assertIsDisplayed()
        assertEquals(0, posts)
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
    }

    @Test fun timeoutShowsTryAgain() {
        show("test", OnboardingUiState(hasNotificationAccess = true, hasPostNotificationPermission = true))
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Send a test").performClick()
        composeRule.mainClock.advanceTimeBy(10_500)
        composeRule.onNodeWithText("Rewind didn't catch it yet").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        assertEquals(1, rebinds)
        assertEquals(1, posts)
    }

    @Test fun pingShowsSuccessAndCancelsTestNotification() {
        show("test", OnboardingUiState(hasNotificationAccess = true, hasPostNotificationPermission = true))
        composeRule.onNodeWithText("Send a test").performClick()
        ping.value = System.currentTimeMillis() + 1
        composeRule.waitForIdle()
        composeRule.onNodeWithText("It's working").assertIsDisplayed()
        composeRule.onNodeWithText("If you can read this in Rewind, it's saving your messages.").assertIsDisplayed()
        assertEquals(1, cancels)
    }

    @Test fun accessGrantedContinueLandsOnTestIt() {
        show("access", OnboardingUiState(hasNotificationAccess = false))
        composeRule.onNodeWithText("Open settings").performClick()
        val scenario = composeRule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Send yourself a test").assertIsDisplayed()
    }

    @Test fun accessAlreadyOnOpensInSuccess() {
        accessGranted = true
        show("access", OnboardingUiState(hasNotificationAccess = true))
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Open settings").assertDoesNotExist()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Send yourself a test").assertIsDisplayed()
    }

    @Test fun reenteringAccessClearsTheConfirmedLatch() {
        show("access", OnboardingUiState(hasNotificationAccess = false))
        composeRule.onNodeWithText("Open settings").performClick()
        val scenario = composeRule.activityRule.scenario
        scenario.moveToState(Lifecycle.State.STARTED)
        scenario.moveToState(Lifecycle.State.RESUMED)
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Continue").performClick()
        composeRule.onNodeWithText("Send yourself a test").assertIsDisplayed()
        // Access is revoked, then the user goes back to the Access step.
        accessGranted = false
        scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        composeRule.onNodeWithText("Not now").performClick()
        composeRule.onNodeWithText("Which chats should Rewind save?").assertIsDisplayed()
    }

    @Test fun tryAgainAfterTimeoutPostsAgain() {
        show("test", OnboardingUiState(hasNotificationAccess = true, hasPostNotificationPermission = true))
        composeRule.mainClock.autoAdvance = false
        composeRule.onNodeWithText("Send a test").performClick()
        composeRule.mainClock.advanceTimeBy(10_500)
        composeRule.onNodeWithText("Try again").performClick()
        composeRule.mainClock.advanceTimeBy(100)
        assertEquals(2, posts)
        assertEquals(1, cancels)
    }
}
