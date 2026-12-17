package com.zynkart.rewind.ui.screens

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
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.AutoDelete
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.CleaningServices
import androidx.compose.material.icons.rounded.DeleteForever
import androidx.compose.material.icons.rounded.Download
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsNone
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Password
import androidx.compose.material.icons.rounded.Restore
import androidx.compose.material.icons.rounded.ScreenshotMonitor
import androidx.compose.material.icons.rounded.Sync
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.R
import com.zynkart.rewind.data.local.IgnoredConversationEntity
import com.zynkart.rewind.data.local.MediaAssetEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.VaultSettings
import com.zynkart.rewind.data.storage.VaultStorageStats
import com.zynkart.rewind.ui.components.IgnoredChatsDialog
import com.zynkart.rewind.ui.components.ListenerStatusPill
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.components.SectionLabel
import com.zynkart.rewind.ui.components.StatusPill
import com.zynkart.rewind.ui.components.VaultFormatters
import com.zynkart.rewind.ui.components.WipeVaultConfirmDialog
import com.zynkart.rewind.ui.components.rememberIs24HourFormat
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.EditedAmber
import com.zynkart.rewind.ui.theme.EditedContainer
import com.zynkart.rewind.ui.theme.LiveContainer
import com.zynkart.rewind.ui.theme.LiveEmerald
import com.zynkart.rewind.ui.theme.MediaViolet
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

