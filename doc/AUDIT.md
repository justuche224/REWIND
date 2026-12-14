# Rewind — App Review & Technical Audit

**Audit Date:** 2026-12-14  
**Scope:** Full codebase audit covering notification ingestion, SAF media backup, Room database & file integrity, security/privacy, performance/battery, Jetpack Compose UI/UX, accessibility, build configuration, and feature roadmap.

---

## Priority Summary

| Priority | Theme | Key Focus |
| :--- | :--- | :--- |
| **P0** | Critical Bugs & Privacy Gaps | Edit/deletion misclassification, SAF missing new files in large folders, biometric lock bypass/flash, privacy & backup gaps, ingestion race conditions |
| **P1** | Reliability, Data Integrity & Performance | Cross-table/disk orphans, broken `LazyColumn` virtualization, 24/7 empty SAF worker wakeups, conversation splitting, OOM/crash edge cases |
| **P2** | UX, Accessibility, Architecture & Build | Thread scrolling & date dividers, media viewer polish, 48dp touch targets, search debounce/FTS, APK size & adaptive icon |
| **P3** | High-Value Additions | OTP filter & chat ignore list, encrypted export/restore, quiet deletion alerts, batch actions & tablet List-Detail |

---

## P0 — Critical Bugs & Privacy Gaps (Fix Immediately)

### 1. Standard-Notification Edit Detection Overwrites Normal Messages
- **Files:** `app/src/main/java/com/example/service/NotificationParser.kt`
- **Issue:**
  - In `SOURCE_STANDARD` fallback (used by apps such as Instagram, Snapchat, X, Discord, or non-`MessagingStyle` alerts), any follow-up message from the same sender within 15 minutes (`1_000L..900_000L`) sharing the same `notificationKey` is classified as an **edit** of the previous message and overwrites it instead of archiving a new message.
  - In `SOURCE_MESSAGING_STYLE`, two distinct messages from the same sender within 1 second (`<= 1000L`) are misclassified as an edit.
  - When an edit updates `currentText`, the stored `fingerprint` remains the original pre-edit hash, risking duplicate/edit mismatches when Android re-posts stacked group notifications.
- **Recommended Fix:**
  - Restrict edit detection to strict edit signals (e.g., identical exact `MessagingStyle` timestamp with explicit edit/revision matching, or explicit edit markers) rather than broad time windows on `SOURCE_STANDARD`.
  - Track both original and latest fingerprints (or check against `currentText` without a 2-minute cutoff for active notifications) so reposted edited messages deduplicate cleanly.

### 2. SAF Folder Backup Misses New Files in Large Folders
- **Files:** `app/src/main/java/com/example/worker/SafMediaSyncEngine.kt`
- **Issue:** `collectFiles()` stops traversing after `360` files (`MAX_FILES_PER_FOLDER_SCAN * 3`) *before* sorting by `lastModified()`. Because directory listings are not guaranteed to be newest-first, folders with >360 files (e.g., `WhatsApp Images`, `Pictures`, `Downloads`) will silently stop backing up newly arriving files.
- **Recommended Fix:**
  - Replace `DocumentFile` traversal with `ContentResolver.query` against `DocumentsContract.buildChildDocumentsUriUsingTree` requesting `COLUMN_DOCUMENT_ID`, `COLUMN_DISPLAY_NAME`, `COLUMN_MIME_TYPE`, `COLUMN_LAST_MODIFIED`, and `COLUMN_SIZE` in a single cursor query.
  - Filter incrementally by `lastModified >= folder.lastScannedAt` (with a small safety overlap) or gather metadata across the full folder before taking the newest items.

