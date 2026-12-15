package com.zynkart.rewind.ui.screens.onboarding.guided

import android.provider.Settings
import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Animatable
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.Icon
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.toPath
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.graphics.shapes.Morph
import com.zynkart.rewind.ui.theme.RewindTheme
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

enum class GuidedPhase { PREVIEW, CHECKING, SUCCESS, FAILED }

/** Plain (non-Compose-state) flag so a launch marked just before ON_RESUME is never stale. */
class GuidedLaunchTracker(launched: Boolean = false) {
    var launched: Boolean = launched

    companion object {
        /** Saved on recreation, so returning from Settings into a new activity still verifies. */
        val Saver: Saver<GuidedLaunchTracker, Boolean> = Saver(
            save = { it.launched },
            restore = { GuidedLaunchTracker(it) },
        )
    }
}

@Composable
fun rememberGuidedLaunchTracker(): GuidedLaunchTracker =
    rememberSaveable(saver = GuidedLaunchTracker.Saver) { GuidedLaunchTracker() }

/**
 * Verifies a recorded launch on the next resume. Callers set [GuidedLaunchTracker.launched]
 * synchronously right before launching the system screen; the resume observer reads it,
 * clears it, and runs the check. With no recorded launch, resume leaves the phase alone.
 * A step that is already satisfied on entry opens in [GuidedPhase.SUCCESS].
 */
