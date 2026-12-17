package com.zynkart.rewind.puzzles

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.disguise.ChallengeCode
import com.zynkart.rewind.disguise.CodeCheck
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.launch

private const val MAX_CODE_LENGTH = 8

@Composable
fun PuzzlesSettings(
    haptics: Boolean,
    theme: PuzzlesThemeMode,
    version: String,
    onSetHaptics: (Boolean) -> Unit,
    onSetTheme: (PuzzlesThemeMode) -> Unit,
    onResetStats: () -> Unit,
    onSubmitCode: suspend (String) -> CodeCheck,
    onUnlocked: () -> Unit,
    onBack: () -> Unit,
) {
    var confirmReset by remember { mutableStateOf(false) }

    Column(Modifier.fillMaxSize().safeDrawingPadding().verticalScroll(rememberScrollState())) {
        Row(Modifier.fillMaxWidth().padding(horizontal = 8.dp, vertical = 8.dp), verticalAlignment = Alignment.CenterVertically) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
            }
            Text("Settings", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.SemiBold)
        }

        SettingRow("Haptics", onClick = { onSetHaptics(!haptics) }) {
            Switch(checked = haptics, onCheckedChange = onSetHaptics)
        }
        SettingRow("Theme", onClick = { onSetTheme(theme.next()) }) {
            Text(theme.name, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }

        ChallengeCodeSection(onSubmitCode, onUnlocked)

        SettingRow("Reset statistics", onClick = { confirmReset = true }) {}
        SettingRow("About", onClick = null) {
            Text("Puzzles · version $version", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }

    if (confirmReset) {
        AlertDialog(
            onDismissRequest = { confirmReset = false },
            title = { Text("Reset statistics?") },
            text = { Text("Best scores and saved games will be cleared.") },
            confirmButton = {
                TextButton(onClick = { confirmReset = false; onResetStats() }) { Text("Reset") }
            },
            dismissButton = { TextButton(onClick = { confirmReset = false }) { Text("Cancel") } },
        )
    }
}

@Suppress("DEPRECATION") // SecureTextField has no number-keyboard + Material outlined variant here
@Composable
private fun ChallengeCodeSection(
    onSubmitCode: suspend (String) -> CodeCheck,
    onUnlocked: () -> Unit,
) {
    var code by remember { mutableStateOf("") }
    var busy by remember { mutableStateOf(false) }
    var error by remember { mutableStateOf<String?>(null) }
    val scope = rememberCoroutineScope()

    fun submit() {
        if (busy) return
        if (!ChallengeCode.isValid(code)) {
            error = "Invalid code"
            return
        }
        busy = true
        error = null
        scope.launch {
            try {
                when (onSubmitCode(code)) {
                    is CodeCheck.Correct -> {
                        code = ""
                        onUnlocked()
                    }
                    is CodeCheck.Wrong -> error = "Invalid code"
                    is CodeCheck.LockedOut -> error = "Too many attempts, try again later"
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                // e.g. the stored code can't be read: say no more than a wrong code would
                error = "Invalid code"
            } finally {
                busy = false
            }
        }
    }

    Column(Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        Text("Challenge code", style = MaterialTheme.typography.bodyLarge)
        Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.Top) {
            OutlinedTextField(
                value = code,
                onValueChange = { v ->
                    code = v.filter { it.isDigit() }.take(MAX_CODE_LENGTH)
                    error = null
                },
                label = { Text("Code") },
                singleLine = true,
                visualTransformation = PasswordVisualTransformation(),
                isError = error != null,
                supportingText = error?.let { { Text(it) } },
                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                modifier = Modifier.weight(1f),
            )
            Button(onClick = ::submit, enabled = !busy, modifier = Modifier.padding(top = 8.dp)) {
                Text("Enter")
            }
        }
    }
}

@Composable
private fun SettingRow(title: String, onClick: (() -> Unit)?, trailing: @Composable () -> Unit) {
    Row(
        Modifier
            .fillMaxWidth()
            .then(if (onClick != null) Modifier.clickable(onClick = onClick) else Modifier)
            .padding(horizontal = 20.dp, vertical = 16.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(title, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
        trailing()
    }
}

private fun PuzzlesThemeMode.next(): PuzzlesThemeMode =
    PuzzlesThemeMode.entries[(ordinal + 1) % PuzzlesThemeMode.entries.size]
