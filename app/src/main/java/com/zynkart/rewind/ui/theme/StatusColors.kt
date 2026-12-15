package com.zynkart.rewind.ui.theme

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.ReadOnlyComposable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

@Immutable
data class StatusColors(
    val deleted: Color,
    val deletedContainer: Color,
    val edited: Color,
    val editedContainer: Color,
    val media: Color,
    val mediaContainer: Color,
    val live: Color,
    val liveContainer: Color,
)

val DefaultStatusColors = StatusColors(
    deleted = DeletedCoral,
    deletedContainer = DeletedContainer,
    edited = EditedAmber,
    editedContainer = EditedContainer,
    media = MediaViolet,
    mediaContainer = MediaContainer,
    live = LiveEmerald,
    liveContainer = LiveContainer,
)

val LocalStatusColors: ProvidableCompositionLocal<StatusColors> =
    staticCompositionLocalOf { DefaultStatusColors }

object RewindTheme {
    val status: StatusColors
        @Composable
        @ReadOnlyComposable
        get() = LocalStatusColors.current
}
