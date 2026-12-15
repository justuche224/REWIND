# Onboarding Revamp + Material 3 Expressive Foundation Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Replace Rewind's 5-step onboarding with a guided, verify-every-step wizard built on a new Material 3 Expressive theme, add `direct`/`play` build flavors, and replace the Chats setup banners with a live "Finish setup" card.

**Architecture:** A new `RewindTheme` (tape-aqua brand palette, true-black dark scheme, fixed status-color tokens, Expressive motion) wraps the app; legacy hard-coded constants stay but their accent is repointed to aqua. Onboarding becomes a pure, unit-tested step model (`OnboardingFlow`) plus pure evaluators (`MediaConnectionVerifier`, `SetupChecklist`), driven by thin Compose screens that share one `GuidedSystemStep` component implementing preview → go → verify.

**Tech Stack:** Kotlin 2.4, Jetpack Compose, Compose Material 3 1.5.0 (Expressive), DataStore Preferences, Room, JUnit4 + Robolectric 4.16 + Compose UI test.

**Spec:** `docs/superpowers/specs/2026-12-15-onboarding-revamp-design.md`

## Global Constraints

- Package `com.zynkart.rewind`; sources under `app/src/main/java/com/zynkart/rewind/`, unit tests under `app/src/test/java/com/zynkart/rewind/`.
- Build with Android Studio's JDK (already set in `~/.gradle/gradle.properties`). After Task 1, unit tests run with `./gradlew testDirectDebugUnitTest`.
- Robolectric tests must use `@Config(sdk = [36], application = android.app.Application::class)`: the real `EchoVaultApp` crashes under Robolectric (WorkManager not initialized).
- Commits: conventional prefix (`feat:`, `build:`, `refactor:`, `test:`), **no `Co-Authored-By` trailer**.
- Brand accent "tape aqua" `#4FD8D0` (dark primary), on-primary `#00302D`. Dark background/surface `#000000`.
- Status colors fixed in every scheme, never replaced by dynamic color: deleted `#FF6B7A`/container `#2F1218`, edited `#FFB74D`/`#2E210D`, media `#B39DFF`/`#221A3B`, live `#4ADE80`/`#102A1B` (current values in `ui/theme/Color.kt`).
- App is forced dark until all screens migrate; light scheme exists but is unused at runtime. Dynamic color defaults off.
- One accent only; no per-step accent hues, no gradients/glows, no emoji in UI chrome.
- Copy: plain words, never "Notification Listener"/"SAF"; "Continue" is the only forward label; "Not now" is the only decline label on guided steps; "Do this later" on media steps.
- Back: step 1 exits (first run) / closes (replay); otherwise previous step; never re-enter onboarding from Home.
- Existing users with `completed_onboarding = true` never see onboarding automatically; Settings replay keeps working.
- Reduce Motion (`Settings.Global.ANIMATOR_DURATION_SCALE == 0f`) collapses spatial motion to cross-fades.

## Review Focus

1. **User returns from Settings without changing anything** → guided step leaves "Checking…" within 2 s and shows the Failed state with "Try again", never stuck. Test in Task 9.
2. **Folder picker cancelled** (result `null`) → step returns to Preview silently; no error, no watched-folder row. Test in Task 9 and Task 12.
3. **Process death while in system Settings/picker** → relaunch restores the same step from the persisted id. Test in Task 4.
4. **User goes back to Pick apps and deselects an app** after its media step existed → step list recomputes and the current step stays valid. Test in Task 4.
5. **Access granted but listener not yet connected** → Test it waits up to 10 s for the ping, calls `requestRebindIfPermitted`, then shows an explanation with "Try again" instead of hanging. Test in Task 6.

---

### Task 1: `direct` / `play` build flavors

**Files:**
- Modify: `app/build.gradle.kts`, `scripts/release.sh`
- Create: `app/src/direct/AndroidManifest.xml`
- Test: `app/src/test/java/com/zynkart/rewind/BuildFlavorTest.kt`

**Interfaces:**
- Produces: `BuildConfig.HAS_BATTERY_DIALOG: Boolean` (`true` in `direct`, `false` in `play`); Gradle tasks `installDirectDebug`, `testDirectDebugUnitTest`, `bundlePlayRelease`, `assembleDirectRelease`.

- [ ] **Step 1: Add flavor dimension `distribution` with flavors `direct` and `play`** in `app/build.gradle.kts`; each sets `buildConfigField("boolean", "HAS_BATTERY_DIALOG", ...)`. No applicationId suffix (both ship as `com.zynkart.rewind`).
- [ ] **Step 2: Create `app/src/direct/AndroidManifest.xml`** declaring only `<uses-permission android:name="android.permission.REQUEST_IGNORE_BATTERY_OPTIMIZATIONS"/>`.
- [ ] **Step 3: Write `BuildFlavorTest`**

```kotlin
@Test fun directFlavorHasBatteryDialog() = assertTrue(BuildConfig.HAS_BATTERY_DIALOG)
```

