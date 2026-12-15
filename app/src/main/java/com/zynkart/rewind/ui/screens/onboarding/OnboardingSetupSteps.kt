package com.zynkart.rewind.ui.screens.onboarding

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DoneAll
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.VerifiedUser
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.data.local.MonitoredAppEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.AppIconImage
import com.zynkart.rewind.ui.components.ListenerStatusPill
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.OneUiGroupedListItem
import com.zynkart.rewind.ui.components.PopularAppFolderGroup
import com.zynkart.rewind.ui.components.PopularAppSetupRow
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SectionLabel
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.components.StatusPill
import com.zynkart.rewind.ui.theme.DeletedContainer
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.EditedAmber
import com.zynkart.rewind.ui.theme.EditedContainer
import com.zynkart.rewind.ui.theme.LiveContainer
import com.zynkart.rewind.ui.theme.LiveEmerald
import com.zynkart.rewind.ui.theme.MediaContainer
import com.zynkart.rewind.ui.theme.MediaViolet
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.OneUiOutline
import com.zynkart.rewind.ui.theme.TextPrimary
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

// =============================================================================
// STEP 3: PERMISSIONS & OPTIONAL QUIET ALERTS
// =============================================================================

@Composable
internal fun PermissionsStepContent(
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    quietAlertsEnabled: Boolean,
    hasPostNotificationPermission: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onToggleQuietAlerts: (Boolean) -> Unit
) {
    val effectiveQuietAlerts = quietAlertsEnabled && hasPostNotificationPermission

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        // Header
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(if (hasNotificationAccess) LiveContainer else OneUiBlueContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.VerifiedUser,
                    contentDescription = null,
                    tint = if (hasNotificationAccess) LiveEmerald else OneUiBlue,
                    modifier = Modifier.size(24.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Set Up Permissions",
                    style = MaterialTheme.typography.headlineMedium,
                    color = TextPrimary
                )
                Text(
                    text = "Grant access so Rewind can archive reliably in the background. You can skip any item for now.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // 1. Notification Access (Core)
        PermissionSetupCard(
            icon = Icons.Rounded.NotificationsActive,
            iconTint = if (hasNotificationAccess) LiveEmerald else DeletedCoral,
            iconBg = if (hasNotificationAccess) LiveContainer else DeletedContainer,
            title = "Notification Access",
            priorityLabel = "CORE",
            priorityColor = if (hasNotificationAccess) LiveEmerald else DeletedCoral,
            description = "Lets Rewind read incoming chat notifications on-device so deleted or edited messages are preserved automatically.",
            statusBadge = {
                ListenerStatusPill(
                    hasAccess = hasNotificationAccess,
                    isConnected = isListenerConnected
                )
            },
            actionContent = {
                if (hasNotificationAccess) {
                    OutlinedButton(
                        onClick = onOpenNotificationSettings,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_notif_access_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CheckCircle,
                            contentDescription = null,
                            tint = LiveEmerald,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Granted • Manage in Settings", color = LiveEmerald)
                    }
                } else {
                    Button(
                        onClick = onOpenNotificationSettings,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OneUiBlue,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .height(48.dp)
                            .testTag("onboarding_notif_access_button")
                    ) {
                        Text(
                            text = "Enable Notification Access",
                            style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.SemiBold)
                        )
                    }
                }
            }
        )

        // 2. Background Battery (Recommended)
        PermissionSetupCard(
            icon = Icons.Rounded.BatteryChargingFull,
            iconTint = if (isBatteryUnrestricted) LiveEmerald else EditedAmber,
            iconBg = if (isBatteryUnrestricted) LiveContainer else EditedContainer,
            title = "Unrestricted Background Battery",
            priorityLabel = "RECOMMENDED",
            priorityColor = if (isBatteryUnrestricted) LiveEmerald else EditedAmber,
            description = "Prevents Android battery savers from pausing Rewind when your screen is off for long stretches.",
            statusBadge = {
                StatusPill(
                    label = if (isBatteryUnrestricted) "Unrestricted" else "May Pause",
                    textColor = if (isBatteryUnrestricted) LiveEmerald else EditedAmber,
                    containerColor = if (isBatteryUnrestricted) LiveContainer else EditedContainer
                )
            },
            actionContent = {
                OutlinedButton(
                    onClick = onOpenBatterySettings,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(
                        width = 1.dp,
                        color = if (isBatteryUnrestricted) LiveEmerald.copy(alpha = 0.45f) else OneUiBlue.copy(alpha = 0.55f)
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("onboarding_battery_button")
                ) {
                    Text(
                        text = if (isBatteryUnrestricted) "Unrestricted • Open Battery Settings" else "Allow Unrestricted Battery",
                        color = if (isBatteryUnrestricted) LiveEmerald else OneUiBlue
                    )
                }
            }
        )

        // 3. Quiet Deletion & Edit Alerts (Optional)
        Surface(
            shape = RoundedCornerShape(22.dp),
            color = OneUiCard,
            border = BorderStroke(
                width = 1.dp,
                color = if (effectiveQuietAlerts) LiveEmerald.copy(alpha = 0.35f) else OneUiDivider
            ),
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleQuietAlerts(!effectiveQuietAlerts) }
                .testTag("onboarding_quiet_alerts_card")
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(EditedContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsNone,
                        contentDescription = null,
                        tint = EditedAmber,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = "Quiet Deletion & Edit Alerts",
                            style = MaterialTheme.typography.titleMedium,
                            color = TextPrimary,
                            modifier = Modifier.weight(1f, fill = false)
                        )
                        StatusPill(
                            label = if (effectiveQuietAlerts) "On" else "Optional",
                            textColor = if (effectiveQuietAlerts) LiveEmerald else TextSecondary,
                            containerColor = if (effectiveQuietAlerts) LiveContainer else OneUiCardElevated
                        )
                    }
                    Spacer(Modifier.height(3.dp))
                    Text(
                        text = "Get a silent notification whenever a saved message is deleted or edited so you can inspect it immediately.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                Switch(
                    checked = effectiveQuietAlerts,
                    onCheckedChange = onToggleQuietAlerts,
                    colors = SwitchDefaults.colors(
                        checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                        checkedTrackColor = OneUiBlue,
                        uncheckedTrackColor = OneUiCardElevated
                    ),
                    modifier = Modifier.testTag("onboarding_quiet_alerts_switch")
                )
            }
        }

        // Soft-gate reassurance hint when Notification Access isn't enabled yet
        if (!hasNotificationAccess) {
            Surface(
                shape = RoundedCornerShape(16.dp),
                color = EditedContainer.copy(alpha = 0.55f),
                border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.3f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = EditedAmber,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "You can continue without granting Notification Access right now and enable it anytime from the Chats banner or Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }
        }

        Spacer(Modifier.height(8.dp))
    }
}

