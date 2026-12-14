package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.MediaAssetEntity
import com.example.data.local.WatchedFolderEntity
import com.example.ui.MediaTab
import com.example.ui.components.OneUiGroupCard
import com.example.ui.components.VaultFormatters
import com.example.ui.theme.DeletedCoral
import com.example.ui.theme.MediaContainer
import com.example.ui.theme.MediaViolet
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiCardElevated
import com.example.ui.theme.OneUiDivider
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.io.File

@Composable
fun MediaVaultScreen(
    activeTab: MediaTab,
    allMedia: List<MediaAssetEntity>,
    watchedFolders: List<WatchedFolderEntity>,
    isScanning: Boolean,
    onSelectTab: (MediaTab) -> Unit,
    onPickSafFolder: () -> Unit,
    onScanNow: () -> Unit,
    onShareMedia: (MediaAssetEntity) -> Unit,
    onDeleteMedia: (Long) -> Unit,
    modifier: Modifier = Modifier
) {
    val previews = remember(allMedia) {
        allMedia.filter { it.source == MediaAssetEntity.SOURCE_NOTIFICATION_PREVIEW }
    }
    val safBackups = remember(allMedia) {
        allMedia.filter { it.source == MediaAssetEntity.SOURCE_SAF_BACKUP }
    }
    val displayed = if (activeTab == MediaTab.PREVIEWS) previews else safBackups
    var inspectedAsset by remember { mutableStateOf<MediaAssetEntity?>(null) }

    LazyVerticalGrid(
        columns = GridCells.Adaptive(minSize = 110.dp),
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Header
        item(span = { GridItemSpan(maxLineSpan) }, key = "media_header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 6.dp, start = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = "Media Vault",
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "${previews.size} previews • ${safBackups.size} folder copies",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    IconButton(
                        onClick = onPickSafFolder,
                        modifier = Modifier.testTag("media_add_folder_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.CreateNewFolder,
                            contentDescription = "Add watched SAF folder",
                            tint = OneUiBlue
                        )
                    }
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
                                contentDescription = "Scan SAF folders now",
                                tint = OneUiBlue
                            )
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
                    .padding(bottom = 6.dp)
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

        if (displayed.isEmpty()) {
            item(span = { GridItemSpan(maxLineSpan) }, key = "media_empty") {
                OneUiGroupCard(modifier = Modifier.padding(top = 8.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 34.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(62.dp)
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
                                modifier = Modifier.size(30.dp)
                            )
                        }
                        Spacer(Modifier.height(14.dp))
                        Text(
                            text = if (activeTab == MediaTab.PREVIEWS) {
                                "No preview images yet"
                            } else if (watchedFolders.isEmpty()) {
                                "No watched folders added"
                            } else {
                                "No folder files backed up yet"
                            },
                            style = MaterialTheme.typography.titleLarge
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (activeTab == MediaTab.PREVIEWS) {
                                "When a chat notification includes an image thumbnail, EchoVault saves a private copy here automatically."
                            } else {
                                "Grant folder access via Android's Storage Access Framework (e.g., Pictures, Downloads, or accessible media folders) so new files are copied into your vault before deletion."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary
                        )
                        if (activeTab == MediaTab.SAF_BACKUPS) {
                            Spacer(Modifier.height(16.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                Button(
                                    onClick = onPickSafFolder,
                                    shape = RoundedCornerShape(50),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = OneUiBlue,
                                        contentColor = MaterialTheme.colorScheme.onPrimary
                                    ),
                                    modifier = Modifier.testTag("media_empty_add_folder")
                                ) {
                                    Text("Add Watched Folder")
                                }
                                if (watchedFolders.isNotEmpty()) {
                                    TextButton(onClick = onScanNow) {
                                        Text("Scan Now", color = OneUiBlue)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        } else {
            items(displayed, key = { it.id }) { asset ->
                MediaTile(
                    asset = asset,
                    onClick = { inspectedAsset = asset }
                )
            }
        }
    }

    inspectedAsset?.let { asset ->
        MediaInspectorDialog(
            asset = asset,
            onDismiss = { inspectedAsset = null },
            onShare = { onShareMedia(asset) },
            onDelete = {
                onDeleteMedia(asset.id)
                inspectedAsset = null
            }
        )
    }
}

@Composable
private fun MediaTile(
    asset: MediaAssetEntity,
    onClick: () -> Unit
) {
    val context = LocalContext.current
    val isImage = asset.mimeType.startsWith("image/")

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .clip(RoundedCornerShape(18.dp))
            .clickable(onClick = onClick)
            .testTag("media_tile_${asset.id}"),
        shape = RoundedCornerShape(18.dp),
        color = OneUiCard,
        border = BorderStroke(1.dp, OneUiDivider)
    ) {
        Box(modifier = Modifier.fillMaxSize()) {
            if (isImage) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(asset.vaultFilePath))
                        .crossfade(true)
                        .build(),
                    contentDescription = asset.fileName,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.fillMaxSize()
                )
            } else {
                val icon = when {
                    asset.mimeType.startsWith("video/") -> Icons.Rounded.VideoFile
                    asset.mimeType.startsWith("audio/") -> Icons.Rounded.AudioFile
                    else -> Icons.Rounded.Description
                }
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(10.dp),
                    verticalArrangement = Arrangement.Center,
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = asset.fileName,
                        tint = MediaViolet,
                        modifier = Modifier.size(34.dp)
                    )
                    Spacer(Modifier.height(6.dp))
                    Text(
                        text = asset.fileName,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextSecondary,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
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
                    text = asset.appName ?: asset.folderName ?: VaultFormatters.formatBytes(asset.sizeBytes),
                    style = MaterialTheme.typography.labelSmall,
                    color = Color.White,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
    }
}

@Composable
private fun MediaInspectorDialog(
    asset: MediaAssetEntity,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onDelete: () -> Unit
) {
    val context = LocalContext.current
    val isImage = asset.mimeType.startsWith("image/")

    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            if (isImage) {
                AsyncImage(
                    model = ImageRequest.Builder(context)
                        .data(File(asset.vaultFilePath))
                        .crossfade(true)
                        .build(),
                    contentDescription = asset.fileName,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(top = 64.dp, bottom = 110.dp, start = 16.dp, end = 16.dp)
                )
            } else {
                Column(
                    modifier = Modifier.align(Alignment.Center),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Description,
                        contentDescription = null,
                        tint = MediaViolet,
                        modifier = Modifier.size(72.dp)
                    )
                    Spacer(Modifier.height(12.dp))
                    Text(
                        text = asset.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White
                    )
                    Text(
                        text = "${asset.mimeType} • ${VaultFormatters.formatBytes(asset.sizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                }
            }

            // Top bar
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 18.dp),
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
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share file", tint = OneUiBlue)
                    }
                    IconButton(
                        onClick = onDelete,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
                    ) {
                        Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete file", tint = DeletedCoral)
                    }
                }
            }

            // Bottom metadata sheet
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.BottomCenter)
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
                    val originLabel = asset.appName ?: asset.folderName ?: "EchoVault"
                    Text(
                        text = "$originLabel • ${VaultFormatters.formatBytes(asset.sizeBytes)} • ${VaultFormatters.formatFullDateTime(asset.capturedAt)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
    }
}
