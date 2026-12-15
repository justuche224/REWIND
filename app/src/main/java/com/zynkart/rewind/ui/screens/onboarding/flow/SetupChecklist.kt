package com.zynkart.rewind.ui.screens.onboarding.flow

import com.zynkart.rewind.data.local.WatchedFolderEntity
import com.zynkart.rewind.ui.components.PopularAppFolderGroup
import com.zynkart.rewind.ui.components.PresetCoverageState
import com.zynkart.rewind.ui.components.SafFolderPathHelper
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog

sealed interface SetupItem {
    val id: String

    data object AccessOff : SetupItem {
        override val id = "access"
    }

    data object BatteryRestricted : SetupItem {
        override val id = "battery"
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
        catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS
    ): List<SetupItem> = buildList {
        if (!hasAccess) add(SetupItem.AccessOff)
        if (!batteryUnrestricted && SetupItem.BatteryRestricted.id !in dismissedIds) {
            add(SetupItem.BatteryRestricted)
        }

        for (group in catalog) {
            if (group.packageNames.none { it in enabledPackages }) continue
            val item = SetupItem.MediaMissing(group.appKey, group.appName)
            if (item.id in dismissedIds) continue

            when (SafFolderPathHelper.resolvePresetCoverage(group.primaryPreset, watchedFolders)) {
                PresetCoverageState.NotConnected, is PresetCoverageState.Paused -> add(item)
                is PresetCoverageState.Active, is PresetCoverageState.CoveredByParent -> Unit
            }
        }
    }
}
