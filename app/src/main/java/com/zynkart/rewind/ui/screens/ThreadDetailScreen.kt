package com.zynkart.rewind.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowBack
import androidx.compose.material.icons.rounded.ArrowDownward
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.ExpandLess
import androidx.compose.material.icons.rounded.ExpandMore
import androidx.compose.material.icons.rounded.History
import androidx.compose.material.icons.rounded.MoreVert
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import kotlinx.coroutines.launch
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalClipboardManager
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.data.local.MessageWithRevisions
import com.zynkart.rewind.ui.components.DeletedPill
import com.zynkart.rewind.ui.components.EditedPill
import com.zynkart.rewind.ui.components.FullscreenImageDialog
import com.zynkart.rewind.ui.components.VaultAvatar
import com.zynkart.rewind.ui.components.VaultFormatters
import com.zynkart.rewind.ui.components.rememberIs24HourFormat
import com.zynkart.rewind.ui.theme.AmoledBlack
import com.zynkart.rewind.ui.theme.DeletedContainer
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.EditedAmber
import com.zynkart.rewind.ui.theme.EditedContainer
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary
import java.io.File

private enum class ThreadFilter(val label: String) {
    ALL("All"),
    DELETED("Deleted"),
    EDITED("Edited"),
    MEDIA("Media")
}

private sealed interface ThreadListItem {
    val key: String

    data class DateHeader(val dayBucket: Int, val label: String) : ThreadListItem {
        override val key: String = "day_$dayBucket"
    }

    data class MessageEntry(val data: MessageWithRevisions) : ThreadListItem {
        override val key: String = "msg_${data.message.id}"
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ThreadDetailScreen(
    conversation: ConversationEntity?,
    messages: List<MessageWithRevisions>,
    isConversationIgnored: Boolean = false,
    showBackButton: Boolean = true,
    onBack: () -> Unit,
    onTogglePin: () -> Unit,
    onToggleIgnoreChat: () -> Unit,
    onExportThreadTxt: () -> Unit,
    onExportThreadJson: () -> Unit,
    onDeleteThread: () -> Unit,
    onShareImagePath: (String) -> Unit,
    onOpenImageExternal: (String) -> Unit,
    onCopiedMessage: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val clipboardManager = LocalClipboardManager.current
    val is24Hour = rememberIs24HourFormat()
    val listState = rememberLazyListState()
    val coroutineScope = rememberCoroutineScope()
    val convId = conversation?.id

    var showDeleteConfirm by remember(convId) { mutableStateOf(false) }
    var showOverflowMenu by remember(convId) { mutableStateOf(false) }
    var fullscreenImagePath by remember(convId) { mutableStateOf<String?>(null) }
    var showSearchBar by remember(convId) { mutableStateOf(false) }
    var searchQuery by remember(convId) { mutableStateOf("") }
    var activeFilter by remember(convId) { mutableStateOf(ThreadFilter.ALL) }
    var hasAutoScrolledInitial by remember(convId) { mutableStateOf(false) }

    BackHandler(enabled = showSearchBar) {
        showSearchBar = false
        searchQuery = ""
    }

    val hasSpecialMessages = remember(messages) {
        messages.any { it.message.isDeleted || it.message.isEdited || !it.message.previewImagePath.isNullOrBlank() }
    }

    val filteredMessages = remember(messages, searchQuery, activeFilter) {
        val q = searchQuery.trim().lowercase()
        messages.filter { item ->
            val msg = item.message
            val matchesFilter = when (activeFilter) {
                ThreadFilter.ALL -> true
                ThreadFilter.DELETED -> msg.isDeleted
                ThreadFilter.EDITED -> msg.isEdited
                ThreadFilter.MEDIA -> !msg.previewImagePath.isNullOrBlank()
            }
            val matchesQuery = q.isEmpty() ||
                msg.currentText.lowercase().contains(q) ||
                msg.originalText.lowercase().contains(q) ||
                msg.senderName.lowercase().contains(q)
            matchesFilter && matchesQuery
        }
    }

    val timelineItems = remember(filteredMessages) {
        val result = mutableListOf<ThreadListItem>()
        var lastBucket: Int? = null
        for (entry in filteredMessages) {
            val bucket = VaultFormatters.dayBucketKey(entry.message.timestamp)
            if (bucket != lastBucket) {
                result.add(
                    ThreadListItem.DateHeader(
                        dayBucket = bucket,
                        label = VaultFormatters.formatDateDivider(entry.message.timestamp)
                    )
                )
                lastBucket = bucket
            }
            result.add(ThreadListItem.MessageEntry(entry))
        }
        result
    }

    val showJumpToLatest by remember(timelineItems.size) {
        derivedStateOf {
            if (timelineItems.size <= 4) {
                false
            } else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                (timelineItems.lastIndex - lastVisible) > 3
            }
        }
    }

