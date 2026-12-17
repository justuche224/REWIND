package com.zynkart.rewind.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.KeyboardArrowRight
import androidx.compose.material.icons.rounded.Extension
import androidx.compose.material.icons.rounded.Pin
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.disguise.ChallengeCode
import com.zynkart.rewind.ui.components.OneUiGroupCard
import com.zynkart.rewind.ui.components.SectionLabel
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.MediaViolet
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary

private const val MAX_CODE_LENGTH = 8

private enum class CodeFlow { TurnOn, ChangeCode }

/**
 * The opt-in puzzle-game disguise: off by default, never offered in onboarding.
 * [isDisguised] null means the state is still loading; the controls stay disabled until it is known.
 * The callbacks receive a validated, confirmed code and do the lock check and the actual work.
 */
@Composable
fun DisguiseSettingsSection(
    isDisguised: Boolean?,
    onTurnOn: (String) -> Unit,
    onChangeCode: (String) -> Unit,
    onTurnOff: () -> Unit,
) {
    var flow by rememberSaveable { mutableStateOf<CodeFlow?>(null) }
    var confirmTurnOff by rememberSaveable { mutableStateOf(false) }
    val on = isDisguised == true

    Column {
        SectionLabel("Disguise")
        OneUiGroupCard {
            DisguiseSwitchRow(
                checked = on,
                enabled = isDisguised != null,
                onToggle = { if (on) confirmTurnOff = true else flow = CodeFlow.TurnOn }
            )
            if (on) {
                HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp), color = OneUiDivider)
                ChangeCodeRow(onClick = { flow = CodeFlow.ChangeCode })
            }
        }
    }

    flow?.let { current ->
        CodeSetupDialog(
            flow = current,
            onDone = { code ->
                flow = null
                if (current == CodeFlow.TurnOn) onTurnOn(code) else onChangeCode(code)
            },
            onDismiss = { flow = null }
        )
    }

    if (confirmTurnOff) {
        AlertDialog(
            onDismissRequest = { confirmTurnOff = false },
            containerColor = OneUiCardElevated,
            text = {
                Text(
                    "Turn off disguise? Rewind's normal icon comes back.",
                    style = MaterialTheme.typography.bodyLarge
                )
            },
            confirmButton = {
                TextButton(
                    onClick = {
                        confirmTurnOff = false
                        onTurnOff()
                    },
                    modifier = Modifier.testTag("disguise_confirm_turn_off")
                ) { Text("Turn off", color = OneUiBlue) }
            },
            dismissButton = {
                TextButton(onClick = { confirmTurnOff = false }) { Text("Cancel", color = TextSecondary) }
            }
        )
    }
}

@Composable
private fun DisguiseSwitchRow(checked: Boolean, enabled: Boolean, onToggle: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .toggleable(value = checked, enabled = enabled, role = Role.Switch, onValueChange = { onToggle() })
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_disguise_switch"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(Icons.Rounded.Extension, MediaViolet)
        Spacer(Modifier.width(14.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text("Disguise as a puzzle game", style = MaterialTheme.typography.titleMedium)
            Text(
                "Rewind will look like a puzzle game called Puzzles. You'll open Rewind by typing a secret code in the game's settings.",
                style = MaterialTheme.typography.bodySmall,
                color = TextSecondary
            )
        }
        Spacer(Modifier.width(10.dp))
        Switch(
            checked = checked,
            onCheckedChange = null,
            enabled = enabled,
            colors = SwitchDefaults.colors(
                checkedThumbColor = MaterialTheme.colorScheme.onPrimary,
                checkedTrackColor = OneUiBlue,
                uncheckedTrackColor = OneUiCardElevated
            )
        )
    }
}

@Composable
private fun ChangeCodeRow(onClick: () -> Unit) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(horizontal = 16.dp, vertical = 14.dp)
            .testTag("settings_disguise_change_code"),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RowIcon(Icons.Rounded.Pin, OneUiBlue)
        Spacer(Modifier.width(14.dp))
        Text("Change code", style = MaterialTheme.typography.titleMedium, modifier = Modifier.weight(1f))
        Icon(Icons.AutoMirrored.Rounded.KeyboardArrowRight, contentDescription = null, tint = TextTertiary)
    }
}

@Composable
private fun RowIcon(icon: ImageVector, tint: Color) {
    Icon(imageVector = icon, contentDescription = null, tint = tint, modifier = Modifier.size(22.dp))
}

