package com.zynkart.rewind.puzzles.mines

import android.os.SystemClock
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.repeatOnLifecycle
import com.zynkart.rewind.puzzles.GameStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.util.Locale
import kotlin.random.Random

private const val MAX_ZOOM = 4f
private const val TICK_MS = 1_000L

/**
 * Loads the saved board (or starts Easy), keeps the clock, saves after every action and when the app
 * stops, records wins, and hosts [MinesScreen].
 */
@Composable
internal fun MinesRoute(
    store: GameStore,
    haptics: Boolean,
    onBack: () -> Unit,
    random: Random = Random.Default,
    clock: () -> Long = SystemClock::elapsedRealtime,
) {
    var board by remember { mutableStateOf<MinesBoard?>(null) }
    var newBest by remember { mutableStateOf(false) }
    var bestMs by remember { mutableStateOf<Long?>(null) }
    val scope = rememberCoroutineScope()
    val lifecycle = LocalLifecycleOwner.current.lifecycle

    // The clock: elapsed time is anchorMs at the instant anchorAt (or frozen while anchorAt < 0).
    val clockState = remember { MinesClock(clock) }

    LaunchedEffect(Unit) {
        board = store.savedMines.first() ?: MinesEngine.newBoard(Difficulty.Easy)
    }
    val current = board
    LaunchedEffect(current?.difficulty) {
        current?.difficulty?.let { d -> bestMs = store.minesBestMs.first()[d] }
    }

    fun live(b: MinesBoard): MinesBoard =
        if (b.status == MinesStatus.Playing) MinesEngine.withElapsed(b, clockState.now(b.elapsedMs)) else b

    fun persist(b: MinesBoard) {
        scope.launch(NonCancellable) { store.saveMines(b) }
    }

    fun update(from: MinesBoard, next: MinesBoard) {
        if (next === from) return
        var result = next
        if (from.status == MinesStatus.Ready && next.status != MinesStatus.Ready) clockState.start(0L)
        if (next.status != MinesStatus.Ready) result = MinesEngine.withElapsed(next, clockState.now(from.elapsedMs))
        if (result.status == MinesStatus.Won || result.status == MinesStatus.Lost) clockState.freeze()
        board = result
        persist(result)
        if (result.status == MinesStatus.Won && from.status != MinesStatus.Won) {
            scope.launch(NonCancellable) {
                val previous = store.minesBestMs.first()[result.difficulty]
                store.recordMinesWin(result.difficulty, result.elapsedMs)
                newBest = previous == null || result.elapsedMs < previous
                bestMs = minOf(previous ?: Long.MAX_VALUE, result.elapsedMs)
            }
        }
    }

    fun newGame(d: Difficulty) {
        val fresh = MinesEngine.newBoard(d)
        clockState.freeze()
        newBest = false
        board = fresh
        persist(fresh)
    }

    // Ticking, only while the board is being played and the screen is in the foreground.
    val playing = current?.status == MinesStatus.Playing
    LaunchedEffect(playing, lifecycle) {
        if (!playing) return@LaunchedEffect
        lifecycle.repeatOnLifecycle(Lifecycle.State.RESUMED) {
            clockState.start(board?.elapsedMs ?: 0L)
            try {
                while (true) {
                    delay(TICK_MS)
                    board?.let { if (it.status == MinesStatus.Playing) board = live(it) }
                }
            } finally {
                board?.let { if (it.status == MinesStatus.Playing) board = live(it) }
                clockState.freeze()
            }
        }
    }

    // Save when the app stops, and when leaving the screen, with the clock brought up to date.
    DisposableEffect(lifecycle) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) board?.let { persist(live(it)) }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            board?.let { b ->
                val snapshot = live(b)
                CoroutineScope(SupervisorJob() + Dispatchers.Default).launch { store.saveMines(snapshot) }
            }
        }
    }

    val b = current ?: return
    MinesScreen(
        board = b,
        onReveal = { i -> board?.let { update(it, MinesEngine.reveal(it, i, random)) } },
        onFlag = { i -> board?.let { update(it, MinesEngine.toggleFlag(it, i)) } },
        onChord = { i -> board?.let { update(it, MinesEngine.chord(it, i)) } },
        onNewGame = ::newGame,
        onBack = onBack,
        haptics = haptics,
        bestMs = bestMs,
        newBest = newBest,
    )
}

