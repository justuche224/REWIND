# Onboarding revamp + Material 3 Expressive foundation — design

Date: 2026-12-15
Status: draft, pending approval

## Intent

Rewind only works after the user completes setup that happens largely *outside* the app: granting notification access in Android Settings, picking media folders in Android's folder picker, and exempting the app from battery restrictions. The owner has had to talk real users through the current onboarding by hand. The goal is an onboarding that a non-technical person completes alone, ends with Rewind demonstrably working, and looks like a premium, current Android app rather than a template.

At the same time the app moves from a hand-rolled Samsung One UI look (hard-coded colors, dark only) to Material 3 Expressive. Onboarding is the first surface built fully on the new system.

## Goals

- A first-time user reaches a working Rewind (notification access on, apps chosen) without help, and is guided through media backup and battery setup with the same hand-holding.
- Every trip into Android system UI follows one pattern: **preview → go → verify** (see below). No step leaves the user wondering whether it worked.
- The user sees proof it works: a live captured test notification, and real media found in a connected folder.
- A real Material 3 Expressive theme (color, shape, type, motion) exists and onboarding is built entirely from it.
- The rest of the app shares the new brand accent immediately, without being restyled yet.

## Non-goals

- Migrating Chats, Media, Thread, Settings, App Picker, dialogs and sheets to the new theme. That is follow-up work, screen by screen.
- Shipping light mode to users in this phase (built, switched off — see Constraints).
- The "Use wallpaper colors" toggle UI in Settings. The theme supports dynamic color; the Settings switch lands with the Settings screen migration. Until then dynamic color is off.
- Changes to capture, parsing, storage or sync logic beyond the test-notification liveness hook described below.

## Anti-goals (failure even if it technically works)

- A "Skip" that marks onboarding complete and drops the user into an app that captures nothing and says nothing.
- Users bounced into Android Settings with no idea what to tap, or returning with no confirmation.
- The test notification being archived as if it were a real chat message.
- Template look: multiple accent hues, gradient glows, feature-card walls, emoji in chrome.
- Already-onboarded users being forced through onboarding again after the update.

## Constraints

- Kotlin + Jetpack Compose, single-activity app (`MainActivity` → `EchoVaultRoot`). minSdk 24, targetSdk 36.
- Compose BOM is `2024.09.00` (material3 1.3). Material 3 Expressive components became stable in **material3 1.5.0** (Dec 2026). The BOM/material3 must be upgraded; this touches every screen's compile and possibly appearance.
- Existing screens use ~650 references to hard-coded color constants in `ui/theme/Color.kt` (`OneUiBlue`, `AmoledBlack`, `TextPrimary`, …) across 17 files.
- Light mode: the light scheme is built and previewable, but the app is forced dark until all screens are migrated, so users never see light onboarding followed by a dark Home.
- Persisted settings live in DataStore (`data/prefs/VaultPreferences.kt`); onboarding completion is `completed_onboarding`.
- Notification listener ignores its own package today (`service/EchoNotificationListenerService.kt`, `if (pkg == applicationContext.packageName) return`).
- Folder picking uses `OpenDocumentTreeAtUriContract` in `ui/EchoVaultRoot.kt`, which already opens the picker at a preset initial URI.
- Notification access currently opens `Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS` (the full list).

## Approaches considered

1. **New theme + new onboarding; legacy screens untouched but recolored** — *chosen.* Upgrade material3, build `RewindTheme`, rebuild onboarding on it. Legacy screens keep their constants, but the legacy accent constants are repointed to the new brand accent so Home matches onboarding. Light mode built but forced off.
2. Rewire legacy constants to read from the new theme. Whole app gets light/dynamic color day one, but none of those screens were designed for light mode; ships ~650 untested color decisions at once.
3. Onboarding-only theme, app theme untouched. Smallest blast radius, but the theme is built twice and Home visibly changes style after onboarding.

Owner picked 1: finished Expressive onboarding now, consistent brand color, nothing shipped untested.

## Decisions made with the owner

