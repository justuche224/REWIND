package com.example.ui.components

import android.content.Context
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.drawable.BitmapDrawable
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
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Group
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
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
import com.example.data.prefs.VaultSettings
import com.example.ui.theme.DeletedContainer
import com.example.ui.theme.DeletedCoral
import com.example.ui.theme.EditedAmber
import com.example.ui.theme.EditedContainer
import com.example.ui.theme.LiveContainer
import com.example.ui.theme.LiveEmerald
import com.example.ui.theme.MediaViolet
import com.example.ui.theme.OneUiBlue
import com.example.ui.theme.OneUiBlueContainer
import com.example.ui.theme.OneUiCard
import com.example.ui.theme.OneUiDivider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import kotlin.math.abs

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
    showPulsingDot: Boolean = false
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(50),
        color = containerColor
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 9.dp, vertical = 4.dp),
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
    isConnected: Boolean
) {
    when {
        hasAccess && isConnected -> StatusPill(
            label = "Live",
            textColor = LiveEmerald,
            containerColor = LiveContainer,
            showPulsingDot = true
        )
        hasAccess -> StatusPill(
            label = "Standby",
            textColor = OneUiBlue,
            containerColor = OneUiBlueContainer
        )
        else -> StatusPill(
            label = "Access Off",
            textColor = DeletedCoral,
            containerColor = DeletedContainer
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
    val avatarFile = avatarPath?.let { File(it) }?.takeIf { it.exists() }
    val palette = listOf(
        OneUiBlue to OneUiBlueContainer,
        LiveEmerald to LiveContainer,
        MediaViolet to Color(0xFF221A3B),
        EditedAmber to EditedContainer,
        DeletedCoral to DeletedContainer
    )
    val (fg, bg) = palette[abs(title.hashCode()) % palette.size]

    Box(modifier = Modifier.size(size)) {
        if (avatarFile != null) {
            AsyncImage(
                model = ImageRequest.Builder(context)
                    .data(avatarFile)
                    .crossfade(true)
                    .build(),
                contentDescription = "$title avatar",
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, OneUiDivider, CircleShape)
            )
        } else {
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
                    val initials = title
                        .trim()
                        .split(Regex("\\s+"))
                        .take(2)
                        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
                        .joinToString("")
                        .ifBlank { "?" }
                    Text(
                        text = initials,
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = fg
                    )
                }
            }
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

@Composable
fun rememberAppIconBitmap(packageName: String): ImageBitmap? {
    val context = LocalContext.current
    val state by produceState<ImageBitmap?>(initialValue = null, key1 = packageName) {
        value = withContext(Dispatchers.IO) {
            loadAppIconBitmap(context, packageName)?.asImageBitmap()
        }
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

object VaultFormatters {
    private val timeFormat = SimpleDateFormat("HH:mm", Locale.getDefault())
    private val dayMonthFormat = SimpleDateFormat("MMM d", Locale.getDefault())
    private val fullDateTimeFormat = SimpleDateFormat("MMM d, HH:mm", Locale.getDefault())

    fun formatConversationTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        val now = Calendar.getInstance()
        val then = Calendar.getInstance().apply { timeInMillis = timestampMs }
        return if (
            now.get(Calendar.YEAR) == then.get(Calendar.YEAR) &&
            now.get(Calendar.DAY_OF_YEAR) == then.get(Calendar.DAY_OF_YEAR)
        ) {
            timeFormat.format(Date(timestampMs))
        } else {
            dayMonthFormat.format(Date(timestampMs))
        }
    }

    fun formatMessageClock(timestampMs: Long): String {
        if (timestampMs <= 0L) return ""
        return timeFormat.format(Date(timestampMs))
    }

    fun formatFullDateTime(timestampMs: Long): String {
        if (timestampMs <= 0L) return "Never"
        return fullDateTimeFormat.format(Date(timestampMs))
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
