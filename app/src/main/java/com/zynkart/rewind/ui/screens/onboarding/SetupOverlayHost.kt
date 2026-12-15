package com.zynkart.rewind.ui.screens.onboarding

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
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
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickRouting
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupOverlay
import com.zynkart.rewind.ui.screens.onboarding.steps.AccessStep
import com.zynkart.rewind.ui.screens.onboarding.steps.ConnectMediaStep
import com.zynkart.rewind.ui.screens.onboarding.steps.KeepRunningStep
import com.zynkart.rewind.ui.screens.onboarding.steps.PickAppsStep

/** Which setup item the Chats card has opened full-screen, if any. */
@Stable
class SetupOverlayState(openId: String? = null) {
    /** Saved, so rotation and process death keep the overlay on its step until Continue or back. */
    var openId by mutableStateOf(openId)
        private set

    fun open(item: SetupItem) {
        openId = item.id
    }

    /** A card folder pick came back after recreation: show its step so the outcome is seen. */
    fun openForPick(presetId: String) {
        val group = FolderPickRouting.groupFor(presetId) ?: return
        open(SetupItem.MediaMissing(group.appKey, group.appName))
    }

    fun close() {
        openId = null
    }

    /**
     * The live item while it is still unfinished; once fixed, the item rebuilt from its id, so the
     * step can show "It worked". Null only for an id that no longer names any item.
     */
    fun resolve(liveItems: List<SetupItem>): SetupItem? =
        SetupOverlay.resolve(openId, liveItems, openId?.let { SetupItem.fromId(it) })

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

/** The guided step for one setup item, shared by the Chats card overlay and the Done step. */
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
        SetupItem.NoAppsChosen -> PickAppsStep(
            apps = state.monitoredApps,
            toggleApp = actions.toggleApp,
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
    val latestItems by rememberUpdatedState(setupItems)
    LaunchedEffect(overlay.openId) {
        // Only an id that names no item at all closes by itself; check again with current state.
        if (overlay.openId != null && overlay.resolve(latestItems) == null) overlay.close()
    }
    if (item == null) return
    val close = {
        overlay.close()
        // A pick result left over from this visit must not greet the next one.
        actions.onRecoveredFolderPickHandled()
        onClosed()
    }
    BackHandler(onBack = close)
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(modifier = Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing)) {
            Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                SetupItemStep(item = item, state = state, actions = actions, onClose = close)
            }
            // The only host while the overlay is open (the Scaffold's is hidden). It takes its own
            // room under the step's buttons, inside the navigation and keyboard insets, so it never
            // covers the step, even in landscape.
            SnackbarHost(hostState = snackbarHostState)
        }
    }
}