- [ ] **Step 4: Run** `./gradlew testDirectDebugUnitTest --tests com.zynkart.rewind.BuildFlavorTest` → PASS.
- [ ] **Step 5: Verify manifests** — `./gradlew assembleDirectDebug assemblePlayDebug`, then `$ANDROID_HOME/build-tools/36.0.0/aapt2 dump permissions` on each APK: `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` present in direct, absent in play.
- [ ] **Step 6: Update `scripts/release.sh`**: `bundle` → `./gradlew bundlePlayRelease` (output `app/build/outputs/bundle/playRelease/app-play-release.aab`); `apk` → `./gradlew assembleDirectRelease` (output `app/build/outputs/apk/direct/release/app-direct-release.apk`). Update the echoed paths.
- [ ] **Step 7: Commit** `build: add direct and play flavors`.

### Task 2: Upgrade to Material 3 1.5.0

**Files:**
- Modify: `gradle/libs.versions.toml`, `app/build.gradle.kts`

- [ ] **Step 1: Bump Compose.** Set `composeBom` to the newest stable BOM whose mapping (developer.android.com/develop/ui/compose/bom/bom-mapping) lists `material3` 1.5.0; if no BOM maps it yet, keep the BOM and add an explicit `material3 = "1.5.0"` version on `androidx-compose-material3`. Bump `activityCompose`, `lifecycle*` and `navigationCompose` only if the new Compose requires it (compile errors say so).
- [ ] **Step 2: Fix compile errors and deprecations that are errors** across existing screens without changing their look.
- [ ] **Step 3: Run** `./gradlew assembleDirectDebug testDirectDebugUnitTest` → BUILD SUCCESSFUL, all existing tests pass.
- [ ] **Step 4: Commit** `build: upgrade Compose Material 3 to 1.5.0`.

(Visual check of legacy screens happens in Task 16 on device.)

### Task 3: `RewindTheme` and legacy accent repoint

**Files:**
- Create: `ui/theme/RewindTheme.kt`, `ui/theme/RewindColorSchemes.kt`, `ui/theme/StatusColors.kt`
- Modify: `ui/theme/Theme.kt` (make `EchoVaultTheme` delegate to `RewindTheme`), `ui/theme/Color.kt`
- Test: `app/src/test/java/com/zynkart/rewind/ui/theme/RewindThemeTest.kt`

**Interfaces:**
- Produces:
  - `@Composable fun RewindTheme(useDynamicColor: Boolean = false, forceDark: Boolean = true, content: @Composable () -> Unit)` — applies color scheme, existing `Typography` from `Type.kt`, shapes, and `MotionScheme.expressive()`.
  - `internal val RewindDarkColorScheme: ColorScheme`, `internal val RewindLightColorScheme: ColorScheme`
  - `@Immutable data class StatusColors(val deleted: Color, val deletedContainer: Color, val edited: Color, val editedContainer: Color, val media: Color, val mediaContainer: Color, val live: Color, val liveContainer: Color)`; `val DefaultStatusColors: StatusColors`; `val LocalStatusColors: ProvidableCompositionLocal<StatusColors>`; `object RewindTheme { val status: StatusColors @Composable @ReadOnlyComposable get() }`
  - Shape rule (state it in a KDoc on the shapes val): actions are pills (`CircleShape`), cards `24.dp`, list items/inputs `16.dp`, chips `8.dp`.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun darkSchemeIsTrueBlackWithAquaPrimary() {
    assertEquals(Color(0xFF4FD8D0), RewindDarkColorScheme.primary)
    assertEquals(Color(0xFF00302D), RewindDarkColorScheme.onPrimary)
    assertEquals(Color(0xFF000000), RewindDarkColorScheme.background)
    assertEquals(Color(0xFF000000), RewindDarkColorScheme.surface)
}
@Test fun statusColorsAreFixed() {
    assertEquals(Color(0xFFFF6B7A), DefaultStatusColors.deleted)
    assertEquals(Color(0xFFFFB74D), DefaultStatusColors.edited)
    assertEquals(Color(0xFFB39DFF), DefaultStatusColors.media)
    assertEquals(Color(0xFF4ADE80), DefaultStatusColors.live)
}
@Test fun legacyAccentRepointedToAqua() = assertEquals(Color(0xFF4FD8D0), OneUiBlue)
```

Plus a Robolectric Compose test `dynamicColorDoesNotChangeStatusColors`: render `RewindTheme(useDynamicColor = true)` and assert `RewindTheme.status == DefaultStatusColors`.

- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*RewindThemeTest*'` → FAIL (unresolved references).
- [ ] **Step 3: Implement.** Dark scheme: primary `#4FD8D0`, onPrimary `#00302D`, primaryContainer `#00504B`, onPrimaryContainer `#8FEDE7`, background/surface/surfaceContainerLowest `#000000`, surfaceContainerLow `#0B0B0E`, surfaceContainer `#141418`, surfaceContainerHigh `#1D1D24`, surfaceContainerHighest `#262630`, onSurface `#F2F4F8`, onSurfaceVariant `#9CA3B0`, outline `#3A3A46`, outlineVariant `#282833`, error `#FF6B7A`. Remaining roles and the full light scheme: generate from seed `#4FD8D0` (Material Theme Builder, "fidelity" scheme) and paste values. Dynamic color only on API 31+ and only when `useDynamicColor`; dark dynamic schemes keep `background`/`surface` overridden to `#000000`. In `Color.kt`: `OneUiBlue = 0xFF4FD8D0`, `OneUiBlueBright = 0xFF8FEDE7`, `OneUiBlueContainer = 0xFF0F3533`, `OneUiOnBlue = 0xFF00302D`.
- [ ] **Step 4: Run** the tests → PASS; `./gradlew assembleDirectDebug` → success.
- [ ] **Step 5: Commit** `feat(theme): add RewindTheme with tape-aqua palette and status tokens`.

