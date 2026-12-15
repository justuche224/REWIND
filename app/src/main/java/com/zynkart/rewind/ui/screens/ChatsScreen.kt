package com.zynkart.rewind.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.BatteryChargingFull
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.FolderCopy
import androidx.compose.material.icons.rounded.MarkChatUnread
import androidx.compose.material.icons.rounded.NotificationsActive
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material.icons.rounded.SelectAll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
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
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.R
import com.zynkart.rewind.data.local.ConversationEntity
import com.zynkart.rewind.ui.ChatFilter
import com.zynkart.rewind.ui.ChatsUiState
import com.zynkart.rewind.ui.components.DeletedPill
import com.zynkart.rewind.ui.components.EditedPill
import com.zynkart.rewind.ui.components.ListenerStatusPill
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.OneUiGroupedListItem
import com.zynkart.rewind.ui.components.SectionLabel
import com.zynkart.rewind.ui.components.VaultAvatar
import com.zynkart.rewind.ui.components.VaultFormatters
import com.zynkart.rewind.ui.components.rememberIs24HourFormat
import com.zynkart.rewind.ui.theme.DeletedContainer
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.EditedAmber
import com.zynkart.rewind.ui.theme.LiveContainer
import com.zynkart.rewind.ui.theme.LiveEmerald
import com.zynkart.rewind.ui.theme.MediaViolet
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.OneUiOutline
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

