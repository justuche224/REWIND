package com.zynkart.rewind.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Folder
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.GraphicEq
import androidx.compose.material.icons.rounded.Lightbulb
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material.icons.rounded.WarningAmber
import androidx.compose.material3.AlertDialog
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
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zynkart.rewind.data.local.MediaAssetEntity
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.SafScanRules
import com.zynkart.rewind.ui.MediaTab
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.components.VaultAudioPlayerCard
import com.zynkart.rewind.ui.components.VaultFormatters
import com.zynkart.rewind.ui.components.ZoomableVaultImage
import com.zynkart.rewind.ui.components.rememberIs24HourFormat
import com.zynkart.rewind.ui.components.rememberVideoThumbnailBitmap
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
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary
import com.zynkart.rewind.worker.SafSyncLogic
import java.io.File

private enum class MediaTypeFilter(val label: String) {
    ALL("All"),
    PHOTOS("Photos"),
    VIDEOS("Videos"),
    VOICE_AUDIO("Voice & Audio"),
    DOCS("Docs")
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun MediaVaultScreen(
    activeTab: MediaTab,
    allMedia: List<MediaAssetEntity>,
    watchedFolders: List<WatchedFolderEntity>,
    scanRules: SafScanRules,
    hasDismissedFolderTipsBanner: Boolean,
    isScanning: Boolean,
    onSelectTab: (MediaTab) -> Unit,
    onOpenFolderGuide: () -> Unit,
    onOpenFolderTips: () -> Unit,
    onOpenScanRules: () -> Unit,
    onDismissFolderTipsBanner: () -> Unit,
    onScanNow: () -> Unit,
    onShareMedia: (MediaAssetEntity) -> Unit,
    onOpenMediaExternal: (MediaAssetEntity) -> Unit,
    onDeleteMedia: (Long) -> Unit,
    onBatchDeleteMedia: (Set<Long>) -> Unit,
    modifier: Modifier = Modifier
) {
    val is24Hour = rememberIs24HourFormat()
    val previews = remember(allMedia) {
        allMedia.filter { it.source == MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW }
    }
    val safBackups = remember(allMedia) {
        allMedia.filter { it.source == MediaAssetEntity.SOURCE_SAF_BACKUP }
    }
    val tabMedia = if (activeTab == MediaTab.PREVIEWS) previews else safBackups

    var typeFilter by remember { mutableStateOf(MediaTypeFilter.ALL) }
    var inspectedAsset by remember { mutableStateOf<MediaAssetEntity?>(null) }
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }

    LaunchedEffect(activeTab) {
        selectedIds = emptySet()
        typeFilter = MediaTypeFilter.ALL
    }

    // Dismiss inspector cleanly if the currently viewed asset was removed by cleanup or wipe
    LaunchedEffect(allMedia, inspectedAsset?.id) {
        val inspectedId = inspectedAsset?.id
        if (inspectedId != null && allMedia.none { it.id == inspectedId }) {
            inspectedAsset = null
        }
    }

    val displayed = remember(tabMedia, typeFilter) {
        when (typeFilter) {
            MediaTypeFilter.ALL -> tabMedia
            MediaTypeFilter.PHOTOS -> tabMedia.filter { it.mimeType.startsWith("image/") }
            MediaTypeFilter.VIDEOS -> tabMedia.filter { it.mimeType.startsWith("video/") }
            MediaTypeFilter.VOICE_AUDIO -> tabMedia.filter { it.mimeType.startsWith("audio/") }
            MediaTypeFilter.DOCS -> tabMedia.filter {
                !it.mimeType.startsWith("image/") &&
                    !it.mimeType.startsWith("video/") &&
                    !it.mimeType.startsWith("audio/")
            }
        }
    }

    val hasWeeklySubfolderWarning = remember(watchedFolders) {
        watchedFolders.any { SafSyncLogic.isWeeklySubfolderName(it.displayName) }
    }

