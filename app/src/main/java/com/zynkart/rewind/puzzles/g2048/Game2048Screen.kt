package com.zynkart.rewind.puzzles.g2048

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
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
import kotlin.math.ln
import kotlin.random.Random

private const val GRID = 4
private val SwipeThreshold = 48.dp
private const val POP_MS = 120

/** Loads the saved game (or starts one), saves after every change, and hosts [Game2048Screen]. */
@Composable
internal fun Game2048Route(store: GameStore, haptics: Boolean, onBack: () -> Unit) {
    var state by remember { mutableStateOf<Game2048State?>(null) }
    val scope = rememberCoroutineScope()
    val random = remember { Random.Default }

    LaunchedEffect(Unit) {
        state = store.saved2048.first() ?: Game2048.newGame(store.best2048.first(), random)
    }

    fun update(next: Game2048State) {
        state = next
        scope.launch { store.save2048(next) }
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
        if (haptics && state.score > lastScore) haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
        lastScore = state.score
    }

    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        Column(
            Modifier.align(Alignment.TopCenter).widthIn(max = 480.dp).fillMaxWidth().padding(horizontal = 16.dp),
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
            Board(state, onMove)
        }

        if (state.won && !state.keepPlaying) {
            Overlay(
                title = "You made 2048!",
                primary = "Keep going" to onKeepPlaying,
                secondary = "New game" to onNewGame,
            )
        } else if (state.isOver) {
            Overlay(title = "No moves left", primary = "Try again" to onNewGame)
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

@Composable
private fun Board(state: Game2048State, onMove: (Direction) -> Unit) {
    val thresholdPx = with(LocalDensity.current) { SwipeThreshold.toPx() }
    val gap = 8.dp
    Column(
        Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag("board2048")
            .clip(MaterialTheme.shapes.medium)
            .background(MaterialTheme.colorScheme.surfaceVariant)
            .pointerInput(thresholdPx) {
                var dx = 0f
                var dy = 0f
                detectDragGestures(
                    onDragStart = { dx = 0f; dy = 0f },
                    onDragEnd = {
                        val dir = when {
                            maxOf(abs(dx), abs(dy)) < thresholdPx -> null
                            abs(dx) >= abs(dy) -> if (dx > 0) Direction.Right else Direction.Left
                            else -> if (dy > 0) Direction.Down else Direction.Up
                        }
                        if (dir != null) onMove(dir)
                    },
                ) { change, drag ->
                    change.consume()
                    dx += drag.x
                    dy += drag.y
                }
            }
            .padding(gap),
        verticalArrangement = Arrangement.spacedBy(gap),
    ) {
        for (r in 0 until GRID) {
            Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(gap)) {
                for (c in 0 until GRID) {
                    Tile(state.cells[r * GRID + c], Modifier.weight(1f))
                }
            }
        }
    }
}

@Composable
private fun Tile(value: Int, modifier: Modifier) {
    val scale = remember { Animatable(1f) }
    var previous by remember { mutableStateOf(value) }
    LaunchedEffect(value) {
        // pop on merge or spawn: the cell now holds a value it did not hold before
        if (value != 0 && value != previous) {
            scale.snapTo(0.82f)
            scale.animateTo(1f, tween(POP_MS))
        }
        previous = value
    }
    Box(
        modifier.fillMaxSize().scale(scale.value).clip(MaterialTheme.shapes.small)
            .background(tileColor(value)),
        contentAlignment = Alignment.Center,
    ) {
        if (value != 0) {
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
        }
    }
}
