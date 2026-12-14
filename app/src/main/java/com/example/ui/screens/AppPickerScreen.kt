package com.example.ui.screens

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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MonitoredAppEntity
import com.example.ui.components.AppIconImage
import com.example.ui.components.OneUiGroupCard
import com.example.ui.components.SectionLabel
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiCardElevated
import com.example.ui.theme.OneUiDivider
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

private enum class AppListFilter(val label: String) {
    ALL("All"),
    ENABLED("Monitored"),
    MESSAGING("Messaging")
}

@Composable
fun AppPickerScreen(
    apps: List<MonitoredAppEntity>,
    searchQuery: String,
    onSearchChange: (String) -> Unit,
    onToggleApp: (String, Boolean) -> Unit,
    onRefreshApps: () -> Unit,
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
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "apps_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 4.dp, start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Monitored Apps",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "$enabledCount of ${apps.size} apps enabled",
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

        item(key = "apps_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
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
            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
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
            item(key = "messaging_group") {
                OneUiGroupCard {
                    messagingApps.forEachIndexed { idx, app ->
                        MonitoredAppRow(
                            app = app,
                            onToggle = { onToggleApp(app.packageName, it) }
                        )
                        if (idx < messagingApps.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                                color = OneUiDivider
                            )
                        }
                    }
                }
            }
        }

        if (otherApps.isNotEmpty()) {
            item(key = "other_header") {
                SectionLabel("Other Installed Apps")
            }
            item(key = "other_group") {
                OneUiGroupCard {
                    otherApps.forEachIndexed { idx, app ->
                        MonitoredAppRow(
                            app = app,
                            onToggle = { onToggleApp(app.packageName, it) }
                        )
                        if (idx < otherApps.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(start = 70.dp, end = 16.dp),
                                color = OneUiDivider
                            )
                        }
                    }
                }
            }
        }

        if (messagingApps.isEmpty() && otherApps.isEmpty()) {
            item(key = "apps_empty") {
                OneUiGroupCard {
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
                            color = TextSecondary
                        )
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
            val subtitle = if (app.capturedCount > 0) {
                "${app.capturedCount} archived • ${app.packageName}"
            } else {
                app.packageName
            }
            Text(
                text = subtitle,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary,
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
