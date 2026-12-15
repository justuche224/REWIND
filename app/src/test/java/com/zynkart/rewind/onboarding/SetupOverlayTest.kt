package com.zynkart.rewind.onboarding

import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupOverlay
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class SetupOverlayTest {
    private val media = SetupItem.MediaMissing("whatsapp", "WhatsApp")

    @Test fun staysOpenAfterItsItemIsFixedSoTheProofShows() {
        assertEquals(SetupItem.AccessOff, SetupOverlay.resolve("access", emptyList(), SetupItem.AccessOff))
        assertEquals(media, SetupOverlay.resolve(media.id, emptyList(), media))
    }

    @Test fun showsTheLiveItemWhilePresent() {
        assertEquals(media, SetupOverlay.resolve(media.id, listOf(SetupItem.AccessOff, media), null))
    }

    @Test fun closesWhenTheItemWasNeverPresent() {
        assertNull(SetupOverlay.resolve("battery", emptyList(), null))
        assertNull(SetupOverlay.resolve("battery", emptyList(), SetupItem.AccessOff))
        assertNull(SetupOverlay.resolve(null, listOf(media), media))
    }

    @Test fun everyItemCanBeRebuiltFromItsId() {
        for (item in listOf(SetupItem.AccessOff, SetupItem.BatteryRestricted, SetupItem.NoAppsChosen, media)) {
            assertEquals(item, SetupItem.fromId(item.id))
        }
        assertNull(SetupItem.fromId("media:nope"))
        assertNull(SetupItem.fromId("something"))
    }
}
