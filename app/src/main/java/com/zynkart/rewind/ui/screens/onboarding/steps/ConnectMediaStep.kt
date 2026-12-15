package com.zynkart.rewind.ui.screens.onboarding.steps

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.Saver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.res.stringResource
import coil.compose.AsyncImage
import com.zynkart.rewind.R
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.screens.onboarding.flow.Coverage
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectionVerifier
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaProbeResult
import com.zynkart.rewind.ui.screens.onboarding.flow.RecoveredFolderPick
import com.zynkart.rewind.ui.screens.onboarding.guided.FolderPickerPreview
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedPhase
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import kotlinx.coroutines.launch

@Composable
fun ConnectMediaStep(
    appKey: String,
    watchedFolders: List<WatchedFolderEntity>,
    pickFolderForStep: (PopularFolderPreset, onResult: (Uri?) -> Unit) -> Boolean,
    connectFolder: suspend (PopularFolderPreset, Uri) -> MediaConnectResult,
    probeFolder: suspend (Uri) -> MediaProbeResult,
    onContinue: () -> Unit,
    onDoThisLater: () -> Unit,
    recoveredFolderPick: RecoveredFolderPick? = null,
    onRecoveredFolderPickHandled: () -> Unit = {},
) {
    val group = SocialMediaFolderCatalog.POPULAR_APPS.firstOrNull { it.appKey == appKey }
    if (group == null) {
        // Unknown app key: nothing to connect, don't strand the user.
        LaunchedEffect(Unit) { onDoThisLater() }
        return
    }
    val preset = group.primaryPreset
    val breadcrumb = preset.displayBreadcrumb()
    val parentFolderName = preset.preferredRelativePath().substringAfterLast('/')
    val scope = rememberCoroutineScope()
    val noPickerTitle = stringResource(R.string.media_no_picker)

    // Saveable so a rotation or process death while the picker is open keeps the step's result.
    var phase by rememberSaveable(stateSaver = RestorablePhaseSaver) { mutableStateOf(GuidedPhase.PREVIEW) }
    var failureTitle by rememberSaveable { mutableStateOf("") }
    var connectedUri by rememberSaveable { mutableStateOf<String?>(null) }
    var coverage by rememberSaveable { mutableStateOf<Coverage?>(null) }
    var probe by remember { mutableStateOf<MediaProbeResult?>(null) }
    // Inline result line per sub-preset id, kept after connecting so the row doesn't vanish.
    val subResults = remember { mutableStateMapOf<String, String>() }

    suspend fun showPrimaryResult(result: MediaConnectResult, uri: Uri) {
        when (result) {
            is MediaConnectResult.Connected -> {
                probe = probeFolder(uri)
                connectedUri = uri.toString()
                coverage = result.coverage
                phase = GuidedPhase.SUCCESS
            }
            is MediaConnectResult.WrongFolder -> {
                failureTitle = wrongFolderText(result)
                phase = GuidedPhase.FAILED
            }
        }
    }

    val startPick: () -> Unit = {
        val opened = pickFolderForStep(preset) { uri ->
            if (uri != null) {
                phase = GuidedPhase.CHECKING
                scope.launch { showPrimaryResult(connectFolder(preset, uri), uri) }
            }
        }
        if (!opened) {
            failureTitle = noPickerTitle
            phase = GuidedPhase.FAILED
        }
    }

    // A pick that finished while the activity was being recreated, already verified by the host.
    val latestHandled by rememberUpdatedState(onRecoveredFolderPickHandled)
    LaunchedEffect(recoveredFolderPick) {
        val recovered = recoveredFolderPick ?: return@LaunchedEffect
        val result = recovered.result
        when {
            recovered.presetId == preset.id -> {
                if (result == null) {
                    phase = GuidedPhase.CHECKING
                    return@LaunchedEffect
                }
                showPrimaryResult(result, recovered.uri)
                latestHandled()
            }
            group.subPresets.any { it.id == recovered.presetId } && result != null -> {
                subResults[recovered.presetId] = subResultText(result)
                latestHandled()
            }
        }
    }

    // Already connected (replay, or a folder added elsewhere): nothing to ask.
    val existingFolder = watchedFolders.firstOrNull { folder ->
        folder.isEnabled && MediaConnectionVerifier.evaluate(preset, folder.treeUri) is MediaConnectResult.Connected
    }
    val shownPhase = if (phase == GuidedPhase.PREVIEW && existingFolder != null) GuidedPhase.SUCCESS else phase
    val shownUri = connectedUri ?: existingFolder?.treeUri
    val shownCoverage = coverage ?: existingFolder?.let {
        (MediaConnectionVerifier.evaluate(preset, it.treeUri) as? MediaConnectResult.Connected)?.coverage
    }
    LaunchedEffect(shownPhase, shownUri) {
        if (shownPhase == GuidedPhase.SUCCESS && probe == null && shownUri != null) {
            probe = probeFolder(Uri.parse(shownUri))
        }
    }

    val coveredByWatched = watchedFolders.filter { it.isEnabled }
    val pendingSubPresets = group.subPresets
        .filterNot { it.id == preset.id }
        .filter { sub ->
            sub.id in subResults ||
                coveredByWatched.none { folder ->
                    val subCoverage = (MediaConnectionVerifier.evaluate(sub, folder.treeUri) as? MediaConnectResult.Connected)
                        ?.coverage
                    subCoverage == Coverage.EXACT || subCoverage == Coverage.PARENT
                }
        }

    val connectedLabel = if (shownCoverage == Coverage.SUBFOLDER) {
        stringResource(R.string.media_connected_only, folderLabel(shownUri))
    } else {
        "Connected"
    }

    GuidedSystemStep(
        stepLabel = "Back up media",
        title = "Back up ${group.appName} photos and videos",
        body = group.autoDownloadTip,
        previewCaption = "Android will open $breadcrumb. Tap \"Use this folder\", then \"Allow\".",
        preview = { FolderPickerPreview(breadcrumb) },
        primaryLabel = "Choose folder",
        secondaryLabel = "Do this later",
        phase = shownPhase,
        successContent = {
            SuccessProof(probe, connectedLabel)
            if (shownCoverage == Coverage.SUBFOLDER) {
                Text(
                    stringResource(R.string.media_pick_parent_hint, parentFolderName),
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.fillMaxWidth(),
                )
                TextButton(onClick = startPick) {
                    Text(stringResource(R.string.media_pick_parent_action, parentFolderName))
                }
            }
            pendingSubPresets.forEach { sub ->
                SubPresetRow(
                    title = sub.title,
                    result = subResults[sub.id],
                    onClick = {
                        val opened = pickFolderForStep(sub) { uri ->
                            if (uri != null) {
                                scope.launch { subResults[sub.id] = subResultText(connectFolder(sub, uri)) }
                            }
                        }
                        if (!opened) subResults[sub.id] = noPickerTitle
                    },
                )
            }
        },
        failureTitle = failureTitle,
        onPrimary = startPick,
        onSecondary = onDoThisLater,
        onContinue = onContinue,
    )
}

