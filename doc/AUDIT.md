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

## P0 — Critical Bugs & Privacy Gaps (Completed)

### [x] 1. Standard-Notification Edit Detection Overwrites Normal Messages
- **Files:** `app/src/main/java/com/zynkart/rewind/service/NotificationParser.kt`
- **Status:** Fixed — tightened `MessagingStyle` and `SOURCE_STANDARD` edit matching with exact-timestamp + lexical similarity/marker checks and improved reposted-edit deduplication.

### [x] 2. SAF Folder Backup Misses New Files in Large Folders
- **Files:** `app/src/main/java/com/zynkart/rewind/worker/SafMediaSyncEngine.kt`
- **Status:** Fixed — replaced `DocumentFile` traversal with single-cursor `DocumentsContract` queries, incremental `lastModified` filtering with a 60s overlap window, 10,000-entry metadata scanning before sorting newest-first, and `Mutex` synchronization.

### [x] 3. Biometric Lock Cold-Launch Flash, Rotation Relock & Launcher Relock
- **Files:** `app/src/main/java/com/zynkart/rewind/MainActivity.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultViewModel.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultRoot.kt`
- **Status:** Fixed — gated cold launch behind loaded DataStore settings with an AMOLED splash, moved session lock state to `ViewModel` to survive rotation, added external picker/settings suppression, kept `FLAG_SECURE` active while locked, and required biometric confirmation before disabling lock.

### [x] 4. Privacy Claim Mismatch, Android 12+ Backup Leakage & 2FA OTP Archiving
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/screens/VaultSettingsScreen.kt`, `app/src/main/res/xml/data_extraction_rules.xml`, `app/src/main/res/xml/backup_rules.xml`, `app/src/main/java/com/zynkart/rewind/data/prefs/VaultPreferences.kt`
- **Status:** Fixed — explicitly excluded `root`, `database`, `file`, and `sharedpref` in both `data_extraction_rules.xml` (`cloud-backup` & `device-transfer`) and `backup_rules.xml`, updated Vault storage subtitle for accuracy, and added an enabled-by-default **Skip 2FA & OTP Codes** filter and Settings toggle.

### [x] 5. Notification Ingestion Race Conditions & Deletion False Positives
- **Files:** `app/src/main/java/com/zynkart/rewind/service/EchoNotificationListenerService.kt`, `app/src/main/java/com/zynkart/rewind/service/NotificationParser.kt`
- **Status:** Fixed — serialized `ingest()` with a coroutine `Mutex`, updated `recentInConv`/`recentByKey` in-loop for multi-message payloads, tightened `isDeletionNotice()` to anchored/exact + multi-language patterns, matched deleted targets by timestamp first, and prevented cascading deletions on reposted placeholders.

---

## P1 — High-Impact Reliability, Data Integrity & Performance Fixes (Completed)

### [x] 6. Cross-Table & Disk Orphan Bugs + Destructive Room Migration
- **Files:** `app/src/main/java/com/zynkart/rewind/data/local/Entities.kt`, `app/src/main/java/com/zynkart/rewind/data/local/EchoVaultDao.kt`, `app/src/main/java/com/zynkart/rewind/data/local/EchoVaultDatabase.kt`, `app/src/main/java/com/zynkart/rewind/data/repository/VaultRepository.kt`, `app/src/main/java/com/zynkart/rewind/worker/SafMediaSyncEngine.kt`, `app/build.gradle.kts`
- **Status:** Fixed — upgraded Room to v2 with explicit `MIGRATION_1_2` and `exportSchema = true` (removed destructive fallback), added `dismissed_media` tombstones so manually deleted SAF copies are not re-imported, wrapped conversation/media deletions and retention cleanup in `@Transaction` methods that clear dangling paths and recalculate surviving conversation summaries, and preserved watched-folder stats on re-add.

### [x] 7. Broken `LazyColumn` Virtualization, Uncached App Icons & Main-Thread Disk Checks
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/components/OneUiComponents.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ChatsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/AppPickerScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ThreadDetailScreen.kt`
- **Status:** Fixed — replaced single-item `forEachIndexed` cards with top-level `LazyColumn` `itemsIndexed` using `OneUiGroupedListItem`, added an in-memory `LruCache` for decoded app icons, and removed synchronous `File.exists()` calls from composables in favor of Coil async error fallbacks.

