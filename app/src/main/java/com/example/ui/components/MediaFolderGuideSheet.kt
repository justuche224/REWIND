package com.example.ui.components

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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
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
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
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
import com.example.data.local.WatchedFolderEntity
import com.example.data.prefs.SafScanRules
import com.example.ui.theme.EditedAmber
import com.example.ui.theme.EditedContainer
import com.example.ui.theme.LiveContainer
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.MediaContainer
import com.example.ui.theme.MediaViolet
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiCardElevated
import com.example.ui.theme.OneUiDivider
import com.example.ui.theme.OneUiOutline
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import com.example.worker.SafSyncLogic

/**
 * Guided bottom sheet for connecting chat media folders, configuring scanner limits,
 * reading auto-download & WhatsApp Voice Notes tips, and finding popular social media folder paths.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MediaFolderGuideSheet(
    watchedFolders: List<WatchedFolderEntity>,
    scanRules: SafScanRules,
    isScanning: Boolean,
    initialExpandTips: Boolean = false,
    onChooseFolder: () -> Unit,
    onOpenScanRules: () -> Unit,
    onToggleFolder: (String, Boolean) -> Unit,
    onRemoveFolder: (String) -> Unit,
    onScanNow: () -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    val is24Hour = rememberIs24HourFormat()
    var showTips by remember(initialExpandTips, watchedFolders.isEmpty()) {
        mutableStateOf(initialExpandTips || watchedFolders.isEmpty())
    }
    var showWhereToFind by remember(watchedFolders.isEmpty(), initialExpandTips) {
        mutableStateOf(watchedFolders.isEmpty() || initialExpandTips)
    }
    var selectedCategory by remember { mutableStateOf(AppFolderCategory.ALL) }

    val filteredApps = remember(selectedCategory) {
        if (selectedCategory == AppFolderCategory.ALL) {
            SocialMediaFolderCatalog.APP_FOLDERS
        } else {
            SocialMediaFolderCatalog.APP_FOLDERS.filter { it.category == selectedCategory }
        }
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
                        text = "Saved Folders & Guide",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Keep photos, videos & voice notes even if deleted",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Connected folders section (if any exist)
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
                            val isWeeklySubfolder = SafSyncLogic.isWeeklySubfolderName(folder.displayName)
                            val isVoiceNotesParent = folder.displayName.contains("voice", ignoreCase = true)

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
                                        imageVector = if (isVoiceNotesParent) Icons.Rounded.GraphicEq else Icons.Rounded.Folder,
                                        contentDescription = null,
                                        tint = when {
                                            isWeeklySubfolder -> EditedAmber
                                            isVoiceNotesParent && folder.isEnabled -> LiveEmerald
                                            folder.isEnabled -> OneUiBlue
                                            else -> TextTertiary
                                        },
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
                                                text = "This looks like a single weekly folder (${folder.displayName}). Connect the parent \"WhatsApp Voice Notes\" folder instead so new weeks sync automatically.",
                                                style = MaterialTheme.typography.labelSmall,
                                                color = TextSecondary
                                            )
                                        }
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

            // Scanner Limits & Rules quick row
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

            // Expandable Pro Tips (Auto Media Download & WhatsApp Voice Notes)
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
                        }
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            // Expandable "Where popular apps store their files" guide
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
                            .clickable { showWhereToFind = !showWhereToFind }
                            .padding(horizontal = 16.dp, vertical = 14.dp)
                            .testTag("guide_toggle_app_folders"),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = "Where popular apps store media (${SocialMediaFolderCatalog.APP_FOLDERS.size})",
                            style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                            color = OneUiBlue
                        )
                        Icon(
                            imageVector = if (showWhereToFind) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                            contentDescription = if (showWhereToFind) "Hide folder locations" else "Show folder locations",
                            tint = OneUiBlue
                        )
                    }

                    AnimatedVisibility(visible = showWhereToFind) {
                        Column(
                            modifier = Modifier.padding(start = 16.dp, end = 16.dp, bottom = 16.dp),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            HorizontalDivider(color = OneUiDivider)

                            LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                items(AppFolderCategory.entries) { category ->
                                    val selected = selectedCategory == category
                                    FilterChip(
                                        selected = selected,
                                        onClick = { selectedCategory = category },
                                        label = { Text(category.label, style = MaterialTheme.typography.labelMedium) },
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

                            filteredApps.forEachIndexed { index, entry ->
                                AppFolderGuideCard(entry = entry)
                                if (index < filteredApps.lastIndex) {
                                    HorizontalDivider(color = OneUiDivider)
                                }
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
                                        text = "Android Tip: If Android says \"Can't use this folder\", open a specific subfolder inside it (like WhatsApp Images or WhatsApp Voice Notes instead of Media) and tap \"Use this folder\".",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = TextSecondary
                                    )
                                }
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            // Primary actions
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
                    text = if (watchedFolders.isEmpty()) "Choose a Folder" else "Add Another Folder",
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
private fun TipItemCard(tip: MediaBackupTip) {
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

@Composable
private fun AppFolderGuideCard(entry: AppFolderGuideEntry) {
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = entry.appName,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = LiveEmerald
            )
            Surface(
                shape = RoundedCornerShape(50),
                color = OneUiCard,
                border = BorderStroke(1.dp, OneUiDivider)
            ) {
                Text(
                    text = entry.supportBadge,
                    style = MaterialTheme.typography.labelSmall,
                    color = TextSecondary,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }
        entry.paths.forEach { path ->
            Surface(
                shape = RoundedCornerShape(10.dp),
                color = OneUiCard,
                modifier = Modifier.fillMaxWidth()
            ) {
                Text(
                    text = path,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurface,
                    modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                )
            }
        }
        Text(
            text = "Tip: ${entry.autoDownloadTip}",
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
        if (!entry.extraNote.isNullOrBlank()) {
            Text(
                text = entry.extraNote,
                style = MaterialTheme.typography.labelSmall,
                color = TextTertiary
            )
        }
    }
}