@Composable
fun rememberGuidedPhase(
    isSatisfied: () -> Boolean,
    tracker: GuidedLaunchTracker,
    onResumeCheck: () -> Unit,
    checkingTimeoutMs: Long = 2_000,
): MutableState<GuidedPhase> {
    val lifecycle = LocalLifecycleOwner.current.lifecycle
    val phase = remember(lifecycle) {
        mutableStateOf(if (isSatisfied()) GuidedPhase.SUCCESS else GuidedPhase.PREVIEW)
    }
    val scope = rememberCoroutineScope()
    val latestTracker by rememberUpdatedState(tracker)
    val latestCheck by rememberUpdatedState(onResumeCheck)
    val latestIsSatisfied by rememberUpdatedState(isSatisfied)
    val latestTimeout by rememberUpdatedState(checkingTimeoutMs)

    DisposableEffect(lifecycle) {
        var verification: Job? = null
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME && latestTracker.launched) {
                latestTracker.launched = false
                verification?.cancel()
                phase.value = GuidedPhase.CHECKING
                latestCheck()
                verification = scope.launch(start = CoroutineStart.UNDISPATCHED) {
                    // System state can change without writing to a Compose snapshot.
                    val satisfied = withTimeoutOrNull(latestTimeout) {
                        while (!latestIsSatisfied()) delay(50)
                        true
                    } ?: latestIsSatisfied()
                    phase.value = if (satisfied) GuidedPhase.SUCCESS else GuidedPhase.FAILED
                }
            }
        }
        lifecycle.addObserver(observer)
        onDispose {
            lifecycle.removeObserver(observer)
            verification?.cancel()
        }
    }
    return phase
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun GuidedSystemStep(
    stepLabel: String,
    title: String,
    body: String,
    previewCaption: String,
    preview: @Composable () -> Unit,
    primaryLabel: String,
    secondaryLabel: String,
    phase: GuidedPhase,
    successContent: @Composable () -> Unit,
    failureTitle: String,
    onPrimary: () -> Unit,
    onSecondary: () -> Unit,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val reduceMotion = isReduceMotionEnabled()
    val colors = MaterialTheme.colorScheme
    Surface(modifier = modifier.fillMaxSize(), color = colors.background) {
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            val phaseContent: @Composable (GuidedPhase) -> Unit = { displayedPhase ->
                when (displayedPhase) {
                    GuidedPhase.PREVIEW, GuidedPhase.FAILED -> GuidedPreview(
                        stepLabel = stepLabel,
                        title = if (displayedPhase == GuidedPhase.FAILED) failureTitle else title,
                        body = body,
                        previewCaption = previewCaption,
                        preview = preview,
                    )

                    GuidedPhase.CHECKING -> CenteredPhase {
                        if (reduceMotion) LoadingIndicator(progress = { 0.5f })
                        else LoadingIndicator()
                        Text("Checking…", style = MaterialTheme.typography.headlineMedium)
                        Text(
                            "Welcome back. Making sure it worked.",
                            color = colors.onSurfaceVariant,
                            textAlign = TextAlign.Center,
                        )
                    }

                    GuidedPhase.SUCCESS -> CenteredPhase {
                        SuccessCheck(reduceMotion)
                        Text("It worked", style = MaterialTheme.typography.headlineMedium)
                        successContent()
                    }
                }
            }
            val contentModifier = Modifier.weight(1f).fillMaxWidth()
            if (reduceMotion) {
                Crossfade(phase, modifier = contentModifier, label = "Guided step", content = phaseContent)
            } else {
                Box(contentModifier) { key(phase) { phaseContent(phase) } }
            }
            if (phase != GuidedPhase.CHECKING) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    val success = phase == GuidedPhase.SUCCESS
                    Button(
                        onClick = if (success) onContinue else onPrimary,
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                    ) {
                        Text(
                            when (phase) {
                                GuidedPhase.SUCCESS -> "Continue"
                                GuidedPhase.FAILED -> "Try again"
                                else -> primaryLabel
                            },
                        )
                    }
                    if (!success) {
                        TextButton(
                            onClick = onSecondary,
                            modifier = Modifier.fillMaxWidth(),
                            shape = CircleShape,
                        ) {
                            Text(secondaryLabel)
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun GuidedPreview(
    stepLabel: String,
    title: String,
    body: String,
    previewCaption: String,
    preview: @Composable () -> Unit,
) {
    val scroll = remember { ScrollState(initial = 0) }
    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Column(
        Modifier
            .fillMaxSize()
            .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
            .drawWithContent {
                drawContent()
                if (scroll.canScrollForward && size.height > 0f) {
                    // Fade the scrolling content into the surface just above the pinned actions.
                    val fadeHeight = 20.dp.toPx().coerceAtMost(size.height)
                    val top = size.height - fadeHeight
                    drawRect(
                        brush = Brush.verticalGradient(
                            listOf(colors.background, colors.background.copy(alpha = 0f)),
                            startY = top,
                            endY = size.height,
                        ),
                        topLeft = Offset(0f, top),
                        size = Size(size.width, fadeHeight),
                        blendMode = BlendMode.DstIn,
                    )
                }
            }
            .verticalScroll(scroll)
            .padding(horizontal = 24.dp, vertical = 20.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        Text(stepLabel, color = colors.primary, style = typography.labelMedium)
        Text(title, style = typography.headlineLarge)
        Text(body, color = colors.onSurfaceVariant, style = typography.bodyLarge)
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = colors.surfaceContainer,
            shape = RoundedCornerShape(24.dp),
        ) {
            Column(
                Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                preview()
                Text(previewCaption, color = colors.primary, style = typography.bodySmall)
            }
        }
    }
}

@Composable
private fun CenteredPhase(content: @Composable () -> Unit) {
    Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
        Column(
            modifier = Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            content()
        }
    }
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun SuccessCheck(reduceMotion: Boolean) {
    val status = RewindTheme.status
    Box(Modifier.size(80.dp), contentAlignment = Alignment.Center) {
        if (reduceMotion) {
            Spacer(Modifier.fillMaxSize().background(status.liveContainer, CircleShape))
        } else {
            val morph = remember { Morph(MaterialShapes.Cookie9Sided, MaterialShapes.Circle) }
            val progress = remember { Animatable(0f) }
            val motion = MaterialTheme.motionScheme.defaultSpatialSpec<Float>()
            LaunchedEffect(Unit) { progress.animateTo(1f, motion) }
            Canvas(Modifier.fillMaxSize()) {
                val outline = morph.toPath(progress.value.coerceIn(0f, 1f))
                scale(size.width, size.height, pivot = Offset.Zero) {
                    drawPath(outline, color = status.liveContainer)
                }
            }
        }
        Icon(
            Icons.Rounded.Check,
            contentDescription = null,
            modifier = Modifier.size(36.dp),
            tint = status.live,
        )
    }
}

@Composable
internal fun isReduceMotionEnabled(): Boolean =
    Settings.Global.getFloat(
        LocalContext.current.contentResolver,
        Settings.Global.ANIMATOR_DURATION_SCALE,
        1f,
    ) == 0f
