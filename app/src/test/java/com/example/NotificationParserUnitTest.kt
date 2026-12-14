package com.example

import com.example.service.NotificationIngestionEngine
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class NotificationParserUnitTest {

    @Test
    fun `detects common deletion notices`() {
        assertTrue(NotificationIngestionEngine.isDeletionNotice("This message was deleted"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("🚫 This message was deleted"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("You deleted this message"))
        assertTrue(NotificationIngestionEngine.isDeletionNotice("Alex unsent a message"))
        assertFalse(NotificationIngestionEngine.isDeletionNotice("I thought you didn't see the message"))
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
