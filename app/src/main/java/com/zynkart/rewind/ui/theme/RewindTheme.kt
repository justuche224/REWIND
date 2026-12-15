package com.zynkart.rewind.ui.theme

import android.os.Build
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialExpressiveTheme
import androidx.compose.material3.MotionScheme
import androidx.compose.material3.Shapes
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp

/**
 * Actions are pills ([androidx.compose.foundation.shape.CircleShape]), cards use 24.dp,
 * list items and inputs use 16.dp, and chips use 8.dp.
 */
private val RewindShapes = Shapes(
    extraSmall = RoundedCornerShape(16.dp),
    small = RoundedCornerShape(8.dp),
    medium = RoundedCornerShape(24.dp),
    large = RoundedCornerShape(16.dp),
)

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
fun RewindTheme(
    useDynamicColor: Boolean = false,
    forceDark: Boolean = true,
    content: @Composable () -> Unit,
) {
    val colorScheme = when {
        useDynamicColor && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S -> {
            val context = LocalContext.current
            if (forceDark) {
                dynamicDarkColorScheme(context).copy(background = AmoledBlack, surface = AmoledBlack)
            } else {
                dynamicLightColorScheme(context)
            }
        }
        forceDark -> RewindDarkColorScheme
        else -> RewindLightColorScheme
    }

    CompositionLocalProvider(LocalStatusColors provides DefaultStatusColors) {
        MaterialExpressiveTheme(
            colorScheme = colorScheme,
            motionScheme = MotionScheme.expressive(),
            shapes = RewindShapes,
            typography = EchoVaultTypography,
            content = content,
        )
    }
}