### Task 4: Onboarding step model and persistence

**Files:**
- Create: `ui/screens/onboarding/flow/OnboardingStep.kt`, `ui/screens/onboarding/flow/OnboardingFlow.kt`
- Modify: `data/prefs/VaultPreferences.kt` (key `onboarding_step`, string), `ui/EchoVaultViewModel.kt`
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/OnboardingFlowTest.kt`

**Interfaces:**
- Consumes: `SocialMediaFolderCatalog.POPULAR_APPS: List<PopularAppFolderGroup>` (`appKey`, `packageNames`).
- Produces:
  - `sealed interface OnboardingStep { val id: String }` with `Welcome("welcome")`, `Access("access")`, `TestIt("test")`, `PickApps("apps")`, `data class ConnectMedia(val appKey: String)` (id `"media:$appKey"`), `KeepRunning("battery")`, `Done("done")`.
  - `object OnboardingFlow`:
    - `fun steps(selectedPackages: Set<String>, accessGranted: Boolean, catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS): List<OnboardingStep>` — order: Welcome, Access, TestIt (only if `accessGranted`), PickApps, one ConnectMedia per catalog group whose `packageNames` intersect `selectedPackages` (catalog order), KeepRunning, Done.
    - `fun next(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep`
    - `fun previous(current: OnboardingStep, steps: List<OnboardingStep>): OnboardingStep?` (null on Welcome)
    - `fun restore(savedId: String?, steps: List<OnboardingStep>): OnboardingStep` — exact id if present; a `media:` id no longer in the list → first step after PickApps; `test` when TestIt absent → PickApps; null/unknown → Welcome.
  - `VaultSettings.onboardingStepId: String?`; `suspend fun VaultPreferences.setOnboardingStepId(id: String?)`; `EchoVaultViewModel.saveOnboardingStep(step: OnboardingStep)`; `completeOnboarding()` also clears the step id.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun fullOrderWithAccessAndWhatsAppTelegram() {
    val s = OnboardingFlow.steps(setOf("com.whatsapp", "org.telegram.messenger"), accessGranted = true)
    assertEquals(listOf("welcome","access","test","apps","media:whatsapp","media:telegram","battery","done"), s.map { it.id })
}
@Test fun declinedAccessSkipsTestIt() =
    assertFalse(OnboardingFlow.steps(emptySet(), accessGranted = false).any { it is OnboardingStep.TestIt })
@Test fun appsWithoutFoldersGetNoMediaStep() =
    assertTrue(OnboardingFlow.steps(setOf("com.google.android.apps.messaging"), true).none { it is OnboardingStep.ConnectMedia })
@Test fun restoreDeselectedMediaStepFallsForward() {   // Review Focus 4
    val s = OnboardingFlow.steps(setOf("org.telegram.messenger"), true)
    assertEquals("media:telegram", OnboardingFlow.restore("media:whatsapp", s).id)
}
@Test fun restoreAfterProcessDeath() {                  // Review Focus 3
    val s = OnboardingFlow.steps(setOf("com.whatsapp"), true)
    assertEquals("media:whatsapp", OnboardingFlow.restore("media:whatsapp", s).id)
    assertEquals("welcome", OnboardingFlow.restore(null, s).id)
}
@Test fun previousOfWelcomeIsNull() = assertNull(OnboardingFlow.previous(OnboardingStep.Welcome, OnboardingFlow.steps(emptySet(), true)))
```

(`org.telegram.messenger` is in the Telegram group; `com.google.android.apps.messaging` is in no catalog group.)

- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*OnboardingFlowTest*'` → FAIL.
- [ ] **Step 3: Implement** `OnboardingStep`, `OnboardingFlow`, the preference key, and the view-model methods.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): add step model with persistence`.

### Task 5: Media verification and setup checklist logic

**Files:**
- Create: `ui/screens/onboarding/flow/MediaConnectionVerifier.kt`, `ui/screens/onboarding/flow/SetupChecklist.kt`
- Modify: `data/prefs/VaultPreferences.kt` (key `dismissed_setup_items`, string set)
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/MediaConnectionVerifierTest.kt`, `.../SetupChecklistTest.kt`

