package com.zynkart.rewind.puzzles

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.isRoot
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.semantics.SemanticsNode
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.semantics.getOrNull
import com.zynkart.rewind.disguise.CodeCheck
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class PuzzlesSettingsTest {
    @get:Rule val composeRule = createComposeRule()

    private var unlocked = 0
    private var submitted = 0

    private fun show(onSubmit: suspend (String) -> CodeCheck) {
        composeRule.setContent {
            PuzzlesTheme {
                PuzzlesSettings(
                    haptics = true,
                    theme = PuzzlesThemeMode.System,
                    version = "1.0",
                    onSetHaptics = {},
                    onSetTheme = {},
                    onResetStats = {},
                    onSubmitCode = { submitted++; onSubmit(it) },
                    onUnlocked = { unlocked++ },
                    onBack = {},
                )
            }
        }
    }

    private fun type(code: String) {
        composeRule.onNode(hasSetTextAction()).performTextInput(code)
    }

    @Test fun wrongCodeShowsInvalid() {
        show { CodeCheck.Wrong }
        type("1234")
        composeRule.onNodeWithText("Enter").performClick()
        composeRule.onNodeWithText("Invalid code").assertIsDisplayed()
        assertEquals(0, unlocked)
    }

    @Test fun failedCheckShowsInvalidAndAllowsRetry() {
        show { throw IllegalStateException("disk") }
        type("1234")
        composeRule.onNodeWithText("Enter").performClick()
        composeRule.onNodeWithText("Invalid code").assertIsDisplayed()
        composeRule.onNodeWithText("Enter").assertIsEnabled()
        assertEquals(0, unlocked)
    }

    @Test fun shortCodeShowsInvalidWithoutChecking() {
        show { CodeCheck.Correct }
        type("123")
        composeRule.onNodeWithText("Enter").performClick()
        composeRule.onNodeWithText("Invalid code").assertIsDisplayed()
        assertEquals(0, submitted)
        assertEquals(0, unlocked)
    }

    @Test fun lockedOutShowsTryLater() {
        show { CodeCheck.LockedOut(1L) }
        type("1234")
        composeRule.onNodeWithText("Enter").performClick()
        composeRule.onNodeWithText("Too many attempts, try again later").assertIsDisplayed()
    }

    @Test fun correctCodeUnlocksAndClearsField() {
        show { CodeCheck.Correct }
        type("1234")
        composeRule.onNodeWithText("Enter").performClick()
        composeRule.waitForIdle()
        assertEquals(1, unlocked)
        composeRule.onNodeWithText("1234").assertDoesNotExist()
    }

    @Test fun doubleTapSubmitsOnce() {
        val gate = CompletableDeferred<CodeCheck>()
        show { gate.await() }
        type("1234")
        composeRule.onNodeWithText("Enter").performClick()
        composeRule.onNodeWithText("Enter").assertIsNotEnabled()
        composeRule.onNodeWithText("Enter").performClick()
        gate.complete(CodeCheck.Wrong)
        composeRule.waitForIdle()
        assertEquals(1, submitted)
    }

    @Test fun fieldAcceptsAtMostEightCharacters() {
        show { CodeCheck.Wrong }
        type("123456789012")
        val text = composeRule.onNode(hasSetTextAction()).fetchSemanticsNode()
            .config.getOrNull(SemanticsProperties.EditableText)?.text
        // the field masks its content, so assert on the length
        assertEquals(8, text?.length)
    }

    @Test fun noForbiddenWords() {
        show { CodeCheck.Wrong }
        val banned = Regex("rewind|deleted|edited|message|archive|vault", RegexOption.IGNORE_CASE)
        val texts = composeRule.onAllNodes(isRoot(), useUnmergedTree = true)
            .fetchSemanticsNodes()
            .flatMap { root -> collect(root) }
        assertFalse("found: $texts", texts.any { banned.containsMatchIn(it) })
    }

    private fun collect(n: SemanticsNode): List<String> {
        val own = n.config.getOrNull(SemanticsProperties.Text)?.map { it.text }.orEmpty() +
            n.config.getOrNull(SemanticsProperties.ContentDescription).orEmpty()
        return own + n.children.flatMap { collect(it) }
    }
}
