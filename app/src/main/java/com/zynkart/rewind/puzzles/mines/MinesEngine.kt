package com.zynkart.rewind.puzzles.mines

import kotlin.random.Random

enum class Difficulty(val rows: Int, val cols: Int, val mines: Int) {
    Easy(9, 9, 10),
    Medium(16, 16, 40),
    Hard(30, 16, 99),
}

enum class CellState { Hidden, Revealed, Flagged }

enum class MinesStatus { Ready, Playing, Won, Lost }

/** Indexes are row * cols + col. [mines] is empty until the first reveal. */
data class MinesBoard(
    val difficulty: Difficulty,
    val mines: Set<Int>,
    val adjacent: List<Int>,
    val states: List<CellState>,
    val status: MinesStatus,
    val elapsedMs: Long,
    val explodedAt: Int?,
) {
    val flagsLeft: Int get() = difficulty.mines - states.count { it == CellState.Flagged }
}

object MinesEngine {

    fun newBoard(d: Difficulty): MinesBoard {
        val n = d.rows * d.cols
        return MinesBoard(d, emptySet(), List(n) { 0 }, List(n) { CellState.Hidden }, MinesStatus.Ready, 0L, null)
    }

    fun reveal(b: MinesBoard, index: Int, random: Random): MinesBoard {
        if (b.status == MinesStatus.Won || b.status == MinesStatus.Lost) return b
        if (index !in b.states.indices || b.states[index] != CellState.Hidden) return b
        val board = if (b.status == MinesStatus.Ready) place(b, index, random) else b
        val states = board.states.toMutableList()
        if (index in board.mines) {
            states[index] = CellState.Revealed
            return board.copy(states = states, status = MinesStatus.Lost, explodedAt = index)
        }
        flood(board, states, index)
        return finish(board, states)
    }

    fun toggleFlag(b: MinesBoard, index: Int): MinesBoard {
        if (b.status != MinesStatus.Playing || index !in b.states.indices) return b
        val next = when (b.states[index]) {
            CellState.Hidden -> CellState.Flagged
            CellState.Flagged -> CellState.Hidden
            CellState.Revealed -> return b
        }
        return b.copy(states = b.states.toMutableList().also { it[index] = next })
    }

    fun chord(b: MinesBoard, index: Int): MinesBoard {
        if (b.status != MinesStatus.Playing || index !in b.states.indices) return b
        if (b.states[index] != CellState.Revealed || b.adjacent[index] == 0) return b
        val around = neighbours(b.difficulty, index)
        if (around.count { b.states[it] == CellState.Flagged } != b.adjacent[index]) return b
        val states = b.states.toMutableList()
        var exploded: Int? = null
        for (n in around) {
            if (states[n] != CellState.Hidden) continue
            if (n in b.mines) {
                states[n] = CellState.Revealed
                if (exploded == null) exploded = n
            } else {
                flood(b, states, n)
            }
        }
        if (exploded != null) {
            return b.copy(states = states, status = MinesStatus.Lost, explodedAt = exploded)
        }
        return finish(b, states)
    }

    fun withElapsed(b: MinesBoard, ms: Long): MinesBoard = b.copy(elapsedMs = ms)

    fun encode(b: MinesBoard): String = listOf(
        b.difficulty.name,
        b.status.name,
        b.elapsedMs.toString(),
        (b.explodedAt ?: -1).toString(),
        b.mines.sorted().joinToString(","),
        b.states.joinToString("") {
            when (it) { CellState.Hidden -> "H"; CellState.Revealed -> "R"; CellState.Flagged -> "F" }
        },
    ).joinToString(";")

    fun decode(s: String): MinesBoard? {
        val p = s.split(";")
        if (p.size != 6) return null
        val d = Difficulty.entries.firstOrNull { it.name == p[0] } ?: return null
        val status = MinesStatus.entries.firstOrNull { it.name == p[1] } ?: return null
        val elapsed = p[2].toLongOrNull()?.takeIf { it >= 0 } ?: return null
        val exploded = p[3].toIntOrNull()?.takeIf { it >= -1 } ?: return null
        val n = d.rows * d.cols
        if (exploded >= n) return null
        val mines = if (p[4].isEmpty()) emptySet() else
            p[4].split(",").map { it.toIntOrNull() ?: return null }.toSet()
        if (mines.any { it !in 0 until n }) return null
        if (status == MinesStatus.Ready) { if (mines.isNotEmpty()) return null }
        else if (mines.size != d.mines) return null
        if (p[5].length != n) return null
        val states = p[5].map {
            when (it) {
                'H' -> CellState.Hidden
                'R' -> CellState.Revealed
                'F' -> CellState.Flagged
                else -> return null
            }
        }
        return MinesBoard(d, mines, adjacency(d, mines), states, status, elapsed, exploded.takeIf { it >= 0 })
    }

    private fun place(b: MinesBoard, first: Int, random: Random): MinesBoard {
        val d = b.difficulty
        val banned = neighbours(d, first).toSet() + first
        val pool = (0 until d.rows * d.cols).filter { it !in banned }.toMutableList()
        pool.shuffle(random)
        val mines = pool.take(d.mines).toSet()
        return b.copy(mines = mines, adjacent = adjacency(d, mines), status = MinesStatus.Playing)
    }

    /** Iterative flood fill: opens [start], spreading through zero cells; flags are never opened. */
    private fun flood(b: MinesBoard, states: MutableList<CellState>, start: Int) {
        val queue = ArrayDeque<Int>()
        states[start] = CellState.Revealed
        queue.add(start)
        while (queue.isNotEmpty()) {
            val cur = queue.removeFirst()
            if (b.adjacent[cur] != 0) continue
            for (n in neighbours(b.difficulty, cur)) {
                if (states[n] == CellState.Hidden && n !in b.mines) {
                    states[n] = CellState.Revealed
                    queue.add(n)
                }
            }
        }
    }

    private fun finish(b: MinesBoard, states: List<CellState>): MinesBoard {
        val won = states.indices.all { it in b.mines || states[it] == CellState.Revealed }
        return b.copy(states = states, status = if (won) MinesStatus.Won else MinesStatus.Playing)
    }

    private fun adjacency(d: Difficulty, mines: Set<Int>): List<Int> =
        List(d.rows * d.cols) { i -> neighbours(d, i).count { it in mines } }

    private fun neighbours(d: Difficulty, i: Int): List<Int> {
        val r = i / d.cols
        val c = i % d.cols
        val out = ArrayList<Int>(8)
        for (dr in -1..1) for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val nr = r + dr
            val nc = c + dc
            if (nr in 0 until d.rows && nc in 0 until d.cols) out += nr * d.cols + nc
        }
        return out
    }
}

/** Test hook: a Playing board with fixed mines. */
internal fun boardWithMines(d: Difficulty, mines: Set<Int>): MinesBoard {
    val n = d.rows * d.cols
    val adj = List(n) { i ->
        val r = i / d.cols; val c = i % d.cols
        var k = 0
        for (dr in -1..1) for (dc in -1..1) {
            if (dr == 0 && dc == 0) continue
            val nr = r + dr; val nc = c + dc
            if (nr in 0 until d.rows && nc in 0 until d.cols && nr * d.cols + nc in mines) k++
        }
        k
    }
    return MinesBoard(d, mines, adj, List(n) { CellState.Hidden }, MinesStatus.Playing, 0L, null)
}
