package com.zynkart.rewind.puzzles

import android.content.ComponentName
import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.R
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class PuzzlesActivityManifestTest {
    /** Started by class (alert tap, redirect, turn-on), the game must not fall back to the app's icon. */
    @Test fun puzzlesActivityHasItsOwnIcon() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val info = ctx.packageManager.getActivityInfo(ComponentName(ctx, PuzzlesActivity::class.java), 0)
        assertEquals(R.mipmap.ic_puzzles, info.icon)
        assertEquals(R.mipmap.ic_puzzles, info.iconResource)
    }
}