/** A check interrupted by recreation can't resume, so it comes back as Preview. */
private val RestorablePhaseSaver = Saver<GuidedPhase, String>(
    save = { (if (it == GuidedPhase.CHECKING) GuidedPhase.PREVIEW else it).name },
    restore = { GuidedPhase.valueOf(it) },
)

private fun wrongFolderText(result: MediaConnectResult.WrongFolder) =
    "That's ${result.pickedLabel} — we need ${result.expectedBreadcrumb}"

private fun subResultText(result: MediaConnectResult) = when (result) {
    is MediaConnectResult.Connected -> "Connected"
    is MediaConnectResult.WrongFolder -> wrongFolderText(result)
}

private fun folderLabel(treeUri: String?): String =
    treeUri?.let { SafFolderPathHelper.extractRelativePath(it) }
        ?.substringAfterLast('/')
        ?.takeIf { it.isNotBlank() }
        ?: "that folder"

@Composable
private fun SuccessProof(probe: MediaProbeResult?, connectedLabel: String) {
    val colors = MaterialTheme.colorScheme
    val centered = Modifier.fillMaxWidth()
    val count = probe?.takeUnless { it.readFailed }
    when {
        count == null -> Text(connectedLabel, textAlign = TextAlign.Center, modifier = centered)
        count.mediaCount == 0 -> Text(
            "$connectedLabel. New photos will show up here as they arrive.",
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = centered,
        )
        else -> {
            Text(connectedLabel, textAlign = TextAlign.Center, modifier = centered)
            val plus = if (count.countIsCapped) "+" else ""
            Text(
                "Found ${count.mediaCount}$plus photos and videos",
                color = colors.onSurfaceVariant,
                textAlign = TextAlign.Center,
                modifier = centered,
            )
            count.latestMediaUri?.let { latest ->
                AsyncImage(
                    model = latest,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.size(96.dp).clip(RoundedCornerShape(16.dp)),
                )
            }
        }
    }
}

@Composable
private fun SubPresetRow(title: String, result: String?, onClick: () -> Unit) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        color = MaterialTheme.colorScheme.surfaceContainer,
    ) {
        Row(
            modifier = Modifier.padding(start = 16.dp, end = 8.dp, top = 4.dp, bottom = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (result == null) {
                TextButton(onClick = onClick, modifier = Modifier.fillMaxWidth()) {
                    Text("Also back up $title")
                }
            } else {
                Column(Modifier.weight(1f).padding(vertical = 8.dp)) {
                    Text(title, style = MaterialTheme.typography.bodyMedium)
                    Text(
                        result,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodySmall,
                    )
                }
                if (result != "Connected") {
                    TextButton(onClick = onClick) { Text("Try again") }
                }
            }
        }
    }
}
