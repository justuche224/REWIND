package com.zynkart.rewind.ui.components

import android.net.Uri
import android.os.Build
import android.provider.DocumentsContract
import com.zynkart.rewind.data.local.WatchedFolderEntity
import java.net.URLDecoder

data class PopularFolderPreset(
    val id: String,
    val title: String,
    val subtitle: String,
    val relativePathModern: String,
    val relativePathLegacy: String? = null,
    val isRecommendedParent: Boolean = false
) {
    fun preferredRelativePath(sdkInt: Int = Build.VERSION.SDK_INT): String {
        return if (sdkInt >= Build.VERSION_CODES.R || relativePathLegacy == null) {
            relativePathModern
        } else {
            relativePathLegacy
        }
    }

    fun allCandidatePaths(): List<String> = buildList {
        add(relativePathModern)
        if (!relativePathLegacy.isNullOrBlank()) add(relativePathLegacy)
    }

    fun displayBreadcrumb(sdkInt: Int = Build.VERSION.SDK_INT): String {
        return preferredRelativePath(sdkInt).replace("/", " › ")
    }
}

data class PopularAppFolderGroup(
    val appKey: String,
    val appName: String,
    val packageNames: List<String>,
    val supportBadge: String,
    val primaryActionLabel: String,
    val primaryPreset: PopularFolderPreset,
    val subPresets: List<PopularFolderPreset>,
    val autoDownloadTip: String
) {
    val allPresets: List<PopularFolderPreset>
        get() = listOf(primaryPreset) + subPresets.filterNot { it.id == primaryPreset.id }
}

sealed interface PresetCoverageState {
    data class Active(val matchingFolders: List<WatchedFolderEntity>) : PresetCoverageState
    data class Paused(val matchingFolders: List<WatchedFolderEntity>) : PresetCoverageState
    data class CoveredByParent(val parentFolder: WatchedFolderEntity) : PresetCoverageState
    data object NotConnected : PresetCoverageState
}

data class MediaBackupTip(
    val title: String,
    val body: String,
    val highlightTag: String
)

/**
 * Pure, testable helper for parsing SAF tree URIs into human-readable labels,
 * constructing deep-link initial URIs, and computing parent/child preset coverage.
 */
object SafFolderPathHelper {

    private const val EXTERNAL_STORAGE_AUTHORITY = "com.android.externalstorage.documents"

    private val AMBIGUOUS_LEAF_NAMES = setOf(
        "private",
        "media",
        "images",
        "image",
        "video",
        "videos",
        "audio",
        "documents",
        "files",
        "download",
        "downloads"
    )

    fun buildInitialDocumentUri(relativePath: String): Uri {
        val cleaned = relativePath.trim().trim('/')
        return DocumentsContract.buildDocumentUri(
            EXTERNAL_STORAGE_AUTHORITY,
            "primary:$cleaned"
        )
    }

    /**
     * Extracts a normalized relative storage path (e.g. "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images/Private")
     * from a SAF treeUri string without relying on Android Uri parsing (safe in JVM unit tests).
     */
    fun extractRelativePath(treeUriString: String): String? {
        if (treeUriString.isBlank()) return null
        val treePart = treeUriString.substringAfter("/tree/", missingDelimiterValue = "")
            .ifBlank { treeUriString.substringAfter("/document/", missingDelimiterValue = "") }
            .substringBefore("/document/")
            .substringBefore("?")
        if (treePart.isBlank()) return null

        val decoded = runCatching { URLDecoder.decode(treePart, "UTF-8") }.getOrDefault(treePart)
        val colonIdx = decoded.indexOf(':')
        val rawRelative = if (colonIdx >= 0) decoded.substring(colonIdx + 1) else decoded
        return rawRelative.trim().trim('/').takeIf { it.isNotEmpty() }
    }

    fun isSmartWhatsAppRoot(treeUriString: String): Boolean {
        val rel = extractRelativePath(treeUriString)?.lowercase() ?: return false
        return rel.endsWith("/whatsapp/media") ||
            rel.endsWith("/whatsapp business/media") ||
            rel == "whatsapp/media" ||
            rel == "whatsapp business/media" ||
            rel.endsWith("/whatsapp") ||
            rel.endsWith("/whatsapp business") ||
            rel == "whatsapp" ||
            rel == "whatsapp business"
    }