internal class MinesClock(private val now: () -> Long) {
    private var anchorMs = 0L
    private var anchorAt = -1L

    fun start(elapsedMs: Long) { anchorMs = elapsedMs; anchorAt = now() }
    fun freeze() { anchorAt = -1L }
    fun now(fallback: Long): Long = if (anchorAt < 0) fallback else anchorMs + (now() - anchorAt)
}

@Composable
fun MinesScreen(
    board: MinesBoard,
    onReveal: (Int) -> Unit,
    onFlag: (Int) -> Unit,
    onChord: (Int) -> Unit,
    onNewGame: (Difficulty) -> Unit,
    onBack: () -> Unit,
    haptics: Boolean = true,
    bestMs: Long? = null,
    newBest: Boolean = false,
) {
    // Gestures outlive a composition, so they must read the latest board and callbacks.
    val currentBoard by rememberUpdatedState(board)
    val currentReveal by rememberUpdatedState(onReveal)
    val currentFlag by rememberUpdatedState(onFlag)
    val currentChord by rememberUpdatedState(onChord)
    val haptic = LocalHapticFeedback.current
    val currentHaptics by rememberUpdatedState(haptics)

    var pendingGame by remember { mutableStateOf<Difficulty?>(null) }
    fun requestNewGame(d: Difficulty) {
        if (board.status == MinesStatus.Playing) pendingGame = d else onNewGame(d)
    }

    val onCellTap: (Int) -> Unit = remember { { i ->
        val b = currentBoard
        if (b.status == MinesStatus.Ready || b.status == MinesStatus.Playing) {
            when (b.states[i]) {
                CellState.Hidden -> currentReveal(i)
                CellState.Revealed -> if (b.adjacent[i] > 0) currentChord(i)
                CellState.Flagged -> Unit
            }
        }
    } }
    val onCellLongPress: (Int) -> Unit = remember { { i ->
        val b = currentBoard
        if (b.status == MinesStatus.Playing && b.states[i] != CellState.Revealed) {
            if (currentHaptics) haptic.performHapticFeedback(HapticFeedbackType.LongPress)
            currentFlag(i)
        }
    } }

    // Same list instance across clock ticks (withElapsed shares these fields), so ticks skip the grid.
    val cells = remember(board.states, board.mines, board.adjacent, board.status, board.explodedAt) {
        List(board.states.size) { CellView(lookOf(board, it), board.adjacent[it]) }
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxSize().padding(horizontal = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                IconButton(onClick = onBack) {
                    Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                }
                for (d in Difficulty.entries) {
                    FilterChip(
                        selected = d == board.difficulty,
                        onClick = { if (d != board.difficulty) requestNewGame(d) },
                        label = { Text(d.name) },
                    )
                }
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    val flagColor = MaterialTheme.colorScheme.primary
                    Canvas(Modifier.size(18.dp)) { drawFlag(flagColor, size.minDimension) }
                    Text(board.flagsLeft.toString(), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                }
                Text(
                    formatTime(board.elapsedMs),
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.weight(1f),
                    textAlign = TextAlign.Center,
                )
                Button(onClick = { requestNewGame(board.difficulty) }) { Text("New game") }
            }

            Box(Modifier.weight(1f).fillMaxWidth()) {
                MinesBoardView(board.difficulty, cells, onCellTap, onCellLongPress)
            }

            if (board.status == MinesStatus.Won || board.status == MinesStatus.Lost) {
                EndPanel(board, bestMs, newBest, onAgain = { onNewGame(board.difficulty) })
            }
        }
    }

    pendingGame?.let { d ->
        AlertDialog(
            onDismissRequest = { pendingGame = null },
            title = { Text("Start a new game?") },
            text = { Text("Your current game will be replaced.") },
            confirmButton = { TextButton(onClick = { pendingGame = null; onNewGame(d) }) { Text("New game") } },
            dismissButton = { TextButton(onClick = { pendingGame = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun EndPanel(board: MinesBoard, bestMs: Long?, newBest: Boolean, onAgain: () -> Unit) {
    val won = board.status == MinesStatus.Won
    Row(
        Modifier.fillMaxWidth().padding(bottom = 12.dp)
            .background(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.shapes.medium)
            .padding(horizontal = 16.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(Modifier.weight(1f)) {
            if (won) {
                Text("Cleared in ${formatTime(board.elapsedMs)}", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                if (newBest) {
                    Text("New best!", color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                } else if (bestMs != null) {
                    Text("Best ${formatTime(bestMs)}", color = MaterialTheme.colorScheme.onSurfaceVariant)
                }
            } else {
                Text("Boom!", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                Text("You hit a mine", color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Button(onClick = onAgain) { Text(if (won) "Play again" else "Try again") }
    }
}

/** Pan bounds for a board of [contentH] px drawn at [s]x inside a [viewW] x [viewH] px view. */
internal fun clampPan(o: Offset, s: Float, viewW: Float, viewH: Float, contentH: Float) = Offset(
    o.x.coerceIn(viewW * (1f - s), 0f),
    o.y.coerceIn(minOf(0f, viewH - contentH * s), 0f),
)

private data class PanBounds(val viewW: Float, val viewH: Float, val contentH: Float)

/**
 * Easy and Medium fit the view (width and height). Hard fits the width and pans and pinch-zooms,
 * so every row can be reached even when the end panel shrinks the view.
 */
@Composable
private fun MinesBoardView(
    d: Difficulty,
    cells: List<CellView>,
    onTap: (Int) -> Unit,
    onLongPress: (Int) -> Unit,
) {
    val zoomable = d == Difficulty.Hard
    BoxWithConstraints(Modifier.fillMaxSize().clipToBounds().testTag("minesBoard")) {
        val cell = if (zoomable) maxWidth / d.cols else minOf(maxWidth / d.cols, maxHeight / d.rows)
        val density = LocalDensity.current
        val bounds = PanBounds(
            viewW = with(density) { maxWidth.toPx() },
            viewH = with(density) { maxHeight.toPx() },
            contentH = with(density) { (cell * d.rows).toPx() },
        )
        val currentBounds by rememberUpdatedState(bounds)
        var scale by remember(d) { mutableStateOf(1f) }
        var offset by remember(d) { mutableStateOf(Offset.Zero) }

        // The view can shrink (end panel, rotation); pull the board back inside the new bounds.
        LaunchedEffect(bounds) {
            offset = clampPan(offset, scale, bounds.viewW, bounds.viewH, bounds.contentH)
        }

        val gesture = if (zoomable) {
            Modifier.pointerInput(d) {
                detectTransformGestures { centroid, pan, zoom, _ ->
                    val b = currentBounds
                    val s = (scale * zoom).coerceIn(1f, MAX_ZOOM)
                    val moved = centroid - (centroid - offset) * (s / scale) + pan
                    scale = s
                    offset = clampPan(moved, s, b.viewW, b.viewH, b.contentH)
                }
            }
        } else Modifier

        Box(
            Modifier.fillMaxSize().then(gesture),
            contentAlignment = Alignment.TopCenter,
        ) {
            Box(
                Modifier.graphicsLayer {
                    transformOrigin = TransformOrigin(0f, 0f)
                    scaleX = scale
                    scaleY = scale
                    translationX = offset.x
                    translationY = offset.y
                },
            ) {
                Column {
                    for (r in 0 until d.rows) {
                        Row {
                            for (c in 0 until d.cols) {
                                val i = r * d.cols + c
                                Cell(cells[i], i, cell, onTap, onLongPress)
                            }
                        }
                    }
                }
            }
        }
    }
}

internal data class CellView(val look: Look, val number: Int)

internal enum class Look { Hidden, Flag, WrongFlag, Number, Empty, Mine, Exploded }

internal fun lookOf(b: MinesBoard, i: Int): Look {
    val over = b.status == MinesStatus.Lost
    val isMine = i in b.mines
    return when (b.states[i]) {
        CellState.Revealed -> when {
            i == b.explodedAt -> Look.Exploded
            isMine -> Look.Mine
            b.adjacent[i] > 0 -> Look.Number
            else -> Look.Empty
        }
        CellState.Flagged -> if (over && !isMine) Look.WrongFlag else Look.Flag
        CellState.Hidden -> when {
            over && isMine -> Look.Mine
            b.status == MinesStatus.Won && isMine -> Look.Flag // a cleared board marks its mines
            else -> Look.Hidden
        }
    }
}

@Composable
private fun Cell(view: CellView, i: Int, size: Dp, onTap: (Int) -> Unit, onLongPress: (Int) -> Unit) {
    val scheme = MaterialTheme.colorScheme
    val look = view.look
    val hiddenLike = look == Look.Hidden || look == Look.Flag || look == Look.WrongFlag
    val fill = when {
        look == Look.Exploded -> scheme.error.copy(alpha = 0.35f)
        hiddenLike -> lerp(scheme.surfaceVariant, scheme.onSurface, 0.1f)
        else -> scheme.surface
    }
    val description = when (look) {
        Look.Hidden -> "Hidden"
        Look.Flag -> "Flagged"
        Look.WrongFlag -> "Wrong flag"
        Look.Number -> view.number.toString()
        Look.Empty -> "Empty"
        Look.Mine -> "Mine"
        Look.Exploded -> "Exploded mine"
    }
    Box(
        Modifier
            .size(size)
            .testTag("cell_$i")
            .semantics(mergeDescendants = true) { contentDescription = description }
            .pointerInput(i) {
                detectTapGestures(onTap = { onTap(i) }, onLongPress = { onLongPress(i) })
            }
            .padding(1.dp)
            .background(fill, RoundedCornerShape(size * 0.18f)),
        contentAlignment = Alignment.Center,
    ) {
        when (look) {
            Look.Number -> Text(
                view.number.toString(),
                color = numberColor(view.number),
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.58f).sp,
                maxLines = 1,
            )
            Look.Flag -> Canvas(Modifier.size(size * 0.6f)) { drawFlag(scheme.primary, this.size.minDimension) }
            Look.WrongFlag -> Canvas(Modifier.size(size * 0.6f)) {
                drawFlag(scheme.onSurfaceVariant, this.size.minDimension)
                drawLine(scheme.error, Offset(0f, 0f), Offset(this.size.width, this.size.height), strokeWidth = this.size.minDimension * 0.14f)
                drawLine(scheme.error, Offset(this.size.width, 0f), Offset(0f, this.size.height), strokeWidth = this.size.minDimension * 0.14f)
            }
            Look.Mine, Look.Exploded -> Canvas(Modifier.size(size * 0.6f)) { drawMine(scheme.onSurface, this.size.minDimension) }
            else -> Unit
        }
    }
}

/** One colour per count, readable on both themes, and deliberately not the classic set. */
private fun numberColor(n: Int): Color = when (n) {
    1 -> Color(0xFF2A9D8F)
    2 -> Color(0xFFC77D0A)
    3 -> Color(0xFFE5654F)
    4 -> Color(0xFF8E5BC9)
    5 -> Color(0xFFC2477F)
    6 -> Color(0xFF4C9A2A)
    7 -> Color(0xFF5E7BB0)
    else -> Color(0xFF8A8F98)
}

private fun DrawScope.drawFlag(color: Color, s: Float) {
    drawLine(color, Offset(s * 0.28f, s * 0.08f), Offset(s * 0.28f, s * 0.92f), strokeWidth = s * 0.12f)
    val cloth = Path().apply {
        moveTo(s * 0.28f, s * 0.1f)
        lineTo(s * 0.9f, s * 0.35f)
        lineTo(s * 0.28f, s * 0.6f)
        close()
    }
    drawPath(cloth, color)
}

private fun DrawScope.drawMine(color: Color, s: Float) {
    val c = Offset(s / 2, s / 2)
    drawCircle(color, radius = s * 0.28f, center = c)
    for (k in 0 until 4) {
        val a = Math.PI / 4 * k
        val dx = (Math.cos(a) * s * 0.46f).toFloat()
        val dy = (Math.sin(a) * s * 0.46f).toFloat()
        drawLine(color, c - Offset(dx, dy), c + Offset(dx, dy), strokeWidth = s * 0.1f)
    }
}

internal fun formatTime(ms: Long): String {
    val total = ms / 1000
    return String.format(Locale.ROOT, "%d:%02d", total / 60, total % 60)
}
