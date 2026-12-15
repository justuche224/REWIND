package com.zynkart.rewind.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.material3.rememberModalBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.SafScanRules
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
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary
import com.zynkart.rewind.worker.SafSyncLogic

/**
 * Guided bottom sheet featuring one-tap SAF deep-link setup for installed chat/social apps
 * (with expandable per-folder lists), connected folder management with smart labels,
 * scanner limits, and auto-download tips.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaFolderGuideSheet(
    watchedFolders: List<WatchedFolderEntity>,
    installedPackages: Set<String>,
    scanRules: SafScanRules,
    isScanning: Boolean,
    initialExpandTips: Boolean = false,
    onChooseFolder: () -> Unit,
    onEnablePreset: (PopularFolderPreset) -> Unit,
    onOpenScanRules: () -> Unit,
    onToggleFolder: (String, Boolean) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onScanNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val is24Hour = rememberIs24HourFormat()

    var expandedAppKeys by remember { mutableStateOf<Set<String>>(emptySet()) }
    var showOtherApps by remember { mutableStateOf(false) }
    var showTips by remember(initialExpandTips) { mutableStateOf(initialExpandTips) }

    val (installedGroups, otherGroups) = remember(installedPackages) {
        val installed = mutableListOf<Pair<PopularAppFolderGroup, String>>()
        val others = mutableListOf<PopularAppFolderGroup>()
        SocialMediaFolderCatalog.POPULAR_APPS.forEach { group ->
            val matchedPkg = group.packageNames.firstOrNull { it in installedPackages }
            if (matchedPkg != null) {
                installed += group to matchedPkg
            } else {
                others += group
            }
        }
        installed to others
    }

    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState = sheetState,
        containerColor = OneUiCard,
        dragHandle = {
            Box(
                modifier = Modifier
                    .padding(top = 12.dp, bottom = 8.dp)
                    .size(width = 40.dp, height = 4.dp)
                    .clip(CircleShape)
                    .background(OneUiOutline)
            )
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .verticalScroll(rememberScrollState())
                .navigationBarsPadding()
                .padding(horizontal = 20.dp, vertical = 8.dp)
        ) {
            // Header
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Box(
                    modifier = Modifier
                        .size(44.dp)
                        .clip(CircleShape)
                        .background(MediaContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.FolderCopy,
                        contentDescription = null,
                        tint = MediaViolet,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Saved Folders & Quick Setup",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Tap Enable on an app to jump straight to its folder, then press Allow",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // ---- 1. ONE-TAP POPULAR APPS (INSTALLED FIRST) ----
            Text(
                text = if (installedGroups.isNotEmpty()) {
                    "QUICK SETUP • INSTALLED ON THIS DEVICE (${installedGroups.size})"
                } else {
                    "QUICK SETUP • POPULAR APPS"
                },
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )

            val primaryDisplayGroups: List<Pair<PopularAppFolderGroup, String?>> =
                if (installedGroups.isNotEmpty()) {
                    installedGroups.map { it.first to it.second }
                } else {
                    otherGroups.map { it to null }
                }

            Surface(
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    primaryDisplayGroups.forEachIndexed { idx, (group, installedPkg) ->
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
                            onEnablePreset = { preset ->
                                onEnablePreset(preset)
                            },
                            onToggleFolder = onToggleFolder
                        )
                        if (idx < primaryDisplayGroups.lastIndex) {
                            HorizontalDivider(
                                modifier = Modifier.padding(horizontal = 14.dp),
                                color = OneUiDivider
                            )
                        }
                    }
                }
            }

            // Collapsible "Other supported apps" when we have installed apps above
            if (installedGroups.isNotEmpty() && otherGroups.isNotEmpty()) {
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
                                .padding(horizontal = 16.dp, vertical = 13.dp)
                                .testTag("guide_toggle_other_apps"),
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
                                otherGroups.forEachIndexed { idx, group ->
                                    PopularAppSetupRow(
                                        group = group,
                                        installedPackageName = null,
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

            Spacer(Modifier.height(14.dp))

            // ---- 2. CONNECTED FOLDERS (with clear disambiguated names) ----
            if (watchedFolders.isNotEmpty()) {
                Text(
                    text = "CONNECTED FOLDERS (${watchedFolders.size})",
                    style = MaterialTheme.typography.labelMedium,
                    color = TextSecondary,
                    modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
                )
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = OneUiCardElevated,
                    border = BorderStroke(1.dp, OneUiDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        watchedFolders.forEachIndexed { idx, folder ->
                            val friendlyName = SafFolderPathHelper.formatFriendlyFolderName(
                                treeUriString = folder.treeUri,
                                fallbackName = folder.displayName
                            )
                            val isWeeklySubfolder = SafSyncLogic.isWeeklySubfolderName(folder.displayName)
                            val isVoiceNotesParent = friendlyName.contains("voice", ignoreCase = true)
                            val isSmartWhatsAppRoot = SafFolderPathHelper.isSmartWhatsAppRoot(folder.treeUri)

                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 14.dp, vertical = 10.dp)
                            ) {
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = when {
                                            isSmartWhatsAppRoot -> Icons.Rounded.AutoAwesome
                                            isVoiceNotesParent -> Icons.Rounded.GraphicEq
                                            else -> Icons.Rounded.Folder
                                        },
                                        contentDescription = null,
                                        tint = when {
                                            isWeeklySubfolder -> EditedAmber
                                            (isVoiceNotesParent || isSmartWhatsAppRoot) && folder.isEnabled -> LiveEmerald
                                            folder.isEnabled -> OneUiBlue
                                            else -> TextTertiary
                                        },
                                        modifier = Modifier.size(22.dp)
                                    )
                                    Spacer(Modifier.width(12.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = friendlyName,
                                            style = MaterialTheme.typography.titleSmall,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = "${folder.filesBackedUpCount} saved • Checked ${VaultFormatters.formatFullDateTime(folder.lastScannedAt, is24Hour)}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = TextTertiary
                                        )
                                    }
                                    Switch(
                                        checked = folder.isEnabled,
                                        onCheckedChange = { onToggleFolder(folder.treeUri, it) },
                                        colors = SwitchDefaults.colors(
                                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                                            checkedTrackColor = OneUiBlue,
                                            uncheckedTrackColor = OneUiCard
                                        )
                                    )
                                    IconButton(
                                        onClick = { onRemoveFolder(folder.treeUri) },
                                        modifier = Modifier.testTag("guide_remove_folder_${idx}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = "Disconnect folder",
                                            tint = TextSecondary,
                                            modifier = Modifier.size(20.dp)
                                        )
                                    }
                                }

                                if (isWeeklySubfolder) {
                                    Spacer(Modifier.height(6.dp))
                                    Surface(
                                        shape = RoundedCornerShape(12.dp),
                                        color = EditedContainer.copy(alpha = 0.75f),
                                        border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.35f)),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Row(
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 7.dp),
                                            verticalAlignment = Alignment.Top,
                                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Rounded.WarningAmber,
                                                contentDescription = null,
                                                tint = EditedAmber,
                                                modifier = Modifier.size(16.dp)
                                            )
                                            Text(
                                                text = "Single weekly folder (${folder.displayName}). Use WhatsApp Quick Setup above to connect Voice Notes or All Media so new weeks auto-sync.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                } else if (isSmartWhatsAppRoot) {
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = LiveContainer
                                    ) {
                                        Text(
                                            text = "Smart 6-folder scan • Includes Private & weekly Voice Notes • Skips Stickers & Sent",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiveEmerald,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                } else if (isVoiceNotesParent) {
                                    Spacer(Modifier.height(4.dp))
                                    Surface(
                                        shape = RoundedCornerShape(50),
                                        color = LiveContainer
                                    ) {
                                        Text(
                                            text = "Auto-tracks newest weekly folders (e.g. 202649, 202650)",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = LiveEmerald,
                                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp)
                                        )
                                    }
                                }
                            }
                            if (idx < watchedFolders.lastIndex) {
                                HorizontalDivider(
                                    modifier = Modifier.padding(horizontal = 14.dp),
                                    color = OneUiDivider
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(12.dp))
            }

            // ---- 3. SCANNER SIZE & TYPE LIMITS ----
            Surface(
                onClick = onOpenScanRules,
                shape = RoundedCornerShape(20.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.3f)),
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag("guide_open_rules_row")
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 14.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(OneUiBlueContainer),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Tune,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(19.dp)
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Scanner Size & Type Limits",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Text(
                            text = scanRules.summaryLabel(),
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    Icon(
                        imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
                        contentDescription = "Configure limits",
                        tint = OneUiBlue
                    )
                }
            }

            Spacer(Modifier.height(12.dp))

            // ---- 4. TIPS FOR BETTER MEDIA BACKUP ----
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
                            .clickable { showTips = !showTips }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("guide_toggle_tips"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Lightbulb,
                                contentDescription = null,
                                tint = EditedAmber,
                                modifier = Modifier.size(19.dp)
                            )
                            Text(
                                text = "Tips for Better Media Backup",
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                color = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Icon(
                            imageVector = if (showTips) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showTips) "Hide tips" else "Show tips",
                            tint = OneUiBlue
                        )
                    }

                    AnimatedVisibility(visible = showTips) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = OneUiDivider)
                            SocialMediaFolderCatalog.QUICK_TIPS.forEach { tip ->
                                TipItemCard(tip = tip)
                            }
                            Surface(
                                shape = RoundedCornerShape(14.dp),
                                color = EditedContainer.copy(alpha = 0.7f),
                                border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.35f)),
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
                                        text = "Android Tip: If Android says \"Can't use this folder\", expand the app above and enable a specific subfolder (like Photos or Voice Notes) instead.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // ---- 5. CUSTOM FOLDER & SCAN ACTIONS ----
            Button(
                onClick = {
                    onDismiss()
                    onChooseFolder()
                },
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OneUiBlue,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(50.dp)
                    .testTag("guide_choose_folder_button")
            ) {
                Icon(
                    imageVector = Icons.Rounded.CreateNewFolder,
                    contentDescription = null,
                    modifier = Modifier.size(20.dp)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = "Choose Custom Folder",
                    style = MaterialTheme.typography.labelLarge
                )
            }

            if (watchedFolders.isNotEmpty()) {
                Spacer(Modifier.height(10.dp))
                OutlinedButton(
                    onClick = onScanNow,
                    enabled = !isScanning,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, OneUiOutline),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("guide_scan_now_button")
                ) {
                    if (isScanning) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(16.dp),
                            strokeWidth = 2.dp,
                            color = OneUiBlue
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scanning folders...", color = OneUiBlue)
                    } else {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Scan Connected Folders Now", color = OneUiBlue)
                    }
                }
            }

            Spacer(Modifier.height(12.dp))
        }
    }
}

@Composable
fun PopularAppSetupRow(
    group: PopularAppFolderGroup,
    installedPackageName: String?,
    watchedFolders: List<WatchedFolderEntity>,
    expanded: Boolean,
    onToggleExpand: () -> Unit,
    onEnablePreset: (PopularFolderPreset) -> Unit,
    onToggleFolder: (String, Boolean) -> Unit
) {
    val primaryCoverage = remember(group, watchedFolders) {
        SafFolderPathHelper.resolvePresetCoverage(group.primaryPreset, watchedFolders)
    }
    val activeSubCount = remember(group, watchedFolders) {
        group.subPresets.count { sub ->
            val cov = SafFolderPathHelper.resolvePresetCoverage(sub, watchedFolders)
            cov is PresetCoverageState.Active || cov is PresetCoverageState.CoveredByParent
        }
    }

    val statusText = when (primaryCoverage) {
        is PresetCoverageState.Active -> if (group.primaryPreset.isRecommendedParent) {
            "All media active • Smart 6-folder scan"
        } else {
            "Active • ${group.primaryPreset.displayBreadcrumb()}"
        }
        is PresetCoverageState.Paused -> "Paused • Tap Resume to re-enable"
        is PresetCoverageState.CoveredByParent -> "Covered automatically"
        PresetCoverageState.NotConnected -> when {
            activeSubCount > 0 -> "$activeSubCount of ${group.subPresets.size} folder(s) active • Tap to expand"
            else -> group.primaryPreset.subtitle
        }
    }

    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable(onClick = onToggleExpand)
                .padding(horizontal = 14.dp, vertical = 12.dp)
                .testTag("preset_app_row_${group.appKey}"),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (installedPackageName != null) {
                AppIconImage(
                    packageName = installedPackageName,
                    appLabel = group.appName,
                    size = 38.dp
                )
            } else {
                Box(
                    modifier = Modifier
                        .size(38.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(OneUiCard),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Folder,
                        contentDescription = null,
                        tint = TextSecondary,
                        modifier = Modifier.size(20.dp)
                    )
                }
            }

            Spacer(Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = group.appName,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = when {
                        primaryCoverage is PresetCoverageState.Active || activeSubCount > 0 -> LiveEmerald
                        else -> TextSecondary
                    },
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(8.dp))

            // Primary 1-tap action pill
            when (primaryCoverage) {
                is PresetCoverageState.Active -> {
                    Surface(
                        onClick = {
                            primaryCoverage.matchingFolders.forEach { onToggleFolder(it.treeUri, false) }
                        },
                        shape = RoundedCornerShape(50),
                        color = LiveContainer,
                        border = BorderStroke(1.dp, LiveEmerald.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preset_primary_action_${group.appKey}")
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.CheckCircle,
                                contentDescription = null,
                                tint = LiveEmerald,
                                modifier = Modifier.size(14.dp)
                            )
                            Text(
                                text = "Active",
                                style = MaterialTheme.typography.labelMedium,
                                color = LiveEmerald
                            )
                        }
                    }
                }
                is PresetCoverageState.Paused -> {
                    Surface(
                        onClick = {
                            primaryCoverage.matchingFolders.forEach { onToggleFolder(it.treeUri, true) }
                        },
                        shape = RoundedCornerShape(50),
                        color = OneUiBlueContainer,
                        border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preset_primary_action_${group.appKey}")
                    ) {
                        Text(
                            text = "Resume",
                            style = MaterialTheme.typography.labelMedium,
                            color = OneUiBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
                is PresetCoverageState.CoveredByParent -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = LiveContainer
                    ) {
                        Text(
                            text = "Covered",
                            style = MaterialTheme.typography.labelMedium,
                            color = LiveEmerald,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 7.dp)
                        )
                    }
                }
                PresetCoverageState.NotConnected -> {
                    Surface(
                        onClick = { onEnablePreset(group.primaryPreset) },
                        shape = RoundedCornerShape(50),
                        color = OneUiBlueContainer,
                        border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.5f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preset_primary_action_${group.appKey}")
                    ) {
                        Text(
                            text = group.primaryActionLabel,
                            style = MaterialTheme.typography.labelMedium.copy(fontWeight = FontWeight.SemiBold),
                            color = OneUiBlue,
                            modifier = Modifier.padding(horizontal = 12.dp, vertical = 7.dp)
                        )
                    }
                }
            }

            IconButton(
                onClick = onToggleExpand,
                modifier = Modifier.testTag("preset_expand_${group.appKey}")
            ) {
                Icon(
                    imageVector = if (expanded) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                    contentDescription = if (expanded) "Collapse folders" else "Expand folders",
                    tint = TextSecondary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }

        AnimatedVisibility(visible = expanded) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 14.dp, end = 14.dp, bottom = 12.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                group.allPresets.forEach { preset ->
                    val cov = SafFolderPathHelper.resolvePresetCoverage(preset, watchedFolders)
                    SubfolderPresetCard(
                        preset = preset,
                        coverage = cov,
                        onEnable = { onEnablePreset(preset) },
                        onToggleFolder = onToggleFolder
                    )
                }

                // Tailored auto-download tip for this app
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = OneUiCard,
                    border = BorderStroke(1.dp, OneUiDivider),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        verticalAlignment = Alignment.Top
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = EditedAmber,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = group.autoDownloadTip,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun SubfolderPresetCard(
    preset: PopularFolderPreset,
    coverage: PresetCoverageState,
    onEnable: () -> Unit,
    onToggleFolder: (String, Boolean) -> Unit
) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = OneUiCard,
        border = BorderStroke(
            width = 1.dp,
            color = when (coverage) {
                is PresetCoverageState.Active,
                is PresetCoverageState.CoveredByParent -> LiveEmerald.copy(alpha = 0.35f)
                else -> OneUiDivider
            }
        ),
        modifier = Modifier
            .fillMaxWidth()
            .testTag("preset_sub_${preset.id}")
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 12.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = preset.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = preset.subtitle,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                Spacer(Modifier.height(2.dp))
                Text(
                    text = preset.displayBreadcrumb(),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            Spacer(Modifier.width(10.dp))

            when (coverage) {
                is PresetCoverageState.CoveredByParent -> {
                    Surface(
                        shape = RoundedCornerShape(50),
                        color = LiveContainer
                    ) {
                        Text(
                            text = "Covered",
                            style = MaterialTheme.typography.labelSmall,
                            color = LiveEmerald,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp)
                        )
                    }
                }
                is PresetCoverageState.Active -> {
                    Switch(
                        checked = true,
                        onCheckedChange = { enabled ->
                            coverage.matchingFolders.forEach { onToggleFolder(it.treeUri, enabled) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = LiveEmerald,
                            uncheckedTrackColor = OneUiCardElevated
                        )
                    )
                }
                is PresetCoverageState.Paused -> {
                    Switch(
                        checked = false,
                        onCheckedChange = { enabled ->
                            coverage.matchingFolders.forEach { onToggleFolder(it.treeUri, enabled) }
                        },
                        colors = SwitchDefaults.colors(
                            checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                            checkedTrackColor = OneUiBlue,
                            uncheckedTrackColor = OneUiCardElevated
                        )
                    )
                }
                PresetCoverageState.NotConnected -> {
                    Surface(
                        onClick = onEnable,
                        shape = RoundedCornerShape(50),
                        color = OneUiBlueContainer,
                        border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .minimumInteractiveComponentSize()
                            .testTag("preset_sub_enable_${preset.id}")
                    ) {
                        Text(
                            text = "Enable",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = OneUiBlue,
                            modifier = Modifier.padding(horizontal = 11.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun TipItemCard(tip: MediaBackupTip) {
    Surface(
        shape = RoundedCornerShape(14.dp),
        color = OneUiCard,
        border = BorderStroke(1.dp, OneUiDivider),
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = tip.title,
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Surface(
                    shape = RoundedCornerShape(50),
                    color = EditedContainer
                ) {
                    Text(
                        text = tip.highlightTag,
                        style = MaterialTheme.typography.labelSmall,
                        color = EditedAmber,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
            Text(
                text = tip.body,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
    }
}
