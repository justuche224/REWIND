package com.zynkart.rewind.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zynkart.rewind.ui.components.FinishSetupCard
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.theme.RewindTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class FinishSetupCardTest {
    @get:Rule val composeRule = createComposeRule()

    private fun show(
        items: List<SetupItem>,
        onOpen: (SetupItem) -> Unit = {},
        onDismiss: (SetupItem) -> Unit = {},
    ) {
        composeRule.setContent {
            RewindTheme { FinishSetupCard(items = items, onOpen = onOpen, onDismiss = onDismiss) }
        }
    }

    @Test fun emptyItemsRendersNothing() {
        show(emptyList())
        composeRule.onNodeWithText("Finish setup").assertDoesNotExist()
    }

    @Test fun accessOffHasNoDismiss() {
        show(listOf(SetupItem.AccessOff))
        composeRule.onNodeWithText("Rewind is paused").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on access so it can save your chats.").assertIsDisplayed()
        composeRule.onNodeWithText("Turn on access").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss").assertDoesNotExist()
    }

    @Test fun dismissCallsCallbackWithItem() {
        var dismissed: SetupItem? = null
        show(listOf(SetupItem.BatteryRestricted), onDismiss = { dismissed = it })
        composeRule.onNodeWithText("Keep Rewind running").assertIsDisplayed()
        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        assertEquals(SetupItem.BatteryRestricted, dismissed)
    }

    @Test fun tappingRowOpensItem() {
        var opened: SetupItem? = null
        val media = SetupItem.MediaMissing("whatsapp", "WhatsApp")
        show(listOf(media), onOpen = { opened = it })
        composeRule.onNodeWithText("Back up WhatsApp photos and videos").performClick()
        assertEquals(media, opened)
    }

    @Test fun noAppsRowOpensPickApps() {
        var opened: SetupItem? = null
        var dismissed: SetupItem? = null
        show(listOf(SetupItem.NoAppsChosen), onOpen = { opened = it }, onDismiss = { dismissed = it })
        composeRule.onNodeWithText("Choose which chats to save").performClick()
        assertEquals(SetupItem.NoAppsChosen, opened)
        composeRule.onNodeWithContentDescription("Dismiss").performClick()
        assertEquals(SetupItem.NoAppsChosen, dismissed)
    }
}
