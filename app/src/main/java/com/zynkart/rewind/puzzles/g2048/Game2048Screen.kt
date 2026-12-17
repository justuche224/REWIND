package com.zynkart.rewind.puzzles.g2048

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.key
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.unit.IntOffset
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.scale
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.zynkart.rewind.puzzles.GameStore
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.roundToInt
import kotlin.math.ln
import kotlin.random.Random

private const val GRID = 4
private val SwipeThreshold = 48.dp
private const val POP_MS = 120

/** Loads the saved game (or starts one), saves after every change, and hosts [Game2048Screen]. */
@Composable
internal fun Game2048Route(
    store: GameStore,
    haptics: Boolean,
    onBack: () -> Unit,
    random: Random = Random.Default,
) {
    var state by remember { mutableStateOf<Game2048State?>(null) }
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        state = store.saved2048.first() ?: Game2048.newGame(store.best2048.first(), random)
    }

    fun update(next: Game2048State) {
        state = next
        // NonCancellable so leaving the screen right after a move cannot drop the save
        scope.launch(NonCancellable) { store.save2048(next) }
    }

    val current = state ?: return
    Game2048Screen(
        state = current,
        onMove = { dir ->
            val next = Game2048.move(current, dir, random)
            if (next !== current) update(next)
        },
        onUndo = { update(Game2048.undo(current)) },
        onNewGame = { update(Game2048.newGame(current.best, random)) },
        onKeepPlaying = { update(current.copy(keepPlaying = true)) },
        onBack = onBack,
        haptics = haptics,
    )
}