**Interfaces:**
- Consumes: `SafFolderPathHelper.extractRelativePath(treeUriString)`, `SafFolderPathHelper.resolvePresetCoverage(preset, watchedFolders)`, `PopularFolderPreset.allCandidatePaths()`, `displayBreadcrumb()`.
- Produces:
  - `sealed interface MediaConnectResult { data class Connected(val coverage: Coverage) ; data class WrongFolder(val pickedLabel: String, val expectedBreadcrumb: String) }`, `enum class Coverage { EXACT, PARENT, SUBFOLDER }`
  - `object MediaConnectionVerifier { fun evaluate(preset: PopularFolderPreset, pickedTreeUri: String): MediaConnectResult }` — compares normalized relative path of the pick against `preset.allCandidatePaths()`: equal → EXACT; candidate starts with `"$picked/"` → PARENT; picked starts with `"$candidate/"` → SUBFOLDER; else WrongFolder (label = last path segment of the pick, or "that folder" if unparsable).
  - `sealed interface SetupItem { val id: String }`: `AccessOff("access")` (never dismissible), `BatteryRestricted("battery")`, `MediaMissing(val appKey: String, val appName: String)` (id `"media:$appKey"`).
  - `object SetupChecklist { fun compute(hasAccess: Boolean, batteryUnrestricted: Boolean, enabledPackages: Set<String>, watchedFolders: List<WatchedFolderEntity>, dismissedIds: Set<String>, catalog: List<PopularAppFolderGroup> = SocialMediaFolderCatalog.POPULAR_APPS): List<SetupItem> }` — AccessOff first; MediaMissing when the group's `primaryPreset` coverage is `NotConnected` or `Paused`; dismissed ids filtered except AccessOff.
  - `VaultSettings.dismissedSetupItemIds: Set<String>`; `VaultPreferences.dismissSetupItem(id: String)`.

- [ ] **Step 1: Write failing tests** — build tree URIs as `content://com.android.externalstorage.documents/tree/primary%3A<path>` with `/` encoded as `%2F`.

```kotlin
@Test fun exactWhatsAppMediaIsConnected()      // Android/media/com.whatsapp/WhatsApp/Media → Connected(EXACT)
@Test fun parentFolderCounts()                 // Android/media/com.whatsapp → Connected(PARENT)
@Test fun subfolderCounts()                    // .../WhatsApp/Media/WhatsApp Images → Connected(SUBFOLDER)
@Test fun downloadsIsWrongFolder() {
    val r = MediaConnectionVerifier.evaluate(whatsAppPrimary, tree("Download"))
    assertEquals(MediaConnectResult.WrongFolder("Download", whatsAppPrimary.displayBreadcrumb()), r)
}
@Test fun accessOffAlwaysFirstAndNotDismissible() {
    val items = SetupChecklist.compute(false, false, emptySet(), emptyList(), dismissedIds = setOf("access","battery"))
    assertEquals(listOf("access"), items.map { it.id })
}
@Test fun selectedAppWithoutFolderIsMissing()  // enabled com.whatsapp, no folders → contains "media:whatsapp"
@Test fun connectedParentClearsMediaItem()     // watched Android/media/com.whatsapp enabled → no "media:whatsapp"
@Test fun dismissedMediaItemHidden()
```

- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*MediaConnectionVerifierTest*' --tests '*SetupChecklistTest*'` → FAIL.
- [ ] **Step 3: Implement** both objects and the preference.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): add media verifier and setup checklist`.

### Task 6: Test notification and liveness ping

**Files:**
- Create: `service/OnboardingTestNotification.kt`
- Modify: `service/EchoNotificationListenerService.kt`
- Test: `app/src/test/java/com/zynkart/rewind/service/OnboardingTestNotificationTest.kt`

**Interfaces:**
- Produces:
  - `object OnboardingTestNotification { const val CHANNEL_ID = "rewind_setup_test"; const val TAG = "rewind_onboarding_test"; const val NOTIFICATION_ID = 4711; fun post(context: Context): Boolean /* false if not allowed */; fun cancel(context: Context); fun isTestNotification(pkg: String, ownPackage: String, tag: String?): Boolean }`
  - `EchoNotificationListenerService.testPingAt: StateFlow<Long?>` — set to `System.currentTimeMillis()` when a test notification is seen; never archived.
  - `suspend fun awaitTestPing(postedAt: Long, ping: StateFlow<Long?>, timeoutMs: Long = 10_000): Boolean` (in the same file as the object).
- Copy (exact): title `Rewind test`, text `If you can read this in Rewind, it's saving your messages.`

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun recognisesOwnTestNotificationOnly() {
    assertTrue(OnboardingTestNotification.isTestNotification("com.zynkart.rewind", "com.zynkart.rewind", "rewind_onboarding_test"))
    assertFalse(OnboardingTestNotification.isTestNotification("com.zynkart.rewind", "com.zynkart.rewind", null))
    assertFalse(OnboardingTestNotification.isTestNotification("com.whatsapp", "com.zynkart.rewind", "rewind_onboarding_test"))
}
@Test fun awaitPingTimesOut() = runTest {          // Review Focus 5
    assertFalse(awaitTestPing(postedAt = 1_000, ping = MutableStateFlow(null), timeoutMs = 10_000))
}
@Test fun awaitPingIgnoresStalePing() = runTest {
    val f = MutableStateFlow<Long?>(500); assertFalse(awaitTestPing(1_000, f, 10_000))
}
@Test fun awaitPingSucceeds() = runTest {
    val f = MutableStateFlow<Long?>(null); launch { delay(200); f.value = 1_500 }
    assertTrue(awaitTestPing(1_000, f, 10_000))
}
```

- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*OnboardingTestNotificationTest*'` → FAIL.
- [ ] **Step 3: Implement.** In `onNotificationPosted`, before the existing `if (pkg == applicationContext.packageName) return`, check `isTestNotification(pkg, packageName, sbn.tag)`: if true, update `testPingAt` and return (no archive).
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(service): add onboarding test notification liveness ping`.

### Task 7: System entry points

**Files:**
- Create: `ui/screens/onboarding/flow/SystemSetupIntents.kt`
- Modify: `ui/EchoVaultRoot.kt` (`openSystemNotificationListenerSettings` and `openSystemBatterySettings` delegate here)
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/SystemSetupIntentsTest.kt` (Robolectric)

**Interfaces:**
- Produces: `object SystemSetupIntents { fun notificationAccess(context: Context, sdkInt: Int = Build.VERSION.SDK_INT): Intent; fun battery(context: Context, hasBatteryDialog: Boolean = BuildConfig.HAS_BATTERY_DIALOG): Intent; fun batteryFallback(context: Context): Intent }`
  - `notificationAccess`: API ≥ 30 → `Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` with `EXTRA_NOTIFICATION_LISTENER_COMPONENT_NAME` = `ComponentName(context, EchoNotificationListenerService::class.java).flattenToString()`; else `ACTION_NOTIFICATION_LISTENER_SETTINGS`.
  - `battery`: dialog → `ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS` with `package:<pkg>` data; else `ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS`. Fallback = app details settings (existing behavior). Callers try fallback when `startActivity` throws.

- [ ] **Step 1: Write failing tests** asserting action, extra and data for: sdk 36 detail intent, sdk 29 list intent, battery with dialog, battery without dialog.
- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*SystemSetupIntentsTest*'` → FAIL.
- [ ] **Step 3: Implement** and switch `EchoVaultRoot` helpers to it.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): open Rewind's own access switch and flavor-aware battery entry`.

### Task 8: Media folder probe

**Files:**
- Create: `ui/screens/onboarding/flow/MediaFolderProbe.kt`

**Interfaces:**
- Produces: `data class MediaProbeResult(val mediaCount: Int, val latestMediaUri: Uri?, val countIsCapped: Boolean)`; `object MediaFolderProbe { suspend fun probe(context: Context, treeUri: Uri, maxFiles: Int = 2000): MediaProbeResult }` — on `Dispatchers.IO`; walks the tree via `DocumentsContract` child queries (not `DocumentFile.listFiles` per file), counts `image/*` and `video/*`, tracks max `COLUMN_LAST_MODIFIED`, skips names starting with `.` and folders named `Sent`/`.Statuses`, stops at `maxFiles` and sets `countIsCapped`.

- [ ] **Step 1: Implement** (device-verified in Task 16; Robolectric's documents provider can't model a SAF tree).
- [ ] **Step 2: Build** `./gradlew assembleDirectDebug` → success.
- [ ] **Step 3: Commit** `feat(onboarding): add media folder probe for connection proof`.

### Task 9: `GuidedSystemStep` component and system-screen previews

