package com.example.ui.components

enum class AppFolderCategory(val label: String) {
    ALL("All Apps"),
    MESSAGING("Chat Apps"),
    SOCIAL("Social & Downloads")
}

data class AppFolderGuideEntry(
    val appName: String,
    val category: AppFolderCategory,
    val supportBadge: String,
    val paths: List<String>,
    val autoDownloadTip: String,
    val extraNote: String? = null
)

data class MediaBackupTip(
    val title: String,
    val body: String,
    val highlightTag: String
)

object SocialMediaFolderCatalog {

    val QUICK_TIPS: List<MediaBackupTip> = listOf(
        MediaBackupTip(
            title = "Turn on Auto Media Download",
            body = "In WhatsApp (Settings › Storage and data › Media auto-download) or Telegram, enable automatic download for Photos, Audio, and Videos. That way files land in the folder immediately so Rewind can copy them before a sender deletes them.",
            highlightTag = "Best for photos"
        ),
        MediaBackupTip(
            title = "WhatsApp Voice Notes (202649, 202650...)",
            body = "Don't pick an individual weekly folder like 202650 — WhatsApp creates a new numbered folder every week. Connect the parent \"WhatsApp Voice Notes\" folder instead and Rewind will automatically scan the newest weekly folders for you.",
            highlightTag = "Voice notes"
        ),
        MediaBackupTip(
            title = "Keep \"Save to Gallery / Media Visibility\" ON",
            body = "Apps like Telegram, Messenger, and Viber hide media in private app caches unless Save to Gallery or Media Visibility is enabled. Turn it on so files appear in readable folders like Pictures or Android › media.",
            highlightTag = "Visibility"
        ),
        MediaBackupTip(
            title = "Set size limits to protect storage",
            body = "Use Scan Limits to skip large videos (e.g. over 15–25 MB) or tiny thumbnails/stickers (e.g. under 10–50 KB) and skip your own outgoing \"Sent\" subfolders.",
            highlightTag = "Save space"
        )
    )