    fun formatFriendlySubfolderName(subfolderName: String, parentLabel: String): String {
        val trimmed = subfolderName.trim()
        if (trimmed.isBlank()) return parentLabel
        val lower = trimmed.lowercase()
        return when {
            lower == "whatsapp business images" -> "WA Business Images"
            lower == "whatsapp business video" -> "WA Business Video"
            lower == "whatsapp business voice notes" -> "WA Business Voice Notes"
            lower == "whatsapp business video notes" -> "WA Business Video Notes"
            lower == "whatsapp business audio" -> "WA Business Audio"
            lower == "whatsapp business documents" -> "WA Business Docs"
            lower.startsWith("whatsapp ") -> trimmed
            else -> trimmed
        }
    }

    /**
     * Turns raw SAF tree URIs into crisp, disambiguated labels — fixing duplicate "Private" folders
     * into "WhatsApp Images › Private" and "WhatsApp Video › Private".
     */
    fun formatFriendlyFolderName(treeUriString: String, fallbackName: String): String {
        val rel = extractRelativePath(treeUriString)
        if (rel.isNullOrBlank()) return fallbackName.ifBlank { "Selected folder" }

        val normalized = rel.lowercase()
        // Known clean aliases for popular roots
        when {
            normalized.endsWith("/whatsapp/media") || normalized == "whatsapp/media" -> return "WhatsApp (All Media)"
            normalized.endsWith("/whatsapp business/media") || normalized == "whatsapp business/media" -> return "WA Business (All Media)"
            normalized == "pictures/telegram" -> return "Telegram Photos"
            normalized == "movies/telegram" -> return "Telegram Videos"
            normalized == "download/telegram" -> return "Telegram Downloads"
            normalized == "pictures/messenger" || normalized == "dcim/messenger" -> return "Messenger Photos"
            normalized == "pictures/instagram" -> return "Instagram Photos"
            normalized == "movies/instagram" -> return "Instagram Videos"
            normalized == "pictures/viber" -> return "Viber Photos"
            normalized == "dcim/snapchat" || normalized == "pictures/snapchat" -> return "Snapchat Media"
            normalized == "pictures/signal" -> return "Signal Photos"
            normalized == "pictures/discord" -> return "Discord Photos"
            normalized == "pictures/twitter" || normalized == "pictures/x" -> return "X / Twitter Photos"
            normalized == "movies/tiktok" || normalized == "dcim/camera" && fallbackName.contains("tiktok", true) -> return "TikTok Videos"
        }

        val segments = rel.split('/').filter { it.isNotBlank() }
        if (segments.isEmpty()) return fallbackName.ifBlank { "Selected folder" }

        val last = segments.last()
        val parent = segments.getOrNull(segments.lastIndex - 1)

        if (parent != null && last.lowercase() in AMBIGUOUS_LEAF_NAMES) {
            val cleanParent = formatFriendlySubfolderName(parent, parent)
            return "$cleanParent › $last"
        }

        return formatFriendlySubfolderName(last, fallbackName.ifBlank { last })
    }

    /**
     * Computes whether a preset is directly active, paused, already covered by an enabled ancestor
     * folder (like WhatsApp/Media covering WhatsApp Images & Voice Notes), or not connected.
     */
    fun resolvePresetCoverage(
        preset: PopularFolderPreset,
        watchedFolders: List<WatchedFolderEntity>
    ): PresetCoverageState {
        if (watchedFolders.isEmpty()) return PresetCoverageState.NotConnected
        val targets = preset.allCandidatePaths().map { normalizePath(it) }

        val exactMatches = watchedFolders.filter { folder ->
            val path = extractRelativePath(folder.treeUri)?.let { normalizePath(it) } ?: return@filter false
            path in targets
        }
        if (exactMatches.isNotEmpty()) {
            return if (exactMatches.any { it.isEnabled }) {
                PresetCoverageState.Active(exactMatches)
            } else {
                PresetCoverageState.Paused(exactMatches)
            }
        }

        // Check if an enabled ancestor folder already covers this preset (e.g., WhatsApp/Media covers WhatsApp Images)
        val coveringParent = watchedFolders.firstOrNull { folder ->
            if (!folder.isEnabled) return@firstOrNull false
            val watchedPath = extractRelativePath(folder.treeUri)?.let { normalizePath(it) } ?: return@firstOrNull false
            targets.any { target -> target.startsWith("$watchedPath/") }
        }
        if (coveringParent != null) {
            return PresetCoverageState.CoveredByParent(coveringParent)
        }

        return PresetCoverageState.NotConnected
    }

