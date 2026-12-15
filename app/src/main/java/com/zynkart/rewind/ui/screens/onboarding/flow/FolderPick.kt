package com.zynkart.rewind.ui.screens.onboarding.flow

import android.net.Uri
import com.zynkart.rewind.ui.components.PopularAppFolderGroup
import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SocialMediaFolderCatalog

/** Where a guided folder pick was started from. */
enum class FolderPickOrigin { ONBOARDING, OVERLAY }

/**
 * A guided folder pick that is waiting for the system picker. Saved as a plain string so it
 * survives activity recreation and process death while the picker is open.
 */
data class PendingFolderPick(val origin: FolderPickOrigin, val presetId: String) {
    fun encode(): String = "${origin.name}|$presetId"

    companion object {
        fun decode(value: String?): PendingFolderPick? {
            if (value == null) return null
            val origin = FolderPickOrigin.entries.firstOrNull { value.startsWith("${it.name}|") } ?: return null
            val presetId = value.substringAfter('|').takeIf { it.isNotBlank() } ?: return null
            return PendingFolderPick(origin, presetId)
        }
    }
}

/** A guided pick whose step callback was lost to recreation; [result] is null while it is verified. */
data class RecoveredFolderPick(val presetId: String, val uri: Uri, val result: MediaConnectResult?)

sealed interface FolderPickRoute {
    /** The step that started the pick is still alive: hand it the result. */
    data class Live(val callback: (Uri?) -> Unit) : FolderPickRoute

    /** The step's callback was lost, but the pick was a guided one: verify before adding. */
    data class Verify(val preset: PopularFolderPreset, val origin: FolderPickOrigin) : FolderPickRoute

    /** A plain "choose any folder" pick from the legacy media guide. */
    data object AddUnverified : FolderPickRoute

    data object Ignore : FolderPickRoute
}

object FolderPickRouting {
    fun route(
        uri: Uri?,
        liveCallback: ((Uri?) -> Unit)?,
        pending: PendingFolderPick?,
        catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS,
    ): FolderPickRoute {
        if (liveCallback != null) return FolderPickRoute.Live(liveCallback)
        if (uri == null) return FolderPickRoute.Ignore
        if (pending == null) return FolderPickRoute.AddUnverified
        // A guided pick must never fall through to an unverified add, even if its preset is gone.
        val preset = presetFor(pending.presetId, catalog) ?: return FolderPickRoute.Ignore
        return FolderPickRoute.Verify(preset, pending.origin)
    }

    fun presetFor(
        presetId: String,
        catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS,
    ): PopularFolderPreset? = catalog.asSequence().flatMap { it.allPresets }.firstOrNull { it.id == presetId }

    fun groupFor(
        presetId: String,
        catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS,
    ): PopularAppFolderGroup? = catalog.firstOrNull { group -> group.allPresets.any { it.id == presetId } }
}

/**
 * Verifies a guided pick before anything is added. Only a matching folder is added; a wrong
 * one gets its grant released (unless it is already watched) and nothing is added.
 */
object FolderStepConnector {
    suspend fun connect(
        preset: PopularFolderPreset,
        pickedUri: String,
        isAlreadyWatched: (String) -> Boolean,
        addFolder: suspend () -> Unit,
        releaseGrant: () -> Unit,
    ): MediaConnectResult {
        val result = MediaConnectionVerifier.evaluate(preset, pickedUri)
        when (result) {
            is MediaConnectResult.Connected -> addFolder()
            is MediaConnectResult.WrongFolder -> if (!isAlreadyWatched(pickedUri)) releaseGrant()
        }
        return result
    }
}
