package com.zynkart.rewind.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
import android.text.format.DateFormat
import android.util.LruCache
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import com.zynkart.rewind.data.prefs.VaultSettings
import com.zynkart.rewind.ui.theme.DeletedContainer
import com.zynkart.rewind.ui.theme.DeletedCoral
import com.zynkart.rewind.ui.theme.EditedAmber
import com.zynkart.rewind.ui.theme.EditedContainer
import com.zynkart.rewind.ui.theme.LiveContainer
import com.zynkart.rewind.ui.theme.LiveEmerald
import com.zynkart.rewind.ui.theme.MediaViolet
import com.zynkart.rewind.ui.theme.OneUiBlue
import com.zynkart.rewind.ui.theme.OneUiBlueContainer
import com.zynkart.rewind.ui.theme.OneUiCard
import com.zynkart.rewind.ui.theme.OneUiDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

@Composable
fun OneUiGroupCard(
    modifier: Modifier = Modifier,
    containerColor: Color = OneUiCard,
    content: @Composable ColumnScope.() -> Unit
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(26.dp),
        color = containerColor,
        border = BorderStroke(1.dp, OneUiDivider)
    ) {
        Column(modifier = Modifier.fillMaxWidth(), content = content)
    }
}

/**
 * Virtualization-friendly row container that recreates the Samsung One UI grouped card aesthetic
 * inside top-level LazyColumn itemsIndexed blocks.
 */
@Composable
fun OneUiGroupedListItem(
    index: Int,
    totalCount: Int,
    modifier: Modifier = Modifier,
    containerColor: Color = OneUiCard,
    dividerStartPadding: Dp = 16.dp,
    content: @Composable ColumnScope.() -> Unit
) {
    val isFirst = index == 0
    val isLast = index == totalCount - 1
    val shape = RoundedCornerShape(
        topStart = if (isFirst) 26.dp else 0.dp,
        topEnd = if (isFirst) 26.dp else 0.dp,
        bottomStart = if (isLast) 26.dp else 0.dp,
        bottomEnd = if (isLast) 26.dp else 0.dp
    )

    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = shape,
        color = containerColor
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            content()
            if (!isLast) {
                HorizontalDivider(
                    modifier = Modifier.padding(start = dividerStartPadding, end = 16.dp),
                    color = OneUiDivider,
                    thickness = 1.dp
                )
            }
        }
    }
}

@Composable
fun SectionLabel(
    text: String,
    modifier: Modifier = Modifier
) {
    Text(
        text = text.uppercase(Locale.getDefault()),
        style = MaterialTheme.typography.labelMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        modifier = modifier.padding(start = 16.dp, top = 16.dp, bottom = 8.dp)
    )
}

@Composable
fun StatusPill(
    label: String,
    textColor: Color,
    containerColor: Color,
    modifier: Modifier = Modifier,
    showPulsingDot: Boolean = false,
    onClick: (() -> Unit)? = null
) {
    if (onClick != null) {
        Surface(
            onClick = onClick,
            modifier = modifier,
            shape = RoundedCornerShape(50),
            color = containerColor
        ) {
            StatusPillContent(
                label = label,
                textColor = textColor,
                showPulsingDot = showPulsingDot
            )
        }
    } else {
        Surface(
            modifier = modifier,
            shape = RoundedCornerShape(50),
            color = containerColor
        ) {
            StatusPillContent(
                label = label,
                textColor = textColor,
                showPulsingDot = showPulsingDot
            )
        }
    }
}

