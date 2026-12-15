package com.zynkart.rewind.ui.components

import android.graphics.Bitmap
import android.media.MediaMetadataRetriever
import android.media.MediaPlayer
import android.os.Build
import android.util.LruCache
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.rememberTransformableState
import androidx.compose.foundation.gestures.transformable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.BrokenImage
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.OpenInNew
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material.icons.rounded.PlayArrow
import androidx.compose.material.icons.rounded.Share
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.SliderDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCardElevated
import com.zynkart.rewind.ui.theme.OneUiDivider
import com.zynkart.rewind.ui.theme.OneUiOutline
import com.zynkart.rewind.ui.theme.TextSecondary
import com.zynkart.rewind.ui.theme.TextTertiary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.withContext
import java.io.File
import java.util.Locale
import kotlin.math.max
import kotlin.math.roundToInt

@Composable
fun ZoomableVaultImage(
    filePath: String,
    contentDescription: String,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var scale by remember(filePath) { mutableFloatStateOf(1f) }
    var offset by remember(filePath) { mutableStateOf(Offset.Zero) }
    var containerSize by remember { mutableStateOf(IntSize.Zero) }
    var imageLoadFailed by remember(filePath) { mutableStateOf(false) }

    fun clampOffset(raw: Offset, currentScale: Float): Offset {
        if (currentScale <= 1f || containerSize == IntSize.Zero) return Offset.Zero
        val maxX = ((containerSize.width * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
        val maxY = ((containerSize.height * (currentScale - 1f)) / 2f).coerceAtLeast(0f)
        return Offset(
            x = raw.x.coerceIn(-maxX, maxX),
            y = raw.y.coerceIn(-maxY, maxY)
        )
    }

    val transformState = rememberTransformableState { zoomChange, panChange, _ ->
        val nextScale = (scale * zoomChange).coerceIn(1f, 4f)
        scale = nextScale
        offset = if (nextScale > 1f) {
            clampOffset(offset + panChange, nextScale)
        } else {
            Offset.Zero
        }
    }

    Box(
        modifier = modifier
            .onSizeChanged { containerSize = it }
            .pointerInput(filePath) {
                detectTapGestures(
                    onDoubleTap = {
                        if (scale > 1.05f) {
                            scale = 1f
                            offset = Offset.Zero
                        } else {
                            scale = 2.5f
                            offset = clampOffset(offset, 2.5f)
                        }
                    }
                )
            }
            .transformable(state = transformState),
        contentAlignment = Alignment.Center
    ) {
        if (imageLoadFailed) {
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
                modifier = Modifier.padding(24.dp)
            ) {
                Icon(
                    imageVector = Icons.Rounded.BrokenImage,
                    contentDescription = null,
                    tint = TextTertiary,
                    modifier = Modifier.size(48.dp)
                )
                Spacer(Modifier.height(10.dp))
                Text(
                    text = "Image file is no longer available",
                    style = MaterialTheme.typography.bodyMedium,
                    color = TextSecondary
                )
            }
        } else {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(filePath))
                    .crossfade(true)
                    .build(),
                contentDescription = contentDescription,
                contentScale = ContentScale.Fit,
                onError = { imageLoadFailed = true },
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
    // Byte-bounded cache (12 MB) so scrolling video-heavy folders never causes OOM
    private const val MAX_CACHE_KB = 12 * 1024
    private val cache = object : LruCache<String, ImageBitmap>(MAX_CACHE_KB) {
        override fun sizeOf(key: String, value: ImageBitmap): Int {
            return ((value.width.toLong() * value.height.toLong() * 4L) / 1024L)
                .coerceAtLeast(1L)
                .toInt()
        }
    }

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
        val maxDim = 512
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O_MR1) {
            retriever.getScaledFrameAtTime(
                0L,
                MediaMetadataRetriever.OPTION_CLOSEST_SYNC,
                maxDim,
                maxDim
            )
        } else {
            val raw = retriever.getFrameAtTime(0L, MediaMetadataRetriever.OPTION_CLOSEST_SYNC)
                ?: return null
            val largest = max(raw.width, raw.height)
            if (largest <= maxDim) {
                raw
            } else {
                val scale = maxDim.toFloat() / largest.toFloat()
                val scaled = Bitmap.createScaledBitmap(
                    raw,
                    (raw.width * scale).roundToInt().coerceAtLeast(1),
                    (raw.height * scale).roundToInt().coerceAtLeast(1),
                    true
                )
                if (scaled !== raw) raw.recycle()
                scaled
            }
        }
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
    val lifecycleOwner = LocalLifecycleOwner.current
    var mediaPlayer by remember(filePath) { mutableStateOf<MediaPlayer?>(null) }
    var isPlaying by remember(filePath) { mutableStateOf(false) }
    var isPrepared by remember(filePath) { mutableStateOf(false) }
    var hasError by remember(filePath) { mutableStateOf(false) }
    var durationMs by remember(filePath) { mutableIntStateOf(0) }
    var positionMs by remember(filePath) { mutableIntStateOf(0) }
    var isSeeking by remember(filePath) { mutableStateOf(false) }
    var playbackSpeed by remember(filePath) { mutableFloatStateOf(1f) }

    // Async preparation off main thread + guaranteed release on error or disposal
    DisposableEffect(filePath) {
        var disposed = false
        val mp = MediaPlayer()
        val started = runCatching {
            mp.setOnPreparedListener { ready ->
                if (disposed) return@setOnPreparedListener
                durationMs = ready.duration.coerceAtLeast(0)
                isPrepared = true
            }
            mp.setOnCompletionListener { finished ->
                if (disposed) return@setOnCompletionListener
                isPlaying = false
                positionMs = 0
                runCatching { finished.seekTo(0) }
            }
            mp.setOnErrorListener { _, _, _ ->
                if (!disposed) {
                    isPlaying = false
                    isPrepared = false
                    hasError = true
                }
                true
            }
            mp.setDataSource(filePath)
            mp.prepareAsync()
            true
        }.getOrElse {
            runCatching { mp.release() }
            hasError = true
            false
        }
        if (started) {
            mediaPlayer = mp
        }

        onDispose {
            disposed = true
            mediaPlayer = null
            runCatching {
                if (mp.isPlaying) mp.stop()
            }
            runCatching { mp.release() }
        }
    }

    // Pause audio gracefully when app goes to background
    DisposableEffect(lifecycleOwner, mediaPlayer) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_STOP) {
                val mp = mediaPlayer
                if (mp != null && isPlaying) {
                    runCatching { mp.pause() }
                    isPlaying = false
                }
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose {
            lifecycleOwner.lifecycle.removeObserver(observer)
        }
    }

    LaunchedEffect(mediaPlayer, isPlaying, isSeeking) {
        val mp = mediaPlayer
        while (isPlaying && mp != null && !isSeeking) {
            positionMs = runCatching { mp.currentPosition }.getOrDefault(positionMs)
            delay(150L)
        }
    }

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = OneUiCardElevated,
        border = BorderStroke(1.dp, OneUiDivider)
    ) {
        when {
            hasError -> {
                Column(
                    modifier = Modifier.padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Text(
                        text = "Built-in player couldn't decode this audio format",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            !isPrepared || mediaPlayer == null -> {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(horizontal = 18.dp, vertical = 18.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Center
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(18.dp),
                        strokeWidth = 2.dp,
                        color = OneUiBlue
                    )
                    Spacer(Modifier.size(10.dp))
                    Text(
                        text = "Loading audio…",
                        style = MaterialTheme.typography.bodySmall,
                        color = TextSecondary
                    )
                }
            }

            else -> {
                val player = mediaPlayer!!
                Column(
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
                                        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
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
                                imageVector = if (isPlaying) Icons.Rounded.Pause else Icons.Rounded.PlayArrow,
                                contentDescription = if (isPlaying) "Pause voice note" else "Play voice note",
                                tint = Color.Black
                            )
                        }

                        Column(modifier = Modifier.weight(1f)) {
                            Slider(
                                value = if (durationMs > 0) {
                                    positionMs.toFloat().coerceIn(0f, durationMs.toFloat())
                                } else {
                                    0f
                                },
                                onValueChange = { target ->
                                    isSeeking = true
                                    positionMs = target.toInt()
                                },
                                onValueChangeFinished = {
                                    runCatching { player.seekTo(positionMs) }
                                    isSeeking = false
                                },
                                valueRange = 0f..durationMs.coerceAtLeast(1).toFloat(),
                                colors = SliderDefaults.colors(
                                    thumbColor = OneUiBlue,
                                    activeTrackColor = OneUiBlue,
                                    inactiveTrackColor = OneUiOutline
                                )
                            )
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = formatAudioDuration(positionMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextSecondary
                                )
                                Text(
                                    text = formatAudioDuration(durationMs),
                                    style = MaterialTheme.typography.labelSmall,
                                    color = TextTertiary
                                )
                            }
                        }

                        Surface(
                            onClick = {
                                playbackSpeed = when (playbackSpeed) {
                                    1f -> 1.5f
                                    1.5f -> 2f
                                    else -> 1f
                                }
                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M && isPlaying) {
                                    runCatching {
                                        player.playbackParams = player.playbackParams.setSpeed(playbackSpeed)
                                    }
                                }
                            },
                            shape = RoundedCornerShape(50),
                            color = OneUiBlueContainer
                        ) {
                            Text(
                                text = if (playbackSpeed == 1.5f) "1.5x" else "${playbackSpeed.toInt()}x",
                                style = MaterialTheme.typography.labelMedium,
                                color = OneUiBlue,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp)
                            )
                        }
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
    return String.format(Locale.US, "%d:%02d", minutes, seconds)
}

