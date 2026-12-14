package com.example.ui.screens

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
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MediaAssetEntity
import com.example.data.local.WatchedFolderEntity
import com.example.data.prefs.VaultSettings
import com.example.data.storage.VaultStorageStats
import com.example.ui.components.ListenerStatusPill
import com.example.ui.components.OneUiGroupCard
import com.example.ui.components.SectionLabel
import com.example.ui.components.StatusPill
import com.example.ui.components.VaultFormatters
import com.example.ui.components.rememberIs24HourFormat
import com.example.ui.theme.DeletedCoral
import com.example.ui.theme.EditedAmber
import com.example.ui.theme.EditedContainer
import com.example.ui.theme.LiveContainer
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.MediaViolet
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiCardElevated
import com.example.ui.theme.OneUiDivider
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@Composable
fun VaultSettingsScreen(
    settings: VaultSettings,
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    biometricAvailable: Boolean,
    watchedFolders: List<WatchedFolderEntity>,
    storageStats: VaultStorageStats,
    isScanningSaf: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onAddSafFolder: () -> Unit,
    onToggleSafFolder: (String, Boolean) -> Unit,
    onRemoveSafFolder: (String) -> Unit,
    onScanSafNow: () -> Unit,
    onToggleAutoScanSaf: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onSelectLockTimeout: (Int) -> Unit,
    onToggleFlagSecure: (Boolean) -> Unit,
    onToggleSkipOtp: (Boolean) -> Unit,
    onSelectRetentionDays: (Int) -> Unit,
    onRunCleanupNow: () -> Unit,
    onClearMediaSource: (String, String) -> Unit,
    modifier: Modifier = Modifier
) {
    var clearConfirmSource by remember { mutableStateOf<Pair<String, String>?>(null) }
    val is24Hour = rememberIs24HourFormat()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        item(key = "vault_header") {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp, start = 4.dp)
            ) {
                Text(
                    text = "Vault & Privacy",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "100% private on-device storage • No cloud sync or backup",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // ---- Background Listener Health ----
        item(key = "section_service") { SectionLabel("Background Capture") }
        item(key = "card_service") {
            OneUiGroupCard {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenNotificationSettings)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                        .testTag("settings_notification_access_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.NotificationsActive,
                        contentDescription = null,
                        tint = if (hasNotificationAccess) LiveEmerald else DeletedCoral,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Notification Listener", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (hasNotificationAccess) {
                                "Permission granted — tap to manage in Android Settings"
                            } else {
                                "Tap to grant Notification Access"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    ListenerStatusPill(
                        hasAccess = hasNotificationAccess,
                        isConnected = isListenerConnected
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable(onClick = onOpenBatterySettings)
                        .padding(horizontal = 16.dp, vertical = 15.dp)
                        .testTag("settings_battery_row"),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Rounded.BatteryChargingFull,
                        contentDescription = null,
                        tint = if (isBatteryUnrestricted) LiveEmerald else OneUiBlue,
                        modifier = Modifier.size(22.dp)
                    )
                    Spacer(Modifier.width(14.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text("Battery Optimization", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isBatteryUnrestricted) {
                                "Unrestricted — background listener stays awake"
                            } else {
                                "Set Rewind to Unrestricted so One UI won't sleep the listener"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = if (isBatteryUnrestricted) "Unrestricted" else "Optimized",
                        textColor = if (isBatteryUnrestricted) LiveEmerald else EditedAmber,
                        containerColor = if (isBatteryUnrestricted) LiveContainer else EditedContainer
                    )
                }
            }
        }

        // ---- Watched SAF Folders ----
        item(key = "section_saf") { SectionLabel("Watched Media Folders (SAF)") }
        item(key = "card_saf") {
            OneUiGroupCard {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Sync,
                    iconTint = MediaViolet,
                    title = "Auto-snapshot on media alert",
                    subtitle = "Scan watched folders automatically when a photo/video notification arrives",
                    checked = settings.autoScanSafOnNotification,
                    onCheckedChange = onToggleAutoScanSaf,
                    tag = "settings_autoscan_saf_switch"
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                if (watchedFolders.isEmpty()) {
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                        Text(
                            text = "No folders watched yet",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary
                        )
                        Text(
                            text = "Pick folders like Pictures, Downloads, or accessible media directories to copy files into Rewind before senders delete them.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextTertiary
                        )
                    }
                } else {
                    watchedFolders.forEach { folder ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 16.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = OneUiBlue,
                                modifier = Modifier.size(22.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = folder.displayName,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${folder.filesBackedUpCount} copied • Last scan: ${VaultFormatters.formatFullDateTime(folder.lastScannedAt, is24Hour)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                            Switch(
                                checked = folder.isEnabled,
                                onCheckedChange = { onToggleSafFolder(folder.treeUri, it) },
                                colors = SwitchDefaults.colors(
                                    checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                    checkedTrackColor = OneUiBlue,
                                    uncheckedTrackColor = OneUiCardElevated
                                )
                            )
                            IconButton(onClick = { onRemoveSafFolder(folder.treeUri) }) {
                                Icon(
                                    imageVector = Icons.Rounded.DeleteOutline,
                                    contentDescription = "Remove watched folder",
                                    tint = TextSecondary,
                                    modifier = Modifier.size(20.dp)
                                )
                            }
                        }
                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    }
                }

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = onAddSafFolder,
                        modifier = Modifier.testTag("settings_add_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(6.dp))
                        Text("Add Folder", color = OneUiBlue)
                    }
                    TextButton(
                        onClick = onScanSafNow,
                        enabled = !isScanningSaf && watchedFolders.isNotEmpty(),
                        modifier = Modifier.testTag("settings_scan_saf_button")
                    ) {
                        Text(
                            text = if (isScanningSaf) "Scanning..." else "Scan Now",
                            color = if (watchedFolders.isNotEmpty()) OneUiBlue else TextTertiary
                        )
                    }
                }
            }
        }

        // ---- Privacy & Biometric Lock ----
        item(key = "section_security") { SectionLabel("Privacy & Biometric Lock") }
        item(key = "card_security") {
            OneUiGroupCard {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Fingerprint,
                    iconTint = OneUiBlue,
                    title = "Biometric App Lock",
                    subtitle = if (biometricAvailable) {
                        "Require fingerprint, face, or device PIN to open Rewind"
                    } else {
                        "No screen lock or biometric enrolled on this device"
                    },
                    checked = settings.biometricLockEnabled,
                    enabled = biometricAvailable || settings.biometricLockEnabled,
                    onCheckedChange = onToggleBiometricLock,
                    tag = "settings_biometric_switch"
                )

                if (settings.biometricLockEnabled) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)) {
                        Text(
                            text = "Re-lock after leaving app",
                            style = MaterialTheme.typography.titleSmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            VaultSettings.LOCK_TIMEOUT_OPTIONS.forEach { sec ->
                                val selected = settings.autoLockTimeoutSeconds == sec
                                FilterChip(
                                    selected = selected,
                                    onClick = { onSelectLockTimeout(sec) },
                                    label = { Text(VaultFormatters.formatLockTimeout(sec)) },
                                    shape = RoundedCornerShape(50),
                                    colors = FilterChipDefaults.filterChipColors(
                                        selectedContainerColor = OneUiBlueContainer,
                                        selectedLabelColor = OneUiBlue,
                                        containerColor = OneUiCardElevated,
                                        labelColor = TextSecondary
                                    )
                                )
                            }
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsSwitchRow(
                    icon = Icons.Rounded.ScreenshotMonitor,
                    iconTint = EditedAmber,
                    title = "Block Screenshots & Recents Preview",
                    subtitle = "Enable Android FLAG_SECURE to hide vault contents in app switcher",
                    checked = settings.flagSecureEnabled,
                    onCheckedChange = onToggleFlagSecure,
                    tag = "settings_flag_secure_switch"
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsSwitchRow(
                    icon = Icons.Rounded.Password,
                    iconTint = LiveEmerald,
                    title = "Skip 2FA & OTP Codes",
                    subtitle = "Automatically ignore one-time passcodes and verification codes from notifications",
                    checked = settings.skipOtpMessages,
                    onCheckedChange = onToggleSkipOtp,
                    tag = "settings_skip_otp_switch"
                )
            }
        }

        // ---- Storage & WorkManager Auto-Cleanup ----
        item(key = "section_storage") { SectionLabel("Storage & Auto-Cleanup") }
        item(key = "card_storage") {
            OneUiGroupCard {
                // Storage visualization
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text("Vault Storage Used", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = VaultFormatters.formatBytes(storageStats.totalBytes),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = OneUiBlue
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    StorageBreakdownBar(stats = storageStats)
                    Spacer(Modifier.height(12.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        StorageLegendDot("DB", storageStats.databaseBytes, OneUiBlue)
                        StorageLegendDot("Avatars", storageStats.avatarsBytes, LiveEmerald)
                        StorageLegendDot("Previews", storageStats.previewsBytes, EditedAmber)
                        StorageLegendDot("SAF", storageStats.safMediaBytes, MediaViolet)
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                // Retention Window Chips
                Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Rounded.AutoDelete,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column {
                            Text("Automatic History Retention", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Daily WorkManager cleanup • Last run: ${VaultFormatters.formatFullDateTime(settings.lastCleanupAt, is24Hour)}",
                                style = MaterialTheme.typography.labelSmall,
                                color = TextTertiary
                            )
                        }
                    }
                    Spacer(Modifier.height(10.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(VaultSettings.RETENTION_OPTIONS) { days ->
                            val selected = settings.retentionDays == days
                            FilterChip(
                                selected = selected,
                                onClick = { onSelectRetentionDays(days) },
                                label = { Text(VaultFormatters.formatRetention(days)) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = OneUiBlueContainer,
                                    selectedLabelColor = OneUiBlue,
                                    containerColor = OneUiCardElevated,
                                    labelColor = TextSecondary
                                ),
                                modifier = Modifier.testTag("retention_chip_$days")
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsActionRow(
                    icon = Icons.Rounded.CleaningServices,
                    iconTint = LiveEmerald,
                    title = "Run Cleanup Now",
                    subtitle = "Remove messages and media older than ${VaultFormatters.formatRetention(settings.retentionDays)}",
                    tag = "settings_run_cleanup_button",
                    onClick = onRunCleanupNow
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 12.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    TextButton(
                        onClick = {
                            clearConfirmSource = MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW to "notification previews"
                        }
                    ) {
                        Text("Clear Previews", color = DeletedCoral)
                    }
                    TextButton(
                        onClick = {
                            clearConfirmSource = MediaAssetEntity.SOURCE_SAF_BACKUP to "SAF folder copies"
                        }
                    ) {
                        Text("Clear SAF Copies", color = DeletedCoral)
                    }
                }
            }
        }

        item { Spacer(Modifier.height(24.dp)) }
    }

    clearConfirmSource?.let { (source, label) ->
        AlertDialog(
            onDismissRequest = { clearConfirmSource = null },
            containerColor = OneUiCardElevated,
            title = { Text("Clear all $label?") },
            text = {
                Text(
                    "Stored files in Rewind's private cache for $label will be deleted. Original files outside Rewind are untouched.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onClearMediaSource(source, label)
                        clearConfirmSource = null
                    }
                ) {
                    Text("Clear", color = DeletedCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { clearConfirmSource = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StorageBreakdownBar(stats: VaultStorageStats) {
    val total = stats.totalBytes.coerceAtLeast(1L).toFloat()
    val dbWeight = (stats.databaseBytes / total).coerceAtLeast(0.02f)
    val avWeight = (stats.avatarsBytes / total).coerceAtLeast(0.01f)
    val pvWeight = (stats.previewsBytes / total).coerceAtLeast(0.01f)
    val safWeight = (stats.safMediaBytes / total).coerceAtLeast(0.01f)

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(OneUiCardElevated),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (stats.totalBytes == 0L) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OneUiCardElevated)
            )
        } else {
            Box(modifier = Modifier.weight(dbWeight).fillMaxSize().background(OneUiBlue))
            Box(modifier = Modifier.weight(avWeight).fillMaxSize().background(LiveEmerald))
            Box(modifier = Modifier.weight(pvWeight).fillMaxSize().background(EditedAmber))
            Box(modifier = Modifier.weight(safWeight).fillMaxSize().background(MediaViolet))
        }
    }
}

@Composable
private fun StorageLegendDot(label: String, bytes: Long, color: Color) {
    Column(horizontalAlignment = Alignment.Start) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(
                modifier = Modifier
                    .size(8.dp)
                    .clip(RoundedCornerShape(50))
                    .background(color)
            )
            Spacer(Modifier.width(5.dp))
            Text(label, style = MaterialTheme.typography.labelSmall, color = TextSecondary)
        }
        Text(
            text = VaultFormatters.formatBytes(bytes),
            style = MaterialTheme.typography.labelSmall,
            color = TextTertiary
        )
    }
}

@Composable
private fun SettingsSwitchRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String,
    enabled: Boolean = true
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(enabled = enabled) { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            enabled = enabled,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = OneUiBlue,
                uncheckedTrackColor = OneUiCardElevated
            )
        )
    }
}

@Composable
private fun SettingsActionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            Text(subtitle, style = MaterialTheme.typography.bodySmall, color = TextSecondary)
        }
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = TextTertiary
        )
    }
}
