package com.zynkart.rewind.ui.screens.onboarding.steps

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.R
import com.zynkart.rewind.service.awaitTestPing
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch

private enum class TestPhase { IDLE, WAITING, SUCCESS, TIMED_OUT, BLOCKED }

private const val TEST_MESSAGE = "If you can read this in Rewind, it's saving your messages."

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun TestItStep(
    needsPostPermission: Boolean,
    requestPostNotifications: ((granted: Boolean) -> Unit) -> Unit,
    postTestNotification: () -> Boolean,
    cancelTestNotification: () -> Unit,
    requestRebind: () -> Unit,
    testPing: StateFlow<Long?>,
    onContinue: () -> Unit,
) {
    var phase by remember { mutableStateOf(TestPhase.IDLE) }
    var job by remember { mutableStateOf<Job?>(null) }
    // Tied to this step's composition, so leaving the step cancels the wait.
    val scope = rememberCoroutineScope()
    val permissionNeeded = needsPostPermission && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU

    // The test notification must not outlive the step.
    val latestCancel by rememberUpdatedState(cancelTestNotification)
    DisposableEffect(Unit) { onDispose { latestCancel() } }

    fun runTest() {
        if (job != null) cancelTestNotification() // retry: clear the previous test first
        job?.cancel()
        job = scope.launch {
            val postedAt = System.currentTimeMillis()
            if (!postTestNotification()) {
                phase = TestPhase.BLOCKED
                return@launch
            }
            phase = TestPhase.WAITING
            if (awaitTestPing(postedAt, testPing, timeoutMs = 10_000)) {
                cancelTestNotification()
                phase = TestPhase.SUCCESS
            } else {
                requestRebind()
                phase = TestPhase.TIMED_OUT
            }
        }
    }

    fun start() {
        if (permissionNeeded) {
            requestPostNotifications { granted ->
                if (granted) runTest() else phase = TestPhase.BLOCKED
            }
        } else {
            runTest()
        }
    }

    val colors = MaterialTheme.colorScheme
    val typography = MaterialTheme.typography
    Surface(modifier = Modifier.fillMaxSize(), color = colors.background) {
        // Same chrome as GuidedSystemStep: top-aligned, scrolling content above pinned actions.
        Column(Modifier.windowInsetsPadding(WindowInsets.safeDrawing)) {
            Column(
                Modifier
                    .weight(1f)
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 24.dp, vertical = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Test it", color = colors.primary, style = typography.labelMedium)
                when (phase) {
                    TestPhase.IDLE -> {
                        Text("Send yourself a test", style = typography.headlineLarge)
                        Text(
                            "Rewind will post a notification and catch it, to prove it's saving your messages.",
                            color = colors.onSurfaceVariant,
                            style = typography.bodyLarge,
                        )
                        if (permissionNeeded) {
                            Text(
                                stringResource(R.string.test_permission_rationale),
                                color = colors.onSurfaceVariant,
                                style = typography.bodyMedium,
                            )
                        }
                    }

                    TestPhase.WAITING -> {
                        LoadingIndicator()
                        Text("Waiting for the test…", style = typography.headlineLarge)
                    }

                    TestPhase.SUCCESS -> {
                        Text("It's working", style = typography.headlineLarge)
                        Surface(
                            modifier = Modifier.fillMaxWidth(),
                            color = colors.surfaceContainer,
                            shape = RoundedCornerShape(24.dp),
                        ) {
                            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Rewind test", color = colors.primary, style = typography.labelMedium)
                                Text(TEST_MESSAGE, style = typography.bodyLarge)
                            }
                        }
                    }

                    TestPhase.TIMED_OUT -> {
                        Text("Rewind didn't catch it yet", style = typography.headlineLarge)
                        Text(
                            "Access is on, but Rewind may still be connecting. Give it a moment and try again.",
                            color = colors.onSurfaceVariant,
                            style = typography.bodyLarge,
                        )
                    }

                    TestPhase.BLOCKED -> {
                        Text("No test this time", style = typography.headlineLarge)
                        Text(
                            "Notifications are off for Rewind, so we can't send a test. " +
                                "Rewind will still save your chats.",
                            color = colors.onSurfaceVariant,
                            style = typography.bodyLarge,
                        )
                    }
                }
            }
            if (phase != TestPhase.WAITING) {
                Column(Modifier.padding(horizontal = 24.dp, vertical = 8.dp)) {
                    Button(
                        onClick = {
                            when (phase) {
                                TestPhase.IDLE -> start()
                                TestPhase.TIMED_OUT -> runTest()
                                else -> onContinue()
                            }
                        },
                        modifier = Modifier.fillMaxWidth(),
                        shape = CircleShape,
                    ) {
                        Text(
                            when (phase) {
                                TestPhase.IDLE -> "Send a test"
                                TestPhase.TIMED_OUT -> "Try again"
                                else -> "Continue"
                            },
                        )
                    }
                    if (phase == TestPhase.IDLE || phase == TestPhase.TIMED_OUT) {
                        TextButton(onClick = onContinue, modifier = Modifier.fillMaxWidth(), shape = CircleShape) {
                            Text("Not now")
                        }
                    }
                }
            }
        }
    }
}
