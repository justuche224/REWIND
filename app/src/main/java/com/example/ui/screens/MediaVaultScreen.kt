package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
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
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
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
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.PlayArrow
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
import com.example.ui.components.ZoomableVaultImage
import com.example.ui.components.rememberIs24HourFormat
import com.example.ui.components.rememberVideoThumbnailBitmap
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
    onOpenMediaExternal: (MediaAssetEntity) -> Unit,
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
                                "When a chat notification includes an image thumbnail, Rewind saves a private copy here automatically."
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
            onOpenExternal = { onOpenMediaExternal(asset) },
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
    val isVideo = asset.mimeType.startsWith("video/")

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
                    val icon = if (asset.mimeType.startsWith("audio/")) {
                        Icons.Rounded.AudioFile
                    } else {
                        Icons.Rounded.Description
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
    onOpenExternal: () -> Unit,
    onDelete: () -> Unit
) {
    val is24Hour = rememberIs24HourFormat()
    val isImage = asset.mimeType.startsWith("image/")
    val isVideo = asset.mimeType.startsWith("video/")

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
                            asset.mimeType.startsWith("audio/") -> Icons.Rounded.AudioFile
                            else -> Icons.Rounded.Description
                        }
                        Icon(
                            imageVector = icon,
                            contentDescription = null,
                            tint = MediaViolet,
                            modifier = Modifier.size(72.dp)
                        )
                    }
                    Spacer(Modifier.height(14.dp))
                    Text(
                        text = asset.fileName,
                        style = MaterialTheme.typography.titleMedium,
                        color = Color.White,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(Modifier.height(4.dp))
                    Text(
                        text = "${asset.mimeType} • ${VaultFormatters.formatBytes(asset.sizeBytes)}",
                        style = MaterialTheme.typography.labelMedium,
                        color = TextSecondary
                    )
                    Spacer(Modifier.height(18.dp))
                    Button(
                        onClick = onOpenExternal,
                        shape = RoundedCornerShape(50),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = OneUiBlue,
                            contentColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.testTag("media_inspector_open_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.OpenInNew,
                            contentDescription = null,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(8.dp))
                        Text("Open with App")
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
                    IconButton(
                        onClick = onOpenExternal,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
                    ) {
                        Icon(Icons.Rounded.OpenInNew, contentDescription = "Open with external app", tint = Color.White)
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
                        onClick = onDelete,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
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
                    val originLabel = asset.appName ?: asset.folderName ?: "Rewind"
                    Text(
                        text = "$originLabel • ${VaultFormatters.formatBytes(asset.sizeBytes)} • ${VaultFormatters.formatFullDateTime(asset.capturedAt, is24Hour)}",
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                }
            }
        }
    }
}
