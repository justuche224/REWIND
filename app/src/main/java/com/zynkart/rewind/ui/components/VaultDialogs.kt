package com.zynkart.rewind.ui.components

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.NotificationsOff
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.data.local.IgnoredConversationEntity
import com.zynkart.rewind.data.storage.VaultBackupCrypto
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

@Composable
fun BackupPassphraseDialog(
    isExport: Boolean,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var passphrase by remember { mutableStateOf("") }
    var confirmPassphrase by remember { mutableStateOf("") }
    var showPassword by remember { mutableStateOf(false) }

    val tooShort = passphrase.length < VaultBackupCrypto.MIN_PASSWORD_LENGTH
    val mismatch = isExport && passphrase != confirmPassphrase
    val canSubmit = !tooShort && !mismatch

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OneUiCardElevated,
        title = {
            Text(
                text = if (isExport) "Encrypt Vault Backup" else "Decrypt Vault Backup",
                style = MaterialTheme.typography.titleLarge
            )
        },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = if (isExport) {
                        "Choose a strong passphrase (min ${VaultBackupCrypto.MIN_PASSWORD_LENGTH} characters). Your backup is encrypted locally with AES-256-GCM before saving."
                    } else {
                        "Enter the passphrase used when this encrypted .rewind backup was created."
                    },
                    style = MaterialTheme.typography.bodySmall,
                    color = TextSecondary
                )

                OutlinedTextField(
                    value = passphrase,
                    onValueChange = { passphrase = it },
                    label = { Text("Passphrase") },
                    singleLine = true,
                    isError = passphrase.isNotEmpty() && tooShort,
                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Password,
                        autoCorrectEnabled = false
                    ),
                    trailingIcon = {
                        IconButton(onClick = { showPassword = !showPassword }) {
                            Icon(
                                imageVector = if (showPassword) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                                contentDescription = if (showPassword) "Hide passphrase" else "Show passphrase",
                                tint = TextSecondary
                            )
                        }
                    },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedContainerColor = OneUiCard,
                        unfocusedContainerColor = OneUiCard,
                        focusedBorderColor = OneUiBlue,
                        unfocusedBorderColor = OneUiDivider,
                        cursorColor = OneUiBlue
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("backup_passphrase_input")
                )

                if (passphrase.isNotEmpty() && tooShort) {
                    Text(
                        text = "Enter at least ${VaultBackupCrypto.MIN_PASSWORD_LENGTH} characters (${passphrase.length}/${VaultBackupCrypto.MIN_PASSWORD_LENGTH})",
                        style = MaterialTheme.typography.labelSmall,
                        color = DeletedCoral
                    )
                }

                if (isExport) {
                    OutlinedTextField(
                        value = confirmPassphrase,
                        onValueChange = { confirmPassphrase = it },
                        label = { Text("Confirm passphrase") },
                        singleLine = true,
                        visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Password,
                            autoCorrectEnabled = false
                        ),
                        isError = confirmPassphrase.isNotEmpty() && mismatch,
                        shape = RoundedCornerShape(16.dp),
                        colors = OutlinedTextFieldDefaults.colors(
                            focusedContainerColor = OneUiCard,
                            unfocusedContainerColor = OneUiCard,
                            focusedBorderColor = OneUiBlue,
                            unfocusedBorderColor = OneUiDivider,
                            cursorColor = OneUiBlue
                        ),
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("backup_passphrase_confirm")
                    )
                    if (confirmPassphrase.isNotEmpty() && mismatch) {
                        Text(
                            text = "Passphrases do not match",
                            style = MaterialTheme.typography.labelSmall,
                            color = DeletedCoral
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(
                onClick = { onConfirm(passphrase) },
                enabled = canSubmit,
                modifier = Modifier.testTag("backup_passphrase_submit")
            ) {
                Text(
                    text = if (isExport) "Save Backup" else "Restore",
                    color = if (canSubmit) OneUiBlue else TextTertiary
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}

@Composable
fun IgnoredChatsDialog(
    ignoredConversations: List<IgnoredConversationEntity>,
    onUnignore: (IgnoredConversationEntity) -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OneUiCardElevated,
        title = { Text("Muted & Ignored Chats") },
        text = {
            if (ignoredConversations.isEmpty()) {
                Text(
                    text = "No muted chats. You can ignore noisy groups or private contacts from any thread menu or by long-pressing chats.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            } else {
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(max = 320.dp)
                ) {
                    items(ignoredConversations, key = { it.conversationKey }) { item ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(vertical = 10.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.NotificationsOff,
                                contentDescription = null,
                                tint = TextSecondary,
                                modifier = Modifier.size(20.dp)
                            )
                            Spacer(Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = item.title,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = item.appName,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                            TextButton(onClick = { onUnignore(item) }) {
                                Text("Resume", color = OneUiBlue)
                            }
                        }
                        HorizontalDivider(color = OneUiDivider)
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = OneUiBlue)
            }
        }
    )
}

@Composable
fun WipeVaultConfirmDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OneUiCardElevated,
        title = { Text("Wipe entire Rewind vault?") },
        text = {
            Column {
                Text(
                    text = "This permanently deletes all archived conversations, edit histories, avatars, preview images, muted chat rules, and saved folder media inside Rewind.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
                Spacer(Modifier.height(8.dp))
                Text(
                    text = "Original files outside Rewind are untouched. This action cannot be undone.",
                    style = MaterialTheme.typography.bodySmall,
                    color = DeletedCoral
                )
            }
        },
        confirmButton = {
            TextButton(
                onClick = onConfirm,
                modifier = Modifier.testTag("confirm_wipe_vault_button")
            ) {
                Text("Wipe Everything", color = DeletedCoral)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = TextSecondary)
            }
        }
    )
}