**Files:**
- Create: `ui/screens/onboarding/guided/GuidedSystemStep.kt`, `ui/screens/onboarding/guided/SystemScreenPreviews.kt`
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/GuidedSystemStepTest.kt` (Robolectric + `createComposeRule`)

**Interfaces:**
- Consumes: `RewindTheme`, `RewindTheme.status`.
- Produces:
  - `enum class GuidedPhase { PREVIEW, CHECKING, SUCCESS, FAILED }`
  - `@Composable fun GuidedSystemStep(stepLabel: String, title: String, body: String, previewCaption: String, preview: @Composable () -> Unit, primaryLabel: String, secondaryLabel: String, phase: GuidedPhase, successContent: @Composable () -> Unit, failureTitle: String, onPrimary: () -> Unit, onSecondary: () -> Unit, onContinue: () -> Unit, modifier: Modifier = Modifier)`
  - `@Composable fun rememberGuidedPhase(isSatisfied: () -> Boolean, launchedAway: Boolean, onResumeCheck: () -> Unit, checkingTimeoutMs: Long = 2_000): MutableState<GuidedPhase>` — on lifecycle `ON_RESUME` after a launch: CHECKING, call `onResumeCheck()`, then SUCCESS if `isSatisfied()` else FAILED once the timeout elapses.
  - Previews (Compose-drawn, no bitmaps): `NotificationAccessSwitchPreview()`, `NotificationAccessListPreview()`, `FolderPickerPreview(breadcrumb: String)` (highlights "Use this folder" then "Allow"), `BatteryDialogPreview()`, `BatteryListPreview()`. Each shows the control to tap with an aqua outline and a caption arrow, as in the approved mockup.
  - Layout rules: content in a vertically scrolling column that **starts at scroll 0**, a pinned bottom action area with a top scrim fading content under it, safe-drawing insets. CHECKING uses Expressive `LoadingIndicator`; SUCCESS uses a shape-morphing check (`MaterialShapes` morph) unless Reduce Motion.

- [ ] **Step 1: Write failing UI tests**

```kotlin
@Test fun previewShowsPrimaryAndNotNow()          // nodes "Open settings" and "Not now" displayed
@Test fun returningUnchangedEndsInFailedWithTryAgain() // Review Focus 1: phase CHECKING → after 2_000ms clock advance → text "Try again" displayed
@Test fun returningSatisfiedShowsContinue()
@Test fun cancelledPickerStaysInPreview()          // Review Focus 2: no launch recorded → resume leaves PREVIEW
```

Drive `ON_RESUME` with a `TestLifecycleOwner` provided via `LocalLifecycleOwner`; advance time with `composeRule.mainClock`.

- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*GuidedSystemStepTest*'` → FAIL.
- [ ] **Step 3: Implement** component, phase helper and previews.
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): add guided preview-go-verify step component`.

### Task 10: New onboarding host, Welcome and Done; wire into root

**Files:**
- Create: `ui/screens/onboarding/OnboardingHost.kt`, `ui/screens/onboarding/steps/WelcomeStep.kt`, `ui/screens/onboarding/steps/DoneStep.kt`
- Modify: `ui/EchoVaultRoot.kt` (replace `OnboardingScreen(...)` call with `OnboardingHost(...)`; drop the "Skip" path), `MainActivity.kt` only if theme entry changes
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/OnboardingHostTest.kt`

**Interfaces:**
- Consumes: `OnboardingFlow`, `OnboardingStep`, `SetupChecklist`, `EchoVaultViewModel.saveOnboardingStep`, `completeOnboarding`.
- Produces: `@Composable fun OnboardingHost(isReplay: Boolean, savedStepId: String?, state: OnboardingUiState, actions: OnboardingActions, onExitApp: () -> Unit, onFinished: () -> Unit)`; `data class OnboardingUiState(hasNotificationAccess: Boolean, isListenerConnected: Boolean, isBatteryUnrestricted: Boolean, hasPostNotificationPermission: Boolean, monitoredApps: List<MonitoredAppEntity>, isMonitoredAppsLoading: Boolean, watchedFolders: List<WatchedFolderEntity>)`; `class OnboardingActions(...)` holding the lambdas later steps need (open access, request post-notifications, toggle app, enable apps, refresh apps, pick folder at preset → result callback, open battery). Later tasks add their step composables into the host's `when`.
- Welcome copy (exact): title `Never miss what they unsent.`; body `Rewind keeps a private copy of your chat notifications, so deleted and edited messages stay readable.`; privacy line `Everything stays on this phone. No accounts, no cloud.`; button `Get started`. Animation: a message card that gets a "Deleted" chip while the text stays, looping ≤ 4 s, static under Reduce Motion.
- Done copy: title `You're all set` when checklist empty; otherwise `Almost there` with the remaining `SetupItem`s listed; if `AccessOff` remains, the line `Rewind is paused until you turn on access.` and a `Turn on access` button. Final button `Start using Rewind`.
- Step transitions: shared-axis horizontal with Expressive spatial spring; progress shown as an Expressive wavy/linear progress indicator (fraction = index / lastIndex), no "STEP X OF Y" label in caps.

- [ ] **Step 1: Write failing tests**

```kotlin
@Test fun firstRunBackOnWelcomeExitsApp()      // Espresso.pressBack → onExitApp called
@Test fun replayBackOnWelcomeFinishes()        // isReplay=true → onFinished called
@Test fun resumesSavedStep()                    // savedStepId="apps" → PickApps step content shown
@Test fun doneWithAccessOffShowsPausedLine()
```

- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*OnboardingHostTest*'` → FAIL.
- [ ] **Step 3: Implement** host (persist step on every change via `saveOnboardingStep`), Welcome, Done; wire into `EchoVaultRoot`; `completed_onboarding` set only from Done.
- [ ] **Step 4: Run** → PASS; `./gradlew installDirectDebug` builds.
- [ ] **Step 5: Commit** `feat(onboarding): new onboarding host with welcome and done`.

