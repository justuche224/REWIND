package com.zynkart.rewind.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.ui.components.AppIconImage
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.OneUiGroupedListItem
import com.zynkart.rewind.ui.components.SectionLabel
import com.zynkart.rewind.ui.theme.DeletedContainer
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.LiveEmerald
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.OneUiOutline
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

private enum class AppListFilter(val label: String) {
    ALL("All"),
    ENABLED("Monitored"),
    MESSAGING("Messaging")
}

@Composable
fun AppPickerScreen(
    apps: List<MonitoredAppEntity>,
    isLoading: Boolean = false,
    searchQuery: String,
    hasNotificationAccess: Boolean,
    onSearchChange: (String) -> Unit,
    onToggleApp: (String, Boolean) -> Unit,
    onRefreshApps: () -> Unit,
    onOpenNotificationSettings: () -> Unit,
    modifier: Modifier = Modifier
) {
    var filter by remember { mutableStateOf(AppListFilter.ALL) }

    val enabledCount = remember(apps) { apps.count { it.isEnabled } }
    val filteredApps = remember(apps, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        apps.filter { app ->
            val matchesFilter = when (filter) {
                AppListFilter.ALL -> true
                AppListFilter.ENABLED -> app.isEnabled
                AppListFilter.MESSAGING -> app.isMessagingDefault
            }
            val matchesQuery = q.isEmpty() ||
                app.appLabel.lowercase().contains(q) ||
                app.packageName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val messagingApps = remember(filteredApps) { filteredApps.filter { it.isMessagingDefault } }
    val otherApps = remember(filteredApps) { filteredApps.filterNot { it.isMessagingDefault } }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Top
    ) {
        item(key = "apps_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 12.dp, start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Monitored Apps",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$enabledCount selected • Choose which apps Rewind saves",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.testTag("apps_refresh_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh installed apps",
                        tint = OneUiBlue
                    )
                }
            }
        }

        if (!hasNotificationAccess) {
            item(key = "apps_access_banner") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = DeletedContainer.copy(alpha = 0.6f),
                    border = BorderStroke(1.dp, DeletedCoral.copy(alpha = 0.4f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 12.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsActive,
                            contentDescription = null,
                            tint = DeletedCoral,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "Turn on Notification Access so selected apps start archiving.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onOpenNotificationSettings) {
                            Text("Enable", color = DeletedCoral, fontWeight = FontWeight.SemiBold)
                        }
                    }
                }
            }
        }

        item(key = "apps_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("apps_search_input"),
                placeholder = {
                    Text(
                        text = "Search installed apps",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary
                    )
                },
                leadingIcon = {
                    Icon(Icons.Rounded.Search, contentDescription = null, tint = TextSecondary)
                },
                trailingIcon = {
                    if (searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear", tint = TextSecondary)
                        }
                    }
                },
                singleLine = true,
                shape = RoundedCornerShape(24.dp),
                colors = OutlinedTextFieldDefaults.colors(
                    focusedContainerColor = OneUiCardElevated,
                    unfocusedContainerColor = OneUiCard,
                    focusedBorderColor = OneUiBlue.copy(alpha = 0.7f),
                    unfocusedBorderColor = OneUiDivider,
                    cursorColor = OneUiBlue
                )
            )
        }

        item(key = "apps_filter_row") {
            LazyRow(
                modifier = Modifier.padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                items(AppListFilter.entries) { entry ->
                    val selected = filter == entry
                    FilterChip(
                        selected = selected,
                        onClick = { filter = entry },
                        label = { Text(entry.label, style = MaterialTheme.typography.labelLarge) },
                        shape = RoundedCornerShape(50),
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = OneUiBlueContainer,
                            selectedLabelColor = OneUiBlue,
                            containerColor = OneUiCard,
                            labelColor = TextSecondary
                        ),
                        border = FilterChipDefaults.filterChipBorder(
                            enabled = true,
                            selected = selected,
                            borderColor = OneUiDivider,
                            selectedBorderColor = OneUiBlue.copy(alpha = 0.5f)
                        )
                    )
                }
            }
        }

        if (messagingApps.isNotEmpty()) {
            item(key = "messaging_header") {
                SectionLabel("Messaging Apps")
            }
            itemsIndexed(
                items = messagingApps,
                key = { _, app -> "msg_${app.packageName}" }
            ) { idx, app ->
                OneUiGroupedListItem(
                    index = idx,
                    totalCount = messagingApps.size,
                    dividerStartPadding = 70.dp
                ) {
                    MonitoredAppRow(
                        app = app,
                        onToggle = { onToggleApp(app.packageName, it) }
                    )
                }
            }
        }

        if (otherApps.isNotEmpty()) {
            item(key = "other_header") {
                SectionLabel("Other Installed Apps")
            }
            itemsIndexed(
                items = otherApps,
                key = { _, app -> "other_${app.packageName}" }
            ) { idx, app ->
                OneUiGroupedListItem(
                    index = idx,
                    totalCount = otherApps.size,
                    dividerStartPadding = 70.dp
                ) {
                    MonitoredAppRow(
                        app = app,
                        onToggle = { onToggleApp(app.packageName, it) }
                    )
                }
            }
        }

        if (isLoading && apps.isEmpty()) {
            item(key = "apps_loading") {
                OneUiGroupCard(modifier = Modifier.padding(top = 8.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(28.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(12.dp)
                    ) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(28.dp),
                            strokeWidth = 2.5.dp,
                            color = OneUiBlue
                        )
                        Text(
                            text = "Loading installed apps…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else if (messagingApps.isEmpty() && otherApps.isEmpty()) {
            item(key = "apps_empty") {
                OneUiGroupCard(modifier = Modifier.padding(top = 8.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text("No apps match this filter", style = MaterialTheme.typography.titleMedium)
                        Spacer(Modifier.height(4.dp))
                        Text(
                            "Try clearing your search or tapping refresh to rescan installed apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (searchQuery.isNotBlank() || filter != AppListFilter.ALL) {
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = {
                                    onSearchChange("")
                                    filter = AppListFilter.ALL
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, OneUiOutline),
                                modifier = Modifier.testTag("apps_reset_filters_button")
                            ) {
                                Text("Reset Filters", color = OneUiBlue)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(20.dp)) }
    }
}

@Composable
private fun MonitoredAppRow(
    app: MonitoredAppEntity,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!app.isEnabled) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("app_row_${app.packageName}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        AppIconImage(
            packageName = app.packageName,
            appLabel = app.appLabel,
            size = 40.dp
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = app.appLabel,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            val statusText = when {
                app.capturedCount > 0 && app.isEnabled -> "${app.capturedCount} archived • Active"
                app.capturedCount > 0 -> "${app.capturedCount} archived • Paused"
                app.isEnabled -> "Archiving notifications"
                else -> "Not monitored"
            }
            Text(
                text = statusText,
                style = MaterialTheme.typography.labelSmall,
                color = if (app.isEnabled) LiveEmerald else TextTertiary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = app.isEnabled,
            onCheckedChange = onToggle,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = OneUiBlue,
                uncheckedTrackColor = OneUiCardElevated
            )
        )
    }
}
