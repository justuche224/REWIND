package com.zynkart.rewind.ui.screens.onboarding.steps

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.keyframes
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.ui.screens.onboarding.guided.isReduceMotionEnabled
import com.zynkart.rewind.ui.theme.RewindTheme

@Composable
fun WelcomeStep(onGetStarted: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        // Scrolls so large font scales don't clip; stays centred when it fits.
        BoxWithConstraints(modifier = Modifier.weight(1f).fillMaxWidth()) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .heightIn(min = maxHeight),
                verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
            ) {
                DeletedMessageDemo()
                Text(
                    "Never miss what they unsent.",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onSurface,
                )
                Text(
                    "Rewind keeps a private copy of your chat notifications, so deleted and edited messages stay readable.",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Text(
                    "Everything stays on this phone. No accounts, no cloud.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
        }
        Button(onClick = onGetStarted, modifier = Modifier.fillMaxWidth()) { Text("Get started") }
    }
}

/** A message card that picks up a "Deleted" chip while its text stays. Loops in 4 s; static under Reduce Motion. */
@Composable
private fun DeletedMessageDemo() {
    val chipAlpha: () -> Float = if (isReduceMotionEnabled()) {
        { 1f }
    } else {
        val alphaState = rememberInfiniteTransition(label = "deletedDemo").animateFloat(
            initialValue = 0f,
            targetValue = 0f,
            animationSpec = infiniteRepeatable(
                animation = keyframes {
                    durationMillis = 4_000
                    0f at 0 using LinearEasing
                    0f at 1_200 using LinearEasing
                    1f at 1_700 using LinearEasing
                    1f at 3_600 using LinearEasing
                    0f at 4_000 using LinearEasing
                },
                repeatMode = RepeatMode.Restart,
            ),
            label = "chipAlpha",
        )
        val read: () -> Float = { alphaState.value }
        read
    }
    val status = RewindTheme.status
    Surface(
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    "Sam",
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f),
                )
                Surface(
                    shape = CircleShape,
                    color = status.deletedContainer,
                    modifier = Modifier.graphicsLayer { alpha = chipAlpha() },
                ) {
                    Text(
                        "Deleted",
                        style = MaterialTheme.typography.labelMedium,
                        color = status.deleted,
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp),
                    )
                }
            }
            Text(
                "Meet at 7, I'll bring the keys",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
            )
        }
    }
}
