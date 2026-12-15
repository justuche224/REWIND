package com.zynkart.rewind.ui.screens.onboarding.flow

import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.PopularAppFolderGroup
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog

sealed interface SetupItem {
    val id: String

    companion object {
        /** Rebuilds an item from its [id], e.g. after the overlay that showed it was restored. */
        fun fromId(
            id: String,
            catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS,
        ): SetupItem? = when {
            id == AccessOff.id -> AccessOff
            id == BatteryRestricted.id -> BatteryRestricted
            id == NoAppsChosen.id -> NoAppsChosen
            id.startsWith("media:") -> catalog.firstOrNull { "media:${it.appKey}" == id }
                ?.let { MediaMissing(it.appKey, it.appName) }
            else -> null
        }
    }

    data object AccessOff : SetupItem {
        override val id = "access"
    }

    data object BatteryRestricted : SetupItem {
        override val id = "battery"
    }

    /** No app is turned on in Pick apps, so Rewind saves nothing. */
    data object NoAppsChosen : SetupItem {
        override val id = "apps"
    }

    data class MediaMissing(val appKey: String, val appName: String) : SetupItem {
        override val id = "media:$appKey"
    }
}

object SetupChecklist {
    fun compute(
        hasAccess: Boolean,
        batteryUnrestricted: Boolean,
        enabledPackages: Set<String>,
        watchedFolders: List<WatchedFolderEntity>,
        dismissedIds: Set<String>,
        appsLoaded: Boolean = true,
        catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS
    ): List<SetupItem> = buildList {
        if (!hasAccess) add(SetupItem.AccessOff)
        // Only once the app list is known, so a loading list never reads as "nothing chosen".
        if (appsLoaded && enabledPackages.isEmpty() && SetupItem.NoAppsChosen.id !in dismissedIds) {
            add(SetupItem.NoAppsChosen)
        }
        if (!batteryUnrestricted && SetupItem.BatteryRestricted.id !in dismissedIds) {
            add(SetupItem.BatteryRestricted)
        }

        for (group in catalog) {
            if (group.packageNames.none { it in enabledPackages }) continue
            val item = SetupItem.MediaMissing(group.appKey, group.appName)
            if (item.id in dismissedIds) continue

            val hasConnectedFolder = watchedFolders.any { folder ->
                folder.isEnabled &&
                    MediaConnectionVerifier.evaluate(group.primaryPreset, folder.treeUri) is MediaConnectResult.Connected
            }
            if (!hasConnectedFolder) add(item)
        }
    }
}

/**
 * Which item the Chats card overlay shows. The overlay stays on its item after the item is fixed,
 * so its step can show "It worked" and the proof; it closes on the step's own Continue or Not now.
 * [shownItem] is the item rebuilt from the saved id; an id that names no item closes it.
 */
object SetupOverlay {
    fun resolve(overlayId: String?, liveItems: List<SetupItem>, shownItem: SetupItem?): SetupItem? {
        if (overlayId == null) return null
        return liveItems.firstOrNull { it.id == overlayId } ?: shownItem?.takeIf { it.id == overlayId }
    }
}