### [x] 8. Wasted 15-Minute Battery Wakeups & Slow `DocumentFile` IPC Overhead
- **Files:** `app/src/main/java/com/zynkart/rewind/worker/VaultWorkers.kt`, `app/src/main/java/com/zynkart/rewind/EchoVaultApp.kt`, `app/src/main/java/com/zynkart/rewind/data/repository/VaultRepository.kt`, `app/src/main/java/com/zynkart/rewind/worker/SafMediaSyncEngine.kt`
- **Status:** Fixed — periodic SAF sync now runs only when at least one watched folder is enabled (and cancels automatically when none are active), added `RequiresBatteryNotLow` constraints to periodic workers, and replaced `DocumentFile` traversal with single-cursor `DocumentsContract` queries.

### [x] 9. Conversation Splitting & Missing `activeNotifications` Backfill
- **Files:** `app/src/main/java/com/zynkart/rewind/service/NotificationParser.kt`, `app/src/main/java/com/zynkart/rewind/service/EchoNotificationListenerService.kt`
- **Status:** Fixed — aligned `shortcutId` conversation keys across `MessagingStyle` and `Standard` paths and added ordered `activeNotifications` backfill in `onListenerConnected()`.

### [x] 10. Crash & Formatting Edge Cases
- **Files:** `app/src/main/java/com/zynkart/rewind/service/NotificationParser.kt`, `app/src/main/java/com/zynkart/rewind/ui/components/OneUiComponents.kt`
- **Status:** Fixed — downsampled URI bitmap decoding to max 1080px, replaced `abs(hash) % size` with `Math.floorMod` in `VaultAvatar`, and replaced thread-unsafe `SimpleDateFormat` singletons with thread-safe, locale/timezone-reactive formatters respecting Android's 12h/24h clock setting.

---

## P2 — UX, Accessibility, Architecture & Build Optimizations (Completed)

### [x] 11. Thread Detail Navigation & Readability
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/screens/ThreadDetailScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/components/OneUiComponents.kt`
- **Status:** Fixed — added auto-scroll to the latest message on thread open and on new arrivals when near the bottom, inserted calendar date divider pills (`Today`, `Yesterday`, `EEE, MMM d`, `MMM d, yyyy`), added collapsible in-thread search + `All` / `Deleted` / `Edited` / `Media` filter chips, and cleaned up multi-revision edit histories so the latest text is not duplicated.

### [x] 12. Media Viewer & Fullscreen Dialog Polish
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/components/MediaViewerComponents.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/MediaVaultScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ThreadDetailScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultRoot.kt`
- **Status:** Fixed — added shared `ZoomableVaultImage` (pinch-to-zoom `1f..4f`, pan, double-tap toggle) and `FullscreenImageDialog` with `statusBarsPadding()` / `navigationBarsPadding()` safe-area insets, extracted cached video frame thumbnails via `MediaMetadataRetriever` for Media Vault grid tiles, and added **"Open with App"** (`Intent.ACTION_VIEW` via `FileProvider`) with biometric auto-lock suppression.

### [x] 13. Touch Target Accessibility, Battery Status Accuracy & Uninstalled App Pruning
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/screens/ChatsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ThreadDetailScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/VaultSettingsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultViewModel.kt`, `app/src/main/java/com/zynkart/rewind/data/repository/VaultRepository.kt`, `app/src/main/java/com/zynkart/rewind/data/local/EchoVaultDao.kt`
- **Status:** Fixed — enforced 48dp minimum touch targets on message copy and setup-card dismiss `IconButton`s, added live `PowerManager.isIgnoringBatteryOptimizations()` status across the setup checklist and Vault Settings, and pruned uninstalled apps without archived history during `syncInstalledApps()`.

### [x] 14. Search Debouncing, Wildcard Escaping & Query Cleanup
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/EchoVaultViewModel.kt`, `app/src/main/java/com/zynkart/rewind/data/local/EchoVaultDao.kt`, `app/src/main/java/com/zynkart/rewind/data/repository/VaultRepository.kt`
- **Status:** Fixed — debounced `_chatSearchQuery` (`200ms` when typing, instant on clear), escaped `%`, `_`, and `\` SQL `LIKE` wildcards with `ESCAPE '\'`, and replaced the redundant `combine(..., flowOf(Unit))` wrapper with `.map { it.toSet() }`.

