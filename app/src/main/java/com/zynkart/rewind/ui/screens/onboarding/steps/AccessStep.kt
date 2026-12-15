package com.zynkart.rewind.ui.screens.onboarding.steps

import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import com.zynkart.rewind.R
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import com.zynkart.rewind.ui.screens.onboarding.guided.NotificationAccessListPreview
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedLaunchTracker
import com.zynkart.rewind.ui.screens.onboarding.guided.rememberGuidedPhase

@Composable
fun AccessStep(
    isAccessGranted: () -> Boolean,
    openAccess: () -> Unit,
    onResumeCheck: () -> Unit,
    onNotNow: () -> Unit,
    onContinue: () -> Unit,
) {
    val tracker = rememberGuidedLaunchTracker()
    val phase by rememberGuidedPhase(
        isSatisfied = isAccessGranted,
        tracker = tracker,
        onResumeCheck = onResumeCheck,
    )
    GuidedSystemStep(
        stepLabel = "Turn on access",
        title = "Let Rewind see your chat notifications",
        body = "That's how it saves messages before they're deleted. " +
            "Keep chat notifications turned on in your apps too.",
        // Many phones (Samsung among them) open the list, not Rewind's own switch.
        previewCaption = stringResource(R.string.access_preview_caption),
        preview = { NotificationAccessListPreview() },
        primaryLabel = "Open settings",
        secondaryLabel = "Not now",
        phase = phase,
        successContent = {
            Text(
                "Rewind can now see your chat notifications.",
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = Modifier.fillMaxWidth(),
            )
        },
        failureTitle = "Access is still off",
        onPrimary = {
            tracker.launched = true
            try {
                openAccess()
            } catch (t: Throwable) {
                tracker.launched = false
                throw t
            }
        },
        onSecondary = onNotNow,
        onContinue = onContinue,
    )
}
