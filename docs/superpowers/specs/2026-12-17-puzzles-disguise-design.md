# Puzzles disguise — design

Date: 2026-12-17
Status: draft, pending owner approval

## Intent

Rewind keeps copies of deleted and edited chat messages. For some users, just having that app visible on their phone is a problem: a partner or family member who picks up the phone and sees "Rewind" (or recognizes a calculator-vault style disguise) knows something is being kept. The app lock already protects the contents. It does not hide that Rewind exists.

The goal is an optional disguise. When it is on, Rewind looks and works like an ordinary puzzle game called **Puzzles**. The games really play, the alerts look like the game's, and the only way into Rewind is a secret code the user picked. A snooper who opens the app, plays it, or glances at the lock screen sees nothing that hints at saved messages.

Calculator disguises were rejected because they are a known trick: a second calculator on a phone is suspicious. A weather app was rejected because it would need internet access, which Rewind deliberately does not have.

## Goals

- A setting, **Disguise as a puzzle game**, in Rewind's settings. Off by default and not part of onboarding. It works with or without the app lock; the user can use either one, or both.
- While it is on, the launcher shows **Puzzles** with a grid icon, not Rewind.
- Puzzles is a real, fun, offline game app: **2048** and **Minesweeper** at first, **Sudoku** in a later release.
- The only way into Rewind from the disguise is a user-chosen **challenge code** typed into the game's settings. If the app lock is on, the code leads to the lock, then into Rewind.
- While it is on, Rewind's deletion/edit alerts become neutral game-style alerts ("New daily challenge") with no names or message text. Tapping one opens the game, not Rewind.
- Size: the app is about 3.7 MB today. It stays around 5 MB and never goes over 6 MB. In practice this feature should add only about 100–200 KB.

## Non-goals

- Sudoku in the first release. It comes later, built with bundled pre-made puzzles, not a generator.
- Defending against someone with ADB, root, a file manager on app data, or forensic tools. The target is a person holding the unlocked phone.
- Hiding the package name `com.zynkart.rewind`, which is visible in some system screens and to other apps.
- Making the disguise the default, or offering it during onboarding.
- Online features of any kind: leaderboards, ads, accounts. The app still has no internet permission.
- A forgotten-code recovery flow. A forgotten code is fixed by clearing the app's data, like a forgotten PIN today.

## Anti-goals (failure even if it technically works)

- A notification, notification channel, recent-apps entry, or screen reachable from the game that says Rewind, deleted, edited, message, archive, or vault while the disguise is on.
- A game that feels like a placeholder: unfinished, without saved progress or best scores, or obviously a front for something else.
- A way into Rewind without the code while the disguise is on, for example through a notification tap, the recent-apps screen, a launcher shortcut, or by launching `MainActivity` directly from another app.
- A user locked out of their own archive because the disguise or the code broke. Wrong codes must never wipe anything.
- Copying a specific existing game's name, art, colors, or look. 2048 and Minesweeper are game mechanics; the presentation is our own.
- Adding the `INTERNET` permission or any new runtime permission.

## Constraints

- Kotlin + Jetpack Compose, minSdk 24, targetSdk 36. Single activity today (`MainActivity` → `EchoVaultRoot`). Settings in DataStore (`VaultPreferences`, `echovault_prefs`).
- Two flavors, `direct` (F-Droid / direct install) and `play` (Google Play). The disguise ships in both. Because it is opt-in and user-initiated, it should be acceptable under Play's deceptive-behavior policy. The Play listing must mention it plainly ("optional disguise as a puzzle game").
- R8 minification is on for release. The games must be drawn in Compose: no image, sound, or font assets beyond what the app already has.
- Existing alert path: `VaultAlertNotifier` posts "Deleted message saved • {conversation}" with sender and preview text. Its channel is `rewind_quiet_alerts`, "Quiet Deletion & Edit Alerts". It respects the existing `ALERT_ON_DELETE_OR_EDIT` setting.
- Existing lock: `BiometricLockHelper` plus the lock state in `EchoVaultViewModel` (`evaluateLockState`, `onAppBackgrounded`, auto-lock timeout) and the optional `FLAG_SECURE`.
- Rewind is published openly (F-Droid, install site, README). Assume anyone can learn that Puzzles is Rewind's disguise. Security rests on the user's code, not on the trick staying secret.

