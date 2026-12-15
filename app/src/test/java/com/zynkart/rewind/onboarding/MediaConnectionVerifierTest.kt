package com.zynkart.rewind.onboarding

import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.screens.onboarding.flow.Coverage
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectionVerifier
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class MediaConnectionVerifierTest {
    private val whatsAppPrimary = SocialMediaFolderCatalog.POPULAR_APPS
        .single { it.appKey == "whatsapp" }.primaryPreset

    @Test fun exactWhatsAppMediaIsConnected() {
        assertEquals(
            MediaConnectResult.Connected(Coverage.EXACT),
            evaluate("Android/media/com.whatsapp/WhatsApp/Media")
        )
    }

    @Test fun parentFolderCounts() {
        assertEquals(
            MediaConnectResult.Connected(Coverage.PARENT),
            evaluate("Android/media/com.whatsapp")
        )
    }

    @Test fun subfolderCounts() {
        assertEquals(
            MediaConnectResult.Connected(Coverage.SUBFOLDER),
            evaluate("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images")
        )
    }

    @Test fun downloadsIsWrongFolder() {
        val r = MediaConnectionVerifier.evaluate(whatsAppPrimary, tree("Download"))
        assertEquals(MediaConnectResult.WrongFolder("Download", whatsAppPrimary.displayBreadcrumb()), r)
    }

    @Test fun legacyPathMatchesIgnoringCase() {
        assertEquals(MediaConnectResult.Connected(Coverage.EXACT), evaluate("whatsapp/media"))
    }

    @Test fun sharedPathPrefixIsNotASubfolder() {
        assertEquals(
            MediaConnectResult.WrongFolder("Media Copy", whatsAppPrimary.displayBreadcrumb()),
            evaluate("WhatsApp/Media Copy")
        )
    }

    @Test fun unparsablePickUsesFallbackLabel() {
        assertEquals(
            MediaConnectResult.WrongFolder("that folder", whatsAppPrimary.displayBreadcrumb()),
            MediaConnectionVerifier.evaluate(whatsAppPrimary, "")
        )
    }

    @Test fun blankPickedLabelUsesFallback() {
        assertEquals(
            MediaConnectResult.WrongFolder("that folder", whatsAppPrimary.displayBreadcrumb()),
            evaluate("Foo/ /")
        )
    }

    private fun evaluate(path: String) = MediaConnectionVerifier.evaluate(whatsAppPrimary, tree(path))

    private fun tree(path: String) =
        "content://com.android.externalstorage.documents/tree/primary%3A" +
            path.replace("/", "%2F").replace(" ", "%20")
}
