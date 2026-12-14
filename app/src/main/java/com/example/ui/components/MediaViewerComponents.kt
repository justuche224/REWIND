package com.example.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.util.LruCache
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiCardElevated
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File

@Composable
fun ZoomableVaultImage(
    filePath: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var scale by remember(filePath) { mutableFloatStateOf(1f) }
    var offset by remember(filePath) { mutableStateOf(Offset.Zero) }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = nextScale
        offset = if (nextScale > 1f) {
            offset + panChange
        } else {
            Offset.Zero
        }
    }

    Box(
        modifier = modifier
            .pointerInput(filePath) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                        }
                    }
                )
            }
            .transformable(state = transformState),
        contentAlignment = Alignment.Center
    ) {
        AsyncImage(
            model = ImageRequest.Builder(context)
                .data(File(filePath))
                .crossfade(true)
                .build(),
            contentDescription = contentDescription,
            contentScale = ContentScale.Fit,
            modifier = Modifier
                .fillMaxSize()
                .graphicsLayer(
                    scaleX = scale,
                    scaleY = scale,
                    translationX = offset.x,
                    translationY = offset.y
                )
        )
    }
}

@Composable
fun FullscreenImageDialog(
    filePath: String,
    onDismiss: () -> Unit,
    onShare: () -> Unit,
    onOpenExternal: (() -> Unit)? = null
) {
    Dialog(
        onDismissRequest = onDismiss,
        properties = DialogProperties(usePlatformDefaultWidth = false, decorFitsSystemWindows = false)
    ) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color.Black.copy(alpha = 0.96f))
        ) {
            ZoomableVaultImage(
                filePath = filePath,
                contentDescription = "Full size vaulted image",
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding()
                    .padding(horizontal = 12.dp, vertical = 56.dp)
            )

            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .align(Alignment.TopCenter)
                    .statusBarsPadding()
                    .padding(horizontal = 16.dp, vertical = 12.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .clip(CircleShape)
                        .background(OneUiCardElevated.copy(alpha = 0.85f))
                ) {
                    Icon(Icons.Rounded.Close, contentDescription = "Close", tint = Color.White)
                }
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (onOpenExternal != null) {
                        IconButton(
                            onClick = onOpenExternal,
                            modifier = Modifier
                                .clip(CircleShape)
                                .background(OneUiCardElevated.copy(alpha = 0.85f))
                        ) {
                            Icon(
                                Icons.Rounded.OpenInNew,
                                contentDescription = "Open with external app",
                                tint = Color.White
                            )
                        }
                    }
                    IconButton(
                        onClick = onShare,
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiCardElevated.copy(alpha = 0.85f))
                    ) {
                        Icon(Icons.Rounded.Share, contentDescription = "Share image", tint = OneUiBlue)
                    }
                }
            }
        }
    }
}

private object VideoThumbnailCache {
    private val cache = LruCache<String, ImageBitmap>(40)
    fun get(path: String): ImageBitmap? = cache.get(path)
    fun put(path: String, bitmap: ImageBitmap) {
        cache.put(path, bitmap)
    }
}

@Composable
fun rememberVideoThumbnailBitmap(filePath: String): ImageBitmap? {
    val cached = remember(filePath) { VideoThumbnailCache.get(filePath) }
    if (cached != null) return cached

    val state by produceState<ImageBitmap?>(initialValue = null, key1 = filePath) {
        val loaded = withContext(Dispatchers.IO) {
            extractVideoThumbnail(filePath)?.asImageBitmap()
        }
        if (loaded != null) {
            VideoThumbnailCache.put(filePath, loaded)
        }
        value = loaded
    }
    return state
}

private fun extractVideoThumbnail(filePath: String): Bitmap? {
    val retriever = MediaMetadataRetriever()
    return try {
        retriever.setDataSource(filePath)
        retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
    } catch (_: Throwable) {
        null
    } finally {
        runCatching { retriever.release() }
    }
}