@Composable
fun Game2048Screen(
    state: Game2048State,
    onMove: (Direction) -> Unit,
    onUndo: () -> Unit,
    onNewGame: () -> Unit,
    onKeepPlaying: () -> Unit,
    onBack: () -> Unit,
    haptics: Boolean = true,
) {
    var confirmNew by remember { mutableStateOf(false) }
    val haptic = LocalHapticFeedback.current

    var lastScore by remember { mutableStateOf(state.score) }
    LaunchedEffect(state.score) {
        if (haptics && state.score > lastScore) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
        lastScore = state.score
    }

    val layer = remember { TileLayer(state) }
    LaunchedEffect(state) { layer.onState(state) }
    val thresholdPx = with(LocalDensity.current) { SwipeThreshold.toPx() }
    val currentOnMove by rememberUpdatedState(onMove)

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxSize().padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                Text("2048", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
                Box(Modifier.weight(1f))
                ScoreBox("Score", state.score)
                Box(Modifier.padding(start = 8.dp)) { ScoreBox("Best", state.best) }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                OutlinedButton(onClick = onUndo, enabled = state.undo != null) { Text("Undo") }
                Button(onClick = { if (state.score > 0) confirmNew = true else onNewGame() }) { Text("New game") }
            }
            // The whole area below the header takes swipes, not just the board.
            Box(
                Modifier.weight(1f).fillMaxWidth().pointerInput(thresholdPx) {
                    var dx = 0f
                    var dy = 0f
                    var fired = false
                    detectDragGestures(
                        onDragStart = { dx = 0f; dy = 0f; fired = false },
                    ) { change, drag ->
                        change.consume()
                        if (fired) return@detectDragGestures
                        dx += drag.x
                        dy += drag.y
                        if (maxOf(abs(dx), abs(dy)) >= thresholdPx) {
                            fired = true
                            val dir = if (abs(dx) >= abs(dy)) {
                                if (dx > 0) Direction.Right else Direction.Left
                            } else {
                                if (dy > 0) Direction.Down else Direction.Up
                            }
                            layer.lastDir = dir
                            currentOnMove(dir)
                        }
                    }
                },
            ) {
                Board(layer)
            }
        }

        if (state.won && !state.keepPlaying) {
            Overlay(
                title = "You made 2048!",
                primary = "Keep going" to onKeepPlaying,
                secondary = "New game" to onNewGame,
                onBack = onBack,
            )
        } else if (state.isOver) {
            Overlay(title = "No moves left", primary = "Try again" to onNewGame, onBack = onBack)
        }
    }

    if (confirmNew) {
        AlertDialog(
            onDismissRequest = { confirmNew = false },
            title = { Text("Start a new game?") },
            text = { Text("Your current game will be replaced.") },
            confirmButton = { TextButton(onClick = { confirmNew = false; onNewGame() }) { Text("New game") } },
            dismissButton = { TextButton(onClick = { confirmNew = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun ScoreBox(label: String, value: Int) {
    Column(
        Modifier.clip(MaterialTheme.shapes.small).background(MaterialTheme.colorScheme.surfaceVariant)
            .padding(horizontal = 14.dp, vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        Text(value.toString(), style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
    }
}

private enum class Pop { None, Merge, Spawn }

private class TileUi(val id: Int, val value: Int, val index: Int, val pop: Pop = Pop.None)

/**
 * Tiles with stable ids, so a move can slide them to their new cells before merged and spawned
 * tiles appear. Only a real swipe animates; undo, new game and restore just redraw.
 */
private class TileLayer(initial: Game2048State) {
    var tiles by mutableStateOf<List<TileUi>>(emptyList())
    var lastDir: Direction? = null
    private var nextId = 0
    private var shown: Game2048State = initial
    private var pendingFinal: List<TileUi>? = null

    init { tiles = fresh(initial.cells) }

    private fun fresh(cells: List<Int>) =
        cells.mapIndexedNotNull { i, v -> if (v == 0) null else TileUi(nextId++, v, i) }

    suspend fun onState(state: Game2048State) {
        pendingFinal?.let { tiles = it; pendingFinal = null } // a new move cut the last slide short
        val prev = shown
        if (prev === state) return
        shown = state
        val dir = lastDir
        lastDir = null
        val isMove = dir != null && state.undo?.cells == prev.cells && state.cells != prev.cells
        val plan = if (isMove) plan(prev, state, dir!!) else null
        if (plan == null) {
            tiles = fresh(state.cells)
            return
        }
        tiles = plan.first
        pendingFinal = plan.second
        delay(POP_MS.toLong())
        tiles = plan.second
        pendingFinal = null
    }

    /** Returns (tiles mid-slide, tiles after merge and spawn), or null when the layout can't be explained. */
    private fun plan(prev: Game2048State, next: Game2048State, dir: Direction): Pair<List<TileUi>, List<TileUi>>? {
        val byIndex = tiles.associateBy { it.index }
        if (byIndex.size != tiles.size || byIndex.keys != prev.cells.indices.filter { prev.cells[it] != 0 }.toSet()) {
            return null
        }
        val moves = Game2048.trace(prev.cells, dir)
        val sliding = moves.map { m -> byIndex[m.from]!!.let { TileUi(it.id, it.value, m.to) } }
        val final = mutableListOf<TileUi>()
        for ((dest, group) in moves.groupBy { it.to }) {
            val first = byIndex[group[0].from]!!
            final += if (group.size == 2 && group[0].merged) {
                TileUi(nextId++, first.value * 2, dest, Pop.Merge)
            } else {
                TileUi(first.id, first.value, dest)
            }
        }
        val placed = final.associate { it.index to it.value }
        val spawned = next.cells.indices.filter { next.cells[it] != 0 && it !in placed }
        if (spawned.size != 1) return null
        if (placed.any { (i, v) -> next.cells[i] != v }) return null
        final += TileUi(nextId++, next.cells[spawned[0]], spawned[0], Pop.Spawn)
        return sliding to final
    }
}

@Composable
private fun Board(layer: TileLayer) {
    val gap = 8.dp
    BoxWithConstraints(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("board2048")
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant),
    ) {
        val cell = (maxWidth - gap * (GRID + 1)) / GRID
        val cellPx = with(LocalDensity.current) { cell.toPx() }
        val gapPx = with(LocalDensity.current) { gap.toPx() }
        for (i in 0 until GRID * GRID) {
            Box(
                Modifier
                    .offset { IntOffset((gapPx + (i % GRID) * (cellPx + gapPx)).roundToInt(), (gapPx + (i / GRID) * (cellPx + gapPx)).roundToInt()) }
                    .size(cell)
                    .clip(MaterialTheme.shapes.small)
                    .background(tileColor(0)),
            )
        }
        for (tile in layer.tiles) {
            key(tile.id) { Tile(tile, cell, cellPx, gapPx) }
        }
    }
}

@Composable
private fun Tile(tile: TileUi, size: androidx.compose.ui.unit.Dp, cellPx: Float, gapPx: Float) {
    val x by animateFloatAsState(tile.index % GRID * (cellPx + gapPx), tween(POP_MS), label = "x")
    val y by animateFloatAsState(tile.index / GRID * (cellPx + gapPx), tween(POP_MS), label = "y")
    val scale = remember { Animatable(if (tile.pop == Pop.None) 1f else 0.6f) }
    LaunchedEffect(Unit) {
        if (tile.pop != Pop.None) scale.animateTo(1f, tween(POP_MS))
    }
    val value = tile.value
    Box(
        Modifier
            .offset { IntOffset((gapPx + x).roundToInt(), (gapPx + y).roundToInt()) }
            .size(size)
            .scale(scale.value)
            .clip(MaterialTheme.shapes.small)
            .background(tileColor(value)),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            value.toString(),
            color = if (value <= 4) MaterialTheme.colorScheme.onSurface else Color.White,
            fontWeight = FontWeight.Bold,
            fontSize = when {
                value < 100 -> 32.sp
                value < 1000 -> 26.sp
                else -> 20.sp
            },
            textAlign = TextAlign.Center,
            maxLines = 1,
        )
    }
}

/** Empty cells blend into the board; filled tiles ramp from the surface to the accent with the value. */
@Composable
private fun tileColor(value: Int): Color {
    val scheme = MaterialTheme.colorScheme
    if (value == 0) return scheme.background.copy(alpha = 0.45f)
    val step = (ln(value.toDouble()) / ln(2.0)).toFloat() // 1 for 2 ... 11 for 2048
    val t = ((step - 1f) / 10f).coerceIn(0f, 1f)
    return lerp(scheme.surface, scheme.primary, t)
}

@Composable
private fun Overlay(
    title: String,
    primary: Pair<String, () -> Unit>,
    secondary: Pair<String, () -> Unit>? = null,
    onBack: () -> Unit,
) {
    Box(
        Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background.copy(alpha = 0.88f))
            .pointerInput(Unit) { detectDragGestures { change, _ -> change.consume() } },
        contentAlignment = Alignment.Center,
    ) {
        Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(16.dp)) {
            Text(title, style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.Bold)
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                Button(onClick = primary.second) { Text(primary.first) }
                secondary?.let { OutlinedButton(onClick = it.second) { Text(it.first) } }
            }
            TextButton(onClick = onBack) { Text("Back") }
        }
    }
}