/**
 * Step 1 "Choose a code", step 2 "Enter it again", and (turning on only) step 3, which shows the code.
 * The in-progress code lives only in this dialog's memory and is dropped when it closes.
 */
@Composable
private fun CodeSetupDialog(flow: CodeFlow, onDone: (String) -> Unit, onDismiss: () -> Unit) {
    // Plain remember: the code never enters the saved-state Bundle. Rotation restarts the dialog at step 1.
    var step by remember { mutableIntStateOf(1) }
    var code by remember { mutableStateOf("") }
    var repeat by remember { mutableStateOf("") }
    var mismatch by remember { mutableStateOf(false) }
    var saved by remember { mutableStateOf(false) }

    val title = when (step) {
        1 -> "Choose a code"
        2 -> "Enter it again"
        else -> "Your code"
    }
    val confirmLabel = when {
        step == 1 -> "Continue"
        step == 2 && flow == CodeFlow.TurnOn -> "Continue"
        step == 2 -> "Save"
        else -> "Turn on"
    }
    val confirmEnabled = when (step) {
        1 -> ChallengeCode.isValid(code)
        2 -> ChallengeCode.isValid(repeat)
        else -> saved
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = OneUiCardElevated,
        title = { Text(title) },
        text = {
            when (step) {
                1 -> CodeField(
                    value = code,
                    onValueChange = { code = it },
                    supportingText = "4–8 digits",
                    isError = false
                )
                2 -> CodeField(
                    value = repeat,
                    onValueChange = {
                        repeat = it
                        mismatch = false
                    },
                    supportingText = if (mismatch) "Codes don't match" else null,
                    isError = mismatch
                )
                else -> CodeSummary(code = code, saved = saved, onSavedChange = { saved = it })
            }
        },
        confirmButton = {
            TextButton(
                enabled = confirmEnabled,
                onClick = {
                    when (step) {
                        1 -> step = 2
                        2 -> when {
                            repeat != code -> mismatch = true
                            flow == CodeFlow.TurnOn -> step = 3
                            else -> onDone(code)
                        }
                        else -> onDone(code)
                    }
                }
            ) { Text(confirmLabel) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text("Cancel", color = TextSecondary) }
        }
    )
}

@Suppress("DEPRECATION") // SecureTextField has no number-keyboard + Material outlined variant here
@Composable
private fun CodeField(
    value: String,
    onValueChange: (String) -> Unit,
    supportingText: String?,
    isError: Boolean,
) {
    OutlinedTextField(
        value = value,
        onValueChange = { v -> onValueChange(v.filter { it.isDigit() }.take(MAX_CODE_LENGTH)) },
        singleLine = true,
        isError = isError,
        visualTransformation = PasswordVisualTransformation(),
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
        supportingText = supportingText?.let { { Text(it, color = if (isError) DeletedCoral else TextSecondary) } },
        modifier = Modifier.fillMaxWidth()
    )
}

@Composable
private fun CodeSummary(code: String, saved: Boolean, onSavedChange: (Boolean) -> Unit) {
    Column {
        // Shown in full on purpose: this is the moment to write it down.
        Text(
            text = code,
            style = MaterialTheme.typography.displayMedium.copy(
                fontFamily = FontFamily.Monospace,
                fontWeight = FontWeight.Bold
            ),
            color = OneUiBlue,
            modifier = Modifier.align(Alignment.CenterHorizontally)
        )
        Spacer(Modifier.height(12.dp))
        Text("Type it in Puzzles → ⚙ → Challenge code.", style = MaterialTheme.typography.bodyMedium)
        Spacer(Modifier.height(8.dp))
        Text(
            "If you forget this code, the only way back into Rewind is clearing the app's data, which erases your archive.",
            style = MaterialTheme.typography.bodyMedium,
            color = DeletedCoral
        )
        Spacer(Modifier.height(8.dp))
        Text(
            "Your home screen icon may disappear; find Puzzles in your app list.",
            style = MaterialTheme.typography.bodyMedium,
            color = TextSecondary
        )
        Spacer(Modifier.height(8.dp))
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .toggleable(value = saved, role = Role.Checkbox, onValueChange = onSavedChange),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(checked = saved, onCheckedChange = null)
            Spacer(Modifier.width(8.dp))
            Text("I've saved it", style = MaterialTheme.typography.bodyLarge)
        }
    }
}
