package com.zynkart.rewind.onboarding

import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.data.prefs.VaultPreferences
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupChecklist
import com.zynkart.rewind.ui.screens.onboarding.flow.SetupItem
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class SetupChecklistTest {

    @Test fun accessOffAlwaysFirstAndNotDismissible() {
        val items = SetupChecklist.compute(false, false, emptySet(), emptyList(), dismissedIds = setOf("access", "battery", "apps"))
        assertEquals(listOf("access"), items.map { it.id })
    }

    @Test fun accessOffPrecedesOtherItems() {
        val items = SetupChecklist.compute(false, false, setOf("com.whatsapp"), emptyList(), emptySet())
        assertEquals(listOf("access", "battery", "media:whatsapp"), items.map { it.id })
    }

    @Test fun noAppsChosenIsListedAfterAccess() {
        val items = SetupChecklist.compute(false, true, emptySet(), emptyList(), emptySet())
        assertEquals(listOf(SetupItem.AccessOff, SetupItem.NoAppsChosen), items)
    }

    @Test fun noAppsChosenWaitsForTheAppList() {
        val items = SetupChecklist.compute(true, true, emptySet(), emptyList(), emptySet(), appsLoaded = false)
        assertEquals(emptyList<SetupItem>(), items)
    }

    @Test fun noAppsChosenIsDismissible() {
        val items = SetupChecklist.compute(true, true, emptySet(), emptyList(), setOf("apps"))
        assertEquals(emptyList<SetupItem>(), items)
    }

    @Test fun selectedAppWithoutFolderIsMissing() {
        assertEquals(listOf(SetupItem.MediaMissing("whatsapp", "WhatsApp")), whatsAppItems())
    }

    @Test fun connectedParentClearsMediaItem() {
        val folder = WatchedFolderEntity(
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3AAndroid%2Fmedia%2Fcom.whatsapp",
            displayName = "com.whatsapp"
        )
        assertEquals(emptyList<SetupItem>(), whatsAppItems(watchedFolders = listOf(folder)))
    }

    @Test fun pausedPrimaryFolderLeavesMediaItem() {
        val folder = WatchedFolderEntity(
            treeUri = "content://com.android.externalstorage.documents/tree/primary%3AWhatsApp%2FMedia",
            displayName = "Media",
            isEnabled = false
        )
        assertEquals(
            listOf(SetupItem.MediaMissing("whatsapp", "WhatsApp")),
            whatsAppItems(watchedFolders = listOf(folder))
        )
    }

    @Test fun enabledSubfolderClearsMediaItem() {
        val folder = watchedFolder("Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images")
        assertEquals(emptyList<SetupItem>(), whatsAppItems(watchedFolders = listOf(folder)))
    }

    @Test fun pausedExactWithEnabledAncestorClearsMediaItem() {
        val exact = watchedFolder("Android/media/com.whatsapp/WhatsApp/Media", isEnabled = false)
        val ancestor = watchedFolder("Android/media/com.whatsapp")
        assertEquals(emptyList<SetupItem>(), whatsAppItems(watchedFolders = listOf(exact, ancestor)))
    }

    @Test fun disabledSubfolderDoesNotClear() {
        val folder = watchedFolder(
            "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images",
            isEnabled = false
        )
        assertEquals(
            listOf(SetupItem.MediaMissing("whatsapp", "WhatsApp")),
            whatsAppItems(watchedFolders = listOf(folder))
        )
    }

    @Test fun dismissedMediaItemHidden() {
        assertEquals(emptyList<SetupItem>(), whatsAppItems(dismissedIds = setOf("media:whatsapp")))
    }

    @Test fun setupDismissalsAccumulateInPreferences() = runBlocking {
        val preferences = VaultPreferences(RuntimeEnvironment.getApplication())
        assertEquals(emptySet<String>(), preferences.getSettings().dismissedSetupItemIds)

        preferences.dismissSetupItem("battery")
        preferences.dismissSetupItem("media:whatsapp")

        assertEquals(setOf("battery", "media:whatsapp"), preferences.getSettings().dismissedSetupItemIds)
    }

    private fun watchedFolder(path: String, isEnabled: Boolean = true) = WatchedFolderEntity(
        treeUri = "content://com.android.externalstorage.documents/tree/primary%3A" +
            path.replace("/", "%2F").replace(" ", "%20"),
        displayName = path.substringAfterLast('/'),
        isEnabled = isEnabled
    )

    private fun whatsAppItems(
        watchedFolders: List<WatchedFolderEntity> = emptyList(),
        dismissedIds: Set<String> = emptySet()
    ) = SetupChecklist.compute(true, true, setOf("com.whatsapp"), watchedFolders, dismissedIds)
}
