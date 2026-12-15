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
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.screens.onboarding.flow.Coverage
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectionVerifier
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaProbeResult
import com.zynkart.rewind.ui.screens.onboarding.guided.FolderPickerPreview
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedPhase
import com.zynkart.rewind.ui.screens.onboarding.guided.GuidedSystemStep
import kotlinx.coroutines.launch

@Composable
fun ConnectMediaStep(
    appKey: String,
    watchedFolders: List<WatchedFolderEntity>,
    pickFolderForStep: (PopularFolderPreset, onResult: (Uri?) -> Unit) -> Unit,
    connectFolder: suspend (PopularFolderPreset, Uri) -> MediaConnectResult,
    probeFolder: suspend (Uri) -> MediaProbeResult,
    onContinue: () -> Unit,
    onDoThisLater: () -> Unit,
) {
    val group = SocialMediaFolderCatalog.POPULAR_APPS.firstOrNull { it.appKey == appKey }
    if (group == null) {
        // Unknown app key: nothing to connect, don't strand the user.
        LaunchedEffect(Unit) { onDoThisLater() }
        return
    }
    val preset = group.primaryPreset
    val breadcrumb = preset.displayBreadcrumb()
    val scope = rememberCoroutineScope()

    var phase by remember { mutableStateOf(GuidedPhase.PREVIEW) }
    var failureTitle by remember { mutableStateOf("") }
    var probe by remember { mutableStateOf<MediaProbeResult?>(null) }
    // Inline result line per sub-preset id, kept after connecting so the row doesn't vanish.
    val subResults = remember { mutableStateMapOf<String, String>() }

    val startPick = {
        pickFolderForStep(preset) { uri ->
            if (uri != null) {
                phase = GuidedPhase.CHECKING
                scope.launch {
                    when (val result = connectFolder(preset, uri)) {
                        is MediaConnectResult.Connected -> {
                            probe = probeFolder(uri)
                            phase = GuidedPhase.SUCCESS
                        }
                        is MediaConnectResult.WrongFolder -> {
                            failureTitle = "That's ${result.pickedLabel} — we need ${result.expectedBreadcrumb}"
                            phase = GuidedPhase.FAILED
                        }
                    }
                }
            }
        }
    }

    val coveredByWatched = watchedFolders.filter { it.isEnabled }
    val pendingSubPresets = group.subPresets
        .filterNot { it.id == preset.id }
        .filter { sub ->
            sub.id in subResults ||
                coveredByWatched.none { folder ->
                    val coverage = (MediaConnectionVerifier.evaluate(sub, folder.treeUri) as? MediaConnectResult.Connected)
                        ?.coverage
                    coverage == Coverage.EXACT || coverage == Coverage.PARENT
                }
        }

    GuidedSystemStep(
        stepLabel = "Back up media",
        title = "Back up ${group.appName} photos and videos",
        body = group.autoDownloadTip,
        previewCaption = "Android will open $breadcrumb. Tap \"Use this folder\", then \"Allow\".",
        preview = { FolderPickerPreview(breadcrumb) },
        primaryLabel = "Choose folder",
        secondaryLabel = "Do this later",
        phase = phase,
        successContent = {
            SuccessProof(probe)
            pendingSubPresets.forEach { sub ->
                SubPresetRow(
                    title = sub.title,
                    result = subResults[sub.id],
                    onClick = {
                        pickFolderForStep(sub) { uri ->
                            if (uri != null) {
                                scope.launch {
                                    subResults[sub.id] = when (val r = connectFolder(sub, uri)) {
                                        is MediaConnectResult.Connected -> "Connected"
                                        is MediaConnectResult.WrongFolder ->
                                            "That's ${r.pickedLabel} — we need ${r.expectedBreadcrumb}"
                                    }
                                }
                            }
                        }
                    },
                )
            }
        },
        failureTitle = failureTitle,
        onPrimary = { startPick() },
        onSecondary = onDoThisLater,
        onContinue = onContinue,
    )
}

@Composable
private fun SuccessProof(probe: MediaProbeResult?) {
    val colors = MaterialTheme.colorScheme
    val centered = Modifier.fillMaxWidth()
    val count = probe?.takeUnless { it.readFailed }
    when {
        count == null -> Text("Connected", textAlign = TextAlign.Center, modifier = centered)
        count.mediaCount == 0 -> Text(
            "Connected. New photos will show up here as they arrive.",
            color = colors.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = centered,
        )
        else -> {
            Text("Connected", textAlign = TextAlign.Center, modifier = centered)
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
