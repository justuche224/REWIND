package com.zynkart.rewind.ui.screens.onboarding

import android.net.Uri
import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearWavyProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.StateFlow
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.service.EchoNotificationListenerService
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaProbeResult
import com.zynkart.rewind.ui.screens.onboarding.flow.OnboardingFlow
import com.zynkart.rewind.ui.screens.onboarding.flow.OnboardingStep
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupChecklist
import com.zynkart.rewind.ui.screens.onboarding.guided.isReduceMotionEnabled
import com.zynkart.rewind.ui.screens.onboarding.steps.AccessStep
import com.zynkart.rewind.ui.screens.onboarding.steps.ConnectMediaStep
import com.zynkart.rewind.ui.screens.onboarding.steps.DoneStep
import com.zynkart.rewind.ui.screens.onboarding.steps.PickAppsStep
import com.zynkart.rewind.ui.screens.onboarding.steps.TestItStep
import com.zynkart.rewind.ui.screens.onboarding.steps.WelcomeStep

data class OnboardingUiState(
    val hasNotificationAccess: Boolean = false,
    val isListenerConnected: Boolean = false,
    val isBatteryUnrestricted: Boolean = false,
    val hasPostNotificationPermission: Boolean = false,
    val monitoredApps: List<MonitoredAppEntity> = emptyList(),
    val isMonitoredAppsLoading: Boolean = false,
    val watchedFolders: List<WatchedFolderEntity> = emptyList(),
    val dismissedSetupItemIds: Set<String> = emptySet(),
)

