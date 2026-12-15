package com.zynkart.rewind

import com.zynkart.rewind.service.NotificationIngestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserUnitTest {

    @Test
    fun `detects common and localized deletion notices without false positives`() {
        assertTrue(NotificationIngestionEngine.isDeletionNotice("This message was deleted"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("🚫 This message was deleted"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("You deleted this message"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("Alex unsent a message"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("Alex: This message was deleted"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("Este mensaje fue eliminado"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("Ce message a été supprimé"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("Mensagem apagada"))

        // Conversational sentences mentioning deletions must NOT be treated as deletion notices
        assertFalse(NotificationIngestionEngine.isDeletionNotice("I thought you didn't see the message"))
        assertFalse(NotificationIngestionEngine.isDeletionNotice("I accidentally deleted a message earlier because of a typo"))
        assertFalse(NotificationIngestionEngine.isDeletionNotice("Hey did you see WhatsApp says this message was deleted?"))
    }

    @Test
    fun `detects 2FA and OTP verification codes while allowing normal numeric messages`() {
        assertTrue(NotificationIngestionEngine.isOtpOrSecurityCode("Your verification code is 482910. Do not share it."))
        assertTrue(NotificationIngestionEngine.isOtpOrSecurityCode("G-934812 is your Google verification code."))
        assertTrue(NotificationIngestionEngine.isOtpOrSecurityCode("Use one-time passcode 512-894 to sign in."))
        assertTrue(NotificationIngestionEngine.isOtpOrSecurityCode("Your 2FA login code: 774123"))

        assertFalse(NotificationIngestionEngine.isOtpOrSecurityCode("Meet me at 630pm outside gate 4"))
        assertFalse(NotificationIngestionEngine.isOtpOrSecurityCode("The total bill came to 48200 naira"))
        assertFalse(NotificationIngestionEngine.isOtpOrSecurityCode("Call me when you get home"))
    }

    @Test
    fun `edit heuristic distinguishes genuine edits from normal follow-up messages`() {
        assertTrue(NotificationIngestionEngine.isLikelyTextEdit("Meet at 6pm today", "Meet at 7pm today"))
        assertTrue(NotificationIngestionEngine.isLikelyTextEdit("On my way", "Almost there (edited)"))
        assertTrue(NotificationIngestionEngine.isLikelyTextEdit("Send the report tonight", "Edited: Send the report tomorrow"))

        assertFalse(NotificationIngestionEngine.isLikelyTextEdit("On my way home", "On my way home (edited)"))
        assertFalse(NotificationIngestionEngine.isLikelyTextEdit("Hey are you free?", "Let's grab dinner later"))
        assertFalse(NotificationIngestionEngine.isLikelyTextEdit("Ok", "On my way"))
        assertFalse(NotificationIngestionEngine.isLikelyTextEdit("First line", "Second line\nFirst line"))
    }

    @Test
    fun `filters noisy system and summary notification strings`() {
        assertTrue(NotificationIngestionEngine.isNoiseText("Checking for new messages"))
        assertTrue(NotificationIngestionEngine.isNoiseText("5 new messages"))
        assertTrue(NotificationIngestionEngine.isNoiseText("12 messages from 3 chats"))
        assertFalse(NotificationIngestionEngine.isNoiseText("Poor me"))
    }

    @Test
    fun `fingerprints deduplicate identical messages and separate edits`() {
        val fp1 = NotificationIngestionEngine.buildFingerprint(
            packageName = "com.whatsapp",
            conversationKey = "com.whatsapp::uche",
            senderName = "Uche",
            text = "Meet at 6pm",
            timestamp = 1_700_000_000_120L,
            isMessagingStyle = true
        )
        val fp2 = NotificationIngestionEngine.buildFingerprint(
            packageName = "com.whatsapp",
            conversationKey = "com.whatsapp::uche",
            senderName = "Uche",
            text = "Meet at 6pm",
            timestamp = 1_700_000_000_850L,
            isMessagingStyle = true
        )
        val fpEdited = NotificationIngestionEngine.buildFingerprint(
            packageName = "com.whatsapp",
            conversationKey = "com.whatsapp::uche",
            senderName = "Uche",
            text = "Meet at 7pm",
            timestamp = 1_700_000_000_120L,
            isMessagingStyle = true
        )
        assertEquals(fp1, fp2)
        assertNotEquals(fp1, fpEdited)
    }
}
