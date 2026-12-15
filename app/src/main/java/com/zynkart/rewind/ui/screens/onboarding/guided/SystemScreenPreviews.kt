package com.zynkart.rewind.ui.screens.onboarding.guided

import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp

@Composable
fun NotificationAccessSwitchPreview() = PreviewLayout {
    PreviewTitle("Rewind")
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text("Allow notification access", modifier = Modifier.weight(1f))
        HighlightedControl {
            Switch(checked = false, onCheckedChange = null)
        }
    }
}

@Composable
fun NotificationAccessListPreview() = PreviewLayout {
    PreviewTitle("Notification access")
    Text("Not allowed", style = MaterialTheme.typography.labelMedium)
    HighlightedControl(Modifier.fillMaxWidth()) {
        PreviewRow("Rewind")
    }
}

@Composable
fun FolderPickerPreview(breadcrumb: String) = PreviewLayout {
    PreviewTitle(breadcrumb)
    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
        HighlightedControl {
            PreviewAction("Use this folder")
        }
    }
    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(
            Modifier.fillMaxWidth().padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            PreviewTitle("Allow Rewind to access files in this folder?")
            DialogActions(dismiss = "Cancel", confirm = "Allow")
        }
    }
}

@Composable
fun BatteryDialogPreview() = PreviewLayout {
    PreviewTitle("Let app always run in background?")
    Text(
        "Allow Rewind to run in the background.",
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        style = MaterialTheme.typography.bodySmall,
    )
    DialogActions(dismiss = "Deny", confirm = "Allow")
}

@Composable
fun BatteryListPreview() = PreviewLayout {
    PreviewTitle("Battery optimization")
    HighlightedControl(Modifier.fillMaxWidth()) {
        PreviewRow("Rewind", "Optimizing battery use")
    }
}

@Composable
private fun PreviewLayout(content: @Composable () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
    }
}

@Composable
private fun PreviewTitle(text: String) {
    Text(text, style = MaterialTheme.typography.titleMedium)
}

@Composable
private fun PreviewRow(title: String, subtitle: String? = null) {
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
    ) {
        Column(Modifier.fillMaxWidth().padding(12.dp)) {
            Text(title, style = MaterialTheme.typography.bodyMedium)
            if (subtitle != null) {
                Text(
                    subtitle,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    style = MaterialTheme.typography.bodySmall,
                )
            }
        }
    }
}

@Composable
private fun DialogActions(dismiss: String, confirm: String) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp, Alignment.End),
        verticalAlignment = Alignment.Top,
    ) {
        Text(dismiss, modifier = Modifier.padding(top = 10.dp), style = MaterialTheme.typography.labelLarge)
        HighlightedControl {
            PreviewAction(confirm)
        }
    }
}

@Composable
private fun PreviewAction(label: String) {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surfaceContainerHighest,
    ) {
        Text(
            label,
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
            style = MaterialTheme.typography.labelLarge,
        )
    }
}

@Composable
private fun HighlightedControl(
    modifier: Modifier = Modifier,
    content: @Composable () -> Unit,
) {
    Column(modifier, horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            Modifier
                .border(2.dp, MaterialTheme.colorScheme.primary, RoundedCornerShape(16.dp))
                .padding(4.dp),
            contentAlignment = Alignment.Center,
        ) {
            content()
        }
        Text(
            "↑",
            modifier = Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.primary,
            style = MaterialTheme.typography.labelMedium,
        )
    }
}