### 3. Biometric Lock Cold-Launch Flash, Rotation Relock & Launcher Relock
- **Files:** `app/src/main/java/com/example/MainActivity.kt`, `app/src/main/java/com/example/ui/EchoVaultViewModel.kt`
- **Issue:**
  - `isVaultLocked` initializes to `false` and `vaultSettings` emits default `VaultSettings(biometricLockEnabled = false)` while DataStore loads asynchronously, briefly revealing private chats on cold launch before the lock overlay appears.
  - `hasUnlockedThisSession` and `lastBackgroundedAt` are stored on `MainActivity`, so rotating the screen resets session state and forces re-authentication.
  - With `autoLockTimeoutSeconds = 0` (`Immediate`), launching the SAF folder picker or system Settings backgrounds `MainActivity` and immediately re-locks the user on return.
  - Disabling biometric lock requires no authentication check.
- **Recommended Fix:**
  - Expose a loading/ready state for `vaultSettings` and render a neutral AMOLED lock/splash state until preferences load.
  - Move session unlock and background-timestamp state into `EchoVaultViewModel`.
  - Suppress auto-lock when returning from expected in-app system pickers, and require biometric verification before turning lock **off**.

### 4. Privacy Claim Mismatch, Android 12+ Backup Leakage & 2FA OTP Archiving
- **Files:** `app/src/main/java/com/example/ui/screens/VaultSettingsScreen.kt`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/java/com/example/data/repository/VaultRepository.kt`
- **Issue:**
  - The Vault header claims *"100% on-device encrypted storage"*, whereas Room (`echovault.db`) and saved media files are stored unencrypted in app-internal storage (relying solely on OS sandbox/FBE).
  - `data_extraction_rules.xml` is still the empty template with commented-out rules; on Android 12+ (`targetSdk = 36`), it takes precedence over `android:allowBackup="false"` for device-to-device transfers unless explicit exclusions are defined.
  - Default monitored packages include Google Messages and Samsung Messages, archiving sensitive 2FA/OTP codes in plaintext.
- **Recommended Fix:**
  - Explicitly exclude `database`, `file`, and `sharedpref` in both `<cloud-backup>` and `<device-transfer>` inside `data_extraction_rules.xml` (and mirror in `backup_rules.xml`).
  - Either implement true app-level encryption (SQLCipher + Android Keystore AES-GCM for vaulted media) or update the UI copy to *"Private on-device storage"*.
  - Add an OTP/verification-code filter enabled by default for SMS apps.

### 5. Notification Ingestion Race Conditions & Deletion False Positives
- **Files:** `app/src/main/java/com/example/service/EchoNotificationListenerService.kt`, `app/src/main/java/com/example/service/NotificationParser.kt`
- **Issue:**
  - Every `onNotificationPosted` launches an unconstrained coroutine on `Dispatchers.IO`; rapid burst updates race on conversation creation, message insertion, and summary recalculation.
  - `recentInConv` is loaded once *before* iterating through `payload.messages`, so multi-message payloads fail to match edits, duplicates, or deletions referencing earlier items within the same notification.
  - `isDeletionNotice()` uses substring `.contains()` on English-only strings; normal messages quoting deletion text (e.g., *"I accidentally deleted a message"*) are dropped and falsely mark an earlier message as deleted.
  - Deleting an older message blindly marks the *most recent* non-deleted message by that sender.
- **Recommended Fix:**
  - Serialize `ingest()` calls with a coroutine `Mutex` (global or per-conversation key).
  - Keep a mutable in-memory list of `recentInConv` updated inside the `for (item in payload.messages)` loop.
  - Tighten `isDeletionNotice()` to anchored/exact pattern matches (with common multi-language variants) and match deleted targets by timestamp first before falling back to most recent.

---

## P1 — High-Impact Reliability, Data Integrity & Performance Fixes

### 6. Cross-Table & Disk Orphan Bugs + Destructive Room Migration
- **Files:** `app/src/main/java/com/example/data/repository/VaultRepository.kt`, `app/src/main/java/com/example/data/local/EchoVaultDao.kt`, `app/src/main/java/com/example/data/local/EchoVaultDatabase.kt`
- **Issue:**
  - `deleteConversation()` deletes preview image files on disk but never deletes corresponding `media_assets` rows, leaving broken ghost tiles in Media Vault.
  - `clearMediaCache(SOURCE_NOTIFICATION_PREVIEW)` and `deleteMediaAsset()` remove `media_assets` rows and files, but never clear `messages.previewImagePath` or recalculate `conversations.hasMedia`.
  - `runCleanupNow()` deletes expired messages without recalculating `totalCount`, `deletedCount`, `editedCount`, `hasMedia`, and `lastMessageText` for surviving conversations.
  - Deleting a SAF backup removes its `originUri` from `media_assets`, so the next SAF scan immediately re-copies the deleted file.
  - `EchoVaultDatabase` uses `fallbackToDestructiveMigration(dropAllTables = true)` with `exportSchema = false`, risking silent total archive loss on any schema change.
- **Recommended Fix:**
  - Run deletion and cleanup flows inside Room `@Transaction` methods that synchronize `messages`, `conversations`, and `media_assets`.
  - Record dismissed/deleted SAF `originUri` tombstones so manually deleted media isn't re-imported.
  - Set `exportSchema = true` and remove destructive migration fallback in favor of explicit `Migration` objects.

### 7. Broken `LazyColumn` Virtualization, Uncached App Icons & Main-Thread Disk Checks
- **Files:** `app/src/main/java/com/example/ui/screens/ChatsScreen.kt`, `app/src/main/java/com/example/ui/screens/AppPickerScreen.kt`, `app/src/main/java/com/example/ui/components/OneUiComponents.kt`, `app/src/main/java/com/example/ui/screens/ThreadDetailScreen.kt`
- **Issue:**
  - Both `ChatsScreen` and `AppPickerScreen` render all conversations and all installed apps (150–300+ on typical devices) via `forEachIndexed` inside a single `LazyColumn` `item { OneUiGroupCard { ... } }`, defeating lazy composition and causing scroll jank and memory spikes.
  - `rememberAppIconBitmap()` has no in-memory cache, repeatedly querying `PackageManager` and allocating new bitmaps when rows re-enter composition.
  - `File(path).exists()` is invoked directly on the main thread during composition in `VaultAvatar` and `MessageBubbleCard`.
- **Recommended Fix:**
  - Render rows with top-level `LazyColumn` `itemsIndexed(...)` using position-aware corner radii (rounded top for index `0`, flat middle, rounded bottom for `lastIndex`) to preserve the One UI grouped-card aesthetic with full virtualization.
  - Add a shared `LruCache<String, ImageBitmap>` for app icons.
  - Let Coil handle missing files via error/fallback placeholders instead of calling `File.exists()` synchronously during composition.

### 8. Wasted 15-Minute Battery Wakeups & Slow `DocumentFile` IPC Overhead
- **Files:** `app/src/main/java/com/example/worker/VaultWorkers.kt`, `app/src/main/java/com/example/EchoVaultApp.kt`, `app/src/main/java/com/example/worker/SafMediaSyncEngine.kt`
- **Issue:**
  - `WorkScheduler.schedulePeriodicSafSync()` runs every 15 minutes 24/7 starting from `Application.onCreate()`, even when the user has **zero** watched SAF folders.
  - `DocumentFile` makes 6+ separate IPC `ContentResolver` calls per file (`name`, `isDirectory`, `isFile`, `lastModified`, `type`, `length`), making scans 10–50x slower on large folders.
- **Recommended Fix:**
  - Schedule periodic SAF sync only when at least one watched folder is enabled; cancel the unique periodic work when all folders are disabled/removed.
  - Add `Constraints.Builder().setRequiresBatteryNotLow(true)` to background periodic workers and switch traversal to `DocumentsContract` cursors.

### 9. Conversation Splitting & Missing `activeNotifications` Backfill
- **Files:** `app/src/main/java/com/example/service/NotificationParser.kt`, `app/src/main/java/com/example/service/EchoNotificationListenerService.kt`
- **Issue:**
  - `MessagingStyle` builds `conversationKey` using `shortcutId`, while the `Standard` fallback ignores `shortcutId` and uses `convTitle.lowercase()`, causing a single chat to split into two conversations whenever an app mixes notification templates.
  - `onListenerConnected()` does not inspect `activeNotifications` to archive unread notifications already in the shade after app startup/rebind.
- **Recommended Fix:**
  - Use `notification.shortcutId` consistently across both `MessagingStyle` and `Standard` parsing paths.
  - Backfill `activeNotifications` safely inside `onListenerConnected()`.

### 10. Crash & Formatting Edge Cases
- **Files:** `app/src/main/java/com/example/service/NotificationParser.kt`, `app/src/main/java/com/example/ui/components/OneUiComponents.kt`
- **Issue:**
  - `decodeUriBitmapSafely()` decodes full-resolution images with `BitmapFactory.decodeStream()` without `inSampleSize` downsampling, risking OOM crashes inside `NotificationListenerService`.
  - `abs(title.hashCode()) % palette.size` in `VaultAvatar` throws `IndexOutOfBoundsException` if a string hashes to `Int.MIN_VALUE`.
  - `VaultFormatters` uses shared `SimpleDateFormat` instances, which are not thread-safe, ignore the user's 12h/24h Android clock preference, and freeze locale/timezone at class-load time.
- **Recommended Fix:**
  - Decode image bounds first (`inJustDecodeBounds = true`) and downsample to max `1080px`.
  - Replace `abs(hash) % size` with `Math.floorMod(title.hashCode(), palette.size)`.
  - Migrate `VaultFormatters` to `java.time` (or `android.text.format.DateFormat.getTimeFormat(context)`).

---

## P2 — UX, Accessibility, Architecture & Build Optimizations

### 11. Thread Detail Navigation & Readability
- **Files:** `app/src/main/java/com/example/ui/screens/ThreadDetailScreen.kt`
- **Issue:** Long conversations open scrolled to the **oldest** message at the top, lack date dividers (`Today`, `Yesterday`, `Dec 12`), lack in-thread search or Deleted/Edited filters, and duplicate the latest text in multi-revision histories.
- **Recommended Fix:** Auto-scroll to the latest message on open (or use `reverseLayout = true` with descending ordering), insert date headers between days, add quick filter chips inside threads, and format edit revisions as a clean chronological diff timeline.

### 12. Media Viewer & Fullscreen Dialog Polish
- **Files:** `app/src/main/java/com/example/ui/screens/MediaVaultScreen.kt`, `app/src/main/java/com/example/ui/screens/ThreadDetailScreen.kt`
- **Issue:**
  - `FullscreenImageDialog` and `MediaInspectorDialog` do not apply `statusBarsPadding()` / `navigationBarsPadding()`, causing buttons and bottom metadata sheets to overlap camera cutouts and gesture navigation bars.
  - Images have no pinch-to-zoom or pan gestures.
  - Non-image assets (video, audio, PDF) show generic icons without video thumbnails and provide no **"Open with..." (`ACTION_VIEW`)** action.
- **Recommended Fix:** Apply safe-area insets to overlay controls, add pinch-to-zoom/pan (`transformable`), extract video thumbnails for the grid, and add an `ACTION_VIEW` button using `FileProvider`.

### 13. Touch Target Accessibility, Battery Status Accuracy & Uninstalled App Pruning
- **Files:** `app/src/main/java/com/example/ui/screens/ChatsScreen.kt`, `app/src/main/java/com/example/ui/screens/ThreadDetailScreen.kt`, `app/src/main/java/com/example/data/repository/VaultRepository.kt`
- **Issue:**
  - Copy message (`30.dp`) and dismiss setup card (`32.dp`) `IconButton`s fall below Android's `48.dp` minimum touch target requirement.
  - The setup checklist does not inspect `PowerManager.isIgnoringBatteryOptimizations(packageName)`, so the "Keep Listener Awake" row cannot reflect completion.
  - `syncInstalledApps()` never removes uninstalled apps from `monitored_apps`.
- **Recommended Fix:** Enforce `48.dp` interactive touch targets, reflect live battery optimization exemption status in the UI, and remove stale/uninstalled packages during app refresh (preserving any with existing archived messages or clearly marking them).

### 14. Search Debouncing, Wildcard Escaping & Full-Text Search
- **Files:** `app/src/main/java/com/example/ui/EchoVaultViewModel.kt`, `app/src/main/java/com/example/data/local/EchoVaultDao.kt`
- **Issue:** Every keystroke runs an un-debounced `LIKE '%query%'` full-table scan on `messages`, does not escape `%`/`_` wildcards, and wraps the flow in an unnecessary `combine(flow, flowOf(Unit))` instead of `.map`.
- **Recommended Fix:** Add `debounce(200)` on `_chatSearchQuery`, escape SQL `LIKE` wildcards (or introduce a Room FTS4/FTS5 virtual table for instant full-text search), and replace `combine(..., flowOf(Unit))` with `.map`.

### 15. Build Size, Adaptive Icon, Localization, Modularity & Test Coverage
- **Files:** `app/build.gradle.kts`, `app/src/main/res/drawable/ic_launcher_foreground.xml`, `app/src/main/res/values/strings.xml`, `app/src/main/java/com/example/ui/EchoVaultRoot.kt`, `app/src/test/`
- **Issue:**
  - `androidx.compose.material:material-icons-extended` bloats APK/DEX size while `release` has `isMinifyEnabled = false`.
  - The adaptive icon foreground uses an opaque `.jpg` (`answer_rewind_icon_fg.jpg`), producing a hard square border inside circular/squircle masks.
  - `res/values/strings.xml` defines 24 string resources that are largely unused because screens hardcode English text, and screens import raw color constants instead of `MaterialTheme.colorScheme` / semantic theme locals.
  - Five source files exceed 500 lines (`ChatsScreen.kt` 729, `VaultSettingsScreen.kt` 627, `NotificationParser.kt` 559, `MediaVaultScreen.kt` 508, `ThreadDetailScreen.kt` 501).
  - Navigation uses legacy string route templates instead of Navigation Compose type-safe `@Serializable` routes; internal naming still mixes `EchoVault` / `com.example` with `Rewind`.
  - Unit tests cover only 3 static helper functions (no tests for `ingest()`, Room DAOs, cleanup integrity, `SafMediaSyncEngine`, or `EchoVaultViewModel`).
- **Recommended Fix:**
  - Replace `material-icons-extended` with local vector drawables for the ~20 extended icons used and enable R8 shrinking (`isMinifyEnabled = true` + keep rules) for release builds.
  - Replace `answer_rewind_icon_fg.jpg` with a transparent PNG or VectorDrawable.
  - Move UI strings to `strings.xml` and colors to semantic theme tokens.
  - Modularize 500+ line files, adopt `@Serializable` Navigation routes, and add Robolectric/Room tests for `NotificationIngestionEngine.ingest()`, DAOs, and cleanup logic.

---

## P3 — High-Value Features to Add Next

1. **Per-Chat Ignore/Blocklist & Automatic 2FA/OTP Filter**  
   Allow muting noisy groups or private contacts from archiving, and automatically skip 2FA/OTP verification codes and banking alerts.
2. **Thread Export, Encrypted Backup/Restore & Wipe Vault**  
   Export individual threads as text/JSON/PDF, export/import password-encrypted local vault backups, and provide a **"Wipe Entire Vault"** option in Settings.
3. **Optional Quiet Deletion/Edit Alerts**  
   Opt-in local notification (requesting `POST_NOTIFICATIONS` on Android 13+) when a monitored chat message is deleted or edited.
4. **Multi-Select Batch Actions & Tablet List-Detail Layout**  
   Batch pin/delete in Chats and Media Vault, plus a canonical two-pane List-Detail view for Chats + Thread Detail on `Expanded` screens (tablets/foldables).