### Task 11: Access and Test it steps

**Files:**
- Create: `ui/screens/onboarding/steps/AccessStep.kt`, `ui/screens/onboarding/steps/TestItStep.kt`
- Modify: `ui/screens/onboarding/OnboardingHost.kt`, `ui/EchoVaultRoot.kt` (post-notification launcher result → actions)
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/AccessAndTestStepTest.kt`

**Interfaces:**
- Consumes: `GuidedSystemStep`, `rememberGuidedPhase`, `SystemSetupIntents.notificationAccess`, `NotificationAccessSwitchPreview` (API ≥ 30) / `NotificationAccessListPreview`, `OnboardingTestNotification`, `awaitTestPing`, `EchoNotificationListenerService.testPingAt`, `requestRebindIfPermitted`.
- Access copy: title `Let Rewind see your chat notifications`; body `That's how it saves messages before they're deleted. Keep chat notifications turned on in your apps too.`; caption `You'll see this. Turn on the switch next to Rewind, then come back.`; primary `Open settings`; failure `Access is still off`. "Not now" advances via `OnboardingFlow.steps(..., accessGranted = false)`.
- Test it: if API ≥ 33 and no post permission, primary `Send a test` requests `POST_NOTIFICATIONS` first (rationale line `So Rewind can send you a test and quiet alerts.`); grant also calls `setAlertOnDeleteOrEdit(true)`. Then `post()`, `awaitTestPing(timeout 10 s)`; on success title `It's working` and the caught test shown as a message card; on timeout call `requestRebindIfPermitted` and show `Rewind didn't catch it yet` + `Try again`. If permission denied: show `Notifications are off for Rewind, so we can't send a test. Rewind will still save your chats.` and `Continue`.

- [ ] **Step 1: Write failing tests** — `notNowSkipsTestIt` (host moves Access → PickApps), `deniedPostPermissionStillContinues`, `timeoutShowsTryAgain` (fake `testPingAt` never set, advance 10 s).
- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*AccessAndTestStepTest*'` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): guided access step and live test`.

### Task 12: Pick apps and Connect media steps

**Files:**
- Create: `ui/screens/onboarding/steps/PickAppsStep.kt`, `ui/screens/onboarding/steps/ConnectMediaStep.kt`
- Modify: `ui/screens/onboarding/OnboardingHost.kt`, `ui/EchoVaultRoot.kt` (folder launcher returns the picked `Uri?` to the active media step before `addWatchedSafFolder`), `ui/EchoVaultViewModel.kt`
- Test: `app/src/test/java/com/zynkart/rewind/onboarding/ConnectMediaStepTest.kt`

**Interfaces:**
- Consumes: `MediaConnectionVerifier.evaluate`, `MediaFolderProbe.probe`, `FolderPickerPreview`, `PopularAppFolderGroup.primaryPreset/subPresets/autoDownloadTip`, `SafFolderPathHelper.buildInitialDocumentUri`.
- Produces: `suspend fun EchoVaultViewModel.connectFolderForStep(preset: PopularFolderPreset, pickedUri: Uri): MediaConnectResult` — evaluates first; only `Connected` results call the existing `addWatchedSafFolder` path; `WrongFolder` releases the persisted permission (`releasePersistableUriPermission`) and adds nothing.
- Pick apps: title `Which chats should Rewind save?`; messaging apps pre-enabled (existing behavior); search field; `Continue`. Rows use list-item shape (16 dp), switch trailing, no status subtitle wall.
- Connect media copy: title `Back up {appName} photos and videos`; caption `Android will open {breadcrumb}. Tap "Use this folder", then "Allow".`; primary `Choose folder`; secondary `Do this later`; success `Connected` + `Found {n} photos and videos` (`{n}+` when capped) with latest thumbnail via Coil; zero media → `Connected. New photos will show up here as they arrive.`; wrong folder → `That's {pickedLabel} — we need {breadcrumb}` + `Try again`. Below success: optional rows `Also back up {subPreset.title}` for `subPresets` not already covered, each its own pick. The group's `autoDownloadTip` shows on the step.

