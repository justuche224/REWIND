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
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem

@Composable
fun DoneStep(
    items: List<SetupItem>,
    onTurnOnAccess: () -> Unit,
    onFinish: () -> Unit,
) {
    val accessOff = items.any { it is SetupItem.AccessOff }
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
                items.forEach { item ->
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
                OutlinedButton(onClick = onTurnOnAccess, modifier = Modifier.fillMaxWidth()) {
                    Text("Turn on access")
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
}
