package com.example.ui.screens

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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.data.local.ConversationEntity
import com.example.data.local.MessageWithRevisions
import com.example.ui.components.DeletedPill
import com.example.ui.components.EditedPill
import com.example.ui.components.VaultAvatar
import com.example.ui.components.VaultFormatters
import com.example.ui.theme.AmoledBlack
import com.example.ui.theme.DeletedContainer
import com.example.ui.theme.DeletedCoral
import com.example.ui.theme.EditedAmber
import com.example.ui.theme.EditedContainer
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiCardElevated
import com.example.ui.theme.OneUiDivider
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    conversation: ConversationEntity?,
    messages: List<MessageWithRevisions>,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onDeleteThread: () -> Unit,
    onShareImagePath: (String) -> Unit,
    onCopiedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var fullscreenImagePath by remember { mutableStateOf<String?>(null) }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = AmoledBlack,
        topBar = {
            TopAppBar(
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AmoledBlack,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    IconButton(
                        onClick = onBack,
                        modifier = Modifier.testTag("thread_back_button")
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                            contentDescription = "Back to chats"
                        )
                    }
                },
                title = {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (conversation != null) {
                            VaultAvatar(
                                title = conversation.title,
                                avatarPath = conversation.avatarPath,
                                isGroup = conversation.isGroup,
                                size = 38.dp,
                                packageNameForBadge = conversation.packageName
                            )
                            Spacer(Modifier.width(12.dp))
                        }
                        Column {
                            Text(
                                text = conversation?.title ?: "Conversation",
                                style = MaterialTheme.typography.titleMedium,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                            if (conversation != null) {
                                val groupSuffix = if (conversation.isGroup) " • Group" else ""
                                Text(
                                    text = "${conversation.appName}$groupSuffix • ${messages.size} archived",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary,
                                    maxLines = 1
                                )
                            }
                        }
                    }
                },
                actions = {
                    if (conversation != null) {
                        IconButton(
                            onClick = onTogglePin,
                            modifier = Modifier.testTag("thread_pin_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (conversation.isPinned) "Unpin" else "Pin",
                                tint = if (conversation.isPinned) OneUiBlue else TextSecondary
                            )
                        }
                        IconButton(
                            onClick = { showDeleteConfirm = true },
                            modifier = Modifier.testTag("thread_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete conversation",
                                tint = TextSecondary
                            )
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding),
            contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            items(messages, key = { it.message.id }) { item ->
                MessageBubbleCard(
                    item = item,
                    isGroup = conversation?.isGroup == true,
                    onCopy = { text ->
                        clipboardManager.setText(AnnotatedString(text))
                        onCopiedMessage("Copied to clipboard")
                    },
                    onOpenImage = { path -> fullscreenImagePath = path }
                )
            }
            item { Spacer(Modifier.height(16.dp)) }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            containerColor = OneUiCardElevated,
            title = { Text("Delete archived thread?") },
            text = {
                Text(
                    "This removes all archived messages and saved preview images for this conversation.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        showDeleteConfirm = false
                        onDeleteThread()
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

    fullscreenImagePath?.let { path ->
        FullscreenImageDialog(
            filePath = path,
            onDismiss = { fullscreenImagePath = null },
            onShare = { onShareImagePath(path) }
        )
    }
}

@Composable
private fun MessageBubbleCard(
    item: MessageWithRevisions,
    isGroup: Boolean,
    onCopy: (String) -> Unit,
    onOpenImage: (String) -> Unit
) {
    val msg = item.message
    val context = LocalContext.current
    var showRevisions by remember { mutableStateOf(msg.isEdited) }

    val bubbleColor = when {
        msg.isDeleted -> DeletedContainer.copy(alpha = 0.65f)
        msg.isEdited -> OneUiCardElevated
        else -> OneUiCard
    }
    val borderColor = when {
        msg.isDeleted -> DeletedCoral.copy(alpha = 0.55f)
        msg.isEdited -> EditedAmber.copy(alpha = 0.45f)
        else -> OneUiDivider
    }

    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.Top
    ) {
        if (isGroup) {
            VaultAvatar(
                title = msg.senderName,
                avatarPath = msg.senderAvatarPath,
                isGroup = false,
                size = 34.dp
            )
            Spacer(Modifier.width(10.dp))
        }

        Surface(
            modifier = Modifier.weight(1f),
            shape = RoundedCornerShape(22.dp),
            color = bubbleColor,
            border = BorderStroke(1.dp, borderColor)
        ) {
            Column(modifier = Modifier.padding(14.dp)) {
                // Header: Sender name + status pills + timestamp + copy
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = msg.senderName,
                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (msg.isDeleted) DeletedCoral else OneUiBlue,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(Modifier.width(8.dp))
                    Text(
                        text = VaultFormatters.formatFullDateTime(msg.timestamp),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    IconButton(
                        onClick = { onCopy(msg.currentText) },
                        modifier = Modifier.size(30.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy message",
                            tint = TextTertiary,
                            modifier = Modifier.size(15.dp)
                        )
                    }
                }

                // Status badges row
                if (msg.isDeleted || msg.isEdited) {
                    Spacer(Modifier.height(6.dp))
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        if (msg.isDeleted) {
                            DeletedPill()
                            msg.deletedAt?.let { delTime ->
                                Text(
                                    text = "removed ${VaultFormatters.formatMessageClock(delTime)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = DeletedCoral.copy(alpha = 0.85f)
                                )
                            }
                        }
                        if (msg.isEdited) {
                            EditedPill()
                            msg.editedAt?.let { edTime ->
                                Text(
                                    text = "at ${VaultFormatters.formatMessageClock(edTime)}",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = EditedAmber.copy(alpha = 0.85f)
                                )
                            }
                        }
                    }
                }

                Spacer(Modifier.height(6.dp))

                // Current preserved message text
                Text(
                    text = msg.currentText,
                    style = MaterialTheme.typography.bodyLarge,
                    color = MaterialTheme.colorScheme.onSurface
                )

                // Notification preview image if captured
                val previewFile = msg.previewImagePath?.let { File(it) }?.takeIf { it.exists() }
                if (previewFile != null) {
                    Spacer(Modifier.height(10.dp))
                    AsyncImage(
                        model = ImageRequest.Builder(context)
                            .data(previewFile)
                            .crossfade(true)
                            .build(),
                        contentDescription = "Captured notification preview image",
                        contentScale = ContentScale.Crop,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 120.dp, max = 220.dp)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onOpenImage(previewFile.absolutePath) }
                    )
                }

                // Original text / revision history accordion for edited messages
                if (msg.isEdited) {
                    Spacer(Modifier.height(10.dp))
                    Surface(
                        shape = RoundedCornerShape(14.dp),
                        color = EditedContainer.copy(alpha = 0.7f),
                        border = BorderStroke(1.dp, EditedAmber.copy(alpha = 0.35f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { showRevisions = !showRevisions }
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Icon(
                                        imageVector = Icons.Rounded.History,
                                        contentDescription = null,
                                        tint = EditedAmber,
                                        modifier = Modifier.size(16.dp)
                                    )
                                    val revCount = item.revisions.size.coerceAtLeast(1)
                                    Text(
                                        text = "Original before edit ($revCount revision${if (revCount > 1) "s" else ""})",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = EditedAmber
                                    )
                                }
                                Icon(
                                    imageVector = if (showRevisions) Icons.Rounded.ExpandLess else Icons.Rounded.ExpandMore,
                                    contentDescription = "Toggle edit history",
                                    tint = EditedAmber,
                                    modifier = Modifier.size(18.dp)
                                )
                            }

                            AnimatedVisibility(visible = showRevisions) {
                                Column(modifier = Modifier.padding(top = 8.dp)) {
                                    Text(
                                        text = "Original: ${msg.originalText}",
                                        style = MaterialTheme.typography.bodyMedium.copy(
                                            textDecoration = TextDecoration.LineThrough
                                        ),
                                        color = TextSecondary
                                    )
                                    if (item.revisions.size > 1) {
                                        Spacer(Modifier.height(6.dp))
                                        HorizontalDivider(color = EditedAmber.copy(alpha = 0.2f))
                                        item.revisions.sortedBy { it.changedAt }.forEach { rev ->
                                            Spacer(Modifier.height(6.dp))
                                            Text(
                                                text = "${VaultFormatters.formatMessageClock(rev.changedAt)} → ${rev.newText}",
                                                style = MaterialTheme.typography.bodySmall,
                                                color = TextSecondary
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun FullscreenImageDialog(
    filePath: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit
) {
    val context = LocalContext.current
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(filePath))
                    .crossfade(true)
                    .build(),
                contentDescription = "Full size vaulted image",
                contentScale = ContentScale.Fit,
                modifier = Modifier
                    .fillMaxSize()
                    .padding(16.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .padding(horizontal = 16.dp, vertical = 20.dp),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(OneUiCardElevated.copy(alpha = 0.85f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
                IconButton(
                    onClick = onShare,
                    modifier = Modifier
                        .clip(RoundedCornerShape(50))
                        .background(OneUiCardElevated.copy(alpha = 0.85f))
                ) {
                    Icon(Icons.Rounded.Share, contentDescription = "Share image", tint = OneUiBlue)
                }
            }
        }
    }
}
