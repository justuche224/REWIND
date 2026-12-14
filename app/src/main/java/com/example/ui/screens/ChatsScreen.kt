package com.example.ui.screens

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.CreateNewFolder
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.Shield
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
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
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.data.local.ConversationEntity
import com.example.ui.ChatFilter
import com.example.ui.ChatsUiState
import com.example.ui.components.DeletedPill
import com.example.ui.components.EditedPill
import com.example.ui.components.ListenerStatusPill
import com.example.ui.components.OneUiGroupCard
import com.example.ui.components.OneUiGroupedListItem
import com.example.ui.components.SectionLabel
import com.example.ui.components.VaultAvatar
import com.example.ui.components.VaultFormatters
import com.example.ui.components.rememberIs24HourFormat
import com.example.ui.theme.DeletedContainer
import com.example.ui.theme.DeletedCoral
import com.example.ui.theme.EditedAmber
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiCardElevated
import com.example.ui.theme.OneUiDivider
import com.example.ui.theme.OneUiOutline
import com.example.ui.theme.TextSecondary
import com.example.ui.theme.TextTertiary

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    uiState: ChatsUiState,
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    watchedFolderCount: Int,
    hasDismissedSetupBanner: Boolean,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (ChatFilter) -> Unit,
    onSelectApp: (String?) -> Unit,
    onOpenConversation: (Long) -> Unit,
    onTogglePin: (ConversationEntity) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismissSetupBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var actionTarget by remember { mutableStateOf<ConversationEntity?>(null) }
    var deleteConfirmId by remember { mutableStateOf<Long?>(null) }
    val is24Hour = rememberIs24HourFormat()

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Top
    ) {
        // Spacious One UI Top Header
        item(key = "header") {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 8.dp, bottom = 14.dp, start = 4.dp, end = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.displaySmall,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "Private message archive",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                ListenerStatusPill(
                    hasAccess = hasNotificationAccess,
                    isConnected = isListenerConnected
                )
            }
        }

        // Permission / Setup Checklist Card
        item(key = "setup_checklist") {
            val needsOptional = watchedFolderCount == 0 || !isBatteryUnrestricted
            val showChecklist = !hasNotificationAccess || (!hasDismissedSetupBanner && needsOptional)
            AnimatedVisibility(visible = showChecklist) {
                Column(modifier = Modifier.padding(bottom = 12.dp)) {
                    SetupChecklistCard(
                        hasNotificationAccess = hasNotificationAccess,
                        isBatteryUnrestricted = isBatteryUnrestricted,
                        watchedFolderCount = watchedFolderCount,
                        onOpenNotificationSettings = onOpenNotificationSettings,
                        onPickSafFolder = onPickSafFolder,
                        onOpenBatterySettings = onOpenBatterySettings,
                        onDismiss = if (hasNotificationAccess) onDismissSetupBanner else null
                    )
                }
            }
        }

        // Vault Telemetry Strip
        item(key = "stats_strip") {
            OneUiGroupCard(modifier = Modifier.padding(bottom = 12.dp)) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(vertical = 16.dp, horizontal = 12.dp),
                    horizontalArrangement = Arrangement.SpaceEvenly
                ) {
                    StatCell(
                        value = uiState.totalMessages.toString(),
                        label = "Archived",
                        accent = OneUiBlue
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(OneUiDivider)
                            .align(Alignment.CenterVertically)
                    )
                    StatCell(
                        value = uiState.totalDeleted.toString(),
                        label = "Deleted",
                        accent = DeletedCoral
                    )
                    Box(
                        modifier = Modifier
                            .width(1.dp)
                            .height(34.dp)
                            .background(OneUiDivider)
                            .align(Alignment.CenterVertically)
                    )
                    StatCell(
                        value = uiState.totalEdited.toString(),
                        label = "Edited",
                        accent = EditedAmber
                    )
                }
            }
        }

        // Search Bar
        item(key = "search") {
            OutlinedTextField(
                value = uiState.searchQuery,
                onValueChange = onSearchChange,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(bottom = 12.dp)
                    .testTag("chats_search_input"),
                placeholder = {
                    Text(
                        text = stringResource(R.string.search_chats_hint),
                        style = MaterialTheme.typography.bodyMedium,
                        color = TextTertiary
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Rounded.Search,
                        contentDescription = "Search archive",
                        tint = TextSecondary
                    )
                },
                trailingIcon = {
                    if (uiState.searchQuery.isNotEmpty()) {
                        IconButton(onClick = { onSearchChange("") }) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Clear search",
                                tint = TextSecondary
                            )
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

        // Status + App Filter Chips
        item(key = "filters") {
            LazyRow(
                modifier = Modifier.padding(bottom = 4.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(horizontal = 2.dp)
            ) {
                items(ChatFilter.entries) { filter ->
                    val selected = uiState.activeFilter == filter
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectFilter(filter) },
                        label = {
                            Text(
                                text = filter.label,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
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
                        modifier = Modifier.testTag("filter_${filter.name.lowercase()}")
                    )
                }

                items(uiState.availableApps, key = { it.first }) { (pkg, appName) ->
                    val selected = uiState.selectedPackage == pkg
                    FilterChip(
                        selected = selected,
                        onClick = { onSelectApp(pkg) },
                        label = {
                            Text(
                                text = appName,
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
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
        }

        // Conversations List or Empty State
        if (uiState.conversations.isEmpty()) {
            item(key = "empty_state") {
                OneUiGroupCard(modifier = Modifier.padding(top = 8.dp)) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 24.dp, vertical = 36.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Box(
                            modifier = Modifier
                                .size(64.dp)
                                .clip(CircleShape)
                                .background(OneUiBlueContainer),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.MarkChatUnread,
                                contentDescription = null,
                                tint = OneUiBlue,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                        Spacer(Modifier.height(16.dp))
                        Text(
                            text = if (uiState.searchQuery.isNotBlank() || uiState.activeFilter != ChatFilter.ALL) {
                                "No matching conversations"
                            } else {
                                "Archive is standing by"
                            },
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(Modifier.height(6.dp))
                        Text(
                            text = if (!hasNotificationAccess) {
                                "Grant Notification Access above so Rewind can capture messages, preserve pre-edit text, and keep deleted chats."
                            } else if (uiState.searchQuery.isNotBlank() || uiState.activeFilter != ChatFilter.ALL) {
                                "Try clearing your search or switching back to the All filter."
                            } else {
                                "New notifications from your selected messaging apps will be grouped here cleanly without group repeats."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = TextSecondary,
                            modifier = Modifier.padding(horizontal = 8.dp)
                        )
                        if (!hasNotificationAccess) {
                            Spacer(Modifier.height(18.dp))
                            Button(
                                onClick = onOpenNotificationSettings,
                                shape = RoundedCornerShape(50),
                                colors = ButtonDefaults.buttonColors(
                                    containerColor = OneUiBlue,
                                    contentColor = MaterialTheme.colorScheme.onPrimary
                                ),
                                modifier = Modifier.testTag("empty_grant_access_button")
                            ) {
                                Text("Enable Notification Access")
                            }
                        }
                    }
                }
            }
        } else {
            item(key = "conversations_label") {
                SectionLabel("Conversations (${uiState.conversations.size})")
            }

            itemsIndexed(
                items = uiState.conversations,
                key = { _, conv -> conv.id }
            ) { index, conversation ->
                OneUiGroupedListItem(
                    index = index,
                    totalCount = uiState.conversations.size,
                    dividerStartPadding = 78.dp
                ) {
                    ConversationRow(
                        conversation = conversation,
                        is24Hour = is24Hour,
                        onClick = { onOpenConversation(conversation.id) },
                        onLongClick = { actionTarget = conversation }
                    )
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(20.dp))
        }
    }

    // Long-press quick actions dialog
    actionTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { actionTarget = null },
            containerColor = OneUiCardElevated,
            title = {
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.titleLarge,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            },
            text = {
                Text(
                    text = "${target.appName} • ${target.totalCount} archived message(s)",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onTogglePin(target)
                        actionTarget = null
                    }
                ) {
                    Text(if (target.isPinned) "Unpin" else "Pin to top", color = OneUiBlue)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = {
                        deleteConfirmId = target.id
                        actionTarget = null
                    }
                ) {
                    Text("Delete", color = DeletedCoral)
                }
            }
        )
    }

    deleteConfirmId?.let { idToDelete ->
        AlertDialog(
            onDismissRequest = { deleteConfirmId = null },
            containerColor = OneUiCardElevated,
            title = { Text("Remove conversation?") },
            text = {
                Text(
                    "All archived messages, revisions, and preview images in this thread will be permanently deleted from Rewind.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onDeleteConversation(idToDelete)
                        deleteConfirmId = null
                    }
                ) {
                    Text("Remove", color = DeletedCoral)
                }
            },
            dismissButton = {
                TextButton(onClick = { deleteConfirmId = null }) {
                    Text("Cancel", color = TextSecondary)
                }
            }
        )
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    accent: Color
) {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun SetupChecklistCard(
    hasNotificationAccess: Boolean,
    isBatteryUnrestricted: Boolean,
    watchedFolderCount: Int,
    onOpenNotificationSettings: () -> Unit,
    onPickSafFolder: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onDismiss: (() -> Unit)?
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = if (!hasNotificationAccess) DeletedContainer.copy(alpha = 0.55f) else OneUiCard,
        border = BorderStroke(
            1.dp,
            if (!hasNotificationAccess) DeletedCoral.copy(alpha = 0.45f) else OneUiOutline
        )
    ) {
        Column(modifier = Modifier.padding(18.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Shield,
                        contentDescription = null,
                        tint = if (hasNotificationAccess) OneUiBlue else DeletedCoral
                    )
                    Text(
                        text = if (!hasNotificationAccess) "Complete Setup" else "Optional Media & Stability",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }
                if (onDismiss != null) {
                    IconButton(
                        onClick = onDismiss,
                        modifier = Modifier.testTag("dismiss_setup_card_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Close,
                            contentDescription = "Dismiss setup card",
                            tint = TextSecondary,
                            modifier = Modifier.size(18.dp)
                        )
                    }
                }
            }

            Spacer(Modifier.height(12.dp))

            if (!hasNotificationAccess) {
                ChecklistActionRow(
                    icon = Icons.Rounded.NotificationsActive,
                    title = "Notification Access",
                    subtitle = "Required to capture deleted & edited chats beyond 24 hours",
                    actionLabel = "Enable",
                    accent = DeletedCoral,
                    tag = "setup_notification_access_button",
                    onClick = onOpenNotificationSettings
                )
                Spacer(Modifier.height(10.dp))
            }

            ChecklistActionRow(
                icon = Icons.Rounded.CreateNewFolder,
                title = if (watchedFolderCount == 0) "SAF Media Folders" else "$watchedFolderCount folder(s) watched",
                subtitle = "Copy downloaded media into vault before senders delete it",
                actionLabel = "Add",
                accent = OneUiBlue,
                tag = "setup_saf_folder_button",
                onClick = onPickSafFolder
            )

            Spacer(Modifier.height(10.dp))

            ChecklistActionRow(
                icon = Icons.Rounded.BatteryChargingFull,
                title = if (isBatteryUnrestricted) "Battery Unrestricted" else "Keep Listener Awake",
                subtitle = if (isBatteryUnrestricted) {
                    "Rewind is exempted from battery sleep restrictions"
                } else {
                    "Set Rewind battery to Unrestricted on Samsung One UI"
                },
                actionLabel = if (isBatteryUnrestricted) "Done" else "Settings",
                accent = LiveEmerald,
                tag = "setup_battery_button",
                onClick = onOpenBatterySettings
            )
        }
    }
}

@Composable
private fun ChecklistActionRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String,
    accent: Color,
    tag: String,
    onClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(18.dp))
            .background(OneUiCardElevated.copy(alpha = 0.85f))
            .padding(horizontal = 14.dp, vertical = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = accent,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary,
                maxLines = 2
            )
        }
        Spacer(Modifier.width(8.dp))
        TextButton(
            onClick = onClick,
            modifier = Modifier.testTag(tag)
        ) {
            Text(actionLabel, color = accent, fontWeight = FontWeight.SemiBold)
        }
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: ConversationEntity,
    is24Hour: Boolean,
    onClick: () -> Unit,
    onLongClick: () -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .combinedClickable(onClick = onClick, onLongClick = onLongClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("conversation_row_${conversation.id}"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        VaultAvatar(
            title = conversation.title,
            avatarPath = conversation.avatarPath,
            isGroup = conversation.isGroup,
            size = 48.dp,
            packageNameForBadge = conversation.packageName
        )

        Spacer(Modifier.width(14.dp))

        Column(modifier = Modifier.weight(1f)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                if (conversation.isPinned) {
                    Icon(
                        imageVector = Icons.Rounded.PushPin,
                        contentDescription = "Pinned",
                        tint = OneUiBlue,
                        modifier = Modifier
                            .size(14.dp)
                            .padding(end = 4.dp)
                    )
                }
                Text(
                    text = conversation.title,
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    text = VaultFormatters.formatConversationTime(conversation.lastTimestamp, is24Hour),
                    style = MaterialTheme.typography.labelSmall,
                    color = TextTertiary
                )
            }

            Spacer(Modifier.height(3.dp))

            val snippetPrefix = if (conversation.isGroup && !conversation.lastSenderName.isNullOrBlank()) {
                "${conversation.lastSenderName}: "
            } else {
                ""
            }
            Text(
                text = "$snippetPrefix${conversation.lastMessageText}",
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis
            )

            if (conversation.deletedCount > 0 || conversation.editedCount > 0 || conversation.totalCount > 1) {
                Spacer(Modifier.height(6.dp))
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    Text(
                        text = conversation.appName,
                        style = MaterialTheme.typography.labelSmall,
                        color = TextTertiary
                    )
                    if (conversation.deletedCount > 0) {
                        DeletedPill(count = conversation.deletedCount)
                    }
                    if (conversation.editedCount > 0) {
                        EditedPill(count = conversation.editedCount)
                    }
                }
            }
        }
    }
}
