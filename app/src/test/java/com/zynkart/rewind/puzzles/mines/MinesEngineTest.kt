package com.zynkart.rewind.puzzles.mines

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

class MinesEngineTest {

    private fun neighbours(d: Difficulty, i: Int): List<Int> {
        val r = i / d.cols; val c = i % d.cols
        return (-1..1).flatMap { dr -> (-1..1).map { dc -> dr to dc } }
            .filter { it != 0 to 0 }
            .map { (r + it.first) to (c + it.second) }
            .filter { it.first in 0 until d.rows && it.second in 0 until d.cols }
            .map { it.first * d.cols + it.second }
    }

    @Test fun firstRevealIsNeverAMineAndOpensAnArea() {
        repeat(200) { seed ->
            val b = MinesEngine.reveal(MinesEngine.newBoard(Difficulty.Easy), 40, Random(seed))
            assertFalse(40 in b.mines); assertEquals(0, b.adjacent[40])
            assertTrue(b.states.count { it == CellState.Revealed } > 1)
            assertEquals(10, b.mines.size)
            assertEquals(MinesStatus.Playing, b.status)
        }
    }

    @Test fun hardFirstTapInCornerStillSafe() {
        repeat(100) { seed ->
            val b = MinesEngine.reveal(MinesEngine.newBoard(Difficulty.Hard), 0, Random(seed))
            assertFalse(0 in b.mines)
            assertTrue(neighbours(Difficulty.Hard, 0).none { it in b.mines })
            assertEquals(99, b.mines.size)
        }
    }

    @Test fun flaggedCellCannotBeRevealed() {
        val b = boardWithMines(Difficulty.Easy, setOf(0))
        val f = MinesEngine.toggleFlag(b, 40)
        assertEquals(CellState.Flagged, f.states[40])
        assertEquals(CellState.Flagged, MinesEngine.reveal(f, 40, Random(1)).states[40])
    }

    @Test fun revealMineLoses() {
        val b = MinesEngine.reveal(boardWithMines(Difficulty.Easy, setOf(5, 70)), 70, Random(1))
        assertEquals(MinesStatus.Lost, b.status); assertEquals(70, b.explodedAt)
    }

    @Test fun chordRevealsNeighboursWhenFlagsMatch() {
        // the chord floods the rest of the board, so it ends Won, not Lost
        var b = boardWithMines(Difficulty.Easy, setOf(0, 80))
        b = MinesEngine.reveal(b, 1, Random(1))
        assertEquals(1, b.adjacent[1])
        b = MinesEngine.toggleFlag(b, 0)
        val c = MinesEngine.chord(b, 1)
        assertEquals(CellState.Revealed, c.states[10])
        assertEquals(CellState.Revealed, c.states[9])
        assertEquals(CellState.Flagged, c.states[0])
        assertEquals(MinesStatus.Won, c.status)
    }

    @Test fun chordDoesNothingWhenFlagsDontMatch() {
        var b = boardWithMines(Difficulty.Easy, setOf(0))
        b = MinesEngine.reveal(b, 1, Random(1))
        assertSame(b, MinesEngine.chord(b, 1))
    }

    @Test fun wrongFlagChordLoses() {
        var b = boardWithMines(Difficulty.Easy, setOf(0))
        b = MinesEngine.reveal(b, 1, Random(1))
        b = MinesEngine.toggleFlag(b, 10)
        val c = MinesEngine.chord(b, 1)
        assertEquals(MinesStatus.Lost, c.status); assertEquals(0, c.explodedAt)
    }

    @Test fun winWhenAllSafeCellsRevealed() {
        val mines = setOf(0, 40)
        var b = boardWithMines(Difficulty.Easy, mines)
        for (i in 0 until 81) if (i !in mines) b = MinesEngine.reveal(b, i, Random(1))
        assertEquals(MinesStatus.Won, b.status)
        assertSame(b, MinesEngine.reveal(b, 0, Random(1)))
        assertSame(b, MinesEngine.toggleFlag(b, 0))
    }

    @Test fun flagsLeftCountsDown() {
        var b = boardWithMines(Difficulty.Easy, (0 until 10).toSet())
        assertEquals(10, b.flagsLeft)
        b = MinesEngine.toggleFlag(MinesEngine.toggleFlag(b, 3), 4)
        assertEquals(8, b.flagsLeft)
        assertEquals(9, MinesEngine.toggleFlag(b, 3).flagsLeft)
    }

    @Test fun floodDoesNotRevealFlaggedCells() {
        var b = boardWithMines(Difficulty.Easy, setOf(80))
        b = MinesEngine.toggleFlag(b, 10)
        b = MinesEngine.reveal(b, 0, Random(1))
        assertEquals(CellState.Flagged, b.states[10])
        assertEquals(CellState.Revealed, b.states[1])
    }

    @Test fun flagAndChordOnReadyBoardAreNoOps() {
        val b = MinesEngine.newBoard(Difficulty.Easy)
        assertSame(b, MinesEngine.toggleFlag(b, 3))
        assertSame(b, MinesEngine.chord(b, 3))
    }

    @Test fun chordOnLostBoardIsNoOp() {
        val lost = MinesEngine.reveal(boardWithMines(Difficulty.Easy, setOf(5)), 5, Random(1))
        assertSame(lost, MinesEngine.chord(lost, 4))
    }

    @Test fun encodeDecodeRoundTrip() {
        var b = MinesEngine.reveal(MinesEngine.newBoard(Difficulty.Medium), 100, Random(7))
        b = MinesEngine.toggleFlag(b, 0)
        b = MinesEngine.withElapsed(b, 12345)
        assertEquals(b, MinesEngine.decode(MinesEngine.encode(b)))
        val ready = MinesEngine.newBoard(Difficulty.Hard)
        assertEquals(ready, MinesEngine.decode(MinesEngine.encode(ready)))
        assertNull(MinesEngine.decode("x"))
        assertNull(MinesEngine.decode(MinesEngine.encode(b).replace("Medium", "Huge")))
    }
}
