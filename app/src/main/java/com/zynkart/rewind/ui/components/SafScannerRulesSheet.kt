package com.zynkart.rewind.ui.components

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
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AudioFile
import androidx.compose.material.icons.rounded.Description
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.FolderOff
import androidx.compose.material.icons.rounded.PhotoLibrary
import androidx.compose.material.icons.rounded.RestartAlt
import androidx.compose.material.icons.rounded.Tune
import androidx.compose.material.icons.rounded.VideoFile
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberModalBottomSheetState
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
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.data.prefs.SafScanRules
import com.zynkart.rewind.ui.theme.EditedAmber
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

private enum class CustomLimitTarget(
    val title: String,
    val unitLabel: String,
    val hint: String
) {
    MIN_KB(
        title = "Minimum file size (KB)",
        unitLabel = "KB",
        hint = "0 = no minimum (e.g. 50 for 50 KB)"
    ),
    MAX_VIDEO_MB(
        title = "Maximum video size (MB)",
        unitLabel = "MB",
        hint = "0 = no limit (e.g. 15 for 15 MB)"
    ),
    MAX_FILE_MB(
        title = "Maximum file size (MB)",
        unitLabel = "MB",
        hint = "0 = no limit (e.g. 30 for 30 MB)"
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SafScannerRulesSheet(
    rules: SafScanRules,
    onUpdateRules: (SafScanRules) -> Unit,
    onDismiss: () -> Unit
) {
    val sheetState = rememberModalBottomSheetState(skipPartiallyExpanded = true)
    var customTarget by remember { mutableStateOf<CustomLimitTarget?>(null) }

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
                        .background(OneUiBlueContainer),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Tune,
                        contentDescription = null,
                        tint = OneUiBlue,
                        modifier = Modifier.size(22.dp)
                    )
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "Folder Scanner Limits",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "Control file types & size limits for automatic folder backups",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
                TextButton(
                    onClick = { onUpdateRules(SafScanRules()) },
                    modifier = Modifier.testTag("saf_rules_reset_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.RestartAlt,
                        contentDescription = "Reset limits",
                        tint = TextSecondary,
                        modifier = Modifier.size(18.dp)
                    )
                    Spacer(Modifier.width(4.dp))
                    Text("Reset", color = TextSecondary)
                }
            }

            Spacer(Modifier.height(16.dp))

            // Section 1: Size Limits
            Text(
                text = "FILE SIZE LIMITS",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    // Max Video Size
                    LimitPickerHeader(
                        title = "Don't back up videos over",
                        currentValue = if (!rules.includeVideos) {
                            "Videos disabled"
                        } else {
                            SafScanRules.formatMbLimit(rules.maxVideoSizeMb)
                        },
                        subtitle = "Saves phone storage by skipping long/heavy video files",
                        onCustomClick = if (rules.includeVideos) {
                            { customTarget = CustomLimitTarget.MAX_VIDEO_MB }
                        } else {
                            null
                        }
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SafScanRules.MAX_VIDEO_MB_OPTIONS) { mb ->
                            val selected = rules.includeVideos && rules.maxVideoSizeMb == mb
                            LimitChip(
                                label = SafScanRules.formatMbLimit(mb),
                                selected = selected,
                                enabled = rules.includeVideos,
                                onClick = {
                                    onUpdateRules(rules.copy(includeVideos = true, maxVideoSizeMb = mb))
                                },
                                tag = "saf_max_video_mb_$mb"
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = OneUiDivider
                    )

                    // Max Other File Size
                    LimitPickerHeader(
                        title = "Don't back up other files over",
                        currentValue = SafScanRules.formatMbLimit(rules.maxFileSizeMb),
                        subtitle = "Applies to photos, voice notes, audio & PDFs",
                        onCustomClick = { customTarget = CustomLimitTarget.MAX_FILE_MB }
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SafScanRules.MAX_FILE_MB_OPTIONS) { mb ->
                            val selected = rules.maxFileSizeMb == mb
                            LimitChip(
                                label = SafScanRules.formatMbLimit(mb),
                                selected = selected,
                                onClick = { onUpdateRules(rules.copy(maxFileSizeMb = mb)) },
                                tag = "saf_max_file_mb_$mb"
                            )
                        }
                    }

                    HorizontalDivider(
                        modifier = Modifier.padding(vertical = 14.dp),
                        color = OneUiDivider
                    )

                    // Minimum File Size
                    LimitPickerHeader(
                        title = "Skip files smaller than",
                        currentValue = SafScanRules.formatKbLimit(rules.minFileSizeKb),
                        subtitle = "Filters out tiny thumbnails, stickers, or empty files",
                        onCustomClick = { customTarget = CustomLimitTarget.MIN_KB }
                    )
                    Spacer(Modifier.height(8.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        items(SafScanRules.MIN_SIZE_KB_OPTIONS) { kb ->
                            val selected = rules.minFileSizeKb == kb
                            LimitChip(
                                label = SafScanRules.formatKbLimit(kb),
                                selected = selected,
                                onClick = { onUpdateRules(rules.copy(minFileSizeKb = kb)) },
                                tag = "saf_min_size_kb_$kb"
                            )
                        }
                    }
                }
            }

            Spacer(Modifier.height(16.dp))

            // Section 2: Media Types to Back Up
            Text(
                text = "MEDIA TYPES TO BACK UP",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    RuleToggleRow(
                        icon = Icons.Rounded.PhotoLibrary,
                        iconTint = OneUiBlue,
                        title = "Photos & Images",
                        subtitle = "JPG, PNG, WEBP, GIF, HEIC",
                        checked = rules.includeImages,
                        onCheckedChange = { onUpdateRules(rules.copy(includeImages = it)) },
                        tag = "saf_rule_images"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    RuleToggleRow(
                        icon = Icons.Rounded.VideoFile,
                        iconTint = MediaViolet,
                        title = "Videos",
                        subtitle = "MP4, MKV, MOV, WEBM (up to ${SafScanRules.formatMbLimit(rules.maxVideoSizeMb)})",
                        checked = rules.includeVideos,
                        onCheckedChange = { onUpdateRules(rules.copy(includeVideos = it)) },
                        tag = "saf_rule_videos"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    RuleToggleRow(
                        icon = Icons.Rounded.AudioFile,
                        iconTint = LiveEmerald,
                        title = "Voice Notes & Audio",
                        subtitle = "WhatsApp OPUS voice notes, OGG, M4A, MP3",
                        checked = rules.includeAudio,
                        onCheckedChange = { onUpdateRules(rules.copy(includeAudio = it)) },
                        tag = "saf_rule_audio"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    RuleToggleRow(
                        icon = Icons.Rounded.Description,
                        iconTint = EditedAmber,
                        title = "PDF Documents",
                        subtitle = "Shared PDFs saved in chat folders",
                        checked = rules.includeDocuments,
                        onCheckedChange = { onUpdateRules(rules.copy(includeDocuments = it)) },
                        tag = "saf_rule_docs"
                    )
                }
            }

            Spacer(Modifier.height(16.dp))

            // Section 3: Folder Behavior & Scan Cap
            Text(
                text = "FOLDER SCANNING BEHAVIOR",
                style = MaterialTheme.typography.labelMedium,
                color = TextSecondary,
                modifier = Modifier.padding(start = 4.dp, bottom = 8.dp)
            )
            Surface(
                shape = RoundedCornerShape(22.dp),
                color = OneUiCardElevated,
                border = BorderStroke(1.dp, OneUiDivider),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column {
                    RuleToggleRow(
                        icon = Icons.Rounded.FolderOff,
                        iconTint = EditedAmber,
                        title = "Skip outgoing \"Sent\" subfolders",
                        subtitle = "Avoids duplicating files you sent yourself while keeping incoming \"Private\" folders",
                        checked = rules.skipSentSubfolders,
                        onCheckedChange = { onUpdateRules(rules.copy(skipSentSubfolders = it)) },
                        tag = "saf_rule_skip_sent"
                    )
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                    Column(modifier = Modifier.padding(16.dp)) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween,
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Text(
                                text = "Max files copied per scan",
                                style = MaterialTheme.typography.titleSmall,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "${rules.maxFilesPerScan} newest",
                                style = MaterialTheme.typography.labelLarge,
                                color = OneUiBlue
                            )
                        }
                        Text(
                            text = "Limits how many newest files each folder copies in one pass",
                            style = MaterialTheme.typography.bodySmall,
                            color = TextSecondary
                        )
                        Spacer(Modifier.height(8.dp))
                        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            items(SafScanRules.MAX_FILES_PER_SCAN_OPTIONS) { count ->
                                LimitChip(
                                    label = "$count files",
                                    selected = rules.maxFilesPerScan == count,
                                    onClick = { onUpdateRules(rules.copy(maxFilesPerScan = count)) },
                                    tag = "saf_max_files_$count"
                                )
                            }
                        }
                    }
                }
            }

            Spacer(Modifier.height(18.dp))

            Button(
                onClick = onDismiss,
                shape = RoundedCornerShape(50),
                colors = ButtonDefaults.buttonColors(
                    containerColor = OneUiBlue,
                    contentColor = MaterialTheme.colorScheme.onPrimary
                ),
                modifier = Modifier
                    .fillMaxWidth()
                    .height(48.dp)
                    .testTag("saf_rules_done_button")
            ) {
                Text("Done", style = MaterialTheme.typography.labelLarge)
            }

            Spacer(Modifier.height(12.dp))
        }
    }

    customTarget?.let { target ->
        val initialValue = when (target) {
            CustomLimitTarget.MIN_KB -> rules.minFileSizeKb
            CustomLimitTarget.MAX_VIDEO_MB -> rules.maxVideoSizeMb
            CustomLimitTarget.MAX_FILE_MB -> rules.maxFileSizeMb
        }
        CustomSizeLimitDialog(
            target = target,
            initialValue = initialValue,
            onDismiss = { customTarget = null },
            onConfirm = { newValue ->
                val updated = when (target) {
                    CustomLimitTarget.MIN_KB -> rules.copy(minFileSizeKb = newValue.coerceIn(0, 102_400))
                    CustomLimitTarget.MAX_VIDEO_MB -> rules.copy(includeVideos = true, maxVideoSizeMb = newValue.coerceIn(0, 2048))
                    CustomLimitTarget.MAX_FILE_MB -> rules.copy(maxFileSizeMb = newValue.coerceIn(0, 2048))
                }
                onUpdateRules(updated)
                customTarget = null
            }
        )
    }
}

