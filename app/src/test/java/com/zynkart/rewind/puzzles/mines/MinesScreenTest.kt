package com.zynkart.rewind.puzzles.mines

import android.content.Context
import androidx.compose.ui.test.assertContentDescriptionEquals
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onAllNodesWithContentDescription
import androidx.compose.ui.test.onAllNodesWithTag
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeUp
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.puzzles.GameStore
import com.zynkart.rewind.puzzles.PuzzlesTheme
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MinesScreenTest {
    @get:Rule val composeRule = createComposeRule()

    private val mines = setOf(0, 20, 40, 60, 80)

    private fun show(
        board: MinesBoard,
        onReveal: (Int) -> Unit = {},
        onFlag: (Int) -> Unit = {},
        onChord: (Int) -> Unit = {},
        onNewGame: (Difficulty) -> Unit = {},
        newBest: Boolean = false,
        bestMs: Long? = null,
    ) {
        composeRule.setContent {
            PuzzlesTheme {
                MinesScreen(board, onReveal, onFlag, onChord, onNewGame, {}, haptics = false, bestMs = bestMs, newBest = newBest)
            }
        }
    }

    @Test fun tapRevealsLongPressFlags() {
        val revealed = mutableListOf<Int>()
        val flagged = mutableListOf<Int>()
        show(boardWithMines(Difficulty.Easy, mines), onReveal = { revealed += it }, onFlag = { flagged += it })
        composeRule.onNodeWithTag("cell_44").performClick()
        composeRule.onNodeWithTag("cell_45").performTouchInput { longClick() }
        composeRule.waitForIdle()
        assertEquals(listOf(44), revealed)
        assertEquals(listOf(45), flagged)
    }

    @Test fun revealedNumberTapChords() {
        val base = boardWithMines(Difficulty.Easy, setOf(0))
        val board = base.copy(states = base.states.toMutableList().also { it[1] = CellState.Revealed })
        val revealed = mutableListOf<Int>()
        val chorded = mutableListOf<Int>()
        show(board, onReveal = { revealed += it }, onChord = { chorded += it })
        composeRule.onNodeWithTag("cell_1").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(1), chorded)
        assertTrue(revealed.isEmpty())
    }

    @Test fun difficultySwitchStartsNewBoard() {
        val started = mutableListOf<Difficulty>()
        show(MinesEngine.newBoard(Difficulty.Easy), onNewGame = { started += it })
        composeRule.onNodeWithText("Medium").performClick()
        composeRule.waitForIdle()
        assertEquals(listOf(Difficulty.Medium), started)
    }

    @Test fun winShowsNewBest() {
        val base = boardWithMines(Difficulty.Easy, mines)
        val won = base.copy(status = MinesStatus.Won, elapsedMs = 83_000)
        show(won, newBest = true, bestMs = 83_000)
        composeRule.onNodeWithText("New best!").assertExists()
        composeRule.onNodeWithText("Cleared in 1:23").assertExists()
    }

    @Test fun winWithoutRecordHidesNewBest() {
        val won = boardWithMines(Difficulty.Easy, mines).copy(status = MinesStatus.Won, elapsedMs = 90_000)
        show(won, newBest = false, bestMs = 60_000)
        composeRule.onNodeWithText("New best!").assertDoesNotExist()
        composeRule.onNodeWithText("Best 1:00").assertExists()
    }

    @Test fun lossShowsEveryMineAndMarksTheExplodedOne() {
        val base = boardWithMines(Difficulty.Easy, mines)
        val lost = base.copy(
            status = MinesStatus.Lost,
            explodedAt = 20,
            states = base.states.toMutableList().also { it[20] = CellState.Revealed; it[1] = CellState.Flagged },
        )
        show(lost)
        assertEquals(4, composeRule.onAllNodesWithContentDescription("Mine").fetchSemanticsNodes().size)
        composeRule.onNodeWithTag("cell_20").assertContentDescriptionEquals("Exploded mine")
        composeRule.onNodeWithTag("cell_1").assertContentDescriptionEquals("Wrong flag")
        composeRule.onNodeWithText("Try again").assertExists()
    }

    @Test fun panOnHardBoardDoesNotReveal() {
        val revealed = mutableListOf<Int>()
        show(boardWithMines(Difficulty.Hard, setOf(0)), onReveal = { revealed += it })
        composeRule.onNodeWithTag("minesBoard").performTouchInput { swipeUp() }
        composeRule.waitForIdle()
        assertTrue(revealed.isEmpty())
    }

    private fun store() = GameStore(ApplicationProvider.getApplicationContext<Context>())

    @Before fun wipe() = runBlocking { store().clearAll() }

    @Test fun revealThenFlagBothLandInTheSavedBoard() {
        val store = store()
        composeRule.setContent {
            PuzzlesTheme { MinesRoute(store, haptics = false, onBack = {}, random = Random(7)) }
        }
        composeRule.waitUntil(5_000) { composeRule.onAllNodesWithTag("minesBoard").fetchSemanticsNodes().isNotEmpty() }
        composeRule.onNodeWithTag("cell_40").performClick()
        composeRule.waitForIdle()
        val afterReveal = runBlocking { composeRule.waitUntil(5_000) { runBlocking { store.savedMines.first() } != null }; store.savedMines.first()!! }
        assertEquals(CellState.Revealed, afterReveal.states[40])
        val target = afterReveal.states.indexOfFirst { it == CellState.Hidden }
        composeRule.onNodeWithTag("cell_$target").performTouchInput { longClick() }
        composeRule.waitForIdle()
        composeRule.waitUntil(5_000) { runBlocking { store.savedMines.first()?.states?.get(target) } == CellState.Flagged }
        val saved = runBlocking { store.savedMines.first()!! }
        assertEquals(CellState.Revealed, saved.states[40])
        assertEquals(CellState.Flagged, saved.states[target])
    }

    @Test fun clampPanKeepsBottomRowsReachableWhenTheViewShrinks() {
        val deep = Offset(-40f, -900f)
        // the content fits the view: no vertical pan at all
        assertEquals(0f, clampPan(deep, 1f, 400f, 1000f, 1000f).y)
        // the view shrinks to 800 px: the bottom 200 px must be reachable, and no further
        assertEquals(-200f, clampPan(deep, 1f, 400f, 800f, 1000f).y)
        assertEquals(-1200f, clampPan(Offset(0f, -5000f), 2f, 400f, 800f, 1000f).y)
        assertEquals(-400f, clampPan(Offset(-900f, 0f), 2f, 400f, 800f, 1000f).x)
    }

    @Test fun clockAdvancesFromItsAnchorAndFreezes() {
        var t = 1_000L
        val clock = MinesClock { t }
        assertEquals(7L, clock.now(7L)) // not started: frozen at the fallback
        clock.start(2_000)
        t = 4_500
        assertEquals(5_500L, clock.now(0L)) // 2000 + (4500 - 1000)
        clock.freeze()
        t = 99_000
        assertEquals(123L, clock.now(123L)) // frozen: the board's own elapsed wins
        clock.start(4_500)
        t = 100_000
        assertEquals(5_500L, clock.now(0L))
    }
}
