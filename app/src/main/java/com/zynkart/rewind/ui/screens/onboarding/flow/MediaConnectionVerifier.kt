package com.zynkart.rewind.ui.screens.onboarding.flow

import com.zynkart.rewind.ui.components.PopularFolderPreset
import com.zynkart.rewind.ui.components.SafFolderPathHelper

sealed interface MediaConnectResult {
    data class Connected(val coverage: Coverage) : MediaConnectResult
    data class WrongFolder(val pickedLabel: String, val expectedBreadcrumb: String) : MediaConnectResult
}

enum class Coverage { EXACT, PARENT, SUBFOLDER }

object MediaConnectionVerifier {
    fun evaluate(preset: PopularFolderPreset, pickedTreeUri: String): MediaConnectResult {
        val relativePath = SafFolderPathHelper.extractRelativePath(pickedTreeUri)
        if (relativePath == null) {
            return MediaConnectResult.WrongFolder("that folder", preset.displayBreadcrumb())
        }

        val picked = relativePath.lowercase()
        val candidates = preset.allCandidatePaths().map { it.trim().trim('/').lowercase() }
        val coverage = when {
            picked in candidates -> Coverage.EXACT
            candidates.any { it.startsWith("$picked/") } -> Coverage.PARENT
            candidates.any { picked.startsWith("$it/") } -> Coverage.SUBFOLDER
            else -> return MediaConnectResult.WrongFolder(
                relativePath.substringAfterLast('/').trim().ifEmpty { "that folder" },
                preset.displayBreadcrumb()
            )
        }
        return MediaConnectResult.Connected(coverage)
    }
}
