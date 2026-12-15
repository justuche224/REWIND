package com.zynkart.rewind.ui.screens.onboarding.steps

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.zynkart.rewind.BuildConfig
import com.zynkart.rewind.ui.screens.onboarding.guided.BatteryDialogPreview
import com.zynkart.rewind.ui.screens.onboarding.guided.BatteryListPreview
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedPhase
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedLaunchTracker
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedPhase

@Composable
fun KeepRunningStep(
    isBatteryUnrestricted: () -> Boolean,
    openBattery: () -> Unit,
    onNotNow: () -> Unit,
    onContinue: () -> Unit,
    hasBatteryDialog: Boolean = BuildConfig.HAS_BATTERY_DIALOG,
) {
    val tracker = rememberGuidedLaunchTracker()
    val trackedPhase by rememberGuidedPhase(
        isSatisfied = isBatteryUnrestricted,
        tracker = tracker,
        onResumeCheck = {},
    )
    // Already unrestricted on entry: nothing to ask, go straight to success.
    val alreadyUnrestricted = remember { isBatteryUnrestricted() }
    val phase = if (alreadyUnrestricted && trackedPhase == GuidedPhase.PREVIEW) {
        GuidedPhase.SUCCESS
    } else {
        trackedPhase
    }
    GuidedSystemStep(
        stepLabel = "Keep it running",
        title = "Keep Rewind running in the background",
        body = "Some phones pause apps to save battery, and Rewind would miss messages.",
        previewCaption = if (hasBatteryDialog) {
            "Tap \"Allow\" on the next screen."
        } else {
            "Find Rewind, choose \"Allow\" or \"Unrestricted\", then come back."
        },
        preview = {
            if (hasBatteryDialog) BatteryDialogPreview() else BatteryListPreview()
        },
        primaryLabel = "Allow",
        secondaryLabel = "Not now",
        phase = phase,
        successContent = {
            Text(
                "Rewind won't be paused to save battery.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        failureTitle = "Rewind can still be paused",
        onPrimary = {
            tracker.launched = true
            try {
                openBattery()
            } catch (t: Throwable) {
                tracker.launched = false
                throw t
            }
        },
        onSecondary = onNotNow,
        onContinue = onContinue,
    )
}
