package com.zynkart.rewind.ui

import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.disguise.VaultTestApp
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** A pending external launch keeps a disguised session alive on stop, so it must not outlive a failed launch. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = VaultTestApp::class)
class ExternalScreenLaunchTest {
    private val vm = EchoVaultViewModel(ApplicationProvider.getApplicationContext())

    @Test fun pendingWhileTheScreenOpens() {
        var pendingDuringLaunch = false
        vm.openExternalScreen {
            pendingDuringLaunch = vm.isExternalLaunchPending()
            true
        }
        assertTrue(pendingDuringLaunch)
        assertTrue(vm.isExternalLaunchPending())
    }

    @Test fun clearedWhenNothingOpened() {
        vm.openExternalScreen { false }
        assertFalse(vm.isExternalLaunchPending())
    }
}