    private fun normalizePath(path: String): String =
        path.trim().trim('/').lowercase()
}

object SocialMediaFolderCatalog {

    val QUICK_TIPS: List<MediaBackupTip> = listOf(
        MediaBackupTip(
            title = "Turn on Auto Media Download",
            body = "In WhatsApp (Settings › Storage and data › Media auto-download) or Telegram, enable automatic download for Photos, Audio, and Videos so files land on disk before a sender can delete them.",
            highlightTag = "Best for photos"
        ),
        MediaBackupTip(
            title = "1-Tap WhatsApp Setup (Smart 6-Folder Scan)",
            body = "Tapping Enable All on WhatsApp lets you grant WhatsApp/Media once. Rewind scans only the 6 real chat folders (including incoming Private folders and newest weekly Voice Notes) and skips Stickers, WallPaper, Profile Photos, and Sent.",
            highlightTag = "Smart scan"
        ),
        MediaBackupTip(
            title = "Keep \"Save to Gallery\" ON for Telegram & Viber",
            body = "Telegram, Messenger, and Viber hide chat media in private app caches unless Save to Gallery is enabled. Turn it on so files appear in readable Pictures/Movies folders.",
            highlightTag = "Visibility"
        ),
        MediaBackupTip(
            title = "Set size limits to protect storage",
            body = "Use Scanner Limits to cap video size (e.g., ≤ 15–25 MB), skip tiny thumbnails (e.g., under 10–50 KB), and skip outgoing \"Sent\" subfolders.",
            highlightTag = "Save space"
        )
    )