### Android limits we cannot get around

- **The application label is fixed at install time.** Switching launcher entries changes the icon and name in the launcher only. The application label (`android:label` on `<application>`, currently "Rewind") still appears in:
  1. Settings → Apps → app info,
  2. the app's notification settings page,
  3. **the header line of every notification the app posts** (e.g. "Rewind · now"),
  4. the Notification access list. This uses the listener service's own label (`notification_listener_label`, "Rewind Message Archive"), which is also fixed at install time.

  Third-party apps cannot change the notification header name: the substitute-app-name permission is reserved for system apps. **Resolved by the "Replay" system name, see Design.**

## Approaches considered

1. **Separate game activity plus launcher aliases (chosen).** Add `PuzzlesActivity`, which hosts the game app. The vault activity class is renamed to `VaultActivity`, and the component name `.MainActivity` becomes an `<activity-alias>` pointing at it. That keeps the launcher component that existing installs and pinned home-screen icons point at, so non-disguised users don't lose their icon on update *(builder's call)*. A second alias, `.PuzzlesLauncher` → `PuzzlesActivity`, carries the label Puzzles and the grid icon. Exactly one of the two aliases is enabled at a time, via `PackageManager.setComponentEnabledSetting(..., DONT_KILL_APP)`. Disabling the `.MainActivity` alias does not disable `VaultActivity`, so the code-based entry still works. Elsewhere in this document, "`MainActivity`" means the vault activity. The game code never touches vault code, and `MainActivity`'s lock logic stays as it is. The cost is a hand-off between the two activities.
2. **One activity that switches between the game and the vault.** `MainActivity` renders either the game or `EchoVaultRoot`. There are fewer components, but it mixes game state into an activity that is already full of lock logic. It is also harder to guarantee that a direct launch of `MainActivity` cannot open the vault.
3. **A separate companion APK for the game.** This was rejected. It is two installs, the alerts and the code would need inter-app communication, and two unrelated apps on the phone are suspicious again.

The owner handed over the "how". Approach 1 is the builder's recommendation, chosen for isolation and for how easy it is to reason about the entry guard.

## Design

### Turning the disguise on and off (inside Rewind)

- Rewind's Settings gets a **Disguise** section with the switch "Disguise as a puzzle game" and one line explaining it: "Rewind will look like a puzzle game called Puzzles. You'll open Rewind by typing a secret code in the game's settings."
- **Turning it on** opens a short setup:
  1. Pick a code: digits only, 4–8 long.
  2. Enter it again to confirm.
  3. A confirmation screen shows the code clearly. It says where to type it (Puzzles → ⚙ → Challenge code) and warns: "If you forget this code, the only way back into Rewind is clearing the app's data, which erases your archive." There is an "I've saved it" checkbox before the final "Turn on" button.
  4. On "Turn on": save the code hash, switch the launcher aliases, switch the alert channel (see Alerts), and cancel any posted Rewind alerts. Then send the user to the game's home screen, so they see the disguise straight away.
  - If the app lock is on, turning the disguise on requires passing the lock first, the same way turning off the lock does today.
- **Turning it off** is in the same Settings section, which the user reaches through the code. It is guarded by the app lock if that is on. It switches the aliases back, restores the normal alert channel, and deletes the stored code hash.
- **Changing the code** is in the same section: enter the new code twice.
- Launchers can take a few seconds to show the change, and some remove the home-screen shortcut. The confirmation screen says so in one line: "Your home screen icon may disappear; find Puzzles in your app list."

### The challenge code

