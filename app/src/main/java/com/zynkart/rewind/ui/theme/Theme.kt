package com.zynkart.rewind.ui.theme

import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.darkColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.unit.dp

private val EchoVaultDarkScheme = darkColorScheme(
    primary = OneUiBlue,
    onPrimary = OneUiOnBlue,
    primaryContainer = OneUiBlueContainer,
    onPrimaryContainer = OneUiBlueBright,
    secondary = MediaViolet,
    onSecondary = AmoledBlack,
    secondaryContainer = MediaContainer,
    onSecondaryContainer = TextPrimary,
    tertiary = LiveEmerald,
    onTertiary = AmoledBlack,
    tertiaryContainer = LiveContainer,
    onTertiaryContainer = LiveEmerald,
    background = AmoledBlack,
    onBackground = TextPrimary,
    surface = AmoledBlack,
    onSurface = TextPrimary,
    surfaceVariant = OneUiCardElevated,
    onSurfaceVariant = TextSecondary,
    surfaceContainerLowest = AmoledBlack,
    surfaceContainerLow = OneUiSurface,
    surfaceContainer = OneUiCard,
    surfaceContainerHigh = OneUiCardElevated,
    surfaceContainerHighest = OneUiCardHighest,
    outline = OneUiOutline,
    outlineVariant = OneUiDivider,
    error = DeletedCoral,
    onError = AmoledBlack,
    errorContainer = DeletedContainer,
    onErrorContainer = DeletedCoral
)

val EchoVaultShapes = Shapes(
    small = RoundedCornerShape(12.dp),
    medium = RoundedCornerShape(20.dp),
    large = RoundedCornerShape(26.dp),
    extraLarge = RoundedCornerShape(30.dp)
)

@Composable
fun EchoVaultTheme(
    content: @Composable () -> Unit
) {
    MaterialTheme(
        colorScheme = EchoVaultDarkScheme,
        typography = EchoVaultTypography,
        shapes = EchoVaultShapes,
        content = content
    )
}