@Composable
private fun PermissionSetupCard(
    icon: ImageVector,
    iconTint: Color,
    iconBg: Color,
    title: String,
    priorityLabel: String,
    priorityColor: Color,
    description: String,
    statusBadge: @Composable () -> Unit,
    actionContent: @Composable () -> Unit
) {
    Surface(
        shape = RoundedCornerShape(22.dp),
        color = OneUiCard,
        border = BorderStroke(1.dp, OneUiDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(40.dp)
                        .clip(RoundedCornerShape(13.dp))
                        .background(iconBg),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = iconTint,
                        modifier = Modifier.size(21.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = priorityLabel,
                        style = MaterialTheme.typography.labelSmall,
                        color = priorityColor
                    )
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleMedium,
                        color = TextPrimary
                    )
                }
                statusBadge()
            }

            Text(
                text = description,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )

            actionContent()
        }
    }
}

// =============================================================================
// STEP 4: CHOOSE WHICH APPS TO TRACK
// =============================================================================

private enum class OnboardingAppFilter(val label: String) {
    ALL("All"),
    MESSAGING("Messaging"),
    ENABLED("Selected")
}

@Composable
internal fun TrackedAppsStepContent(
    apps: List<MonitoredAppEntity>,
    isLoading: Boolean,
    onToggleApp: (String, Boolean) -> Unit,
    onEnableAllMessagingApps: (Collection<String>) -> Unit,
    onRefreshApps: () -> Unit
) {
    var searchQuery by rememberSaveable { mutableStateOf("") }
    var filter by rememberSaveable { mutableStateOf(OnboardingAppFilter.ALL) }

    val enabledCount = remember(apps) { apps.count { it.isEnabled } }
    val disabledMessagingPackages = remember(apps) {
        apps.filter { it.isMessagingDefault && !it.isEnabled }.map { it.packageName }
    }

    val filteredApps = remember(apps, searchQuery, filter) {
        val q = searchQuery.trim().lowercase()
        apps.filter { app ->
            val matchesFilter = when (filter) {
                OnboardingAppFilter.ALL -> true
                OnboardingAppFilter.MESSAGING -> app.isMessagingDefault
                OnboardingAppFilter.ENABLED -> app.isEnabled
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
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 20.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Top
    ) {
        item(key = "onboarding_apps_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(46.dp)
                        .clip(CircleShape)
                        .background(OneUiBlueContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Apps,
                        contentDescription = null,
                        tint = OneUiBlue,
                        modifier = Modifier.size(23.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Choose Apps to Track",
                        style = MaterialTheme.typography.headlineMedium,
                        color = TextPrimary
                    )
                    Text(
                        text = "$enabledCount selected • We'll set up saved folders for these next",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                IconButton(
                    onClick = onRefreshApps,
                    modifier = Modifier.testTag("onboarding_apps_refresh")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = "Refresh installed apps",
                        tint = OneUiBlue
                    )
                }
            }
        }

        item(key = "onboarding_apps_search") {
            OutlinedTextField(
                value = searchQuery,
                onValueChange = { searchQuery = it },
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 10.dp)
                    .testTag("onboarding_apps_search"),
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
                        IconButton(onClick = { searchQuery = "" }) {
                            Icon(Icons.Rounded.Close, contentDescription = "Clear search", tint = TextSecondary)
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

        item(key = "onboarding_apps_filters") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                LazyRow(
                    modifier = Modifier.weight(1f),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(OnboardingAppFilter.entries) { entry ->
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

                if (disabledMessagingPackages.isNotEmpty()) {
                    TextButton(
                        onClick = { onEnableAllMessagingApps(disabledMessagingPackages) },
                        modifier = Modifier.testTag("onboarding_enable_all_messaging")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.DoneAll,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(16.dp)
                        )
                        Spacer(Modifier.width(4.dp))
                        Text("All Chat Apps", color = OneUiBlue, style = MaterialTheme.typography.labelLarge)
                    }
                }
            }
        }

        if (messagingApps.isNotEmpty()) {
            item(key = "onboarding_msg_header") {
                SectionLabel("Messaging Apps")
            }
            itemsIndexed(
                items = messagingApps,
                key = { _, app -> "onb_msg_${app.packageName}" }
            ) { idx, app ->
                OneUiGroupedListItem(
                    index = idx,
                    totalCount = messagingApps.size,
                    dividerStartPadding = 70.dp
                ) {
                    OnboardingAppRow(
                        app = app,
                        onToggle = { onToggleApp(app.packageName, it) }
                    )
                }
            }
        }

        if (otherApps.isNotEmpty()) {
            item(key = "onboarding_other_header") {
                SectionLabel("Other Installed Apps")
            }
            itemsIndexed(
                items = otherApps,
                key = { _, app -> "onb_other_${app.packageName}" }
            ) { idx, app ->
                OneUiGroupedListItem(
                    index = idx,
                    totalCount = otherApps.size,
                    dividerStartPadding = 70.dp
                ) {
                    OnboardingAppRow(
                        app = app,
                        onToggle = { onToggleApp(app.packageName, it) }
                    )
                }
            }
        }

        if (isLoading && apps.isEmpty()) {
            item(key = "onboarding_apps_loading") {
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
                            text = "Scanning installed apps…",
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                    }
                }
            }
        } else if (messagingApps.isEmpty() && otherApps.isEmpty()) {
            item(key = "onboarding_apps_empty") {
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
                            text = "Clear your search or switch back to All to see your installed apps.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            textAlign = TextAlign.Center
                        )
                        if (searchQuery.isNotBlank() || filter != OnboardingAppFilter.ALL) {
                            Spacer(Modifier.height(12.dp))
                            OutlinedButton(
                                onClick = {
                                    searchQuery = ""
                                    filter = OnboardingAppFilter.ALL
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, OneUiOutline)
                            ) {
                                Text("Reset Filters", color = OneUiBlue)
                            }
                        }
                    }
                }
            }
        }

        item { Spacer(Modifier.height(16.dp)) }
    }
}