- [ ] **Step 1: Write failing tests** — `wrongFolderShowsTryAgainAndAddsNothing`, `zeroMediaIsSuccess`, `cancelledPickReturnsToPreview` (Review Focus 2: callback with `null`), `doThisLaterAdvances`.
- [ ] **Step 2: Run** `./gradlew testDirectDebugUnitTest --tests '*ConnectMediaStepTest*'` → FAIL.
- [ ] **Step 3: Implement.**
- [ ] **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): pick apps and guided media connection with proof`.

### Task 13: Keep it running step

**Files:**
- Create: `ui/screens/onboarding/steps/KeepRunningStep.kt`
- Modify: `ui/screens/onboarding/OnboardingHost.kt`

**Interfaces:**
- Consumes: `SystemSetupIntents.battery/batteryFallback`, `BuildConfig.HAS_BATTERY_DIALOG`, `BatteryDialogPreview` / `BatteryListPreview`, `GuidedSystemStep`.
- Copy: title `Keep Rewind running in the background`; body `Some phones pause apps to save battery, and Rewind would miss messages.`; caption (dialog) `Tap "Allow" on the next screen.`; caption (list) `Find Rewind, choose "Allow" or "Unrestricted", then come back.`; primary `Allow`; failure `Rewind can still be paused`.

- [ ] **Step 1: Write failing test** `KeepRunningStepTest.alreadyUnrestrictedShowsSuccessImmediately`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement.** **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(onboarding): guided battery step per flavor`.

### Task 14: "Finish setup" card on Chats

**Files:**
- Create: `ui/components/FinishSetupCard.kt`
- Modify: `ui/screens/ChatsScreen.kt` (remove the access-off banner and dismissible tip banner, lines ~343–450; render the card), `ui/EchoVaultRoot.kt` (compute items with `SetupChecklist.compute`; card actions open the same guided step screens as standalone full-screen destinations reusing the step composables)
- Test: `app/src/test/java/com/zynkart/rewind/ui/FinishSetupCardTest.kt`

**Interfaces:**
- Consumes: `SetupChecklist`, `SetupItem`, `VaultPreferences.dismissSetupItem`, step composables from Tasks 11–13.
- Produces: `@Composable fun FinishSetupCard(items: List<SetupItem>, onOpen: (SetupItem) -> Unit, onDismiss: (SetupItem) -> Unit, modifier: Modifier = Modifier)` — hidden when `items` empty; `AccessOff` renders as `Rewind is paused` / `Turn on access so it can save your chats.` with no dismiss control; others as checklist rows with a dismiss icon button.

- [ ] **Step 1: Write failing tests** — `emptyItemsRendersNothing`, `accessOffHasNoDismiss`, `dismissCallsCallbackWithItem`.
- [ ] **Step 2: Run** → FAIL. **Step 3: Implement** and replace the banners. **Step 4: Run** → PASS.
- [ ] **Step 5: Commit** `feat(chats): replace setup banners with live finish-setup card`.

### Task 15: Remove old onboarding and relocate tips

**Files:**
- Delete: `ui/screens/onboarding/OnboardingScreen.kt`, `ui/screens/onboarding/OnboardingSetupSteps.kt`
- Modify: `ui/screens/VaultSettingsScreen.kt` (add a small "Good to know" block: 2FA codes are skipped automatically; biometric lock available above), unused strings in `res/values/strings.xml`

- [ ] **Step 1: Delete files, remove dead references and strings.**
- [ ] **Step 2: Run** `./gradlew assembleDirectDebug assemblePlayDebug testDirectDebugUnitTest` → all green; `grep -rn "OnboardingSetupSteps\|TipsStepContent" app/src` → no matches.
- [ ] **Step 3: Commit** `refactor(onboarding): remove legacy onboarding`.

### Task 16: On-device verification (owner's Samsung, Android 16)

Needs the phone plugged in; ask the owner first. Before every `adb shell input` tap, confirm `dumpsys activity activities | grep topResumedActivity` shows `com.zynkart.rewind`; stop if not.

- [ ] **Step 1: Fresh install, direct flavor:** `adb uninstall com.zynkart.rewind; ./gradlew installDirectDebug`. Walk the whole flow granting everything; screenshot each step. Expected: test notification caught; WhatsApp folder shows a real count and thumbnail; battery one-tap dialog; Done says "You're all set"; back from Home exits app.
- [ ] **Step 2: Decline paths:** reinstall; "Not now" on access → Test it skipped → Done shows paused line → Chats shows non-dismissible "Rewind is paused".
- [ ] **Step 3: Failure paths:** return from Settings without toggling (Failed + Try again within 2 s); pick Downloads for WhatsApp (wrong-folder message, no folder added); cancel picker (back to preview); kill app via `adb shell am kill` while in picker, relaunch (same step).
- [ ] **Step 4: Play flavor:** `./gradlew installPlayDebug`; battery step opens the settings list with list preview.
- [ ] **Step 5: Upgrade path:** install the pre-revamp build (`git stash`/checkout `4e743b2`), complete old onboarding, then install new build → no onboarding shown; Settings → replay works.
- [ ] **Step 6: Legacy screens after Material upgrade:** open Chats, a thread, Media, viewer, Settings, App picker, each sheet/dialog; screenshot; nothing shifted or broken; accent is aqua.
- [ ] **Step 7: Reduce Motion + font scale:** `adb shell settings put global animator_duration_scale 0` and `adb shell settings put system font_scale 1.3`; re-walk onboarding; restore both settings afterwards.
- [ ] **Step 8: Record findings**; fix defects in their owning task's files, re-run tests, commit `fix(onboarding): <defect>`.