@OptIn(ExperimentalFoundationApi::class)
@Composable
fun ChatsScreen(
    uiState: ChatsUiState,
    hasNotificationAccess: Boolean,
    isListenerConnected: Boolean,
    isBatteryUnrestricted: Boolean,
    watchedFolderCount: Int,
    hasDismissedSetupBanner: Boolean,
    selectedConversationId: Long? = null,
    onSearchChange: (String) -> Unit,
    onSelectFilter: (ChatFilter) -> Unit,
    onSelectApp: (String?) -> Unit,
    onOpenConversation: (Long) -> Unit,
    onTogglePin: (ConversationEntity) -> Unit,
    onDeleteConversation: (Long) -> Unit,
    onBatchPin: (Set<Long>, Boolean) -> Unit,
    onBatchIgnore: (List<ConversationEntity>) -> Unit,
    onBatchDelete: (Set<Long>) -> Unit,
    onOpenNotificationSettings: () -> Unit,
    onOpenMediaFolderGuide: () -> Unit,
    onOpenBatterySettings: () -> Unit,
    onOpenAppsTab: () -> Unit,
    onStatusPillClick: () -> Unit,
    onDismissSetupBanner: () -> Unit,
    modifier: Modifier = Modifier
) {
    var selectedIds by remember { mutableStateOf<Set<Long>>(emptySet()) }
    var showBatchDeleteConfirm by remember { mutableStateOf(false) }
    val is24Hour = rememberIs24HourFormat()

    val hasAnyArchiveData = uiState.totalMessages > 0 || uiState.conversations.isNotEmpty()

    // Drop any IDs that are no longer visible in the list
    val visibleIdSet = remember(uiState.conversations) { uiState.conversations.map { it.id }.toSet() }
    val activeSelection = remember(selectedIds, visibleIdSet) { selectedIds.intersect(visibleIdSet) }
    val isSelectionMode = activeSelection.isNotEmpty()

    BackHandler(enabled = isSelectionMode) {
        selectedIds = emptySet()
    }

    LazyColumn(
        modifier = modifier.fillMaxSize(),
        contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.Top
    ) {
        // Top Header or Contextual Multi-Select Action Bar
        item(key = "header") {
            if (isSelectionMode) {
                val selectedConvs = uiState.conversations.filter { it.id in activeSelection }
                val shouldPinAll = selectedConvs.any { !it.isPinned }
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = OneUiCardElevated,
                    border = BorderStroke(1.dp, OneUiBlue.copy(alpha = 0.45f)),
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(top = 6.dp, bottom = 12.dp)
                        .testTag("chats_batch_bar")
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(horizontal = 8.dp, vertical = 6.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        IconButton(
                            onClick = { selectedIds = emptySet() },
                            modifier = Modifier.testTag("chats_batch_close")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Close,
                                contentDescription = "Exit selection mode",
                                tint = MaterialTheme.colorScheme.onSurface
                            )
                        }
                        Text(
                            text = "${activeSelection.size} selected",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface,
                            modifier = Modifier.weight(1f)
                        )
                        IconButton(
                            onClick = {
                                selectedIds = if (activeSelection.size == uiState.conversations.size) {
                                    emptySet()
                                } else {
                                    visibleIdSet
                                }
                            },
                            modifier = Modifier.testTag("chats_batch_select_all")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.SelectAll,
                                contentDescription = "Select all chats",
                                tint = OneUiBlue
                            )
                        }
                        IconButton(
                            onClick = {
                                onBatchPin(activeSelection, shouldPinAll)
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("chats_batch_pin")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.PushPin,
                                contentDescription = if (shouldPinAll) "Pin selected" else "Unpin selected",
                                tint = OneUiBlue
                            )
                        }
                        IconButton(
                            onClick = {
                                onBatchIgnore(selectedConvs)
                                selectedIds = emptySet()
                            },
                            modifier = Modifier.testTag("chats_batch_ignore")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = "Mute selected chats",
                                tint = EditedAmber
                            )
                        }
                        IconButton(
                            onClick = { showBatchDeleteConfirm = true },
                            modifier = Modifier.testTag("chats_batch_delete")
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.DeleteOutline,
                                contentDescription = "Delete selected chats",
                                tint = DeletedCoral
                            )
                        }
                    }
                }
            } else {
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
                        isConnected = isListenerConnected,
                        onClick = onStatusPillClick,
                        modifier = Modifier.testTag("chats_status_pill")
                    )
                }
            }
        }

        // Progressive disclosure: wait for initial Room snapshot to avoid flashing onboarding
        if (uiState.isLoading) {
            // Keep clean AMOLED canvas while initial archive query resolves
        } else if (!hasAnyArchiveData) {
            item(key = "first_run_hero") {
                FirstRunHeroCard(
                    hasNotificationAccess = hasNotificationAccess,
                    onOpenNotificationSettings = onOpenNotificationSettings,
                    onOpenAppsTab = onOpenAppsTab
                )
            }

            item(key = "first_run_optional_label") {
                SectionLabel("Recommended & Optional")
            }

            item(key = "first_run_optional_card") {
                OneUiGroupCard {
                    SetupOptionRow(
                        icon = Icons.Rounded.BatteryChargingFull,
                        iconTint = LiveEmerald,
                        title = "Keep running in background",
                        subtitle = if (isBatteryUnrestricted) {
                            "Unrestricted battery is enabled"
                        } else {
                            "Stop Android from pausing Rewind while your screen is off"
                        },
                        isDone = isBatteryUnrestricted,
                        actionLabel = if (isBatteryUnrestricted) "Done" else "Set up",
                        tag = "setup_battery_button",
                        onClick = onOpenBatterySettings
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = OneUiDivider
                    )

                    SetupOptionRow(
                        icon = Icons.Rounded.FolderCopy,
                        iconTint = MediaViolet,
                        title = "Auto-save chat media",
                        subtitle = if (watchedFolderCount > 0) {
                            "$watchedFolderCount folder(s) connected — tap to manage"
                        } else {
                            "Back up full photos, videos & voice notes before senders delete them"
                        },
                        isDone = watchedFolderCount > 0,
                        actionLabel = if (watchedFolderCount > 0) "Manage" else "Guide",
                        tag = "setup_media_folder_button",
                        onClick = onOpenMediaFolderGuide
                    )

                    HorizontalDivider(
                        modifier = Modifier.padding(horizontal = 16.dp),
                        color = OneUiDivider
                    )

                    SetupOptionRow(
                        icon = Icons.Rounded.Apps,
                        iconTint = OneUiBlue,
                        title = "Choose monitored apps",
                        subtitle = "WhatsApp, Telegram, Signal, Messenger & any other app",
                        isDone = false,
                        actionLabel = "Pick apps",
                        tag = "setup_choose_apps_button",
                        onClick = onOpenAppsTab
                    )
                }
            }
        } else {
            // Compact status warning if notification access was turned off after messages were saved
            item(key = "paused_banner") {
                AnimatedVisibility(visible = !hasNotificationAccess) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = DeletedContainer.copy(alpha = 0.65f),
                        border = BorderStroke(1.dp, DeletedCoral.copy(alpha = 0.45f)),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 14.dp, vertical = 12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsActive,
                                contentDescription = null,
                                tint = DeletedCoral,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "Message capture is paused",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = "Turn on Notification Access to save new chats",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            TextButton(
                                onClick = onOpenNotificationSettings,
                                modifier = Modifier.testTag("setup_notification_access_button")
                            ) {
                                Text("Enable", color = DeletedCoral, fontWeight = FontWeight.SemiBold)
                            }
                        }
                    }
                }
            }

            // Compact 1-row dismissible tip when access is on but media folders / battery aren't set up
            item(key = "optional_tip_banner") {
                val showTip = hasNotificationAccess &&
                    !hasDismissedSetupBanner &&
                    (watchedFolderCount == 0 || !isBatteryUnrestricted)
                AnimatedVisibility(visible = showTip) {
                    Surface(
                        shape = RoundedCornerShape(20.dp),
                        color = OneUiCard,
                        border = BorderStroke(1.dp, OneUiDivider),
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(bottom = 12.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    if (watchedFolderCount == 0) onOpenMediaFolderGuide()
                                    else onOpenBatterySettings()
                                }
                                .padding(start = 14.dp, end = 6.dp, top = 10.dp, bottom = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = if (watchedFolderCount == 0) Icons.Rounded.FolderCopy else Icons.Rounded.BatteryChargingFull,
                                contentDescription = null,
                                tint = if (watchedFolderCount == 0) MediaViolet else LiveEmerald,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = if (watchedFolderCount == 0) {
                                        "Want full photo & video backups?"
                                    } else {
                                        "Keep Rewind awake in background"
                                    },
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = if (watchedFolderCount == 0) {
                                        "Tap for a quick guide to connecting a chat media folder"
                                    } else {
                                        "Set battery to Unrestricted so Android won't pause capture"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = TextSecondary
                                )
                            }
                            IconButton(
                                onClick = onDismissSetupBanner,
                                modifier = Modifier.testTag("dismiss_setup_card_button")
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

            // Interactive Telemetry Strip (tapping filters chats!)
            item(key = "stats_strip") {
                OneUiGroupCard(modifier = Modifier.padding(bottom = 12.dp)) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 8.dp, horizontal = 8.dp),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        StatCell(
                            value = uiState.totalMessages.toString(),
                            label = "Archived",
                            accent = OneUiBlue,
                            selected = uiState.activeFilter == ChatFilter.ALL,
                            onClick = { onSelectFilter(ChatFilter.ALL) },
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(OneUiDivider)
                        )
                        StatCell(
                            value = uiState.totalDeleted.toString(),
                            label = "Deleted",
                            accent = DeletedCoral,
                            selected = uiState.activeFilter == ChatFilter.DELETED,
                            onClick = {
                                onSelectFilter(
                                    if (uiState.activeFilter == ChatFilter.DELETED) ChatFilter.ALL
                                    else ChatFilter.DELETED
                                )
                            },
                            modifier = Modifier.weight(1f)
                        )
                        Box(
                            modifier = Modifier
                                .width(1.dp)
                                .height(32.dp)
                                .background(OneUiDivider)
                        )
                        StatCell(
                            value = uiState.totalEdited.toString(),
                            label = "Edited",
                            accent = EditedAmber,
                            selected = uiState.activeFilter == ChatFilter.EDITED,
                            onClick = {
                                onSelectFilter(
                                    if (uiState.activeFilter == ChatFilter.EDITED) ChatFilter.ALL
                                    else ChatFilter.EDITED
                                )
                            },
                            modifier = Modifier.weight(1f)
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
                        .padding(bottom = 10.dp)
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

            // Conversations List or Filtered Empty State
            if (uiState.conversations.isEmpty()) {
                item(key = "filtered_empty_state") {
                    OneUiGroupCard(modifier = Modifier.padding(top = 8.dp)) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(horizontal = 24.dp, vertical = 32.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Text(
                                text = "No matching conversations",
                                style = MaterialTheme.typography.titleLarge,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Spacer(Modifier.height(6.dp))
                            Text(
                                text = "Try clearing your search or switching back to the All filter.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = TextSecondary,
                                textAlign = TextAlign.Center
                            )
                            Spacer(Modifier.height(14.dp))
                            OutlinedButton(
                                onClick = {
                                    onSearchChange("")
                                    onSelectFilter(ChatFilter.ALL)
                                    onSelectApp(null)
                                },
                                shape = RoundedCornerShape(50),
                                border = BorderStroke(1.dp, OneUiOutline)
                            ) {
                                Text("Reset Filters", color = OneUiBlue)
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
                    val isSelected = conversation.id in activeSelection
                    val isActivePane = !isSelectionMode && selectedConversationId == conversation.id
                    OneUiGroupedListItem(
                        index = index,
                        totalCount = uiState.conversations.size,
                        containerColor = when {
                            isSelected -> OneUiBlueContainer.copy(alpha = 0.45f)
                            isActivePane -> OneUiBlueContainer.copy(alpha = 0.25f)
                            else -> OneUiCard
                        },
                        dividerStartPadding = 78.dp
                    ) {
                        ConversationRow(
                            conversation = conversation,
                            is24Hour = is24Hour,
                            isSelected = isSelected,
                            onClick = {
                                if (isSelectionMode) {
                                    selectedIds = if (isSelected) {
                                        activeSelection - conversation.id
                                    } else {
                                        activeSelection + conversation.id
                                    }
                                } else {
                                    onOpenConversation(conversation.id)
                                }
                            },
                            onLongClick = {
                                selectedIds = if (isSelected) {
                                    activeSelection - conversation.id
                                } else {
                                    activeSelection + conversation.id
                                }
                            }
                        )
                    }
                }
            }
        }

        item(key = "bottom_spacer") {
            Spacer(Modifier.height(20.dp))
        }
    }

    if (showBatchDeleteConfirm && activeSelection.isNotEmpty()) {
        AlertDialog(
            onDismissRequest = { showBatchDeleteConfirm = false },
            containerColor = OneUiCardElevated,
            title = {
                Text(
                    if (activeSelection.size == 1) "Remove conversation?"
                    else "Remove ${activeSelection.size} conversations?"
                )
            },
            text = {
                Text(
                    "All archived messages, revisions, and preview images in the selected thread(s) will be permanently deleted from Rewind.",
                    color = TextSecondary
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        onBatchDelete(activeSelection)
                        selectedIds = emptySet()
                        showBatchDeleteConfirm = false
                    }
                ) {
                    Text("Remove", color = DeletedCoral)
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

@Composable
private fun FirstRunHeroCard(
    hasNotificationAccess: Boolean,
    onOpenNotificationSettings: () -> Unit,
    onOpenAppsTab: () -> Unit
) {
    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .padding(bottom = 8.dp),
        shape = RoundedCornerShape(26.dp),
        color = OneUiCard,
        border = BorderStroke(
            width = 1.dp,
            color = if (!hasNotificationAccess) OneUiBlue.copy(alpha = 0.45f) else LiveEmerald.copy(alpha = 0.35f)
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 22.dp, vertical = 24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Box(
                modifier = Modifier
                    .size(58.dp)
                    .clip(CircleShape)
                    .background(if (!hasNotificationAccess) OneUiBlueContainer else LiveContainer),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = if (!hasNotificationAccess) {
                        Icons.Rounded.NotificationsActive
                    } else {
                        Icons.Rounded.MarkChatUnread
                    },
                    contentDescription = null,
                    tint = if (!hasNotificationAccess) OneUiBlue else LiveEmerald,
                    modifier = Modifier.size(28.dp)
                )
            }

            Spacer(Modifier.height(14.dp))

            Text(
                text = if (!hasNotificationAccess) {
                    "Turn on Notification Access"
                } else {
                    "Archive is ready"
                },
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(6.dp))

            Text(
                text = if (!hasNotificationAccess) {
                    "Rewind saves incoming chat notifications privately on your phone so deleted and edited messages stay readable."
                } else {
                    "Incoming messages from your monitored apps will appear here automatically — with edit history and deleted texts preserved."
                },
                style = MaterialTheme.typography.bodyMedium,
                color = TextSecondary,
                textAlign = TextAlign.Center
            )

            Spacer(Modifier.height(18.dp))

            if (!hasNotificationAccess) {
                Button(
                    onClick = onOpenNotificationSettings,
                    shape = RoundedCornerShape(50),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = OneUiBlue,
                        contentColor = MaterialTheme.colorScheme.onPrimary
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(48.dp)
                        .testTag("empty_grant_access_button")
                ) {
                    Text(
                        text = "Turn On Notification Access",
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            } else {
                OutlinedButton(
                    onClick = onOpenAppsTab,
                    shape = RoundedCornerShape(50),
                    border = BorderStroke(1.dp, OneUiOutline),
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("ready_choose_apps_button")
                ) {
                    Text(
                        text = "Review Monitored Apps",
                        color = OneUiBlue,
                        style = MaterialTheme.typography.labelLarge
                    )
                }
            }
        }
    }
}

@Composable
private fun SetupOptionRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    isDone: Boolean,
    actionLabel: String,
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
            imageVector = if (isDone) Icons.Rounded.CheckCircle else icon,
            contentDescription = null,
            tint = if (isDone) LiveEmerald else iconTint,
            modifier = Modifier.size(22.dp)
        )
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface
            )
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(Modifier.width(8.dp))
        Text(
            text = actionLabel,
            style = MaterialTheme.typography.labelLarge,
            color = if (isDone) LiveEmerald else OneUiBlue
        )
        Icon(
            imageVector = Icons.AutoMirrored.Rounded.KeyboardArrowRight,
            contentDescription = null,
            tint = TextTertiary,
            modifier = Modifier.size(18.dp)
        )
    }
}

@Composable
private fun StatCell(
    value: String,
    label: String,
    accent: Color,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .background(if (selected) accent.copy(alpha = 0.12f) else Color.Transparent)
            .clickable(onClick = onClick)
            .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineSmall.copy(fontWeight = FontWeight.Bold),
            color = accent
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) accent else TextSecondary
        )
    }
}

@OptIn(ExperimentalFoundationApi::class)
@Composable
private fun ConversationRow(
    conversation: ConversationEntity,
    is24Hour: Boolean,
    isSelected: Boolean,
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
        Box(contentAlignment = Alignment.Center) {
            VaultAvatar(
                title = conversation.title,
                avatarPath = conversation.avatarPath,
                isGroup = conversation.isGroup,
                size = 48.dp,
                packageNameForBadge = conversation.packageName
            )
            if (isSelected) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(CircleShape)
                        .background(OneUiBlue.copy(alpha = 0.9f))
                        .border(2.dp, MaterialTheme.colorScheme.onPrimary, CircleShape),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Check,
                        contentDescription = "Selected",
                        tint = MaterialTheme.colorScheme.onPrimary,
                        modifier = Modifier.size(24.dp)
                    )
                }
            }
        }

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

            val snippetPrefix = if (
                conversation.isGroup &&
                !conversation.lastSenderName.isNullOrBlank() &&
                !conversation.lastSenderName.equals(conversation.title, ignoreCase = true)
            ) {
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