### [x] 15. Build Size, Adaptive Icon, Localization & Test Coverage
- **Files:** `app/build.gradle.kts`, `app/proguard-rules.pro`, `app/src/main/res/drawable/ic_launcher_monochrome.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher.xml`, `app/src/main/res/mipmap-anydpi-v26/ic_launcher_round.xml`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultRoot.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ChatsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/BiometricLockOverlay.kt`, `app/src/test/java/com/zynkart/rewind/VaultUtilityUnitTest.kt`
- **Status:** Fixed — enabled R8 code and resource shrinking (`isMinifyEnabled = true`, `isShrinkResources = true`) with Room/WorkManager/Service ProGuard rules to strip unused Material extended icons from release APKs, added a dedicated transparent vector `ic_launcher_monochrome.xml` for Android 13+ Material You themed icons, wired shared `strings.xml` resources into navigation/search/lock UI, modularized media viewer components, and added `VaultUtilityUnitTest` alongside `NotificationParserUnitTest`. (Optional structural refactors such as package rename or `@Serializable` Navigation routes can be tackled separately if desired.)

---

## P3 — High-Value Features to Add Next (Completed)

### [x] 16. Per-Chat Ignore/Blocklist & Automatic 2FA/OTP Filter
- **Files:** `app/src/main/java/com/zynkart/rewind/data/local/Entities.kt`, `app/src/main/java/com/zynkart/rewind/data/local/EchoVaultDatabase.kt`, `app/src/main/java/com/zynkart/rewind/data/local/EchoVaultDao.kt`, `app/src/main/java/com/zynkart/rewind/service/NotificationParser.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ThreadDetailScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/components/VaultDialogs.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/VaultSettingsScreen.kt`
- **Status:** Implemented — upgraded Room to v3 (`MIGRATION_2_3`) with `ignored_conversations`, enforced blocklist checks inside `NotificationIngestionEngine.ingest()`, added mute/resume actions in Thread Detail and multi-select batch bar, and added a **Muted & Ignored Chats** manager in Vault Settings (alongside the P0 automatic 2FA/OTP filter).

### [x] 17. Thread Export, Encrypted Backup/Restore & Wipe Vault
- **Files:** `app/src/main/java/com/zynkart/rewind/data/storage/VaultBackupCrypto.kt`, `app/src/main/java/com/zynkart/rewind/data/storage/VaultBackupManager.kt`, `app/src/main/java/com/zynkart/rewind/data/storage/VaultFileManager.kt`, `app/src/main/java/com/zynkart/rewind/ui/components/VaultDialogs.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/VaultSettingsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultRoot.kt`, `app/src/main/java/com/zynkart/rewind/MainActivity.kt`
- **Status:** Implemented — added per-thread `.txt` and `.json` export via SAF `CreateDocument`, passphrase-protected PBKDF2-HMAC-SHA256 + AES-256-GCM `.rewind` encrypted backup export and merge-safe restore, and **Wipe Entire Vault** with confirmation dialog (plus biometric verification when app lock is enabled).

### [x] 18. Optional Quiet Deletion/Edit Alerts
- **Files:** `app/src/main/AndroidManifest.xml`, `app/src/main/java/com/zynkart/rewind/service/VaultAlertNotifier.kt`, `app/src/main/java/com/zynkart/rewind/service/EchoNotificationListenerService.kt`, `app/src/main/java/com/zynkart/rewind/data/prefs/VaultPreferences.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/VaultSettingsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultRoot.kt`
- **Status:** Implemented — added opt-in **Quiet Deletion & Edit Alerts** setting with runtime `POST_NOTIFICATIONS` permission flow on Android 13+, a silent `IMPORTANCE_LOW` notification channel, and live delete/edit event dispatch (skipping backfill notifications).

### [x] 19. Multi-Select Batch Actions & Tablet List-Detail Layout
- **Files:** `app/src/main/java/com/zynkart/rewind/ui/screens/ChatsScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/MediaVaultScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/screens/ThreadDetailScreen.kt`, `app/src/main/java/com/zynkart/rewind/ui/EchoVaultRoot.kt`
- **Status:** Implemented — added long-press multi-select batch bars with `BackHandler` exit for Chats (Select All, Pin/Unpin, Mute/Ignore, Delete) and Media Vault (Select All, Delete), plus a canonical two-pane List-Detail layout for Chats + Thread Detail on `Expanded` screens (`>= 840dp`).
