package com.zynkart.rewind.onboarding

import android.net.Uri
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.screens.onboarding.flow.Coverage
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickOrigin
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickRoute
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderPickRouting
import com.zynkart.rewind.ui.screens.onboarding.flow.FolderStepConnector
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.PendingFolderPick
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class FolderPickRoutingTest {
    private val whatsApp = SocialMediaFolderCatalog.POPULAR_APPS.single { it.appKey == "whatsapp" }
    private val downloads = tree("Download")
    private val whatsAppMedia = tree("Android/media/com.whatsapp/WhatsApp/Media")

    @Test fun pendingPickWithLostCallbackIsVerifiedNotAddedBlindly() {
        val pending = PendingFolderPick(FolderPickOrigin.ONBOARDING, whatsApp.primaryPreset.id)
        val route = FolderPickRouting.route(Uri.parse(downloads), liveCallback = null, pending = pending)
        assertEquals(FolderPickRoute.Verify(whatsApp.primaryPreset, FolderPickOrigin.ONBOARDING), route)
    }

    @Test fun overlayOriginSurvivesEncoding() {
        val pending = PendingFolderPick(FolderPickOrigin.OVERLAY, "wa_images")
        assertEquals(pending, PendingFolderPick.decode(pending.encode()))
        assertEquals(null, PendingFolderPick.decode(null))
        assertEquals(null, PendingFolderPick.decode("garbage"))
    }

    @Test fun liveCallbackWins() {
        val callback: (Uri?) -> Unit = {}
        val pending = PendingFolderPick(FolderPickOrigin.ONBOARDING, whatsApp.primaryPreset.id)
        val route = FolderPickRouting.route(Uri.parse(downloads), callback, pending)
        assertTrue(route is FolderPickRoute.Live)
        assertSame(callback, (route as FolderPickRoute.Live).callback)
    }

    @Test fun plainPickWithoutPendingPresetIsAddedAsBefore() {
        assertEquals(FolderPickRoute.AddUnverified, FolderPickRouting.route(Uri.parse(downloads), null, null))
    }

    @Test fun cancelledOrUnknownPresetAddsNothing() {
        val pending = PendingFolderPick(FolderPickOrigin.ONBOARDING, whatsApp.primaryPreset.id)
        assertEquals(FolderPickRoute.Ignore, FolderPickRouting.route(null, null, pending))
        val unknown = PendingFolderPick(FolderPickOrigin.ONBOARDING, "no_such_preset")
        assertEquals(FolderPickRoute.Ignore, FolderPickRouting.route(Uri.parse(downloads), null, unknown))
    }

    @Test fun wrongFolderViaConnectorAddsNothingAndReleasesGrant() = runTest {
        var added = 0
        var released = 0
        val result = FolderStepConnector.connect(
            whatsApp.primaryPreset, downloads,
            isAlreadyWatched = { false },
            addFolder = { added++ },
            releaseGrant = { released++ },
        )
        assertTrue(result is MediaConnectResult.WrongFolder)
        assertEquals(0, added)
        assertEquals(1, released)
    }

    @Test fun wrongFolderAlreadyWatchedKeepsItsGrant() = runTest {
        var released = 0
        FolderStepConnector.connect(
            whatsApp.primaryPreset, downloads,
            isAlreadyWatched = { it == downloads },
            addFolder = {},
            releaseGrant = { released++ },
        )
        assertEquals(0, released)
    }

    @Test fun rightFolderViaConnectorIsAdded() = runTest {
        var added = 0
        val result = FolderStepConnector.connect(
            whatsApp.primaryPreset, whatsAppMedia,
            isAlreadyWatched = { false },
            addFolder = { added++ },
            releaseGrant = {},
        )
        assertEquals(MediaConnectResult.Connected(Coverage.EXACT), result)
        assertEquals(1, added)
    }

    private fun tree(path: String) =
        "content://com.android.externalstorage.documents/tree/primary%3A" +
            path.replace("/", "%2F").replace(" ", "%20")
}