    val APP_FOLDERS: List<AppFolderGuideEntry> = listOf(
        AppFolderGuideEntry(
            appName = "WhatsApp",
            category = AppFolderCategory.MESSAGING,
            supportBadge = "Auto-download + Weekly Voice Notes",
            paths = listOf(
                "Android › media › com.whatsapp › WhatsApp › Media › WhatsApp Images",
                "Android › media › com.whatsapp › WhatsApp › Media › WhatsApp Video",
                "Android › media › com.whatsapp › WhatsApp › Media › WhatsApp Voice Notes",
                "Android › media › com.whatsapp › WhatsApp › Media › WhatsApp Audio",
                "Android › media › com.whatsapp › WhatsApp › Media › WhatsApp Documents"
            ),
            autoDownloadTip = "Turn ON WhatsApp › Settings › Storage and data › Media auto-download (Photos, Audio, Videos) and Chats › Media visibility.",
            extraNote = "For Voice Notes, connect the parent \"WhatsApp Voice Notes\" folder — Rewind auto-tracks new weekly folders (e.g. 202649, 202650) and skips \"Sent\" folders by default. On Android 10 or older, look under Internal Storage › WhatsApp › Media."
        ),
        AppFolderGuideEntry(
            appName = "WhatsApp Business",
            category = AppFolderCategory.MESSAGING,
            supportBadge = "Auto-download + Weekly Voice Notes",
            paths = listOf(
                "Android › media › com.whatsapp.w4b › WhatsApp Business › Media › WhatsApp Business Images",
                "Android › media › com.whatsapp.w4b › WhatsApp Business › Media › WhatsApp Business Video",
                "Android › media › com.whatsapp.w4b › WhatsApp Business › Media › WhatsApp Business Voice Notes"
            ),
            autoDownloadTip = "Enable Settings › Storage and data › Media auto-download inside WhatsApp Business so incoming media saves immediately.",
            extraNote = "Select the parent \"WhatsApp Business Voice Notes\" folder so new weekly folders sync automatically."
        ),
        AppFolderGuideEntry(
            appName = "Telegram",
            category = AppFolderCategory.MESSAGING,
            supportBadge = "Save to Gallery required",
            paths = listOf(
                "Pictures › Telegram",
                "Movies › Telegram",
                "Download › Telegram",
                "Telegram › Telegram Images  (older installs)"
            ),
            autoDownloadTip = "Enable Telegram › Settings › Data and Storage › Automatic media download AND Settings › Chat Settings › Save to Gallery (for Private Chats & Groups).",
            extraNote = "Without Save to Gallery, Telegram keeps media inside Android/data which Android blocks other apps from reading."
        ),
        AppFolderGuideEntry(
            appName = "Facebook Messenger",
            category = AppFolderCategory.MESSAGING,
            supportBadge = "Auto-save photos",
            paths = listOf(
                "Pictures › Messenger",
                "DCIM › Messenger  (some devices)"
            ),
            autoDownloadTip = "In Messenger, open Settings › Photos & media and enable \"Save on capture\" / auto-save photos when available.",
            extraNote = "Incoming photo notifications also back up automatically into Rewind's Chat Previews tab without folder access."
        ),
        AppFolderGuideEntry(
            appName = "Viber",
            category = AppFolderCategory.MESSAGING,
            supportBadge = "Auto-download supported",
            paths = listOf(
                "Pictures › Viber",
                "Viber › Media › Viber Images",
                "Viber › Media › Viber Videos",
                "Android › media › com.viber.voip"
            ),
            autoDownloadTip = "Turn ON Viber › Settings › Media › Auto download media over Wi-Fi / mobile data and Save to Gallery."
        ),
        AppFolderGuideEntry(
            appName = "Instagram",
            category = AppFolderCategory.SOCIAL,
            supportBadge = "Saved media + Chat Previews",
            paths = listOf(
                "Pictures › Instagram",
                "Movies › Instagram"
            ),
            autoDownloadTip = "Instagram keeps private DM photos in its sandbox until saved, so keep Chat Previews enabled in Rewind to catch incoming DM thumbnails.",
            extraNote = "Connecting Pictures › Instagram backs up any photos/reels saved from Instagram."
        ),
        AppFolderGuideEntry(
            appName = "Snapchat",
            category = AppFolderCategory.SOCIAL,
            supportBadge = "Exported snaps only",
            paths = listOf(
                "DCIM › Snapchat",
                "Pictures › Snapchat"
            ),
            autoDownloadTip = "Only snaps exported or saved to Camera Roll appear in storage folders. Chat notifications are still archived in the Chats tab."
        ),
        AppFolderGuideEntry(
            appName = "Signal",
            category = AppFolderCategory.MESSAGING,
            supportBadge = "Manual save only",
            paths = listOf(
                "Pictures › Signal",
                "Download"
            ),
            autoDownloadTip = "Signal encrypts chat media inside its private database by default; only files you manually save to device appear in Pictures › Signal or Download."
        ),
        AppFolderGuideEntry(
            appName = "Discord",
            category = AppFolderCategory.SOCIAL,
            supportBadge = "Downloaded attachments",
            paths = listOf(
                "Pictures › Discord",
                "Download"
            ),
            autoDownloadTip = "Images and files you tap Save on in Discord land in Pictures › Discord or your main Download folder."
        ),
        AppFolderGuideEntry(
            appName = "X (Twitter), TikTok & Downloads",
            category = AppFolderCategory.SOCIAL,
            supportBadge = "General saved media",
            paths = listOf(
                "Pictures › Twitter  (or Pictures › X)",
                "DCIM › Camera  /  Movies › TikTok",
                "Download"
            ),
            autoDownloadTip = "When watching the main Download folder, set a Max File / Video Size limit (e.g. 25 MB) so large APKs or movies aren't duplicated."
        )
    )
}