class OnboardingActions(
    val openAccess: () -> Unit = {},
    val openBattery: () -> Unit = {},
    val requestPostNotifications: ((granted: Boolean) -> Unit) -> Unit = {},
    val toggleApp: (String, Boolean) -> Unit = { _, _ -> },
    val enableApps: (Collection<String>) -> Unit = {},
    val refreshApps: () -> Unit = {},
    val pickFolderAtPreset: (PopularFolderPreset) -> Unit = {},
    val pickFolderForStep: (PopularFolderPreset, onResult: (Uri?) -> Unit) -> Unit = { _, onResult -> onResult(null) },
    val connectFolder: suspend (PopularFolderPreset, Uri) -> MediaConnectResult =
        { _, _ -> MediaConnectResult.WrongFolder("that folder", "") },
    val probeFolder: suspend (Uri) -> MediaProbeResult =
        { MediaProbeResult(mediaCount = 0, latestMediaUri = null, countIsCapped = false, readFailed = true) },
    val saveStep: (OnboardingStep) -> Unit = {},
    val isAccessGranted: () -> Boolean = { false },
    val postTestNotification: () -> Boolean = { false },
    val cancelTestNotification: () -> Unit = {},
    val requestRebind: () -> Unit = {},
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun OnboardingHost(
    isReplay: Boolean,
    savedStepId: String?,
    state: OnboardingUiState,
    actions: OnboardingActions,
    onExitApp: () -> Unit,
    onFinished: () -> Unit,
    testPing: StateFlow<Long?> = EchoNotificationListenerService.testPingAt,
) {
    // Restoring needs the real step list; media steps only exist once apps have loaded.
    // Latched: once a step has rendered, a later loading blip must not discard it.
    var hasRendered by rememberSaveable { mutableStateOf(false) }
    if (state.isMonitoredAppsLoading && !hasRendered) {
        Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {}
        return
    }
    hasRendered = true
    OnboardingHostContent(isReplay, savedStepId, state, actions, onExitApp, onFinished, testPing)
}

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
private fun OnboardingHostContent(
    isReplay: Boolean,
    savedStepId: String?,
    state: OnboardingUiState,
    actions: OnboardingActions,
    onExitApp: () -> Unit,
    onFinished: () -> Unit,
    testPing: StateFlow<Long?>,
) {
    val enabledPackages = state.monitoredApps.filter { it.isEnabled }.map { it.packageName }.toSet()
    // Set when the Access step verified access, so TestIt stays valid even if state lags a frame.
    var accessConfirmed by rememberSaveable { mutableStateOf(false) }
    val steps = OnboardingFlow.steps(enabledPackages, state.hasNotificationAccess || accessConfirmed)

    var currentId by rememberSaveable {
        mutableStateOf(OnboardingFlow.restore(savedStepId.takeUnless { isReplay }, steps).id)
    }
    // The step list can shrink under the user (access revoked, app deselected).
    val currentStep = OnboardingFlow.restore(currentId, steps)

    LaunchedEffect(currentStep) { if (!isReplay) actions.saveStep(currentStep) }

    BackHandler {
        val previous = OnboardingFlow.previous(currentStep, steps)
        when {
            previous != null -> currentId = previous.id
            isReplay -> onFinished()
            else -> onExitApp()
        }
    }

    val goNext = { currentId = OnboardingFlow.next(currentStep, steps).id }
    val reduceMotion = isReduceMotionEnabled()
    val lastIndex = steps.lastIndex.coerceAtLeast(1)
    val progress = steps.indexOf(currentStep).coerceAtLeast(0).toFloat() / lastIndex

    Column(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        LinearWavyProgressIndicator(
            progress = { progress },
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 24.dp, vertical = 16.dp),
        )
        AnimatedContent(
            targetState = currentStep,
            modifier = Modifier.weight(1f),
            transitionSpec = {
                val forward = steps.indexOf(targetState) >= steps.indexOf(initialState)
                stepTransition(forward, reduceMotion)
            },
            label = "onboardingStep",
        ) { step ->
            when (step) {
                OnboardingStep.Welcome -> WelcomeStep(onGetStarted = goNext)
                OnboardingStep.Done -> DoneStep(
                    items = SetupChecklist.compute(
                        hasAccess = state.hasNotificationAccess,
                        batteryUnrestricted = state.isBatteryUnrestricted,
                        enabledPackages = enabledPackages,
                        watchedFolders = state.watchedFolders,
                        dismissedIds = state.dismissedSetupItemIds,
                    ),
                    onTurnOnAccess = actions.openAccess,
                    onFinish = onFinished,
                )
                OnboardingStep.Access -> AccessStep(
                    isAccessGranted = actions.isAccessGranted,
                    openAccess = actions.openAccess,
                    onResumeCheck = actions.requestRebind,
                    onNotNow = goNext,
                    onContinue = {
                        accessConfirmed = true
                        currentId = OnboardingStep.TestIt.id
                    },
                )
                OnboardingStep.TestIt -> TestItStep(
                    needsPostPermission = !state.hasPostNotificationPermission,
                    requestPostNotifications = actions.requestPostNotifications,
                    postTestNotification = actions.postTestNotification,
                    cancelTestNotification = actions.cancelTestNotification,
                    requestRebind = actions.requestRebind,
                    testPing = testPing,
                    onContinue = goNext,
                )
                OnboardingStep.PickApps -> PickAppsStep(
                    apps = state.monitoredApps,
                    toggleApp = actions.toggleApp,
                    onContinue = goNext,
                )
                is OnboardingStep.ConnectMedia -> ConnectMediaStep(
                    appKey = step.appKey,
                    watchedFolders = state.watchedFolders,
                    pickFolderForStep = actions.pickFolderForStep,
                    connectFolder = actions.connectFolder,
                    probeFolder = actions.probeFolder,
                    onContinue = goNext,
                    onDoThisLater = goNext,
                )
                OnboardingStep.KeepRunning -> PlaceholderStep("Keep it running", goNext)
            }
        }
    }
}

private fun stepTransition(forward: Boolean, reduceMotion: Boolean): ContentTransform {
    if (reduceMotion) return fadeIn() togetherWith fadeOut()
    val sign = if (forward) 1 else -1
    val offsetSpec = spring<IntOffset>(dampingRatio = 0.8f, stiffness = 380f)
    return (slideInHorizontally(offsetSpec) { it / 4 * sign } + fadeIn()) togetherWith
        (slideOutHorizontally(offsetSpec) { -it / 4 * sign } + fadeOut())
}

/** Temporary stand-in until each step's real screen lands. */
@Composable
internal fun PlaceholderStep(title: String, onContinue: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp, Alignment.CenterVertically),
    ) {
        Text(title, style = MaterialTheme.typography.headlineMedium)
        Button(onClick = onContinue, modifier = Modifier.fillMaxWidth()) { Text("Continue") }
    }
}