@Composable
private fun OnboardingAppRow(
    app: MonitoredAppEntity,
    onToggle: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onToggle(!app.isEnabled) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag("onboarding_app_row_${app.packageName}"),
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
                color = TextPrimary,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text = if (app.isEnabled) "Archiving notifications" else "Not monitored",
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

// =============================================================================
// STEP 5: SAVED FOLDERS FOR ENABLED APPS (MATCHING MEDIA SCREEN QUICK SETUP)
// =============================================================================

@Composable
internal fun SavedFoldersStepContent(
    monitoredApps: List<MonitoredAppEntity>,
    watchedFolders: List<WatchedFolderEntity>,
    onEnablePreset: (PopularFolderPreset) -> Unit,
    onToggleFolder: (String, Boolean) -> Unit,
    onChooseCustomFolder: () -> Unit
) {
    var expandedAppKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showOtherApps by remember { mutableStateOf(false) }

    val installedPackages = remember(monitoredApps) {
        monitoredApps.map { it.packageName }.toSet()
    }
    val enabledPackages = remember(monitoredApps) {
        monitoredApps.filter { it.isEnabled }.map { it.packageName }.toSet()
    }

    // Partition supported folder groups into:
    // 1) Enabled apps from Step 4 (shown first)
    // 2) Other supported apps (collapsed underneath, showing real icon if installed)
    val (enabledGroups, otherGroups) = remember(enabledPackages, installedPackages) {
        val enabled = mutableListOf<Pair<PopularAppFolderGroup, String>>()
        val others = mutableListOf<Pair<PopularAppFolderGroup, String?>>()
        SocialMediaFolderCatalog.POPULAR_APPS.forEach { group ->
            val enabledPkg = group.packageNames.firstOrNull { it in enabledPackages }
            if (enabledPkg != null) {
                enabled += group to enabledPkg
            } else {
                val installedPkg = group.packageNames.firstOrNull { it in installedPackages }
                others += group to installedPkg
            }
        }
        enabled to others
    }

    val activeFolderCount = remember(watchedFolders) { watchedFolders.count { it.isEnabled } }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        // Header mirroring Media screen's "Saved Folders & Quick Setup"
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Box(
                modifier = Modifier
                    .size(46.dp)
                    .clip(CircleShape)
                    .background(MediaContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Rounded.FolderCopy,
                    contentDescription = null,
                    tint = MediaViolet,
                    modifier = Modifier.size(23.dp)
                )
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Saved Folders & Quick Setup",
                    style = MaterialTheme.typography.titleLarge,
                    color = TextPrimary
                )
                Text(
                    text = "Tap Enable on an app to jump straight to its folder, then press Allow",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        if (activeFolderCount > 0) {
            Spacer(Modifier.height(12.dp))
            Surface(
                shape = RoundedCornerShape(14.dp),
                color = LiveContainer,
                border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.4f)),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.CheckCircle,
                        contentDescription = null,
                        tint = LiveEmerald,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = "$activeFolderCount saved folder(s) connected & ready to back up media",
                        style = MaterialTheme.typography.labelMedium,
                        color = LiveEmerald
                    )
                }
            }
        }

        Spacer(Modifier.height(16.dp))

        if (enabledGroups.isNotEmpty()) {
            Text(
                text = "QUICK SETUP • YOUR ENABLED APPS (${enabledGroups.size})",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_enabled_folders_card")
            ) {
                Column {
                    enabledGroups.forEachIndexed { idx, (group, pkg) ->
                        PopularAppSetupRow(
                            group = group,
                            installedPackageName = pkg,
                            watchedFolders = watchedFolders,
                            expanded = group.appKey in expandedAppKeys,
                            onToggleExpand = {
                                expandedAppKeys = if (group.appKey in expandedAppKeys) {
                                    expandedAppKeys - group.appKey
                                } else {
                                    expandedAppKeys + group.appKey
                                }
                            },
                            onEnablePreset = onEnablePreset,
                            onToggleFolder = onToggleFolder
                        )
                        if (idx < enabledGroups.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = OneUiDivider
                            )
                        }
                    }
                }
            }

            // Collapsible "Other supported apps" below
            if (otherGroups.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = OneUiCardElevated,
                    border = BorderStroke(1.dp, OneUiDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable { showOtherApps = !showOtherApps }
                                .padding(horizontal = 16.dp, vertical = 14.dp)
                                .testTag("onboarding_toggle_other_apps"),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Text(
                                text = "Other supported apps (${otherGroups.size})",
                                style = MaterialTheme.typography.titleSmall,
                                color = TextSecondary
                            )
                            Icon(
                                imageVector = if (showOtherApps) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                contentDescription = if (showOtherApps) "Hide other apps" else "Show other apps",
                                tint = TextSecondary
                            )
                        }
                        AnimatedVisibility(visible = showOtherApps) {
                            Column {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = OneUiDivider
                                )
                                otherGroups.forEachIndexed { idx, (group, installedPkg) ->
                                    PopularAppSetupRow(
                                        group = group,
                                        installedPackageName = installedPkg,
                                        watchedFolders = watchedFolders,
                                        expanded = group.appKey in expandedAppKeys,
                                        onToggleExpand = {
                                            expandedAppKeys = if (group.appKey in expandedAppKeys) {
                                                expandedAppKeys - group.appKey
                                            } else {
                                                expandedAppKeys + group.appKey
                                            }
                                        },
                                        onEnablePreset = onEnablePreset,
                                        onToggleFolder = onToggleFolder
                                    )
                                    if (idx < otherGroups.lastIndex) {
                                        HorizontalDivider(
                                            modifier = Modifier.padding(horizontal = 14.dp),
                                            color = OneUiDivider
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            // Fallback when none of the currently enabled apps have preset folder definitions
            Surface(
                shape = RoundedCornerShape(20.dp),
                color = OneUiCard,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(14.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.Top
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Info,
                        contentDescription = null,
                        tint = OneUiBlue,
                        modifier = Modifier.size(18.dp)
                    )
                    Text(
                        text = if (enabledPackages.isEmpty()) {
                            "No chat apps were selected in the previous step. You can still connect any popular media folder below or choose a custom folder."
                        } else {
                            "Your selected apps archive text and notification previews automatically. You can also connect media folders for popular apps below."
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = "QUICK SETUP • POPULAR APPS",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("onboarding_popular_folders_card")
            ) {
                Column {
                    otherGroups.forEachIndexed { idx, (group, installedPkg) ->
                        PopularAppSetupRow(
                            group = group,
                            installedPackageName = installedPkg,
                            watchedFolders = watchedFolders,
                            expanded = group.appKey in expandedAppKeys,
                            onToggleExpand = {
                                expandedAppKeys = if (group.appKey in expandedAppKeys) {
                                    expandedAppKeys - group.appKey
                                } else {
                                    expandedAppKeys + group.appKey
                                }
                            },
                            onEnablePreset = onEnablePreset,
                            onToggleFolder = onToggleFolder
                        )
                        if (idx < otherGroups.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = OneUiDivider
                            )
                        }
                    }
                }
            }
        }

        Spacer(Modifier.height(12.dp))

        // Android SAF tip (same helpful note from MediaFolderGuideSheet)
        Surface(
            shape = RoundedCornerShape(14.dp),
            color = EditedContainer.copy(alpha = 0.65f),
            border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.32f)),
            modifier = Modifier.fillMaxWidth()
        ) {
            Row(
                modifier = Modifier.padding(12.dp),
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                verticalAlignment = Alignment.Top
            ) {
                Icon(
                    imageVector = Icons.Rounded.Info,
                    contentDescription = null,
                    tint = EditedAmber,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Android Tip: Tap any app row above to expand individual folders. If Android says \"Can't use this folder\", enable a specific subfolder (like Photos or Voice Notes) instead.",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        Spacer(Modifier.height(12.dp))

        // Choose Custom Folder button
        OutlinedButton(
            onClick = onChooseCustomFolder,
            shape = RoundedCornerShape(50),
            border = BorderStroke(1.dp, OneUiOutline),
            modifier = Modifier
                .fillMaxWidth()
                .height(48.dp)
                .testTag("onboarding_choose_custom_folder_button")
        ) {
            Icon(
                imageVector = Icons.Rounded.CreateNewFolder,
                contentDescription = null,
                tint = OneUiBlue,
                modifier = Modifier.size(18.dp)
            )
            Spacer(Modifier.width(8.dp))
            Text("Choose Custom Folder", color = OneUiBlue)
        }

        Spacer(Modifier.height(16.dp))
    }
}
