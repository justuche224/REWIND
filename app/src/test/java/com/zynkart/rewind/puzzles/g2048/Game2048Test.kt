package com.zynkart.rewind.puzzles.g2048

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

private fun st(vararg c: Int) = Game2048State(c.toList(), 0, 0, null, false, false)
private fun row(s: Game2048State) = s.cells.take(4)

class Game2048Test {

    @Test fun mergesPairsOncePerMove() {
        val r = Game2048.move(st(2,2,2,2, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Left, Random(1))
        assertEquals(listOf(4, 4, 0, 0), row(r)); assertEquals(8, r.score)
    }

    @Test fun noDoubleMerge() {
        assertEquals(
            listOf(4, 4, 0, 0),
            row(Game2048.move(st(2,2,4,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Left, Random(1)))
        )
    }

    @Test fun mergePrefersLeadingEdge() {
        assertEquals(
            listOf(0, 0, 2, 4),
            row(Game2048.move(st(2,2,2,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Right, Random(1)))
        )
    }

    @Test fun verticalMovesWork() {
        val up = Game2048.move(st(2,0,0,0, 2,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Up, Random(1))
        assertEquals(4, up.cells[0]); assertEquals(4, up.score)
        val down = Game2048.move(st(2,0,0,0, 2,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Down, Random(1))
        assertEquals(4, down.cells[12])
    }

    @Test fun noSpawnWhenNothingMoves() {
        val s = st(2,4,8,16, 0,0,0,0, 0,0,0,0, 0,0,0,0)
        assertSame(s, Game2048.move(s, Direction.Left, Random(1)))
    }

    @Test fun spawnsExactlyOneTwoOrFourInEmptyCell() {
        val r = Game2048.move(st(2,0,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Right, Random(7))
        assertEquals(2, r.cells.count { it != 0 })
        assertTrue(r.cells.filter { it != 0 }.all { it in setOf(2, 4) })
    }

    @Test fun newGameHasTwoTilesAndKeepsBest() {
        val g = Game2048.newGame(500, Random(3))
        assertEquals(16, g.cells.size)
        assertEquals(2, g.cells.count { it != 0 })
        assertEquals(500, g.best); assertEquals(0, g.score); assertNull(g.undo)
    }

    @Test fun spawnDistributionIsAboutNinetyTen() {
        var fours = 0; var total = 0
        for (seed in 0 until 10_000) {
            Game2048.newGame(0, Random(seed)).cells.filter { it != 0 }.forEach {
                total++; if (it == 4) fours++
            }
        }
        val share = fours.toDouble() / total
        assertTrue("share=$share", share in 0.08..0.12)
    }

    @Test fun scoreAndBestUpdate() {
        val s = Game2048State(listOf(2,2,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), 10, 12, null, false, false)
        val r = Game2048.move(s, Direction.Left, Random(1))
        assertEquals(14, r.score); assertEquals(14, r.best)
    }

    @Test fun undoRestoresBoardAndScoreOnlyOnce() {
        val s0 = st(2,2,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0)
        val s1 = Game2048.move(s0, Direction.Left, Random(1))
        val back = Game2048.undo(s1)
        assertEquals(s0.cells, back.cells); assertEquals(0, back.score); assertNull(back.undo)
        assertSame(back, Game2048.undo(back))
    }

    @Test fun undoKeepsBestScore() {
        val s0 = st(2,2,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0)
        val s1 = Game2048.move(s0, Direction.Left, Random(1))
        assertEquals(4, Game2048.undo(s1).best)
    }

    @Test fun undoChainIsOneStepOnly() {
        val s1 = Game2048.move(st(2,2,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Left, Random(1))
        val s2 = Game2048.move(s1, Direction.Down, Random(2))
        assertNull(s2.undo!!.undo)
    }

    @Test fun reaching2048SetsWon() {
        val r = Game2048.move(st(1024,1024,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Left, Random(1))
        assertTrue(r.won); assertEquals(2048, r.cells[0])
    }

    @Test fun isOverOnlyWhenFullAndNoPairs() {
        val checker = st(2,4,2,4, 4,2,4,2, 2,4,2,4, 4,2,4,2)
        assertTrue(checker.isOver)
        assertFalse(st(2,4,2,4, 4,2,4,2, 2,4,2,4, 4,2,2,4).isOver)
        assertFalse(st(2,4,2,4, 4,2,4,2, 2,4,2,4, 4,2,4,0).isOver)
        assertFalse(st(2,4,2,4, 2,2,4,2, 4,4,2,4, 2,2,4,2).isOver)
    }

    @Test fun encodeDecodeRoundTrip() {
        val s0 = st(2,2,0,0, 0,0,0,0, 0,0,0,0, 0,0,4,0)
        val s1 = Game2048.move(s0, Direction.Left, Random(1)).copy(won = true, keepPlaying = true)
        assertEquals(s1, Game2048.decode(Game2048.encode(s1)))
        assertEquals(s0, Game2048.decode(Game2048.encode(s0)))
        assertNull(Game2048.decode("garbage"))
        assertNull(Game2048.decode(""))
    }

    @Test fun traceMarksMergesInAFullRow() {
        val cells = listOf(2,2,2,2, 0,0,0,0, 0,0,0,0, 0,0,0,0)
        assertEquals(
            listOf(TileMove(0, 0, true), TileMove(1, 0, true), TileMove(2, 1, true), TileMove(3, 1, true)),
            Game2048.trace(cells, Direction.Left),
        )
    }

    @Test fun traceSlidesAcrossGapAndMerges() {
        val cells = listOf(2,0,0,2, 0,0,0,0, 0,0,0,0, 0,0,0,0)
        assertEquals(
            listOf(TileMove(0, 0, true), TileMove(3, 0, true)),
            Game2048.trace(cells, Direction.Left),
        )
    }

    @Test fun traceUsesBoardIndicesForVerticalMoves() {
        val cells = listOf(0,0,0,0, 0,0,0,0, 0,4,0,0, 0,0,0,0)
        assertEquals(listOf(TileMove(9, 1, false)), Game2048.trace(cells, Direction.Up))
    }
}