    // Auto-scroll to newest message on initial open and when new messages arrive while viewing unfiltered latest
    LaunchedEffect(convId, timelineItems.size, activeFilter, searchQuery) {
        if (timelineItems.isNotEmpty() && activeFilter == ThreadFilter.ALL && searchQuery.isBlank()) {
            val lastIndex = timelineItems.lastIndex
            if (!hasAutoScrolledInitial) {
                listState.scrollToItem(lastIndex)
                hasAutoScrolledInitial = true
            } else {
                val lastVisible = listState.layoutInfo.visibleItemsInfo.lastOrNull()?.index ?: 0
                if (lastIndex - lastVisible <= 3) {
                    listState.animateScrollToItem(lastIndex)
                }
            }
        }
    }

    Scaffold(
        modifier = modifier.fillMaxSize(),
        containerColor = AmoledBlack,
        // Parent EchoVaultRoot Scaffold already applies WindowInsets.safeDrawing
        contentWindowInsets = WindowInsets(0, 0, 0, 0),
        topBar = {
            TopAppBar(
                windowInsets = WindowInsets(0, 0, 0, 0),
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = AmoledBlack,
                    titleContentColor = MaterialTheme.colorScheme.onSurface
                ),
                navigationIcon = {
                    if (showBackButton) {
                        IconButton(
                            onClick = onBack,
                            modifier = Modifier.testTag("thread_back_button")
                        ) {
                            Icon(
                                imageVector = Icons.AutoMirrored.Rounded.ArrowBack,
                                contentDescription = "Back to chats"
                            )
                        }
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
                    IconButton(
                        onClick = {
                            showSearchBar = !showSearchBar
                            if (!showSearchBar) searchQuery = ""
                        },
                        modifier = Modifier.testTag("thread_search_toggle")
                    ) {
                        Icon(
                            imageVector = if (showSearchBar) Icons.Rounded.Close else Icons.Rounded.Search,
                            contentDescription = if (showSearchBar) "Close search" else "Search in thread",
                            tint = if (showSearchBar) OneUiBlue else TextSecondary
                        )
                    }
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
                        Box {
                            IconButton(
                                onClick = { showOverflowMenu = true },
                                modifier = Modifier.testTag("thread_more_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.MoreVert,
                                    contentDescription = "More thread options",
                                    tint = TextSecondary
                                )
                            }
                            DropdownMenu(
                                expanded = showOverflowMenu,
                                onDismissRequest = { showOverflowMenu = false },
                                containerColor = OneUiCardElevated
                            ) {
                                DropdownMenuItem(
                                    text = { Text("Export as Text (.txt)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = OneUiBlue
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onExportThreadTxt()
                                    }
                                )
                                DropdownMenuItem(
                                    text = { Text("Export as JSON (.json)") },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.Description,
                                            contentDescription = null,
                                            tint = EditedAmber
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onExportThreadJson()
                                    }
                                )
                                DropdownMenuItem(
                                    text = {
                                        Text(
                                            if (isConversationIgnored) "Resume Archiving Chat" else "Mute / Ignore Chat"
                                        )
                                    },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = if (isConversationIgnored) {
                                                Icons.Rounded.NotificationsActive
                                            } else {
                                                Icons.Rounded.NotificationsOff
                                            },
                                            contentDescription = null,
                                            tint = if (isConversationIgnored) OneUiBlue else TextSecondary
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        onToggleIgnoreChat()
                                    }
                                )
                                HorizontalDivider(color = OneUiDivider)
                                DropdownMenuItem(
                                    text = { Text("Delete Conversation", color = DeletedCoral) },
                                    leadingIcon = {
                                        Icon(
                                            imageVector = Icons.Rounded.DeleteOutline,
                                            contentDescription = null,
                                            tint = DeletedCoral
                                        )
                                    },
                                    onClick = {
                                        showOverflowMenu = false
                                        showDeleteConfirm = true
                                    }
                                )
                            }
                        }
                    }
                }
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (isConversationIgnored && conversation != null) {
                Surface(
                    color = OneUiCard,
                    border = BorderStroke(1.dp, OneUiDivider),
                    shape = RoundedCornerShape(18.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.NotificationsOff,
                            contentDescription = null,
                            tint = EditedAmber,
                            modifier = Modifier.size(18.dp)
                        )
                        Spacer(Modifier.width(10.dp))
                        Text(
                            text = "This chat is muted — new messages won't be archived.",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary,
                            modifier = Modifier.weight(1f)
                        )
                        TextButton(onClick = onToggleIgnoreChat) {
                            Text("Resume", color = OneUiBlue)
                        }
                    }
                }
            }
            AnimatedVisibility(visible = showSearchBar) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 6.dp)
                        .testTag("thread_search_input"),
                    placeholder = {
                        Text(
                            text = "Search messages in this thread",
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
                                Icon(Icons.Rounded.Close, contentDescription = "Clear thread search", tint = TextSecondary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(22.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OneUiCardElevated,
                        unfocusedContainerColor = OneUiCard,
                        focusedBorderColor = OneUiBlue.copy(alpha = 0.7f),
                        unfocusedBorderColor = OneUiDivider,
                        cursorColor = OneUiBlue
                    )
                )
            }

            if (hasSpecialMessages || activeFilter != ThreadFilter.ALL) {
                LazyRow(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 16.dp, vertical = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(ThreadFilter.entries) { filter ->
                        val selected = activeFilter == filter
                        FilterChip(
                            selected = selected,
                            onClick = { activeFilter = filter },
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
                            ),
                            modifier = Modifier.testTag("thread_filter_${filter.name.lowercase()}")
                        )
                    }
                }
            }