### Theme
- **Brand accent: "tape aqua"**, reference value `#4FD8D0` (dark-scheme primary; on-primary `#00302D`). A full Material tonal palette is generated from it (light and dark schemes).
- **Dark scheme is true black** (`#000000` background/surface base), surface containers stepping up from near-black, keeping today's AMOLED character.
- **Status colors stay fixed** in every scheme and are *not* replaced by dynamic color: deleted = red/coral, edited = amber, media = violet, live/success = green. They are exposed as theme extension tokens (each with a container color), not as `primary`/`secondary`.
- **Color source:** fixed brand palette by default; theme accepts a `useDynamicColor` flag (Android 12+) for the future Settings switch. Default off.
- One accent only. No per-step accent hues (today's blue/amber/violet glow per step goes away).

### Flow
A guided wizard, one ask per screen. Order:

1. **Welcome** — short animation of a chat message being deleted while Rewind keeps a copy; one privacy line ("Everything stays on this phone. No accounts, no cloud."); one button "Get started".
2. **Turn on access** (required for Rewind to work) — guided step (pattern below). Uses `Settings.ACTION_NOTIFICATION_LISTENER_DETAIL_SETTINGS` with Rewind's listener `ComponentName` on API 30+ so the user lands on Rewind's own switch; falls back to the list screen below API 30, with the preview showing the list and where Rewind is.
3. **Test it** — asks for `POST_NOTIFICATIONS` (API 33+) framed as "so Rewind can send you a test"; granting it also turns on quiet delete/edit alerts. Rewind posts a test notification; the listener recognizes it and the screen shows it as caught ("It's working"). If the permission is denied, the step still proves capture another way or explains and lets the user continue (builder's call on the mechanism, but it must never dead-end).
4. **Pick apps** — detected chat apps pre-enabled (current behavior), search for others. Plain language.
5. **Connect media** — one screen per *selected* app that has known media folders (e.g. WhatsApp, WA Business, Telegram). Each is a guided step that opens the picker at the right folder, verifies on return, and shows proof: "Found N photos" with a real thumbnail of the latest. Each is skippable ("Do this later"). Apps with no known folders get no screen.
6. **Keep it running** — battery exemption, guided step. Skippable.
7. **Done** — one-line summary of what's set up and what's left; button to Home.

Anything skipped (access, media for an app, battery) appears on Home as a **"Finish setup" card**: a short checklist that launches the same guided step and disappears when everything is done or dismissed.

### The guided-step pattern (preview → go → verify)
Used for notification access, each media folder, and battery.
- **Preview:** before leaving, show a picture of the exact system screen the user is about to see with the control to tap highlighted, plus one sentence ("Turn on the switch next to Rewind, then come back"). Primary button "Open settings" (or equivalent); secondary "Not now".
- **Go:** use the most direct system entry point available (detail settings, picker at initial URI).
- **Verify:** on return (resume), show "Checking…" with the Expressive loading indicator, then either success (morphing check, auto-advance or Continue) or a specific failure state: "That didn't go through. Here's what it looked like" with the preview again and "Try again". No dead ends.
- Previews must reflect the user's actual device where it matters (e.g. Samsung vs Pixel settings layout) — builder decides how to source the visuals; static illustrations are acceptable.

### Behavior rules
- **No global Skip that fakes completion.** The user can always move forward past optional steps; declining access still reaches Home, but Home shows a clear "Rewind is paused — turn on access" state instead of an empty app.
- **Resume:** quitting mid-onboarding resumes at the same step next launch (persist the step).
- **Existing users** with `completed_onboarding = true` never see the new onboarding automatically.
- **Replay from Settings** keeps working (existing `onReplayOnboarding`).
- **Back:** on step 1 exits the app (first run) or closes (replay). Within the wizard, back goes to the previous step. Finishing is a one-way door: back from Home never re-enters onboarding.
- **Copy:** plain words, no jargon ("see your chat notifications", not "Notification Listener"); one label per intent ("Continue" everywhere, not Continue/Next/Proceed).
- **Motion:** Material 3 Expressive motion scheme; springs for step transitions; morphing check on success; Expressive loading indicator for verification. Reduce Motion collapses spatial motion to cross-fades.
- **Tips screen is removed.** Each tip moves to where it matters: WhatsApp auto-download / Telegram "save to gallery" tip inside that app's Connect-media step; "keep chat notifications on" inside Turn-on-access; 2FA-skipping and biometric lock to Settings (out of scope to restyle, content just moves).

### Connect media: what counts as success (Claude's call, owner to check)
- One screen per selected app with known folders (from `ui/components/SocialMediaFolderCatalog.kt`). The screen's primary action connects the app's **main** folder (WhatsApp/WA Business: the recommended `.../WhatsApp/Media` parent; Telegram: `Pictures/Telegram`). Extra folders for that app (e.g. Telegram videos, downloads) are listed below as optional "Also back up…" rows, each its own guided pick.
- **Success** = Rewind holds access to a folder that covers the expected path: the exact folder or a parent of it (reuse the existing "covered by parent" logic). A subfolder of the expected folder counts as success too, but the proof line says what's covered.
- **Wrong folder** (unrelated path) = specific failure: "That's *Downloads* — we need *WhatsApp › Media*", with the preview and "Try again". Rewind does not keep the wrong grant as a watched folder.
- **Right folder, zero media** = success, with copy "Connected. New photos will show up here as they arrive." plus the app-specific auto-download tip. Not the failure state.

### "Finish setup" card and Home states (Claude's call, owner to check)
- The card is computed from **live state**, not from recorded skips: notification access off, battery restricted, or a selected app with known folders that has no connected main folder. It therefore also appears for existing users once anything is missing.
- It **replaces** the existing "access off" banner and the dismissible tip banner in `ChatsScreen.kt`. When notification access is off, the card's top item is the "Rewind is paused — turn on access" state, styled as the most prominent item and **not dismissible**.
- Optional items (battery, each app's media) can be dismissed individually; dismissal is permanent per item, stored in preferences. The old `hasDismissedSetupBanner` flag does not carry over.
- Restyling the rest of Home is still out of scope; only the card/banner area changes.

### Declining notification access (Claude's call, owner to check)
- "Not now" on Turn-on-access continues the wizard: **Test it is skipped**, then Pick apps, Connect media, Keep it running, Done. Those steps are still useful without access, and a non-technical user ends with everything else configured.
- The Done screen says plainly that Rewind is paused until access is on, with a button to turn it on.
- `completed_onboarding` is set at **Done** (whatever was skipped). Before Done, relaunch resumes at the persisted step.

### Distribution: two build flavors (owner decided)
The app ships both on Google Play (possibly later) and as a direct APK, so the build gets two product flavors:
- **`direct`** (APK / non-Play stores): declares `REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`; "Keep it running" uses the one-tap system dialog (`ACTION_REQUEST_IGNORE_BATTERY_OPTIMIZATIONS`), then verifies.
- **`play`**: does not declare that permission (Play restricts it); "Keep it running" is a guided step into the battery-optimization settings list, using the preview → go → verify pattern.
- Everything else is identical between flavors. Gradle task names change accordingly (e.g. `installDirectDebug`), and `scripts/release.sh` must build the right flavor (`direct` APK, `play` AAB).

### Test-notification liveness hook
The listener must treat Rewind's own **test** notification (identifiable by channel/tag/extra) as a liveness signal the onboarding screen can observe, and must **not** archive it. All other own-package notifications stay ignored as today.

## Known defects that the rebuild must not reproduce

- Step content opening pre-scrolled with the title clipped.
- Header chips truncating ("Ed…").
- Scrolling content passing under the fixed bottom bar without a scrim/fade.
- Skip marking onboarding complete.

## Left to the builder

- Exact structure of the new theme files (`RewindTheme`, scheme generation, extension tokens) and how legacy accent constants are repointed.
- Navigation mechanics inside onboarding (state machine vs nav graph), and how per-app media steps are generated.
- How the welcome animation is built (Compose animation, Lottie, etc.), within the motion rules.
- How "Found N photos" counts and picks the latest thumbnail from a SAF tree efficiently.
- Mechanism for the test notification when `POST_NOTIFICATIONS` is denied.
- Typography: keep current font families or adopt Expressive type tokens — must form one coherent type ramp.
- Verification on device: every screen and failure path run on the owner's Samsung (Android 16), and every legacy screen checked after the material3 upgrade.
