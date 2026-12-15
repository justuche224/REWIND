package com.zynkart.rewind.ui.theme

import android.app.Application
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = Application::class)
class RewindThemeTest {
    @get:Rule
    val composeRule = createComposeRule()

    @Test
    fun darkSchemeIsTrueBlackWithAquaPrimary() {
        assertEquals(Color(0xFF4FD8D0), RewindDarkColorScheme.primary)
        assertEquals(Color(0xFF00302D), RewindDarkColorScheme.onPrimary)
        assertEquals(Color(0xFF000000), RewindDarkColorScheme.background)
        assertEquals(Color(0xFF000000), RewindDarkColorScheme.surface)
    }

    @Test
    fun statusColorsAreFixed() {
        assertEquals(Color(0xFFFF6B7A), DefaultStatusColors.deleted)
        assertEquals(Color(0xFF2F1218), DefaultStatusColors.deletedContainer)
        assertEquals(Color(0xFFFFB74D), DefaultStatusColors.edited)
        assertEquals(Color(0xFF2E210D), DefaultStatusColors.editedContainer)
        assertEquals(Color(0xFFB39DFF), DefaultStatusColors.media)
        assertEquals(Color(0xFF221A3B), DefaultStatusColors.mediaContainer)
        assertEquals(Color(0xFF4ADE80), DefaultStatusColors.live)
        assertEquals(Color(0xFF102A1B), DefaultStatusColors.liveContainer)
    }

    @Test
    fun legacyAccentRepointedToAqua() = assertEquals(Color(0xFF4FD8D0), OneUiBlue)

    @Test
    fun dynamicColorDoesNotChangeStatusColors() {
        var status: StatusColors? = null
        composeRule.setContent {
            RewindTheme(useDynamicColor = true) {
                status = RewindTheme.status
            }
        }
        composeRule.runOnIdle {
            assertEquals(DefaultStatusColors, status)
        }
    }
}
