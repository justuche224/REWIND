package com.zynkart.rewind.ui.screens.onboarding.steps

import android.os.Build
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import com.zynkart.rewind.ui.screens.onboarding.guided.NotificationAccessListPreview
import com.zynkart.rewind.ui.screens.onboarding.guided.NotificationAccessSwitchPreview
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
        previewCaption = "You'll see this. Turn on the switch next to Rewind, then come back.",
        preview = {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) NotificationAccessSwitchPreview()
            else NotificationAccessListPreview()
        },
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
