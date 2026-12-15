package com.zynkart.rewind.ui

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zynkart.rewind.ui.screens.ChatsScreen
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
class ChatsEmptyStateTest {
    @get:Rule val composeRule = createComposeRule()

    private var opened: SetupItem? = null

    private fun show(hasAccess: Boolean, items: List<SetupItem>) {
        composeRule.setContent {
            RewindTheme {
                ChatsScreen(
                    uiState = ChatsUiState(isLoading = false),
                    hasNotificationAccess = hasAccess,
                    isListenerConnected = hasAccess,
                    setupItems = items,
                    onSearchChange = {},
                    onSelectFilter = {},
                    onSelectApp = {},
                    onOpenConversation = {},
                    onTogglePin = {},
                    onDeleteConversation = {},
                    onBatchPin = { _, _ -> },
                    onBatchIgnore = {},
                    onBatchDelete = {},
                    onOpenAppsTab = {},
                    onStatusPillClick = {},
                    onOpenSetupItem = { opened = it },
                    onDismissSetupItem = {},
                )
            }
        }
    }

    @Test fun emptyArchiveWithAccessOffShowsFinishSetupCard() {
        show(hasAccess = false, items = listOf(SetupItem.AccessOff, SetupItem.BatteryRestricted))
        composeRule.onNodeWithText("Rewind is paused").assertIsDisplayed()
        composeRule.onNodeWithText("Recommended & Optional").assertDoesNotExist()
        composeRule.onNodeWithText("Turn on Notification Access").assertDoesNotExist()
        composeRule.onNodeWithText("Turn on access").performClick()
        assertEquals(SetupItem.AccessOff, opened)
    }

    @Test fun emptyArchiveWithAccessOnShowsCardAndCalmReadyState() {
        show(hasAccess = true, items = listOf(SetupItem.MediaMissing("whatsapp", "WhatsApp")))
        composeRule.onNodeWithText("Back up WhatsApp photos and videos").assertIsDisplayed()
        composeRule.onNodeWithText("Archive is ready").assertIsDisplayed()
        composeRule.onNodeWithText("Recommended & Optional").assertDoesNotExist()
    }
}