            if (timelineItems.isEmpty() && messages.isNotEmpty()) {
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "No messages match this filter",
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextSecondary
                    )
                }
            } else {
                Box(modifier = Modifier.fillMaxSize()) {
                    LazyColumn(
                        state = listState,
                        modifier = Modifier.fillMaxSize(),
                        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        items(timelineItems, key = { it.key }) { item ->
                            when (item) {
                                is ThreadListItem.DateHeader -> {
                                    DateDividerPill(label = item.label)
                                }
                                is ThreadListItem.MessageEntry -> {
                                    MessageBubbleCard(
                                        item = item.data,
                                        isGroup = conversation?.isGroup == true,
                                        is24Hour = is24Hour,
                                        onCopy = { text ->
                                            clipboardManager.setText(AnnotatedString(text))
                                            onCopiedMessage("Copied to clipboard")
                                        },
                                        onOpenImage = { path -> fullscreenImagePath = path }
                                    )
                                }
                            }
                        }
                        item { Spacer(Modifier.height(16.dp)) }
                    }

                    androidx.compose.animation.AnimatedVisibility(
                        visible = showJumpToLatest,
                        enter = fadeIn(),
                        exit = fadeOut(),
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(end = 16.dp, bottom = 16.dp)
                    ) {
                        Surface(
                            onClick = {
                                if (timelineItems.isNotEmpty()) {
                                    coroutineScope.launch {
                                        listState.animateScrollToItem(timelineItems.lastIndex)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = OneUiCardElevated,
                            border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.45f)),
                            modifier = Modifier.testTag("thread_jump_latest_button")
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ArrowDownward,
                                    contentDescription = "Jump to latest message",
                                    tint = OneUiBlue,
                                    modifier = Modifier.size(16.dp)
                                )
                                Text(
                                    text = "Latest",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = OneUiBlue
                                )
                            }
                        }
                    }
                }
            }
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
            onShare = { onShareImagePath(path) },
            onOpenExternal = { onOpenImageExternal(path) }
        )
    }
}

@Composable
private fun DateDividerPill(label: String) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        contentAlignment = Alignment.Center
    ) {
        Surface(
            shape = RoundedCornerShape(50),
            color = OneUiCardElevated,
            border = BorderStroke(1.dp, OneUiDivider)
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = TextSecondary,
                modifier = Modifier.padding(horizontal = 12.dp, vertical = 4.dp)
            )
        }
    }
}

