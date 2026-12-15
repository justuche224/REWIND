package com.zynkart.rewind.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickRouting
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupOverlay
import com.zynkart.rewind.ui.screens.onboarding.steps.AccessStep
import com.zynkart.rewind.ui.screens.onboarding.steps.ConnectMediaStep
import com.zynkart.rewind.ui.screens.onboarding.steps.KeepRunningStep

/** Which setup item the Chats card has opened full-screen, if any. */
@Stable
class SetupOverlayState(openId: String? = null) {
    var openId by mutableStateOf(openId)
        private set
    private var shown by mutableStateOf<SetupItem?>(null)

    fun open(item: SetupItem) {
        openId = item.id
        shown = item
    }

    /** A card folder pick came back after recreation: show its step so the outcome is seen. */
    fun openForPick(presetId: String) {
        if (openId != null) return
        val group = FolderPickRouting.groupFor(presetId) ?: return
        open(SetupItem.MediaMissing(group.appKey, group.appName))
    }

    fun close() {
        openId = null
        shown = null
    }

    fun resolve(liveItems: List<SetupItem>): SetupItem? = SetupOverlay.resolve(openId, liveItems, shown)

    internal fun keepShown(item: SetupItem) {
        shown = item
    }

    companion object {
        val Saver: Saver<SetupOverlayState, String> = Saver(
            save = { it.openId ?: "" },
            restore = { SetupOverlayState(it.ifEmpty { null }) },
        )
    }
}

@Composable
fun rememberSetupOverlayState(): SetupOverlayState =
    rememberSaveable(saver = SetupOverlayState.Saver) { SetupOverlayState() }

/** The guided step for one setup item, shared by the Chats card overlay. */
@Composable
fun SetupItemStep(
    item: SetupItem,
    state: OnboardingUiState,
    actions: OnboardingActions,
    onClose: () -> Unit,
) {
    when (item) {
        SetupItem.AccessOff -> AccessStep(
            isAccessGranted = actions.isAccessGranted,
            openAccess = actions.openAccess,
            onResumeCheck = actions.requestRebind,
            onNotNow = onClose,
            onContinue = onClose,
        )
        SetupItem.BatteryRestricted -> KeepRunningStep(
            isBatteryUnrestricted = { state.isBatteryUnrestricted || actions.isBatteryUnrestricted() },
            openBattery = actions.openBattery,
            onNotNow = onClose,
            onContinue = onClose,
        )
        is SetupItem.MediaMissing -> ConnectMediaStep(
            appKey = item.appKey,
            watchedFolders = state.watchedFolders,
            pickFolderForStep = actions.pickFolderForStep,
            connectFolder = actions.connectFolder,
            probeFolder = actions.probeFolder,
            onContinue = onClose,
            onDoThisLater = onClose,
            recoveredFolderPick = actions.recoveredFolderPick,
            onRecoveredFolderPickHandled = actions.onRecoveredFolderPickHandled,
        )
    }
}

/**
 * The Chats card's full-screen overlay: shows the guided step for [overlay]'s item over the app,
 * with its own snackbar host because it covers the Scaffold's.
 */
@Composable
fun SetupOverlayHost(
    overlay: SetupOverlayState,
    setupItems: List<SetupItem>,
    state: OnboardingUiState,
    actions: OnboardingActions,
    snackbarHostState: SnackbarHostState,
    onClosed: () -> Unit = {},
) {
    val item = overlay.resolve(setupItems)
    LaunchedEffect(item) {
        if (item != null) overlay.keepShown(item)
    }
    if (overlay.openId != null && item == null) {
        // Restored after process death for an item that is no longer there.
        LaunchedEffect(Unit) { overlay.close() }
    }
    if (item == null) return
    val close = {
        overlay.close()
        onClosed()
    }
    BackHandler(onBack = close)
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Box(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            SetupItemStep(item = item, state = state, actions = actions, onClose = close)
            // The overlay covers the Scaffold's host, so messages show here, above the step's buttons.
            SnackbarHost(
                hostState = snackbarHostState,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 120.dp)
            )
        }
    }
}
