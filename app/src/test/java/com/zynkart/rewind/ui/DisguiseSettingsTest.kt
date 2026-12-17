package com.zynkart.rewind.ui

import android.content.Context
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextClearance
import androidx.compose.ui.test.performTextInput
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.disguise.DisguisePreferences
import com.zynkart.rewind.ui.screens.DisguiseSettingsSection
import com.zynkart.rewind.ui.theme.EchoVaultTheme
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class DisguiseSettingsTest {
    @get:Rule val composeRule = createComposeRule()

    private val turnedOn = mutableListOf<String>()
    private val changed = mutableListOf<String>()
    private var turnedOff = 0

    private fun show(isDisguised: Boolean?) {
        composeRule.setContent {
            EchoVaultTheme {
                DisguiseSettingsSection(
                    isDisguised = isDisguised,
                    onTurnOn = { turnedOn += it },
                    onChangeCode = { changed += it },
                    onTurnOff = { turnedOff++ },
                )
            }
        }
    }

    private fun switch() = composeRule.onNode(isToggleable() and hasText("Disguise as a puzzle game"))

    private fun type(code: String) {
        val field = composeRule.onNode(hasSetTextAction())
        field.performTextClearance()
        field.performTextInput(code)
    }

    private fun continueButton() = composeRule.onNodeWithText("Continue")

    private fun throughStepTwo(code: String) {
        switch().performClick()
        type(code)
        continueButton().performClick()
        type(code)
        continueButton().performClick()
    }

    @Test fun notShownAsOnByDefault() {
        val ctx: Context = ApplicationProvider.getApplicationContext()
        val prefs = DisguisePreferences(ctx)
        runBlocking { prefs.clear() }
        show(runBlocking { prefs.isEnabled() })

        switch().assertIsOff()
        composeRule.onNodeWithText(
            "Rewind will look like a puzzle game called Puzzles. You'll open Rewind by typing a secret code in the game's settings."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Change code").assertDoesNotExist()
    }

    @Test fun continueDisabledForInvalidCode() {
        show(false)
        switch().performClick()
        composeRule.onNodeWithText("Choose a code").assertIsDisplayed()

        continueButton().assertIsNotEnabled()
        type("123")
        continueButton().assertIsNotEnabled()
        type("12a4")
        continueButton().assertIsNotEnabled()
        type("1234")
        continueButton().assertIsEnabled()
    }

    @Test fun mismatchShowsError() {
        show(false)
        switch().performClick()
        type("1234")
        continueButton().performClick()
        composeRule.onNodeWithText("Enter it again").assertIsDisplayed()

        type("4321")
        continueButton().performClick()

        composeRule.onNodeWithText("Codes don't match").assertIsDisplayed()
        composeRule.onNodeWithText("Enter it again").assertIsDisplayed()
        composeRule.onNodeWithText("I've saved it").assertDoesNotExist()
    }

    @Test fun turnOnRequiresSavedCheckbox() {
        show(false)
        throughStepTwo("2580")

        composeRule.onNodeWithText("2580").assertIsDisplayed()
        composeRule.onNodeWithText("Type it in Puzzles → ⚙ → Challenge code.").assertIsDisplayed()
        composeRule.onNodeWithText(
            "If you forget this code, the only way back into Rewind is clearing the app's data, which erases your archive."
        ).assertIsDisplayed()
        composeRule.onNodeWithText("Your home screen icon may disappear; find Puzzles in your app list.")
            .assertIsDisplayed()
        composeRule.onNodeWithText("Turn on").assertIsNotEnabled()

        composeRule.onNode(isToggleable() and hasText("I've saved it")).performClick()
        composeRule.onNodeWithText("Turn on").assertIsEnabled().performClick()

        assertEquals(listOf("2580"), turnedOn)
        composeRule.onNodeWithText("2580").assertDoesNotExist()
    }

    @Test fun whileOnSwitchAsksBeforeTurningOff() {
        show(true)
        switch().assertIsOn()
        switch().performClick()

        composeRule.onNodeWithText("Turn off disguise? Rewind's normal icon comes back.").assertIsDisplayed()
        assertEquals(0, turnedOff)
        composeRule.onNodeWithTag("disguise_confirm_turn_off").performClick()

        assertEquals(1, turnedOff)
    }

    @Test fun changeCodeUsesStepsOneAndTwo() {
        show(true)
        composeRule.onNodeWithText("Change code").performClick()
        type("13579")
        continueButton().performClick()
        type("13579")
        composeRule.onNodeWithText("Save").performClick()

        assertEquals(listOf("13579"), changed)
        assertEquals(emptyList<String>(), turnedOn)
    }
}