@Composable
fun VaultAudioPlayerCard(
    filePath: String,
    modifier: Modifier = Modifier
) {
    var isPlaying by remember(filePath) { mutableStateOf(false) }
    var isPrepared by remember(filePath) { mutableStateOf(false) }
    var hasError by remember(filePath) { mutableStateOf(false) }
    var durationMs by remember(filePath) { mutableStateOf(0) }
    var positionMs by remember(filePath) { mutableStateOf(0) }
    var playbackSpeed by remember(filePath) { mutableFloatStateOf(1f) }

    val player = remember(filePath) {
        runCatching {
            android.media.MediaPlayer().apply {
                setDataSource(filePath)
                prepare()
                durationMs = duration.coerceAtLeast(0)
                isPrepared = true
            }
        }.onFailure {
            hasError = true
        }.getOrNull()
    }

    androidx.compose.runtime.DisposableEffect(player) {
        player?.setOnCompletionListener {
            isPlaying = false
            positionMs = 0
            runCatching { it.seekTo(0) }
        }
        onDispose {
            runCatching {
                if (player?.isPlaying == true) player.stop()
                player?.release()
            }
        }
    }

    androidx.compose.runtime.LaunchedEffect(player, isPlaying) {
        while (isPlaying && player != null) {
            positionMs = runCatching { player.currentPosition }.getOrDefault(positionMs)
            kotlinx.coroutines.delay(150L)
        }
    }

    androidx.compose.material3.Surface(
        modifier = modifier.fillMaxWidth(),
        shape = androidx.compose.foundation.shape.RoundedCornerShape(22.dp),
        color = OneUiCardElevated,
        border = androidx.compose.foundation.BorderStroke(1.dp, com.example.ui.theme.OneUiDivider)
    ) {
        if (hasError || !isPrepared || player == null) {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(18.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                androidx.compose.material3.Text(
                    text = "Built-in player couldn't decode this audio format",
                    style = androidx.compose.material3.MaterialTheme.typography.bodySmall,
                    color = com.example.ui.theme.TextSecondary
                )
            }
        } else {
            androidx.compose.foundation.layout.Column(
                modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    IconButton(
                        onClick = {
                            runCatching {
                                if (isPlaying) {
                                    player.pause()
                                    isPlaying = false
                                } else {
                                    if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M) {
                                        runCatching {
                                            player.playbackParams = player.playbackParams.setSpeed(playbackSpeed)
                                        }
                                    }
                                    player.start()
                                    isPlaying = true
                                }
                            }
                        },
                        modifier = Modifier
                            .clip(CircleShape)
                            .background(OneUiBlue)
                    ) {
                        Icon(
                            imageVector = if (isPlaying) {
                                androidx.compose.material.icons.Icons.Rounded.Pause
                            } else {
                                androidx.compose.material.icons.Icons.Rounded.PlayArrow
                            },
                            contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                            tint = Color.Black
                        )
                    }

                    androidx.compose.foundation.layout.Column(modifier = Modifier.weight(1f)) {
                        androidx.compose.material3.Slider(
                            value = if (durationMs > 0) positionMs.toFloat().coerceIn(0f, durationMs.toFloat()) else 0f,
                            onValueChange = { target ->
                                positionMs = target.toInt()
                                runCatching { player.seekTo(positionMs) }
                            },
                            valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                            colors = androidx.compose.material3.SliderDefaults.colors(
                                thumbColor = OneUiBlue,
                                activeTrackColor = OneUiBlue,
                                inactiveTrackColor = com.example.ui.theme.OneUiOutline
                            )
                        )
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            androidx.compose.material3.Text(
                                text = formatAudioDuration(positionMs),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = com.example.ui.theme.TextSecondary
                            )
                            androidx.compose.material3.Text(
                                text = formatAudioDuration(durationMs),
                                style = androidx.compose.material3.MaterialTheme.typography.labelSmall,
                                color = com.example.ui.theme.TextTertiary
                            )
                        }
                    }

                    androidx.compose.material3.Surface(
                        onClick = {
                            playbackSpeed = when (playbackSpeed) {
                                1f -> 1.5f
                                1.5f -> 2f
                                else -> 1f
                            }
                            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.M && isPlaying) {
                                runCatching {
                                    player.playbackParams = player.playbackParams.setSpeed(playbackSpeed)
                                }
                            }
                        },
                        shape = androidx.compose.foundation.shape.RoundedCornerShape(50),
                        color = com.example.ui.theme.OneUiBlueContainer
                    ) {
                        androidx.compose.material3.Text(
                            text = if (playbackSpeed == 1.5f) "1.5x" else "${playbackSpeed.toInt()}x",
                            style = androidx.compose.material3.MaterialTheme.typography.labelMedium,
                            color = OneUiBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun formatAudioDuration(ms: Int): String {
    val totalSeconds = (ms / 1000).coerceAtLeast(0)
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return String.format(java.util.Locale.US, "%d:%02d", minutes, seconds)
}