@Composable
private fun MessageBubbleCard(
    item: MessageWithRevisions,
    isGroup: Boolean,
    is24Hour: Boolean,
    onCopy: (String) -> Unit,
    onOpenImage: (String) -> Unit
) {
    val msg = item.message
    val context = LocalContext.current
    var showRevisions by remember(msg.id, msg.isEdited) { mutableStateOf(msg.isEdited) }
    var previewLoadFailed by remember(msg.previewImagePath) { mutableStateOf(false) }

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
            Column(modifier = Modifier.padding(start = 14.dp, end = 6.dp, top = 6.dp, bottom = 14.dp)) {
                // Header: Sender name + timestamp + 48dp accessible copy button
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
                        text = VaultFormatters.formatMessageClock(msg.timestamp, is24Hour),
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    IconButton(
                        onClick = { onCopy(msg.currentText) },
                        modifier = Modifier.testTag("copy_message_${msg.id}")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.ContentCopy,
                            contentDescription = "Copy message",
                            tint = TextTertiary,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }

                Column(modifier = Modifier.padding(end = 8.dp)) {
                    // Status badges row
                    if (msg.isDeleted || msg.isEdited) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            if (msg.isDeleted) {
                                DeletedPill()
                                msg.deletedAt?.let { delTime ->
                                    Text(
                                        text = "removed ${VaultFormatters.formatMessageClock(delTime, is24Hour)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = DeletedCoral.copy(alpha = 0.85f)
                                    )
                                }
                            }
                            if (msg.isEdited) {
                                EditedPill()
                                msg.editedAt?.let { edTime ->
                                    Text(
                                        text = "at ${VaultFormatters.formatMessageClock(edTime, is24Hour)}",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = EditedAmber.copy(alpha = 0.85f)
                                    )
                                }
                            }
                        }
                        Spacer(Modifier.height(6.dp))
                    }

                    // Current preserved message text
                    Text(
                        text = msg.currentText,
                        style = MaterialTheme.typography.bodyLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    // Notification preview image if captured (loaded off main thread via Coil)
                    val previewPath = msg.previewImagePath
                    if (!previewPath.isNullOrBlank() && !previewLoadFailed) {
                        Spacer(Modifier.height(10.dp))
                        AsyncImage(
                            model = ImageRequest.Builder(context)
                                .data(File(previewPath))
                                .crossfade(true)
                                .build(),
                            contentDescription = "Captured notification preview image",
                            contentScale = ContentScale.Crop,
                            onError = { previewLoadFailed = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 120.dp, max = 220.dp)
                                .clip(RoundedCornerShape(16.dp))
                                .clickable { onOpenImage(previewPath) }
                        )
                    }

                    // Original text / chronological revision history accordion for edited messages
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
                                            text = "Edit history ($revCount edit${if (revCount > 1) "s" else ""})",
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
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            verticalAlignment = Alignment.Top
                                        ) {
                                            Text(
                                                text = "Original: ${msg.originalText}",
                                                style = MaterialTheme.typography.bodyMedium.copy(
                                                    textDecoration = TextDecoration.LineThrough
                                                ),
                                                color = TextSecondary,
                                                modifier = Modifier.weight(1f)
                                            )
                                            IconButton(
                                                onClick = { onCopy(msg.originalText) },
                                                modifier = Modifier.testTag("copy_original_${msg.id}")
                                            ) {
                                                Icon(
                                                    imageVector = Icons.Rounded.ContentCopy,
                                                    contentDescription = "Copy original message",
                                                    tint = EditedAmber,
                                                    modifier = Modifier.size(16.dp)
                                                )
                                            }
                                        }
                                        val sorted = remember(item.revisions) {
                                            item.revisions.sortedBy { it.changedAt }
                                        }
                                        // Show intermediate revisions without duplicating the current top-level text
                                        val intermediate = if (sorted.size > 1) sorted.dropLast(1) else emptyList()
                                        if (intermediate.isNotEmpty()) {
                                            Spacer(Modifier.height(6.dp))
                                            HorizontalDivider(color = EditedAmber.copy(alpha = 0.2f))
                                            intermediate.forEach { rev ->
                                                Spacer(Modifier.height(6.dp))
                                                Text(
                                                    text = "${VaultFormatters.formatMessageClock(rev.changedAt, is24Hour)} → ${rev.newText}",
                                                    style = MaterialTheme.typography.bodySmall.copy(
                                                        textDecoration = TextDecoration.LineThrough
                                                    ),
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
}
