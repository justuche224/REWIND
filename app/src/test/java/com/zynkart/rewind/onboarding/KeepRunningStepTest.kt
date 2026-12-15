package com.zynkart.rewind.onboarding

import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zynkart.rewind.ui.screens.onboarding.steps.KeepRunningStep
import com.zynkart.rewind.ui.theme.RewindTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class KeepRunningStepTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private var continues = 0

    private fun show(unrestricted: Boolean, hasBatteryDialog: Boolean) {
        composeRule.setContent {
            RewindTheme {
                KeepRunningStep(
                    isBatteryUnrestricted = { unrestricted },
                    openBattery = {},
                    onNotNow = {},
                    onContinue = { continues++ },
                    hasBatteryDialog = hasBatteryDialog,
                )
            }
        }
    }

    @Test fun alreadyUnrestrictedShowsSuccessImmediately() {
        show(unrestricted = true, hasBatteryDialog = true)
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        assertEquals(1, continues)
    }

    @Test fun playFlavorShowsListCaption() {
        show(unrestricted = false, hasBatteryDialog = false)
        composeRule.onNodeWithText("Keep Rewind running in the background").assertIsDisplayed()
        composeRule.onNodeWithText("Scroll to Rewind, tap it, choose Unrestricted, then come back.")
            .assertExists()
        composeRule.onNode(hasText("Open battery settings") and hasClickAction()).assertIsDisplayed()
        composeRule.onNode(hasText("Allow") and hasClickAction()).assertDoesNotExist()
    }

    @Test fun directFlavorShowsDialogCaption() {
        show(unrestricted = false, hasBatteryDialog = true)
        composeRule.onNodeWithText("Tap \"Allow\" on the next screen.").assertExists()
        composeRule.onNode(hasText("Allow") and hasClickAction()).assertIsDisplayed()
    }
}