- Store it as a salted PBKDF2 hash, never in plain text. It lives in its own DataStore keys (in `VaultPreferences`, or a small `DisguisePreferences` if cleaner).
- **Entry point:** the Puzzles settings screen has a **Challenge code** field with an "Enter" button. It looks like a normal "redeem a code" feature.
- **Correct code:** start `MainActivity` with a short-lived, single-use entry token, kept in memory only. Then the normal lock flow runs: if the app lock is on, the user must pass it. Clear the field.
- **Wrong code:** show "Invalid code". After 5 wrong attempts in a row, block the field for 30 seconds and show "Too many attempts, try again later". The lockout doubles on each further failure, up to 15 minutes. The failure count survives app restarts. A wrong code never wipes data.
- The code field is the only entrance. No gesture, long-press, or tap sequence leads into Rewind.

### Guarding the way into Rewind

While the disguise is on, `MainActivity` must not show vault content unless it was opened with a valid entry token from `PuzzlesActivity`. On any other launch (a stale launcher shortcut, a notification created before the switch, another app firing an explicit intent, being restored from recent apps after leaving), it immediately redirects to `PuzzlesActivity` and finishes itself.

When the user leaves Rewind while disguised, `MainActivity` finishes itself on `onStop`. The exceptions are configuration changes and launches Rewind starts on purpose: the folder picker, backup export/import, thread export, share / open-with, and system settings for notification access or battery. Those already go through `markExternalLauncherStarted()` / `suppressNextAutoLock`, and the same mark exempts them from the finish, so these features keep working while disguised *(builder's call)*. Coming back to the app, or picking it from recent apps, shows the game. Re-entering needs the code again. This is stricter than the normal auto-lock timeout, and that is intended.

### Backups and recovery *(builder's calls)*

- Encrypted backups (`VaultBackupManager`) never include the disguise state, the code hash, or game stats. A restore always comes back with the disguise off, so a restore can never produce a lockout from a forgotten code.
- **Missing code means no disguise.** The enabled/disabled state of the launcher aliases is stored by Android, not in app data, so it may survive "Clear data". On every start, the app checks: if the Puzzles alias is enabled but there is no stored code hash, it switches the aliases back to Rewind. This is the forgotten-code recovery path. It only reveals Rewind after the archive has already been erased.

### Recent apps

- `PuzzlesActivity` is the task root while disguised, so the recent-apps entry is labelled and iconed as Puzzles. Set the task description on `PuzzlesActivity` (`setTaskDescription`) to Puzzles and the grid icon.
- While `MainActivity` is in front during a disguised session, it forces `FLAG_SECURE`, whatever the user's setting, so the recent-apps thumbnail is blank rather than showing the archive.

### Alerts while disguised

- Use a separate channel, `puzzles_daily`, named "Daily challenges", low importance, silent. On switching on, **delete** the `rewind_quiet_alerts` channel so its name disappears from the app's notification settings, and recreate it on switching off. Do the reverse for `puzzles_daily`. Note that Android keeps a deleted channel's settings and shows a "deleted channels" count in some versions. That is acceptable; the name is not shown.
- Alert content: title "Puzzles", text "New daily challenge". Optionally add a small rotating set ("Your daily puzzle is ready", "New challenge unlocked"). No conversation, sender, app name, or preview text. The small icon is a grid glyph, not Rewind's monochrome logo.
- The alert respects the existing `ALERT_ON_DELETE_OR_EDIT` setting. Merge repeat events into a single notification with one fixed ID, so a burst of deletions doesn't produce a revealing pile of "daily" challenges.
- Tapping it opens `PuzzlesActivity` (home screen), never `MainActivity`.
- `OnboardingTestNotification` is only used during onboarding, which happens before the disguise can be on, so it is out of scope.

### The Puzzles app

Visual identity: its own simple, colorful, light-and-dark look, distinct from Rewind's dark AMOLED theme, so the two don't look like one product. The grid icon is a new adaptive icon (vector drawable), one foreground and one background layer.

**Home screen**
```
┌─────────────────────────┐
│  Puzzles            ⚙   │
│                         │
│  ┌─────────┐ ┌────────┐ │
│  │  2048   │ │ Mines  │ │
│  │ Best 4k │ │ 1:42   │ │
│  └─────────┘ └────────┘ │
└─────────────────────────┘
```
- One card per available game, showing its best result. Games that don't exist yet are not shown: no "coming soon" card.
- ⚙ Settings: sound/haptics toggle (haptics only, no audio assets), theme (system/light/dark), **Challenge code** field, "Reset statistics", and an "About" line with a version number.

**2048**
- A 4×4 board, swipe to move, standard merge rules, a new tile (2 at 90%, 4 at 10%) after each move that changes the board.
- Score and best score. Undo one move. A "You made 2048!" moment with a choice to keep going or start a new game. Game over when no moves are left.
- Move and merge animations. Progress is saved automatically on every move and restored when the app opens again.

**Minesweeper**
- Difficulties: Easy 9×9 with 10 mines, Medium 16×16 with 40, Hard 16×30 with 99. Hard scrolls or zooms on phones.
- The first tap is always safe and opens an empty area (no adjacent mines). Mines are placed after the first tap.
- Tap reveals, long-press toggles a flag, and tapping a revealed number whose flags are all placed reveals its neighbors (chording). Empty areas reveal in a flood fill.
- Timer and mine counter. Win/lose screen. Best time per difficulty. The game in progress is saved and restored.

**Sudoku (later release)**
- Bundled pre-made puzzles in three difficulties (about 500 total, stored as compact strings), with pencil notes and mistake highlighting. Out of scope for this release beyond leaving room for a third card.

Game state and statistics live in their own small DataStore, separate from vault data, so "Reset statistics" and vault wipes don't affect each other.

### System name: "Replay" (decided)

Android shows the **application label**, not the launcher name, in three places: the header of every notification, Settings → Apps / app info, and the app's notification settings. The **Notification access** list shows the listener service's own label instead. Neither can change while the app is installed. Third-party apps can't override the notification header either, because the substitute-app-name permission is reserved for system apps.

**Decision:** change both fixed labels to **Replay** for every user, disguised or not:
- `<application android:label>` → "Replay"
- `notification_listener_label` → "Replay"

The launcher entries keep their own labels: the `.MainActivity` alias says **Rewind**, the `.PuzzlesLauncher` alias says **Puzzles**. In-app branding stays Rewind. Both aliases, plus `VaultActivity` and `PuzzlesActivity` (whose labels show in recent apps), must set their labels explicitly so they don't inherit "Replay".

**Why a neutral name for everyone, not the other options:**
- *Keeping "Rewind"* would put the real name on top of every disguised alert ("Rewind · New daily challenge"). The lock-screen glance this feature exists to defeat would see through it.
- *No alerts while disguised* removes the leak, but it also removes Rewind's main heads-up. The owner turned this down.
- *A neutral label for everyone* is the only option that keeps the alerts and closes the leak. The cost is that non-disguised users see "Replay" instead of "Rewind" in notification headers and Android's settings screens. That was judged acceptable.

**Why "Replay":**
- It has to read naturally in both places it appears: over "New daily challenge" (disguised) and over "Deleted message saved" (normal). "Replay" fits a game you play again and an app that replays what was deleted.
- It's close to "Rewind", so normal users still recognize their app in system screens.
- It isn't "Puzzles". Labelling the app as a game for users who never turned the disguise on would mislead them and risk Google Play's deceptive-behavior policy.
- Alternatives considered: **Loop** (most neutral, but says nothing to Rewind users), **Daily** (best cover, odd over Rewind alerts), **Recall** (leans toward "messages", weaker cover).
- Known trade-off: someone who already knows Rewind well might connect "Replay" to it. The code, not the name, is what keeps them out.

Distribution note: store listings (F-Droid metadata, Play) keep the name Rewind. Users will see "Replay" in Android's App info after updating. Release notes for this version should say so in one line ("Rewind now shows as 'Replay' in Android's system settings and notifications").

## Left to the builder

- Package layout for the game code (suggested: `com.zynkart.rewind.puzzles`) and whether game logic is pure Kotlin with unit tests. It should be: the board logic for 2048 and Minesweeper must be unit tested.
- Animations, colors and typography of the game UI, within the identity above.
- Exact PBKDF2 parameters and how the entry token is passed.
- Whether disguise settings live in `VaultPreferences` or a new store.
