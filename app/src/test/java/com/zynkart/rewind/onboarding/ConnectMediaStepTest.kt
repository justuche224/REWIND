package com.zynkart.rewind.onboarding

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.screens.onboarding.flow.Coverage
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaProbeResult
import com.zynkart.rewind.ui.screens.onboarding.steps.ConnectMediaStep
import com.zynkart.rewind.ui.theme.RewindTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class ConnectMediaStepTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val group = SocialMediaFolderCatalog.POPULAR_APPS.single { it.appKey == "whatsapp" }
    private val picked = Uri.parse("content://fake/tree/picked")

    private var pickedResult: Uri? = picked
    private var connectResult: MediaConnectResult = MediaConnectResult.Connected(Coverage.EXACT)
    private var probeResult = MediaProbeResult(mediaCount = 12, latestMediaUri = null, countIsCapped = false)
    private var picks = 0
    private val connected = mutableListOf<String>()
    private var continued = 0
    private var later = 0

    private fun show() {
        composeRule.setContent {
            RewindTheme {
                ConnectMediaStep(
                    appKey = "whatsapp",
                    watchedFolders = emptyList(),
                    pickFolderForStep = { _: PopularFolderPreset, onResult: (Uri?) -> Unit ->
                        picks++
                        onResult(pickedResult)
                    },
                    connectFolder = { preset, _ ->
                        connected += preset.id
                        connectResult
                    },
                    probeFolder = { probeResult },
                    onContinue = { continued++ },
                    onDoThisLater = { later++ },
                )
            }
        }
    }

    @Test fun wrongFolderShowsTryAgainAndAddsNothing() {
        connectResult = MediaConnectResult.WrongFolder("Download", group.primaryPreset.displayBreadcrumb())
        show()
        composeRule.onNodeWithText("Back up WhatsApp photos and videos").assertIsDisplayed()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("That's Download — we need ${group.primaryPreset.displayBreadcrumb()}")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertIsDisplayed()
        assertEquals(0, continued)
        composeRule.onNodeWithText("Try again").performClick()
        assertEquals(2, picks)
    }

    @Test fun zeroMediaIsSuccess() {
        probeResult = MediaProbeResult(mediaCount = 0, latestMediaUri = null, countIsCapped = false)
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Connected. New photos will show up here as they arrive.").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        assertEquals(1, continued)
    }

    @Test fun foundCountIsShownAndCappedGetsPlus() {
        probeResult = MediaProbeResult(mediaCount = 2000, latestMediaUri = null, countIsCapped = true)
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Connected").assertIsDisplayed()
        composeRule.onNodeWithText("Found 2000+ photos and videos").assertIsDisplayed()
    }

    @Test fun readFailedShowsConnectedWithoutCount() {
        probeResult = MediaProbeResult(mediaCount = 0, latestMediaUri = null, countIsCapped = false, readFailed = true)
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Connected").assertIsDisplayed()
        composeRule.onNodeWithText("Found 0 photos and videos").assertDoesNotExist()
        composeRule.onNodeWithText("Connected. New photos will show up here as they arrive.").assertDoesNotExist()
    }

    @Test fun cancelledPickReturnsToPreview() {
        pickedResult = null
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Choose folder").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertDoesNotExist()
        assertTrue(connected.isEmpty())
    }

    @Test fun doThisLaterAdvances() {
        show()
        composeRule.onNodeWithText("Do this later").performClick()
        assertEquals(1, later)
        assertEquals(0, picks)
    }

    @Test fun uncoveredSubPresetRowRunsItsOwnPick() {
        val sub = group.subPresets.first { it.id != group.primaryPreset.id }
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Also back up ${sub.title}").performClick()
        assertEquals(listOf(group.primaryPreset.id, sub.id), connected)
    }
}