@Composable
private fun LimitPickerHeader(
    title: String,
    currentValue: String,
    subtitle: String,
    onCustomClick: (() -> Unit)?
) {
    Column(verticalArrangement = Arrangement.spacedBy(2.dp)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                color = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.weight(1f)
            )
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Surface(
                    shape = RoundedCornerShape(50),
                    color = MediaContainer
                ) {
                    Text(
                        text = currentValue,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = MediaViolet,
                        modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                    )
                }
                if (onCustomClick != null) {
                    Surface(
                        onClick = onCustomClick,
                        shape = RoundedCornerShape(50),
                        color = OneUiCard,
                        border = BorderStroke(1.dp, OneUiOutline)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(3.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Edit,
                                contentDescription = "Custom size",
                                tint = OneUiBlue,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = "Custom",
                                style = MaterialTheme.typography.labelSmall,
                                color = OneUiBlue
                            )
                        }
                    }
                }
            }
        }
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodySmall,
            color = TextSecondary
        )
    }
}

@Composable
private fun LimitChip(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    tag: String,
    enabled: Boolean = true
) {
    FilterChip(
        selected = selected,
        enabled = enabled,
        onClick = onClick,
        label = { Text(label, style = MaterialTheme.typography.labelMedium) },
        shape = RoundedCornerShape(50),
        colors = FilterChipDefaults.filterChipColors(
            selectedContainerColor = OneUiBlueContainer,
            selectedLabelColor = OneUiBlue,
            containerColor = OneUiCard,
            labelColor = TextSecondary
        ),
        border = FilterChipDefaults.filterChipBorder(
            enabled = enabled,
            selected = selected,
            borderColor = OneUiDivider,
            selectedBorderColor = OneUiBlue.copy(alpha = 0.5f)
        ),
        modifier = Modifier.testTag(tag)
    )
}