    val visibleIds = remember(displayed) { displayed.map { it.id }.toSet() }
    val activeSelection = remember(selectedIds, visibleIds) { selectedIds.intersect(visibleIds) }
    val isSelectionMode = activeSelection.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header or Batch Selection Bar
        item(span = { GridItemSpan(maxLineSpan) }, key = "media_header") {
            if (isSelectionMode) {
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = OneUiCardElevated,
                    border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 6.dp)
                        .testTag("media_batch_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { selectedIds = emptySet() },
                            modifier = Modifier.testTag("media_batch_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Exit media selection",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${activeSelection.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                selectedIds = if (activeSelection.size == displayed.size) {
                                    emptySet()
                                } else {
                                    visibleIds
                                }
                            },
                            modifier = Modifier.testTag("media_batch_select_all")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = "Select all media",
                                tint = OneUiBlue
                            )
                        }
                        IconButton(
                            onClick = { showBatchDeleteConfirm = true },
                            modifier = Modifier.testTag("media_batch_delete")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete selected media",
                                tint = DeletedCoral
                            )
                        }
                    }
                }
            } else {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 8.dp, bottom = 6.dp, start = 4.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = "Media",
                            style = MaterialTheme.typography.displaySmall,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                        Text(
                            text = "${previews.size} previews • ${safBackups.size} from folders",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                    }

                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        Surface(
                            onClick = onOpenFolderGuide,
                            shape = RoundedCornerShape(50),
                            color = OneUiBlueContainer,
                            border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.4f)),
                            modifier = Modifier.testTag("media_add_folder_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.FolderCopy,
                                    contentDescription = null,
                                    tint = OneUiBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = if (watchedFolders.isEmpty()) "Folders" else "Folders (${watchedFolders.size})",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = OneUiBlue
                                )
                            }
                        }

                        if (watchedFolders.isNotEmpty()) {
                            IconButton(
                                onClick = onScanNow,
                                enabled = !isScanning,
                                modifier = Modifier.testTag("media_scan_now_button")
                            ) {
                                if (isScanning) {
                                    CircularProgressIndicator(
                                        modifier = Modifier.size(20.dp),
                                        strokeWidth = 2.dp,
                                        color = OneUiBlue
                                    )
                                } else {
                                    Icon(
                                        imageVector = Icons.Rounded.Refresh,
                                        contentDescription = "Scan connected folders now",
                                        tint = OneUiBlue
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // Segmented pill tabs
        item(span = { GridItemSpan(maxLineSpan) }, key = "media_tabs") {
            Surface(
                shape = RoundedCornerShape(50),
                color = OneUiCard,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 4.dp)
            ) {
                Row(modifier = Modifier.padding(4.dp)) {
                    MediaTab.entries.forEach { tab ->
                        val selected = activeTab == tab
                        val count = if (tab == MediaTab.PREVIEWS) previews.size else safBackups.size
                        Surface(
                            shape = RoundedCornerShape(50),
                            color = if (selected) OneUiBlueContainer else Color.Transparent,
                            modifier = Modifier
                                .weight(1f)
                                .clip(RoundedCornerShape(50))
                                .clickable { onSelectTab(tab) }
                                .testTag("media_tab_${tab.name.lowercase()}")
                        ) {
                            Box(
                                modifier = Modifier.padding(vertical = 10.dp),
                                contentAlignment = Alignment.Center
                            ) {
                                Text(
                                    text = "${tab.label} ($count)",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selected) OneUiBlue else TextSecondary
                                )
                            }
                        }
                    }
                }
            }
        }

        // Connected folders + Scanner Limits control card on the Saved Folders tab
        if (activeTab == MediaTab.SAF_BACKUPS && watchedFolders.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "connected_folders_strip") {
                Surface(
                    shape = RoundedCornerShape(20.dp),
                    color = OneUiCard,
                    border = BorderStroke(
                        1.dp,
                        if (hasWeeklySubfolderWarning) EditedAmber.copy(alpha = 0.45f) else OneUiDivider
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenFolderGuide)
                                .padding(horizontal = 14.dp, vertical = 11.dp)
                                .testTag("media_manage_folders_strip"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (hasWeeklySubfolderWarning) Icons.Rounded.WarningAmber else Icons.Rounded.Folder,
                                contentDescription = null,
                                tint = if (hasWeeklySubfolderWarning) EditedAmber else MediaViolet,
                                modifier = Modifier.size(18.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            val names = watchedFolders.joinToString(", ") {
                                SafFolderPathHelper.formatFriendlyFolderName(it.treeUri, it.displayName)
                            }
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Watching: $names",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                if (hasWeeklySubfolderWarning) {
                                    Text(
                                        text = "Weekly folder detected — connect parent Voice Notes folder",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EditedAmber,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                            }
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Manage",
                                style = MaterialTheme.typography.labelLarge,
                                color = OneUiBlue
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 14.dp), color = OneUiDivider)

                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable(onClick = onOpenScanRules)
                                .padding(horizontal = 14.dp, vertical = 10.dp)
                                .testTag("media_scan_limits_strip"),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Tune,
                                contentDescription = null,
                                tint = OneUiBlue,
                                modifier = Modifier.size(17.dp)
                            )
                            Spacer(Modifier.width(10.dp))
                            Text(
                                text = scanRules.summaryLabel(),
                                style = MaterialTheme.typography.labelSmall,
                                color = TextSecondary,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                                modifier = Modifier.weight(1f)
                            )
                            Spacer(Modifier.width(8.dp))
                            Text(
                                text = "Limits",
                                style = MaterialTheme.typography.labelLarge,
                                color = OneUiBlue
                            )
                        }
                    }
                }
            }
        }

        // Auto-Download & Folder Paths Quick Tip Banner on Saved Folders tab
        if (activeTab == MediaTab.SAF_BACKUPS && !hasDismissedFolderTipsBanner) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "folder_tips_banner") {
                Surface(
                    shape = RoundedCornerShape(18.dp),
                    color = EditedContainer.copy(alpha = 0.55f),
                    border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.35f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("media_folder_tips_banner")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable(onClick = onOpenFolderTips)
                            .padding(start = 14.dp, top = 10.dp, bottom = 10.dp, end = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Lightbulb,
                            contentDescription = null,
                            tint = EditedAmber,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Tip: Turn on Auto Media Download",
                                style = MaterialTheme.typography.labelLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Enable auto-download in WhatsApp/Telegram so photos & voice notes save before deletion. Tap for app folder paths & limits.",
                                style = MaterialTheme.typography.bodySmall,
                                color = TextSecondary
                            )
                        }
                        IconButton(
                            onClick = onDismissFolderTipsBanner,
                            modifier = Modifier.testTag("media_dismiss_tips_banner")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Dismiss tip",
                                tint = TextTertiary,
                                modifier = Modifier.size(18.dp)
                            )
                        }
                    }
                }
            }
        }

        // Media type filter chips + quick Tips pill when Saved Folders tab has media
        if (activeTab == MediaTab.SAF_BACKUPS && tabMedia.isNotEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "media_type_filters") {
                LazyRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(MediaTypeFilter.entries) { filter ->
                        val selected = typeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { typeFilter = filter },
                            label = { Text(filter.label, style = MaterialTheme.typography.labelLarge) },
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
                    if (hasDismissedFolderTipsBanner) {
                        item(key = "tips_chip") {
                            FilterChip(
                                selected = false,
                                onClick = onOpenFolderTips,
                                leadingIcon = {
                                    Icon(
                                        imageVector = Icons.Rounded.Lightbulb,
                                        contentDescription = null,
                                        tint = EditedAmber,
                                        modifier = Modifier.size(15.dp)
                                    )
                                },
                                label = { Text("App Tips", style = MaterialTheme.typography.labelLarge) },
                                shape = RoundedCornerShape(50),
                                colors = FilterChipDefaults.filterChipColors(
                                    containerColor = OneUiCard,
                                    labelColor = EditedAmber
                                ),
                                border = FilterChipDefaults.filterChipBorder(
                                    enabled = true,
                                    selected = false,
                                    borderColor = EditedAmber.copy(alpha = 0.35f)
                                )
                            )
                        }
                    }
                }
            }
        }

        if (displayed.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "media_empty") {
                if (tabMedia.isNotEmpty() && typeFilter != MediaTypeFilter.ALL) {
                    OneUiGroupCard(modifier = Modifier.padding(top = 6.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No ${typeFilter.label.lowercase()} saved yet",
                                style = MaterialTheme.typography.titleMedium
                            )
                            Spacer(Modifier.height(10.dp))
                            OutlinedButton(
                                onClick = { typeFilter = MediaTypeFilter.ALL },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, OneUiOutline)
                            ) {
                                Text("Show All Media", color = OneUiBlue)
                            }
                        }
                    }
                } else {
                    OneUiGroupCard(modifier = Modifier.padding(top = 6.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 22.dp, vertical = 28.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .size(58.dp)
                                    .clip(CircleShape)
                                    .background(if (activeTab == MediaTab.PREVIEWS) OneUiBlueContainer else MediaContainer),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = if (activeTab == MediaTab.PREVIEWS) {
                                        Icons.Rounded.PhotoLibrary
                                    } else {
                                        Icons.Rounded.FolderCopy
                                    },
                                    contentDescription = null,
                                    tint = if (activeTab == MediaTab.PREVIEWS) OneUiBlue else MediaViolet,
                                    modifier = Modifier.size(28.dp)
                                )
                            }
                            Spacer(Modifier.height(14.dp))
                            Text(
                                text = when {
                                    activeTab == MediaTab.PREVIEWS -> "Chat previews save automatically"
                                    watchedFolders.isEmpty() -> "Back up full chat media"
                                    else -> "Connected & waiting for files"
                                },
                                style = MaterialTheme.typography.titleLarge,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = when {
                                    activeTab == MediaTab.PREVIEWS ->
                                        "No folder setup needed here. Whenever a chat notification includes an image preview, Rewind automatically saves a private copy."
                                    watchedFolders.isEmpty() ->
                                        "Connect folders like WhatsApp Images, WhatsApp Voice Notes, or Telegram so Rewind copies full photos, videos, and voice notes before senders delete them."
                                    else ->
                                        "Rewind is watching your connected folder(s). Tap Scan Now to check immediately, or adjust your size limits anytime."
                                },
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )

                            Spacer(Modifier.height(18.dp))

                            if (activeTab == MediaTab.PREVIEWS) {
                                OutlinedButton(
                                    onClick = { onSelectTab(MediaTab.SAF_BACKUPS) },
                                    shape = RoundedCornerShape(50),
                                    border = BorderStroke(1.dp, OneUiOutline)
                                ) {
                                    Text("Set Up Full Media Backup", color = OneUiBlue)
                                }
                            } else {
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
                                    verticalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = onOpenFolderGuide,
                                        shape = RoundedCornerShape(50),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = OneUiBlue,
                                            contentColor = MaterialTheme.colorScheme.onPrimary
                                        ),
                                        modifier = Modifier.testTag("media_empty_add_folder")
                                    ) {
                                        Text(
                                            if (watchedFolders.isEmpty()) "Set Up Media Folders" else "Manage Folders"
                                        )
                                    }
                                    if (watchedFolders.isNotEmpty()) {
                                        OutlinedButton(
                                            onClick = onScanNow,
                                            enabled = !isScanning,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, OneUiOutline)
                                        ) {
                                            Text(if (isScanning) "Scanning..." else "Scan Now", color = OneUiBlue)
                                        }
                                    } else {
                                        OutlinedButton(
                                            onClick = onOpenScanRules,
                                            shape = RoundedCornerShape(50),
                                            border = BorderStroke(1.dp, OneUiOutline),
                                            modifier = Modifier.testTag("media_empty_scan_limits")
                                        ) {
                                            Text("Scan Limits", color = OneUiBlue)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(displayed, key = { it.id }) { asset ->
                val isSelected = asset.id in activeSelection
                MediaTile(
                    asset = asset,
                    is24Hour = is24Hour,
                    isSelected = isSelected,
                    onClick = {
                        if (isSelectionMode) {
                            selectedIds = if (isSelected) {
                                activeSelection - asset.id
                            } else {
                                activeSelection + asset.id
                            }
                        } else {
                            inspectedAsset = asset
                        }
                    },
                    onLongClick = {
                        selectedIds = if (isSelected) {
                            activeSelection - asset.id
                        } else {
                            activeSelection + asset.id
                        }
                    }
                )
            }
        }
    }

    inspectedAsset?.let { asset ->
        MediaInspectorDialog(
            asset = asset,
            onDismiss = { inspectedAsset = null },
            onShare = { onShareMedia(asset) },
            onOpenExternal = { onOpenMediaExternal(asset) },
            onDelete = {
                onDeleteMedia(asset.id)
                inspectedAsset = null
            }
        )
    }

    if (showBatchDeleteConfirm && activeSelection.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            containerColor = OneUiCardElevated,
            title = { Text("Delete ${activeSelection.size} media item(s)?") },
            text = {
                Text(
                    "Selected files will be permanently removed from Rewind's private storage. Original device files are untouched.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBatchDeleteMedia(activeSelection)
                        selectedIds = emptySet()
                        showBatchDeleteConfirm = false
                    }
                ) {
                    Text("Delete", color = DeletedCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showBatchDeleteConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

private fun isVoiceNoteAsset(asset: MediaAssetEntity): Boolean {
    if (!asset.mimeType.startsWith("audio/")) return false
    val name = asset.fileName.lowercase()
    val folder = asset.folderName.orEmpty().lowercase()
    return name.startsWith("ptt-") || name.endsWith(".opus") || folder.contains("voice")
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun MediaTile(
    asset: MediaAssetEntity,
    is24Hour: Boolean,
    isSelected: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    val context = LocalContext.current
    val isImage = asset.mimeType.startsWith("image/")
    val isVideo = asset.mimeType.startsWith("video/")
    val isVoiceNote = isVoiceNoteAsset(asset)

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .testTag("media_tile_${asset.id}"),
        shape = RoundedCornerShape(18.dp),
        color = OneUiCard,
        border = BorderStroke(
            width = if (isSelected) 2.5.dp else 1.dp,
            color = if (isSelected) OneUiBlue else OneUiDivider
        )
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            when {
                isImage -> {
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(File(asset.vaultFilePath))
                            .crossfade(true)
                            .build(),
                        contentDescription = asset.fileName,
                        contentScale = ContentScale.Crop,
                        modifier = Modifier.fillMaxSize()
                    )
                }

                isVideo -> {
                    val thumb = rememberVideoThumbnailBitmap(asset.vaultFilePath)
                    if (thumb != null) {
                        Image(
                            bitmap = thumb,
                            contentDescription = asset.fileName,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.fillMaxSize()
                        )
                    } else {
                        Box(
                            modifier = Modifier.fillMaxSize(),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.VideoFile,
                                contentDescription = asset.fileName,
                                tint = MediaViolet,
                                modifier = Modifier.size(34.dp)
                            )
                        }
                    }
                    Box(
                        modifier = Modifier
                            .align(Alignment.Center)
                            .size(34.dp)
                            .clip(CircleShape)
                            .background(Color.Black.copy(alpha = 0.65f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.PlayArrow,
                            contentDescription = "Video file",
                            tint = Color.White,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                }

                else -> {
                    val icon = when {
                        isVoiceNote -> Icons.Rounded.GraphicEq
                        asset.mimeType.startsWith("audio/") -> Icons.Rounded.AudioFile
                        else -> Icons.Rounded.Description
                    }
                    val tint = if (isVoiceNote) LiveEmerald else MediaViolet
                    val badgeBg = if (isVoiceNote) LiveContainer else MediaContainer

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .padding(10.dp),
                        verticalArrangement = Arrangement.Center,
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(42.dp)
                                .clip(CircleShape)
                                .background(badgeBg),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = asset.fileName,
                                tint = tint,
                                modifier = Modifier.size(24.dp)
                            )
                        }
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (isVoiceNote) "Voice Note" else asset.fileName,
                            style = MaterialTheme.typography.labelSmall,
                            color = TextSecondary,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }

            // Bottom gradient label
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .background(
                        Brush.verticalGradient(
                            colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.78f))
                        )
                    )
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = if (isVoiceNote) {
                        VaultFormatters.formatConversationTime(asset.capturedAt, is24Hour)
                    } else {
                        asset.appName ?: asset.folderName ?: VaultFormatters.formatBytes(asset.sizeBytes)
                    },
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            if (isSelected) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(OneUiBlue.copy(alpha = 0.22f))
                )
                Box(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(8.dp)
                        .size(26.dp)
                        .clip(CircleShape)
                        .background(OneUiBlue),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected media",
                        tint = Color.White,
                        modifier = Modifier.size(16.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun MediaInspectorDialog(
    asset: MediaAssetEntity,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    val is24Hour = rememberIs24HourFormat()
    val isImage = asset.mimeType.startsWith("image/")
    val isVideo = asset.mimeType.startsWith("video/")
    val isAudio = asset.mimeType.startsWith("audio/")
    val isVoiceNote = isVoiceNoteAsset(asset)
    var showDeleteConfirm by remember(asset.id) { mutableStateOf(false) }

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            if (isImage) {
                ZoomableVaultImage(
                    filePath = asset.vaultFilePath,
                    contentDescription = asset.fileName,
                    modifier = Modifier
                        .fillMaxSize()
                        .statusBarsPadding()
                        .navigationBarsPadding()
                        .padding(top = 60.dp, bottom = 104.dp, start = 12.dp, end = 12.dp)
                )
            } else {
                val videoThumb = if (isVideo) rememberVideoThumbnailBitmap(asset.vaultFilePath) else null
                Column(
                    modifier = Modifier
                        .align(Alignment.Center)
                        .fillMaxWidth()
                        .padding(horizontal = 24.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (videoThumb != null) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .aspectRatio(16f / 9f)
                                .clip(RoundedCornerShape(20.dp))
                                .clickable(onClick = onOpenExternal),
                            contentAlignment = Alignment.Center
                        ) {
                            Image(
                                bitmap = videoThumb,
                                contentDescription = asset.fileName,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.fillMaxSize()
                            )
                            Box(
                                modifier = Modifier
                                    .size(56.dp)
                                    .clip(CircleShape)
                                    .background(Color.Black.copy(alpha = 0.7f)),
                                contentAlignment = Alignment.Center
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.PlayArrow,
                                    contentDescription = "Play video",
                                    tint = Color.White,
                                    modifier = Modifier.size(34.dp)
                                )
                            }
                        }
                    } else {
                        val icon = when {
                            isVideo -> Icons.Rounded.VideoFile
                            isVoiceNote -> Icons.Rounded.GraphicEq
                            isAudio -> Icons.Rounded.AudioFile
                            else -> Icons.Rounded.Description
                        }
                        Box(
                            modifier = Modifier
                                .size(78.dp)
                                .clip(CircleShape)
                                .background(if (isVoiceNote) LiveContainer else MediaContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = icon,
                                contentDescription = null,
                                tint = if (isVoiceNote) LiveEmerald else MediaViolet,
                                modifier = Modifier.size(40.dp)
                            )
                        }
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = when {
                            isVoiceNote -> "Voice Note"
                            isVideo -> "Saved Video"
                            isAudio -> "Audio File"
                            else -> "Saved Document"
                        },
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )

                    if (isAudio) {
                        Spacer(Modifier.height(16.dp))
                        VaultAudioPlayerCard(filePath = asset.vaultFilePath)
                    }

                    Spacer(Modifier.height(16.dp))
                    OutlinedButton(
                        onClick = onOpenExternal,
                        shape = RoundedCornerShape(50),
                        border = BorderStroke(1.dp, OneUiOutline),
                        modifier = Modifier.testTag("media_inspector_open_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            tint = OneUiBlue,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Open with App", color = OneUiBlue)
                    }
                }
            }

            // Top bar with safe-area status bar insets
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OneUiCardElevated.copy(alpha = 0.85f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }

                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (isImage) {
                        IconButton(
                            onClick = onOpenExternal,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(OneUiCardElevated.copy(alpha = 0.85f))
                        ) {
                            Icon(Icons.Rounded.OpenInNew, contentDescription = "Open with external app", tint = Color.White)
                        }
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = OneUiBlue)
                    }
                    IconButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
                            .testTag("media_inspector_delete_button")
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = DeletedCoral)
                    }
                }
            }

            // Bottom metadata sheet with safe-area navigation bar insets
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(16.dp),
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated.copy(alpha = 0.94f),
                border = BorderStroke(1.dp, OneUiDivider)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text(
                        text = asset.fileName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    val originLabel = when {
                        asset.source == MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW && !asset.appName.isNullOrBlank() ->
                            "From ${asset.appName} notification"
                        !asset.folderName.isNullOrBlank() ->
                            "Saved from ${asset.folderName} folder"
                        else -> "Saved in Rewind"
                    }
                    Text(
                        text = "$originLabel • ${VaultFormatters.formatBytes(asset.sizeBytes)} • ${VaultFormatters.formatFullDateTime(asset.capturedAt, is24Hour)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = OneUiCardElevated,
            title = { Text("Delete vaulted media?") },
            text = {
                Text(
                    "\"${asset.fileName}\" will be permanently removed from Rewind's private storage. Original files on your phone are untouched.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDelete()
                    }
                ) {
                    Text("Delete", color = DeletedCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirm = false }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}