@Composable
private fun StatusPillContent(
    label: String,
    textColor: Color,
    showPulsingDot: Boolean
) {
    Row(
        modifier = Modifier.padding(horizontal = 10.dp, vertical = 5.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(5.dp)
    ) {
        if (showPulsingDot) {
            val transition = rememberInfiniteTransition(label = "live_dot")
            val dotAlpha by transition.animateFloat(
                initialValue = 0.35f,
                targetValue = 1f,
                animationSpec = infiniteRepeatable(
                    animation = tween(900),
                    repeatMode = RepeatMode.Reverse
                ),
                label = "dot_alpha"
            )
            Box(
                modifier = Modifier
                    .size(7.dp)
                    .alpha(dotAlpha)
                    .clip(CircleShape)
                    .background(textColor)
            )
        }
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun DeletedPill(count: Int? = null) {
    val label = if (count != null && count > 1) "$count deleted" else "Deleted"
    StatusPill(label = label, textColor = DeletedCoral, containerColor = DeletedContainer)
}

@Composable
fun EditedPill(count: Int? = null) {
    val label = if (count != null && count > 1) "$count edited" else "Edited"
    StatusPill(label = label, textColor = EditedAmber, containerColor = EditedContainer)
}

@Composable
fun ListenerStatusPill(
    hasAccess: Boolean,
    isConnected: Boolean,
    onClick: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    when {
        hasAccess && isConnected -> StatusPill(
            label = "Live",
            textColor = LiveEmerald,
            containerColor = LiveContainer,
            showPulsingDot = true,
            onClick = onClick,
            modifier = modifier
        )
        hasAccess -> StatusPill(
            label = "Standby",
            textColor = OneUiBlue,
            containerColor = OneUiBlueContainer,
            onClick = onClick,
            modifier = modifier
        )
        else -> StatusPill(
            label = "Paused",
            textColor = DeletedCoral,
            containerColor = DeletedContainer,
            onClick = onClick,
            modifier = modifier
        )
    }
}

@Composable
fun VaultAvatar(
    title: String,
    avatarPath: String?,
    isGroup: Boolean,
    size: Dp = 48.dp,
    packageNameForBadge: String? = null
) {
    val context = LocalContext.current
    val palette = remember {
        listOf(
            OneUiBlue to OneUiBlueContainer,
            LiveEmerald to LiveContainer,
            MediaViolet to Color(0xFF221A3B),
            EditedAmber to EditedContainer,
            DeletedCoral to DeletedContainer
        )
    }
    // Safe modulo: never throws IndexOutOfBoundsException even if hashCode() == Int.MIN_VALUE
    val paletteIndex = Math.floorMod(title.hashCode(), palette.size)
    val (fg, bg) = palette[paletteIndex]

    var imageLoadFailed by remember(avatarPath) { mutableStateOf(false) }

    Box(modifier = Modifier.size(size)) {
        // Fallback initials/group avatar stays underneath; Coil loads file off main thread without File.exists()
        Box(
            modifier = Modifier
                .size(size)
                .clip(CircleShape)
                .background(bg)
                .border(1.dp, fg.copy(alpha = 0.25f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            if (isGroup) {
                Icon(
                    imageVector = Icons.Rounded.Group,
                    contentDescription = "Group conversation",
                    tint = fg,
                    modifier = Modifier.size(size * 0.48f)
                )
            } else {
                val initials = remember(title) {
                    title
                        .trim()
                        .split(Regex("\\s+"))
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifBlank { "?" }
                }
                Text(
                    text = initials,
                    style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                    color = fg
                )
            }
        }

        if (!avatarPath.isNullOrBlank() && !imageLoadFailed) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(File(avatarPath))
                    .crossfade(true)
                    .build(),
                contentDescription = "$title avatar",
                contentScale = ContentScale.Crop,
                onError = { imageLoadFailed = true },
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, OneUiDivider, CircleShape)
            )
        }

        if (packageNameForBadge != null) {
            val badgeIcon = rememberAppIconBitmap(packageNameForBadge)
            if (badgeIcon != null) {
                Box(
                    modifier = Modifier
                        .align(Alignment.BottomEnd)
                        .size(18.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.background)
                        .padding(1.5.dp)
                ) {
                    Image(
                        bitmap = badgeIcon,
                        contentDescription = null,
                        modifier = Modifier
                            .size(15.dp)
                            .clip(CircleShape)
                    )
                }
            }
        }
    }
}

@Composable
fun AppIconImage(
    packageName: String,
    appLabel: String,
    size: Dp = 40.dp
) {
    val iconBitmap = rememberAppIconBitmap(packageName)
    if (iconBitmap != null) {
        Image(
            bitmap = iconBitmap,
            contentDescription = "$appLabel icon",
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
        )
    } else {
        Box(
            modifier = Modifier
                .size(size)
                .clip(RoundedCornerShape(12.dp))
                .background(OneUiBlueContainer),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Rounded.Apps,
                contentDescription = "$appLabel icon",
                tint = OneUiBlue,
                modifier = Modifier.size(size * 0.55f)
            )
        }
    }
}

private object AppIconMemoryCache {
    private val cache = LruCache<String, ImageBitmap>(150)

    fun get(packageName: String): ImageBitmap? = cache.get(packageName)

    fun put(packageName: String, bitmap: ImageBitmap) {
        cache.put(packageName, bitmap)
    }
}

@Composable
fun rememberAppIconBitmap(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    val cached = remember(packageName) { AppIconMemoryCache.get(packageName) }
    if (cached != null) return cached

    val state by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        val loaded = withContext(Dispatchers.IO) {
            loadAppIconBitmap(context, packageName)?.asImageBitmap()
        }
        if (loaded != null) {
            AppIconMemoryCache.put(packageName, loaded)
        }
        value = loaded
    }
    return state
}