@Composable
private fun RuleToggleRow(
    icon: ImageVector,
    iconTint: Color,
    title: String,
    subtitle: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    tag: String
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onCheckedChange(!checked) }
            .padding(horizontal = 16.dp, vertical = 12.dp)
            .testTag(tag),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            tint = iconTint,
            modifier = Modifier.size(21.dp)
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
                color = TextSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = OneUiBlue,
                uncheckedTrackColor = OneUiCard
            )
        )
    }
}

@Composable
private fun CustomSizeLimitDialog(
    target: CustomLimitTarget,
    initialValue: Int,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var text by remember(target, initialValue) {
        mutableStateOf(if (initialValue > 0) initialValue.toString() else "")
    }
    val parsed = text.trim().toIntOrNull()
    val valid = text.isBlank() || (parsed != null && parsed >= 0)

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OneUiCardElevated,
        title = { Text(target.title) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text(
                    text = target.hint,
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )
                OutlinedTextField(
                    value = text,
                    onValueChange = { input ->
                        if (input.all { it.isDigit() } && input.length <= 5) {
                            text = input
                        }
                    },
                    singleLine = true,
                    suffix = { Text(target.unitLabel, color = TextTertiary) },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = OneUiBlue,
                        unfocusedBorderColor = OneUiOutline,
                        focusedTextColor = MaterialTheme.colorScheme.onSurface,
                        unfocusedTextColor = MaterialTheme.colorScheme.onSurface
                    ),
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            TextButton(
                enabled = valid,
                onClick = { onConfirm(parsed ?: 0) }
            ) {
                Text("Apply", color = OneUiBlue)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
