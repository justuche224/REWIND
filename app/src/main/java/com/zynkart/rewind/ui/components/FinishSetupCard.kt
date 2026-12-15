package com.zynkart.rewind.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import com.zynkart.rewind.R
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.theme.RewindTheme

/** Live checklist of unfinished setup, shown at the top of Chats. Hidden when [items] is empty. */
@Composable
fun FinishSetupCard(
    items: List<SetupItem>,
    onOpen: (SetupItem) -> Unit,
    onDismiss: (SetupItem) -> Unit,
    modifier: Modifier = Modifier,
) {
    if (items.isEmpty()) return
    val access = items.firstOrNull { it is SetupItem.AccessOff }
    val others = items.filter { it !is SetupItem.AccessOff }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
                text = "Finish setup",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (access != null) {
                PausedRow(onTurnOn = { onOpen(access) })
            }
            others.forEach { item ->
                SetupRow(item = item, onOpen = { onOpen(item) }, onDismiss = { onDismiss(item) })
            }
        }
    }
}

@Composable
private fun PausedRow(onTurnOn: () -> Unit) {
    val status = RewindTheme.status
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = status.deletedContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text(
                text = "Rewind is paused",
                style = MaterialTheme.typography.titleSmall,
                color = status.deleted,
            )
            Text(
                text = "Turn on access so it can save your chats.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(12.dp))
            Button(
                onClick = onTurnOn,
                colors = ButtonDefaults.buttonColors(
                    containerColor = status.deleted,
                    contentColor = status.deletedContainer,
                ),
            ) {
                Text("Turn on access")
            }
        }
    }
}

@Composable
private fun SetupRow(item: SetupItem, onOpen: () -> Unit, onDismiss: () -> Unit) {
    val (icon: ImageVector, label: String) = when (item) {
        SetupItem.BatteryRestricted -> Icons.Rounded.BatteryChargingFull to "Keep Rewind running"
        is SetupItem.MediaMissing -> Icons.Rounded.FolderCopy to "Back up ${item.appName} photos and videos"
        SetupItem.AccessOff -> return
        SetupItem.NoAppsChosen -> Icons.Rounded.Apps to stringResource(R.string.setup_choose_apps)
    }
    Surface(
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onOpen),
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, top = 4.dp, bottom = 4.dp, end = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.primary,
                modifier = Modifier.size(20.dp),
            )
            Spacer(Modifier.width(12.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f),
            )
            IconButton(onClick = onDismiss) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Dismiss",
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(18.dp),
                )
            }
        }
    }
}