private fun loadAppIconBitmap(context: Context, packageName: String): Bitmap? {
    return runCatching {
        val drawable = context.packageManager.getApplicationIcon(packageName)
        if (drawable is BitmapDrawable && drawable.bitmap != null) {
            drawable.bitmap
        } else {
            val bmp = Bitmap.createBitmap(96, 96, Bitmap.Config.ARGB_8888)
            val canvas = Canvas(bmp)
            drawable.setBounds(0, 0, canvas.width, canvas.height)
            drawable.draw(canvas)
            bmp
        }
    }.getOrNull()
}

@Composable
fun rememberIs24HourFormat(): Boolean {
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current
    var is24Hour by remember(context) { mutableStateOf(DateFormat.is24HourFormat(context)) }
    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                is24Hour = DateFormat.is24HourFormat(context)
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }
    return is24Hour
}

object VaultFormatters {
    private val formatterCache = object : ThreadLocal<MutableMap<String, SimpleDateFormat>>() {
        override fun initialValue(): MutableMap<String, SimpleDateFormat> = HashMap()
    }

    private fun formatWithPattern(pattern: String, timestampMs: Long): String {
        val locale = Locale.getDefault()
        val tz = TimeZone.getDefault()
        val key = "$pattern|${locale.toLanguageTag()}|${tz.id}"
        val map = formatterCache.get()!!
        val formatter = map.getOrPut(key) {
            SimpleDateFormat(pattern, locale).apply { timeZone = tz }
        }
        return formatter.format(Date(timestampMs))
    }

    fun formatConversationTime(timestampMs: Long, is24Hour: Boolean = true): String {
        if (timestampMs <= 0L) return ""
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return if (
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            formatMessageClock(timestampMs, is24Hour)
        } else {
            formatWithPattern("MMM d", timestampMs)
        }
    }

    fun formatMessageClock(timestampMs: Long, is24Hour: Boolean = true): String {
        if (timestampMs <= 0L) return ""
        return formatWithPattern(if (is24Hour) "HH:mm" else "h:mm a", timestampMs)
    }

    fun formatFullDateTime(timestampMs: Long, is24Hour: Boolean = true): String {
        if (timestampMs <= 0L) return "Never"
        return formatWithPattern(if (is24Hour) "MMM d, HH:mm" else "MMM d, h:mm a", timestampMs)
    }

    fun dayBucketKey(timestampMs: Long): Int {
        val cal = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return cal.get(Calendar.YEAR) * 1000 + cal.get(Calendar.DAY_OF_YEAR)
    }

    fun formatDateDivider(timestampMs: Long, nowMs: Long = System.currentTimeMillis()): String {
        if (timestampMs <= 0L) return ""
        val now = Calendar.getInstance().apply { timeInMillis = nowMs }
        val then = Calendar.getInstance().apply { timeInMillis = timestampMs }

        val sameYear = now.get(Calendar.YEAR) == then.get(Calendar.YEAR)
        if (sameYear && now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)) {
            return "Today"
        }

        val yesterday = (now.clone() as Calendar).apply { add(Calendar.DAY_OF_YEAR, -1) }
        if (
            yesterday.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            yesterday.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            return "Yesterday"
        }

        return if (sameYear) {
            formatWithPattern("EEE, MMM d", timestampMs)
        } else {
            formatWithPattern("MMM d, yyyy", timestampMs)
        }
    }

    fun formatBytes(bytes: Long): String {
        if (bytes < 1024L) return "$bytes B"
        val kb = bytes / 1024.0
        if (kb < 1024.0) return String.format(Locale.getDefault(), "%.1f KB", kb)
        val mb = kb / 1024.0
        if (mb < 1024.0) return String.format(Locale.getDefault(), "%.1f MB", mb)
        val gb = mb / 1024.0
        return String.format(Locale.getDefault(), "%.2f GB", gb)
    }

    fun formatRetention(days: Int): String = when (days) {
        VaultSettings.RETENTION_FOREVER -> "Forever"
        7 -> "7 days"
        30 -> "30 days"
        90 -> "90 days"
        365 -> "1 year"
        else -> "$days days"
    }

    fun formatLockTimeout(seconds: Int): String = when (seconds) {
        0 -> "Immediate"
        60 -> "1 minute"
        300 -> "5 minutes"
        else -> "${seconds}s"
    }
}