@Composable
fun VaultSettingsScreen(
    settings: VaultSettings,
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    hasPostNotificationPermission: Boolean,
    biometricAvailable: Boolean,
    watchedFolders: List<WatchedFolderEntity>,
    ignoredConversations: List<IgnoredConversationEntity>,
    storageStats: VaultStorageStats,
    isScanningSaf: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenMediaFolderGuide: () -> Unit,
    onOpenSafScanRules: () -> Unit,
    onScanSafNow: () -> Unit,
    onToggleAutoScanSaf: (Boolean) -> Unit,
    onToggleBiometricLock: (Boolean) -> Unit,
    onSelectLockTimeout: (Int) -> Unit,
    onToggleFlagSecure: (Boolean) -> Unit,
    onToggleSkipOtp: (Boolean) -> Unit,
    onToggleAlertOnDeleteOrEdit: (Boolean) -> Unit,
    onUnignoreConversation: (IgnoredConversationEntity) -> Unit,
    onStartExportEncryptedBackup: () -> Unit,
    onStartImportEncryptedBackup: () -> Unit,
    onWipeEntireVault: () -> Unit,
    onSelectRetentionDays: (Int) -> Unit,
    onRunCleanupNow: () -> Unit,
    onClearMediaSource: (String, String) -> Unit,
    onReplayOnboarding: () -> Unit,
    isDisguised: Boolean?,
    onTurnOnDisguise: (String) -> Unit,
    onChangeDisguiseCode: (String) -> Unit,
    onTurnOffDisguise: () -> Unit,
    modifier: Modifier = Modifier
) {
    var clearConfirmSource by remember { mutableStateOf<Pair<String, String>?>(null) }
    var showIgnoredDialog by remember { mutableStateOf(false) }
    var showWipeConfirm by remember { mutableStateOf(false) }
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
                    text = "Settings",
                    style = MaterialTheme.typography.displaySmall,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "100% private on-device • No cloud sync or tracking",
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
            }
        }

        // ---- Capture & Background Reliability ----
        item(key = "section_service") { SectionLabel("Capture & Reliability") }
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
                        Text("Notification Access", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (hasNotificationAccess) {
                                "Granted — tap to manage in Android Settings"
                            } else {
                                "Required so Rewind can archive incoming messages"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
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
                        Text("Background Battery", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = if (isBatteryUnrestricted) {
                                "Unrestricted — Rewind stays active when screen is off"
                            } else {
                                "Allow unrestricted battery use so Android won't pause Rewind"
                            },
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }
                    Spacer(Modifier.width(8.dp))
                    StatusPill(
                        label = if (isBatteryUnrestricted) "Unrestricted" else "May Pause",
                        textColor = if (isBatteryUnrestricted) LiveEmerald else EditedAmber,
                        containerColor = if (isBatteryUnrestricted) LiveContainer else EditedContainer
                    )
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsSwitchRow(
                    icon = Icons.Rounded.NotificationsNone,
                    iconTint = EditedAmber,
                    title = "Quiet Deletion & Edit Alerts",
                    subtitle = if (settings.alertOnDeleteOrEdit && !hasPostNotificationPermission) {
                        "Notification permission is off — tap to allow silent alerts"
                    } else {
                        "Show a silent alert whenever a saved message is deleted or edited"
                    },
                    checked = settings.alertOnDeleteOrEdit && hasPostNotificationPermission,
                    onCheckedChange = onToggleAlertOnDeleteOrEdit,
                    tag = "settings_quiet_alerts_switch"
                )

                // Setup posts a test notification that names Rewind, so it is off while disguised (or unknown).
                if (isDisguised == false) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                    SettingsActionRow(
                        icon = Icons.Rounded.AutoAwesome,
                        iconTint = OneUiBlue,
                        title = stringResource(R.string.settings_replay_onboarding_title),
                        subtitle = stringResource(R.string.settings_replay_onboarding_subtitle),
                        tag = "settings_replay_onboarding_row",
                        onClick = onReplayOnboarding
                    )
                }
            }
        }

        // ---- Media Folder Backup (Unified with Media Guide Sheet) ----
        item(key = "section_media") { SectionLabel("Media Folder Backup") }
        item(key = "card_media") {
            OneUiGroupCard {
                val enabledCount = watchedFolders.count { it.isEnabled }
                SettingsActionRow(
                    icon = Icons.Rounded.FolderCopy,
                    iconTint = MediaViolet,
                    title = "Connected Media Folders",
                    subtitle = if (watchedFolders.isEmpty()) {
                        "None connected yet — tap for a step-by-step folder guide"
                    } else {
                        val names = watchedFolders.joinToString(", ") {
                            SafFolderPathHelper.formatFriendlyFolderName(it.treeUri, it.displayName)
                        }
                        "$enabledCount active ($names) • Tap to manage or add"
                    },
                    tag = "settings_add_folder_button",
                    onClick = onOpenMediaFolderGuide
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsActionRow(
                    icon = Icons.Rounded.Tune,
                    iconTint = OneUiBlue,
                    title = "Folder Scanner Limits",
                    subtitle = settings.safScanRules.summaryLabel(),
                    tag = "settings_saf_rules_button",
                    onClick = onOpenSafScanRules
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsSwitchRow(
                    icon = Icons.Rounded.Sync,
                    iconTint = OneUiBlue,
                    title = "Auto-back up when media arrives",
                    subtitle = "Runs staggered follow-up checks (+3s, +10s, +25s & +45s) after a media notification so auto-downloads aren't missed",
                    checked = settings.autoScanSafOnNotification,
                    onCheckedChange = onToggleAutoScanSaf,
                    tag = "settings_autoscan_saf_switch"
                )

                if (watchedFolders.isNotEmpty()) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 12.dp, vertical = 4.dp),
                        horizontalArrangement = Arrangement.End
                    ) {
                        TextButton(
                            onClick = onScanSafNow,
                            enabled = !isScanningSaf,
                            modifier = Modifier.testTag("settings_scan_saf_button")
                        ) {
                            Text(
                                text = if (isScanningSaf) "Scanning folders..." else "Scan Connected Folders Now",
                                color = OneUiBlue
                            )
                        }
                    }
                }
            }
        }

        // ---- Privacy & Biometric Lock ----
        item(key = "section_security") { SectionLabel("Privacy & Lock") }
        item(key = "card_security") {
            OneUiGroupCard {
                SettingsSwitchRow(
                    icon = Icons.Rounded.Fingerprint,
                    iconTint = OneUiBlue,
                    title = "Biometric App Lock",
                    subtitle = if (biometricAvailable) {
                        "Require fingerprint, face unlock, or device PIN to open Rewind"
                    } else {
                        "Set up a screen lock (PIN, pattern, or fingerprint) in Android Settings first"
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
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(VaultSettings.LOCK_TIMEOUT_OPTIONS) { sec ->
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
                    subtitle = "Hide message contents in the app switcher and prevent screenshots",
                    checked = settings.flagSecureEnabled,
                    onCheckedChange = onToggleFlagSecure,
                    tag = "settings_flag_secure_switch"
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsSwitchRow(
                    icon = Icons.Rounded.Password,
                    iconTint = LiveEmerald,
                    title = "Skip 2FA & Verification Codes",
                    subtitle = "Automatically ignore one-time login and security codes",
                    checked = settings.skipOtpMessages,
                    onCheckedChange = onToggleSkipOtp,
                    tag = "settings_skip_otp_switch"
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsActionRow(
                    icon = Icons.Rounded.NotificationsOff,
                    iconTint = TextSecondary,
                    title = "Muted & Ignored Chats",
                    subtitle = if (ignoredConversations.isEmpty()) {
                        "No chats muted — mute noisy groups or private contacts anytime"
                    } else {
                        "${ignoredConversations.size} chat(s) excluded from future archiving"
                    },
                    tag = "settings_ignored_chats_row",
                    onClick = { showIgnoredDialog = true }
                )
            }
        }

        item(key = "card_disguise") {
            DisguiseSettingsSection(
                isDisguised = isDisguised,
                onTurnOn = onTurnOnDisguise,
                onChangeCode = onChangeDisguiseCode,
                onTurnOff = onTurnOffDisguise
            )
        }

        item(key = "section_good_to_know") { SectionLabel("Good to know") }
        item(key = "card_good_to_know") {
            OneUiGroupCard {
                Text(
                    text = "One-time login codes (2FA/OTP) are skipped automatically, so they never land in your archive.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                Text(
                    text = "You can turn on Biometric App Lock above to keep Rewind private.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp)
                )
            }
        }

        // ---- Storage & Auto-Cleanup ----
        item(key = "section_storage") { SectionLabel("Storage & Auto-Cleanup") }
        item(key = "card_storage") {
            OneUiGroupCard {
                Column(modifier = Modifier.padding(16.dp)) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.Bottom
                    ) {
                        Text("Storage Used", style = MaterialTheme.typography.titleMedium)
                        Text(
                            text = VaultFormatters.formatBytes(storageStats.totalBytes),
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                            color = OneUiBlue
                        )
                    }
                    Spacer(Modifier.height(10.dp))
                    StorageBreakdownBar(stats = storageStats)
                    Spacer(Modifier.height(12.dp))
                    Column(
                        modifier = Modifier.fillMaxWidth(),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StorageLegendDot(
                                label = "Messages",
                                bytes = storageStats.databaseBytes,
                                color = OneUiBlue,
                                modifier = Modifier.weight(1f)
                            )
                            StorageLegendDot(
                                label = "Avatars",
                                bytes = storageStats.avatarsBytes,
                                color = LiveEmerald,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            StorageLegendDot(
                                label = "Previews",
                                bytes = storageStats.previewsBytes,
                                color = EditedAmber,
                                modifier = Modifier.weight(1f)
                            )
                            StorageLegendDot(
                                label = "Folders",
                                bytes = storageStats.safMediaBytes,
                                color = MediaViolet,
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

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
                            Text("Keep History For", style = MaterialTheme.typography.titleMedium)
                            Text(
                                text = "Auto-cleans daily • Last run: ${VaultFormatters.formatFullDateTime(settings.lastCleanupAt, is24Hour)}",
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
                            clearConfirmSource = MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW to "chat preview images"
                        }
                    ) {
                        Text("Clear Previews", color = DeletedCoral)
                    }
                    TextButton(
                        onClick = {
                            clearConfirmSource = MediaAssetEntity.SOURCE_SAF_BACKUP to "saved folder media"
                        }
                    ) {
                        Text("Clear Folder Media", color = DeletedCoral)
                    }
                }
            }
        }

        // ---- Encrypted Backup, Restore & Full Wipe ----
        item(key = "section_backup") { SectionLabel("Backup & Reset") }
        item(key = "card_backup") {
            OneUiGroupCard {
                SettingsActionRow(
                    icon = Icons.Rounded.Download,
                    iconTint = OneUiBlue,
                    title = "Export Encrypted Backup",
                    subtitle = "Save a password-protected .rewind backup file to your device",
                    tag = "settings_export_backup_button",
                    onClick = onStartExportEncryptedBackup
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsActionRow(
                    icon = Icons.Rounded.Restore,
                    iconTint = LiveEmerald,
                    title = "Restore Encrypted Backup",
                    subtitle = "Unlock and merge conversations from an existing .rewind file",
                    tag = "settings_import_backup_button",
                    onClick = onStartImportEncryptedBackup
                )

                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)

                SettingsActionRow(
                    icon = Icons.Rounded.DeleteForever,
                    iconTint = DeletedCoral,
                    title = "Wipe All Saved Data",
                    subtitle = "Permanently erase all archived chats, edit history, and saved media",
                    tag = "settings_wipe_vault_button",
                    onClick = { showWipeConfirm = true }
                )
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
                    "Stored copies inside Rewind for $label will be deleted. Original files elsewhere on your phone are untouched.",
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

    if (showIgnoredDialog) {
        IgnoredChatsDialog(
            ignoredConversations = ignoredConversations,
            onUnignore = onUnignoreConversation,
            onDismiss = { showIgnoredDialog = false }
        )
    }

    if (showWipeConfirm) {
        WipeVaultConfirmDialog(
            onConfirm = {
                showWipeConfirm = false
                onWipeEntireVault()
            },
            onDismiss = { showWipeConfirm = false }
        )
    }
}

@Composable
private fun StorageBreakdownBar(stats: VaultStorageStats) {
    val nonZeroSegments = listOf(
        stats.databaseBytes to OneUiBlue,
        stats.avatarsBytes to LiveEmerald,
        stats.previewsBytes to EditedAmber,
        stats.safMediaBytes to MediaViolet
    ).filter { it.first > 0L }

    val total = nonZeroSegments.sumOf { it.first }.coerceAtLeast(1L).toFloat()

    Row(
        modifier = Modifier
            .fillMaxWidth()
            .height(10.dp)
            .clip(RoundedCornerShape(50))
            .background(OneUiCardElevated),
        horizontalArrangement = Arrangement.spacedBy(2.dp)
    ) {
        if (nonZeroSegments.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(OneUiCardElevated)
            )
        } else {
            nonZeroSegments.forEach { (bytes, color) ->
                val weight = (bytes / total).coerceAtLeast(0.02f)
                Box(
                    modifier = Modifier
                        .weight(weight)
                        .fillMaxSize()
                        .background(color)
                )
            }
        }
    }
}

@Composable
private fun StorageLegendDot(
    label: String,
    bytes: Long,
    color: Color,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.Start
    ) {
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