    val POPULAR_APPS: List<PopularAppFolderGroup> = listOf(
        PopularAppFolderGroup(
            appKey = "whatsapp",
            appName = "WhatsApp",
            packageNames = listOf("com.whatsapp"),
            supportBadge = "1-tap smart scan",
            primaryActionLabel = "Enable All",
            primaryPreset = PopularFolderPreset(
                id = "wa_all_media",
                title = "All WhatsApp Media (Recommended)",
                subtitle = "Scans 6 chat folders + Private & Voice Notes; skips Stickers & Sent",
                relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media",
                relativePathLegacy = "WhatsApp/Media",
                isRecommendedParent = true
            ),
            subPresets = listOf(
                PopularFolderPreset(
                    id = "wa_images",
                    title = "Photos (incl. Private)",
                    subtitle = "Incoming chat images + Media Visibility Off Private folder",
                    relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Images",
                    relativePathLegacy = "WhatsApp/Media/WhatsApp Images"
                ),
                PopularFolderPreset(
                    id = "wa_video",
                    title = "Videos (incl. Private)",
                    subtitle = "Incoming chat videos + Private folder",
                    relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video",
                    relativePathLegacy = "WhatsApp/Media/WhatsApp Video"
                ),
                PopularFolderPreset(
                    id = "wa_voice_notes",
                    title = "Voice Notes (auto-weekly)",
                    subtitle = "Auto-tracks newest weekly folders (e.g. 202649, 202650)",
                    relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Voice Notes",
                    relativePathLegacy = "WhatsApp/Media/WhatsApp Voice Notes"
                ),
                PopularFolderPreset(
                    id = "wa_video_notes",
                    title = "Video Notes",
                    subtitle = "Round video messages in chats",
                    relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Video Notes",
                    relativePathLegacy = "WhatsApp/Media/WhatsApp Video Notes"
                ),
                PopularFolderPreset(
                    id = "wa_audio",
                    title = "Audio Files",
                    subtitle = "Shared songs & audio clips",
                    relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Audio",
                    relativePathLegacy = "WhatsApp/Media/WhatsApp Audio"
                ),
                PopularFolderPreset(
                    id = "wa_documents",
                    title = "Documents (PDFs)",
                    subtitle = "Shared PDF documents in chats",
                    relativePathModern = "Android/media/com.whatsapp/WhatsApp/Media/WhatsApp Documents",
                    relativePathLegacy = "WhatsApp/Media/WhatsApp Documents"
                )
            ),
            autoDownloadTip = "Turn ON WhatsApp › Settings › Storage and data › Media auto-download so incoming photos, videos & voice notes save immediately."
        ),
        PopularAppFolderGroup(
            appKey = "whatsapp_business",
            appName = "WA Business",
            packageNames = listOf("com.whatsapp.w4b"),
            supportBadge = "1-tap smart scan",
            primaryActionLabel = "Enable All",
            primaryPreset = PopularFolderPreset(
                id = "wab_all_media",
                title = "All WA Business Media (Recommended)",
                subtitle = "Scans 6 chat folders + Private & Voice Notes; skips Stickers & Sent",
                relativePathModern = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media",
                relativePathLegacy = "WhatsApp Business/Media",
                isRecommendedParent = true
            ),
            subPresets = listOf(
                PopularFolderPreset(
                    id = "wab_images",
                    title = "Photos (incl. Private)",
                    subtitle = "Incoming business chat images + Private folder",
                    relativePathModern = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Images",
                    relativePathLegacy = "WhatsApp Business/Media/WhatsApp Business Images"
                ),
                PopularFolderPreset(
                    id = "wab_video",
                    title = "Videos (incl. Private)",
                    subtitle = "Incoming business chat videos + Private folder",
                    relativePathModern = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Video",
                    relativePathLegacy = "WhatsApp Business/Media/WhatsApp Business Video"
                ),
                PopularFolderPreset(
                    id = "wab_voice_notes",
                    title = "Voice Notes (auto-weekly)",
                    subtitle = "Auto-tracks newest weekly voice note folders",
                    relativePathModern = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Voice Notes",
                    relativePathLegacy = "WhatsApp Business/Media/WhatsApp Business Voice Notes"
                ),
                PopularFolderPreset(
                    id = "wab_documents",
                    title = "Documents (PDFs)",
                    subtitle = "Shared business PDFs",
                    relativePathModern = "Android/media/com.whatsapp.w4b/WhatsApp Business/Media/WhatsApp Business Documents",
                    relativePathLegacy = "WhatsApp Business/Media/WhatsApp Business Documents"
                )
            ),
            autoDownloadTip = "Enable WA Business › Settings › Storage and data › Media auto-download for instant capture."
        ),
        PopularAppFolderGroup(
            appKey = "telegram",
            appName = "Telegram",
            packageNames = listOf("org.telegram.messenger", "org.telegram.messenger.web", "org.thunderdog.challegram"),
            supportBadge = "Save to Gallery",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "tg_photos",
                title = "Telegram Photos",
                subtitle = "Saved photos from chats & groups",
                relativePathModern = "Pictures/Telegram",
                relativePathLegacy = "Telegram/Telegram Images"
            ),
            subPresets = listOf(
                PopularFolderPreset(
                    id = "tg_videos",
                    title = "Telegram Videos",
                    subtitle = "Saved videos from chats & channels",
                    relativePathModern = "Movies/Telegram",
                    relativePathLegacy = "Telegram/Telegram Video"
                ),
                PopularFolderPreset(
                    id = "tg_downloads",
                    title = "Telegram Downloads",
                    subtitle = "Downloaded files, audio & PDFs",
                    relativePathModern = "Download/Telegram",
                    relativePathLegacy = "Telegram/Telegram Documents"
                )
            ),
            autoDownloadTip = "Turn ON Telegram › Settings › Chat Settings › Save to Gallery AND Data and Storage › Automatic media download."
        ),
        PopularAppFolderGroup(
            appKey = "messenger",
            appName = "Messenger",
            packageNames = listOf("com.facebook.orca", "com.facebook.mlite"),
            supportBadge = "Auto-save photos",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "msg_photos",
                title = "Messenger Photos",
                subtitle = "Saved & auto-captured Messenger images",
                relativePathModern = "Pictures/Messenger"
            ),
            subPresets = emptyList(),
            autoDownloadTip = "In Messenger, open Settings › Photos & media and turn on auto-save photos. Notification previews also save automatically."
        ),
        PopularAppFolderGroup(
            appKey = "instagram",
            appName = "Instagram",
            packageNames = listOf("com.instagram.android"),
            supportBadge = "Saved + Previews",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "ig_photos",
                title = "Instagram Photos",
                subtitle = "Saved photos from Instagram",
                relativePathModern = "Pictures/Instagram"
            ),
            subPresets = listOf(
                PopularFolderPreset(
                    id = "ig_videos",
                    title = "Instagram Videos",
                    subtitle = "Saved reels & videos",
                    relativePathModern = "Movies/Instagram"
                )
            ),
            autoDownloadTip = "Instagram keeps private DM photos inside its app sandbox until saved, so keep Chat Previews enabled in Rewind for incoming DM thumbnails."
        ),
        PopularAppFolderGroup(
            appKey = "viber",
            appName = "Viber",
            packageNames = listOf("com.viber.voip"),
            supportBadge = "Auto-download",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "viber_photos",
                title = "Viber Photos",
                subtitle = "Received Viber images",
                relativePathModern = "Pictures/Viber",
                relativePathLegacy = "Viber/Media/Viber Images"
            ),
            subPresets = listOf(
                PopularFolderPreset(
                    id = "viber_videos",
                    title = "Viber Videos",
                    subtitle = "Received Viber videos",
                    relativePathModern = "Movies/Viber",
                    relativePathLegacy = "Viber/Media/Viber Videos"
                )
            ),
            autoDownloadTip = "Turn ON Viber › Settings › Media › Auto download media and Save to Gallery."
        ),
        PopularAppFolderGroup(
            appKey = "snapchat",
            appName = "Snapchat",
            packageNames = listOf("com.snapchat.android"),
            supportBadge = "Saved snaps",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "snap_media",
                title = "Snapchat Media",
                subtitle = "Snaps exported or saved to Camera Roll",
                relativePathModern = "DCIM/Snapchat",
                relativePathLegacy = "Pictures/Snapchat"
            ),
            subPresets = emptyList(),
            autoDownloadTip = "Only snaps exported or saved to Camera Roll appear in device folders; chat notifications still archive in the Chats tab."
        ),
        PopularAppFolderGroup(
            appKey = "signal",
            appName = "Signal",
            packageNames = listOf("org.thoughtcrime.securesms"),
            supportBadge = "Manual save",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "signal_photos",
                title = "Signal Saved Media",
                subtitle = "Photos & media saved from Signal",
                relativePathModern = "Pictures/Signal"
            ),
            subPresets = emptyList(),
            autoDownloadTip = "Signal encrypts chat media in its private sandbox by default; only files manually saved to device appear in Pictures › Signal."
        ),
        PopularAppFolderGroup(
            appKey = "discord",
            appName = "Discord",
            packageNames = listOf("com.discord"),
            supportBadge = "Saved attachments",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "discord_photos",
                title = "Discord Saved Photos",
                subtitle = "Images saved from Discord chats",
                relativePathModern = "Pictures/Discord"
            ),
            subPresets = emptyList(),
            autoDownloadTip = "Images saved in Discord land in Pictures › Discord (other downloaded files land in your Download folder)."
        ),
        PopularAppFolderGroup(
            appKey = "x_twitter",
            appName = "X (Twitter)",
            packageNames = listOf("com.twitter.android"),
            supportBadge = "Saved images",
            primaryActionLabel = "Enable",
            primaryPreset = PopularFolderPreset(
                id = "x_photos",
                title = "X / Twitter Photos",
                subtitle = "Saved photos from X posts & DMs",
                relativePathModern = "Pictures/Twitter"
            ),
            subPresets = emptyList(),
            autoDownloadTip = "Photos saved from X appear in Pictures › Twitter (or Pictures › X depending on app version)."
        )
    )
}
