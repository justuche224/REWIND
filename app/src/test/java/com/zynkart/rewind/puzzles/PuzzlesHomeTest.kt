package com.zynkart.rewind.puzzles

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class PuzzlesHomeTest {
    @get:Rule val composeRule = createComposeRule()

    private fun show(best2048: Int = 0, easyMs: Long? = null, onOpen: (String) -> Unit = {}) {
        composeRule.setContent {
            PuzzlesTheme {
                PuzzlesHome(best2048 = best2048, minesEasyBestMs = easyMs, onOpen = onOpen, onSettings = {})
            }
        }
    }

    @Test fun showsTwoGameCardsOnly() {
        show(best2048 = 1024)
        composeRule.onNodeWithText("Puzzles").assertIsDisplayed()
        composeRule.onNodeWithText("2048").assertIsDisplayed()
        composeRule.onNodeWithText("Best 1024").assertIsDisplayed()
        composeRule.onNodeWithText("Minesweeper").assertIsDisplayed()
        composeRule.onNodeWithText("Sudoku").assertDoesNotExist()
        composeRule.onNodeWithText("coming soon", ignoreCase = true).assertDoesNotExist()
    }

    @Test fun notPlayedYetWhenNoBest() {
        show()
        composeRule.onNodeWithText("Not played yet").assertIsDisplayed()
    }

    @Test fun formatsEasyBestAsMinutesSeconds() {
        show(easyMs = 95_000)
        composeRule.onNodeWithText("Best 1:35").assertIsDisplayed()
    }

    @Test fun cardsOpenTheirRoutes() {
        var opened = ""
        show(onOpen = { opened = it })
        composeRule.onNodeWithText("Minesweeper").performClick()
        assertEquals("mines", opened)
    }
}
