package com.zynkart.rewind.puzzles.g2048

import kotlin.random.Random

enum class Direction { Up, Down, Left, Right }

/** Board is 4x4, row-major, 0 = empty. [undo] holds at most one previous step. */
data class Game2048State(
    val cells: List<Int>,
    val score: Int,
    val best: Int,
    val undo: Game2048State?,
    val won: Boolean,
    val keepPlaying: Boolean,
) {
    val isOver: Boolean
        get() {
            if (cells.any { it == 0 }) return false
            for (r in 0 until SIZE) for (c in 0 until SIZE) {
                val v = cells[r * SIZE + c]
                if (c + 1 < SIZE && cells[r * SIZE + c + 1] == v) return false
                if (r + 1 < SIZE && cells[(r + 1) * SIZE + c] == v) return false
            }
            return true
        }
}

/** One tile's journey in a swipe: board index [from] to [to]; [merged] when it joins another tile. */
internal data class TileMove(val from: Int, val to: Int, val merged: Boolean)

private const val SIZE = 4
private const val FIELDS_PER_STATE = SIZE * SIZE + 4

object Game2048 {

    fun newGame(best: Int, random: Random): Game2048State {
        val empty = Game2048State(List(SIZE * SIZE) { 0 }, 0, best, null, false, false)
        return spawn(spawn(empty.cells, random), random).let { empty.copy(cells = it) }
    }

    fun move(state: Game2048State, dir: Direction, random: Random): Game2048State {
        val cells = state.cells.toMutableList()
        var gained = 0
        for (line in lines(dir)) {
            val merged = slideAndMerge(line.map { cells[it] })
            gained += merged.second
            line.forEachIndexed { i, idx -> cells[idx] = merged.first[i] }
        }
        if (cells == state.cells) return state
        val spawned = spawn(cells, random)
        val score = state.score + gained
        return Game2048State(
            cells = spawned,
            score = score,
            best = maxOf(state.best, score),
            undo = state.copy(undo = null),
            won = state.won || spawned.any { it >= 2048 },
            keepPlaying = state.keepPlaying,
        )
    }

    fun undo(state: Game2048State): Game2048State {
        val prev = state.undo ?: return state
        return prev.copy(best = maxOf(prev.best, state.best), undo = null)
    }

    fun encode(state: Game2048State): String {
        val parts = mutableListOf<String>()
        fun add(s: Game2048State) {
            parts += s.cells.map { it.toString() }
            parts += s.score.toString(); parts += s.best.toString()
            parts += if (s.won) "1" else "0"; parts += if (s.keepPlaying) "1" else "0"
        }
        add(state)
        state.undo?.let { add(it) }
        return parts.joinToString(";")
    }

    fun decode(s: String): Game2048State? {
        val p = s.split(";")
        if (p.size != FIELDS_PER_STATE && p.size != FIELDS_PER_STATE * 2) return null
        fun read(off: Int, undo: Game2048State?): Game2048State? {
            val cells = p.subList(off, off + SIZE * SIZE).map { it.toIntOrNull() ?: return null }
            if (cells.any { it < 0 }) return null
            val score = p[off + 16].toIntOrNull() ?: return null
            val best = p[off + 17].toIntOrNull() ?: return null
            val won = flag(p[off + 18]) ?: return null
            val keep = flag(p[off + 19]) ?: return null
            return Game2048State(cells, score, best, undo, won, keep)
        }
        val undo = if (p.size > FIELDS_PER_STATE) read(FIELDS_PER_STATE, null) ?: return null else null
        return read(0, undo)
    }

    private fun flag(s: String): Boolean? = when (s) { "1" -> true; "0" -> false; else -> null }

    /** Index lists for each line, ordered from the edge tiles move toward. */
    private fun lines(dir: Direction): List<List<Int>> = (0 until SIZE).map { i ->
        (0 until SIZE).map { j ->
            when (dir) {
                Direction.Left -> i * SIZE + j
                Direction.Right -> i * SIZE + (SIZE - 1 - j)
                Direction.Up -> j * SIZE + i
                Direction.Down -> (SIZE - 1 - j) * SIZE + i
            }
        }
    }

    /** Where each tile of [cells] goes when swiped [dir]; tiles that merge share a destination. */
    internal fun trace(cells: List<Int>, dir: Direction): List<TileMove> =
        lines(dir).flatMap { line ->
            slide(line.map { cells[it] }).moves.map { TileMove(line[it.from], line[it.to], it.merged) }
        }

    private class Slid(val values: List<Int>, val gained: Int, val moves: List<TileMove>)

    private fun slideAndMerge(line: List<Int>): Pair<List<Int>, Int> = slide(line).let { it.values to it.gained }

    /** Moves are by position within [line]; empty slots produce no move. */
    private fun slide(line: List<Int>): Slid {
        val out = mutableListOf<Int>()
        val moves = mutableListOf<TileMove>()
        var gained = 0
        val sources = line.indices.filter { line[it] != 0 }
        var i = 0
        while (i < sources.size) {
            val dest = out.size
            if (i + 1 < sources.size && line[sources[i]] == line[sources[i + 1]]) {
                val v = line[sources[i]] * 2
                out += v; gained += v
                moves += TileMove(sources[i], dest, true)
                moves += TileMove(sources[i + 1], dest, true)
                i += 2
            } else {
                out += line[sources[i]]
                moves += TileMove(sources[i], dest, false)
                i++
            }
        }
        while (out.size < SIZE) out += 0
        return Slid(out, gained, moves)
    }

    private fun spawn(cells: List<Int>, random: Random): List<Int> {
        val empties = cells.indices.filter { cells[it] == 0 }
        if (empties.isEmpty()) return cells
        val at = empties[random.nextInt(empties.size)]
        val value = if (random.nextDouble() < 0.9) 2 else 4
        return cells.toMutableList().also { it[at] = value }
    }
}
