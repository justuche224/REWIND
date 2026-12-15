package com.zynkart.rewind.onboarding

import android.net.Uri
import androidx.activity.ComponentActivity
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog
import com.zynkart.rewind.ui.screens.onboarding.OnboardingActions
import com.zynkart.rewind.ui.screens.onboarding.OnboardingUiState
import com.zynkart.rewind.ui.screens.onboarding.SetupOverlayHost
import com.zynkart.rewind.ui.screens.onboarding.SetupOverlayState
import com.zynkart.rewind.ui.screens.onboarding.rememberSetupOverlayState
import com.zynkart.rewind.ui.screens.onboarding.flow.MediaConnectResult
import com.zynkart.rewind.ui.screens.onboarding.flow.RecoveredFolderPick
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.theme.RewindTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import androidx.compose.ui.test.hasText
import kotlinx.coroutines.launch
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SetupOverlayHostTest {
    @get:Rule val composeRule = createAndroidComposeRule<ComponentActivity>()

    private val group = SocialMediaFolderCatalog.POPULAR_APPS.single { it.appKey == "whatsapp" }
    private val media = SetupItem.MediaMissing("whatsapp", "WhatsApp")
    private val whatsAppFolder = WatchedFolderEntity(
        treeUri = "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp",
        displayName = "com.whatsapp",
    )

    private var items by mutableStateOf<List<SetupItem>>(emptyList())
    private var folders by mutableStateOf<List<WatchedFolderEntity>>(emptyList())
    private var recovered by mutableStateOf<RecoveredFolderPick?>(null)
    private var recoveredHandled = 0
    private lateinit var overlay: SetupOverlayState

    private val snackbar = SnackbarHostState()

    @Composable
    private fun Root() {
        overlay = rememberSetupOverlayState()
        RewindTheme {
            Box {
                SetupOverlayHost(
                    overlay = overlay,
                    setupItems = items,
                    state = OnboardingUiState(watchedFolders = folders),
                    actions = OnboardingActions(
                        recoveredFolderPick = recovered,
                        onRecoveredFolderPickHandled = {
                            recoveredHandled++
                            recovered = null
                        },
                    ),
                    snackbarHostState = snackbar,
                )
            }
        }
    }

    private fun openMedia() {
        composeRule.runOnIdle { overlay.open(media) }
        composeRule.onNodeWithText("Back up WhatsApp photos and videos").assertIsDisplayed()
    }

    @Test fun itWorkedSurvivesRotationAfterTheItemIsFixed() {
        val restorer = StateRestorationTester(composeRule)
        items = listOf(media)
        restorer.setContent { Root() }
        openMedia()

        items = emptyList()
        folders = listOf(whatsAppFolder)
        composeRule.onNodeWithText("It worked").assertIsDisplayed()

        restorer.emulateSavedInstanceStateRestore()
        composeRule.onNodeWithText("It worked").assertIsDisplayed()
    }

    @Test fun pickAfterProcessDeathShowsItsOutcome() {
        val restorer = StateRestorationTester(composeRule)
        items = listOf(media)
        restorer.setContent { Root() }
        openMedia()

        // Process death while the picker is open: a new ViewModel has no apps loaded yet.
        items = emptyList()
        restorer.emulateSavedInstanceStateRestore()
        val breadcrumb = group.primaryPreset.displayBreadcrumb()
        recovered = RecoveredFolderPick(
            group.primaryPreset.id,
            Uri.parse("content://fake/tree/picked"),
            MediaConnectResult.WrongFolder("Download", breadcrumb),
        )
        composeRule.onNodeWithText("That's Download — we need $breadcrumb").assertIsDisplayed()
    }

    @Test fun pickForAClosedOverlayOpensItsStep() {
        val state = SetupOverlayState()
        state.openForPick(group.primaryPreset.id)
        assertEquals(media, state.resolve(emptyList()))
    }

    @Test fun closingDropsALeftoverPickSoTheNextOpenStartsClean() {
        items = listOf(media)
        composeRule.setContent { Root() }
        openMedia()
        // Verification still running when the user backs out.
        recovered = RecoveredFolderPick(group.primaryPreset.id, Uri.parse("content://fake/tree/picked"), null)
        composeRule.waitForIdle()
        composeRule.activityRule.scenario.onActivity { it.onBackPressedDispatcher.onBackPressed() }
        composeRule.waitForIdle()
        assertEquals(1, recoveredHandled)
        composeRule.onNodeWithText("Back up WhatsApp photos and videos").assertDoesNotExist()
    }

    @Config(qualifiers = "w640dp-h360dp")
    @Test fun snackbarInLandscapeCoversNeitherTheStepNorItsButtons() {
        items = listOf(media)
        composeRule.setContent { Root() }
        openMedia()
        composeRule.runOnIdle { scope().launch { snackbar.showSnackbar("Connected WhatsApp") } }
        val message = composeRule.onNodeWithText("Connected WhatsApp").fetchSemanticsNode().boundsInRoot
        val stepTexts = composeRule.onAllNodes(hasText("", substring = true), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .filter { node -> node.config.getOrNull(SemanticsProperties.Text)?.none { "Connected WhatsApp" in it.text } != false }
        assertTrue(stepTexts.isNotEmpty())
        for (node in stepTexts) {
            val visible = node.boundsInRoot
            if (visible.height <= 0f) continue
            val text = node.config.getOrNull(SemanticsProperties.Text)?.joinToString()
            assertFalse("snackbar covers \"$text\"", message.overlaps(visible))
        }
    }

    private fun scope() = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.Main)
}
