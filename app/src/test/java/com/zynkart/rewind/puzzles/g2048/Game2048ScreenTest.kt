package com.zynkart.rewind.puzzles.g2048

import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import com.zynkart.rewind.puzzles.PuzzlesTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class Game2048ScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private fun state(
        cells: List<Int> = List(16) { 0 }.toMutableList().also { it[0] = 2; it[5] = 4 },
        undo: Game2048State? = null,
        won: Boolean = false,
        keepPlaying: Boolean = false,
    ) = Game2048State(cells, score = 0, best = 0, undo = undo, won = won, keepPlaying = keepPlaying)

    private fun show(
        s: Game2048State,
        onMove: (Direction) -> Unit = {},
        onKeepPlaying: () -> Unit = {},
        onNewGame: () -> Unit = {},
    ) {
        composeRule.setContent {
            PuzzlesTheme {
                Game2048Screen(s, onMove, {}, onNewGame, onKeepPlaying, {})
            }
        }
    }

    @Test fun swipeLeftCallsOnMoveLeft() {
        val moves = mutableListOf<Direction>()
        show(state(), onMove = { moves += it })
        composeRule.onNodeWithTag("board2048").performTouchInput { swipeLeft() }
        composeRule.waitForIdle()
        assertEquals(listOf(Direction.Left), moves)
    }

    @Test fun undoDisabledWithoutHistory() {
        show(state())
        composeRule.onNodeWithText("Undo").assertIsNotEnabled()
    }

    @Test fun undoEnabledWithHistory() {
        show(state(undo = state()))
        composeRule.onNodeWithText("Undo").assertIsEnabled()
    }

    @Test fun wonOverlayOffersKeepGoing() {
        var kept = false
        show(state(won = true), onKeepPlaying = { kept = true })
        composeRule.onNodeWithText("You made 2048!").assertExists()
        composeRule.onNodeWithText("Keep going").performClick()
        assertEquals(true, kept)
    }

    @Test fun wonOverlayHiddenWhenKeepPlaying() {
        show(state(won = true, keepPlaying = true))
        composeRule.onNodeWithText("You made 2048!").assertDoesNotExist()
    }

    @Test fun gameOverOverlayShown() {
        val full = listOf(2, 4, 2, 4, 4, 2, 4, 2, 2, 4, 2, 4, 4, 2, 4, 2)
        var fresh = false
        show(state(cells = full), onNewGame = { fresh = true })
        composeRule.onNodeWithText("No moves left").assertExists()
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(true, fresh)
    }
}
