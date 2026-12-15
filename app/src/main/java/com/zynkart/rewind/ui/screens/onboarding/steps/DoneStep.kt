package com.zynkart.rewind.ui.screens.onboarding.steps

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.R
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem

@Composable
fun DoneStep(
    items: List<SetupItem>,
    /** Opens the item's guided step (Access, Pick apps), the same one the Chats card uses. */
    onOpenItem: (SetupItem) -> Unit,
    onFinish: () -> Unit,
) {
    val accessOff = items.any { it is SetupItem.AccessOff }
    val noApps = items.any { it is SetupItem.NoAppsChosen }
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(horizontal = 24.dp, vertical = 16.dp),
        verticalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        Column(
            modifier = Modifier
                .weight(1f)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp, Alignment.CenterVertically),
        ) {
            Text(
                if (items.isEmpty()) "You're all set" else "Almost there",
                style = MaterialTheme.typography.displaySmall,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (items.isNotEmpty()) {
                Text(
                    "Still to do:",
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                items.filter { it !is SetupItem.NoAppsChosen }.forEach { item ->
                    Text(
                        item.label(),
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                }
            }
            if (accessOff) {
                Text(
                    "Rewind is paused until you turn on access.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { onOpenItem(SetupItem.AccessOff) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text("Turn on access")
                }
            }
            if (noApps) {
                Text(
                    stringResource(R.string.done_no_apps),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                OutlinedButton(
                    onClick = { onOpenItem(SetupItem.NoAppsChosen) },
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Text(stringResource(R.string.setup_choose_apps))
                }
            }
        }
        Button(onClick = onFinish, modifier = Modifier.fillMaxWidth()) { Text("Start using Rewind") }
    }
}

private fun SetupItem.label(): String = when (this) {
    SetupItem.AccessOff -> "Access is off"
    SetupItem.BatteryRestricted -> "Battery saver may stop Rewind"
    is SetupItem.MediaMissing -> "$appName photos and videos aren't backed up yet"
    SetupItem.NoAppsChosen -> "No apps chosen"
}
