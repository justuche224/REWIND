package com.zynkart.rewind.onboarding

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.runtime.Composable
import androidx.compose.ui.test.junit4.StateRestorationTester
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.screens.onboarding.flow.RecoveredFolderPick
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

    private var pickerAvailable = true
    private var recovered: RecoveredFolderPick? = null
    private var recoveredHandled = 0
    private var probes = 0

    @Composable
    private fun Step(watchedFolders: List<WatchedFolderEntity> = emptyList()) {
        RewindTheme {
            ConnectMediaStep(
                appKey = "whatsapp",
                watchedFolders = watchedFolders,
                pickFolderForStep = { _: PopularFolderPreset, onResult: (Uri?) -> Unit ->
                    picks++
                    if (pickerAvailable) onResult(pickedResult)
                    pickerAvailable
                },
                connectFolder = { preset, _ ->
                    connected += preset.id
                    connectResult
                },
                probeFolder = { probes++; probeResult },
                onContinue = { continued++ },
                onDoThisLater = { later++ },
                recoveredFolderPick = recovered,
                onRecoveredFolderPickHandled = { recoveredHandled++ },
            )
        }
    }

    private fun show(watchedFolders: List<WatchedFolderEntity> = emptyList()) {
        composeRule.setContent { Step(watchedFolders) }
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

    @Test fun pickResultArrivingAfterRecreationShowsProof() {
        recovered = RecoveredFolderPick(group.primaryPreset.id, picked, MediaConnectResult.Connected(Coverage.EXACT))
        show()
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Found 12 photos and videos").assertIsDisplayed()
        assertEquals(1, recoveredHandled)
        assertTrue(connected.isEmpty())
    }

    @Test fun wrongPickArrivingAfterRecreationShowsWhy() {
        recovered = RecoveredFolderPick(
            group.primaryPreset.id,
            picked,
            MediaConnectResult.WrongFolder("Download", group.primaryPreset.displayBreadcrumb()),
        )
        show()
        composeRule.onNodeWithText("That's Download — we need ${group.primaryPreset.displayBreadcrumb()}")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test fun successSurvivesRecreation() {
        val restorer = StateRestorationTester(composeRule)
        restorer.setContent { Step() }
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Found 12 photos and videos").assertIsDisplayed()
        restorer.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Found 12 photos and videos").assertIsDisplayed()
        assertEquals(1, picks)
    }

    @Test fun missingFolderPickerShowsFailure() {
        pickerAvailable = false
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("This phone can't open the folder picker").assertIsDisplayed()
        composeRule.onNodeWithText("Try again").assertIsDisplayed()
    }

    @Test fun alreadyConnectedFolderOpensInSuccess() {
        show(watchedFolders = listOf(WatchedFolderEntity(tree("Android/media/com.whatsapp/WhatsApp/Media"), "Media")))
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
        composeRule.onNodeWithText("Found 12 photos and videos").assertIsDisplayed()
        composeRule.onNodeWithText("Continue").performClick()
        assertEquals(1, continued)
        assertEquals(0, picks)
    }

    @Test fun subfolderPickSaysWhatIsCoveredAndNudgesToParent() {
        pickedResult = Uri.parse(tree("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images"))
        connectResult = MediaConnectResult.Connected(Coverage.SUBFOLDER)
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Connected WhatsApp Images only").assertIsDisplayed()
        composeRule.onNodeWithText("To back up everything, choose the Media folder instead.").assertIsDisplayed()
        composeRule.onNodeWithText("Choose the Media folder").performClick()
        assertEquals(2, picks)
    }

    @Test fun uncoveredSubPresetRowRunsItsOwnPick() {
        val sub = group.subPresets.first { it.id != group.primaryPreset.id }
        show()
        composeRule.onNodeWithText("Choose folder").performClick()
        composeRule.onNodeWithText("Also back up ${sub.title}").performClick()
        assertEquals(listOf(group.primaryPreset.id, sub.id), connected)
    }

    private fun tree(path: String) =
        "content://com.android.externalstorage.documents/tree/primary%3A" +
            path.replace("/", "%2F").replace(" ", "%20")
}
