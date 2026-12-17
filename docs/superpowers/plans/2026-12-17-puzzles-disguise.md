# Puzzles Disguise Implementation Plan

> **For agentic workers:** REQUIRED SUB-SKILL: Use superpowers:subagent-driven-development or superpowers:executing-plans to implement this plan task-by-task. Steps use checkbox (`- [ ]`) syntax for tracking.

**Goal:** Add an opt-in disguise. When it's on, Rewind shows up as a working puzzle game called Puzzles (2048 + Minesweeper), and the only way back into Rewind is a user-chosen challenge code.

**Architecture:** A new `PuzzlesActivity` hosts the game app. The vault activity is renamed `VaultActivity`, and `.MainActivity` becomes a launcher `<activity-alias>` to it. A second alias, `.PuzzlesLauncher`, points at `PuzzlesActivity`. The disguise is on exactly when a code hash is stored. `LauncherSwitcher` enables the matching alias, and the app's `onCreate` reconciles the two. Game logic is pure Kotlin engines under `puzzles/`. Disguise logic (code hashing, attempt limits, entry token, alert channel swap) lives under `disguise/`.

**Tech Stack:** Kotlin, Jetpack Compose (Material 3), DataStore Preferences, JUnit4 + Robolectric 4.16 + Compose UI test.

**Spec:** `docs/superpowers/specs/2026-12-17-puzzles-disguise-design.md`

## Global Constraints

- Package `com.zynkart.rewind`. Game code goes in `com.zynkart.rewind.puzzles`, disguise code in `com.zynkart.rewind.disguise`. Unit tests go under `app/src/test/java/com/zynkart/rewind/`, mirroring the package.
- Run tests with `./gradlew testDirectDebugUnitTest`. Robolectric tests use `@Config(sdk = [36], application = android.app.Application::class)`, because the real `EchoVaultApp` crashes under Robolectric.
- Commits: conventional prefix (`feat:`, `refactor:`, `test:`, `docs:`), **no `Co-Authored-By` trailer, no "Generated with" line**.
- minSdk 24, targetSdk 36. No new permissions, **never `INTERNET`**. No new library dependencies.
- No image, audio or font assets. Icons are vector drawables, and games are drawn with Compose.
- The disguise is off by default and never appears in onboarding.
- Fixed system labels: `<application android:label>` = **"Replay"**, `notification_listener_label` = **"Replay"**. Launcher alias labels: `.MainActivity` = **"Rewind"**, `.PuzzlesLauncher` = **"Puzzles"**. `VaultActivity` label "Rewind", `PuzzlesActivity` label "Puzzles".
- While disguised, no text the app shows outside Rewind (notifications, channel names, recent-apps labels, game screens) may contain "Rewind", "deleted", "edited", "message", "archive" or "vault".
- Code: digits only, length 4–8. Stored as PBKDF2WithHmacSHA1, 60 000 iterations, 16-byte random salt, 256-bit key. Compare with `MessageDigest.isEqual`. SHA1 is used because PBKDF2WithHmacSHA256 is missing on API 24–25.
- Wrong-code lockout: no delay for the first 4 consecutive failures. From the 5th failure on, lockout = `min(30 s × 2^(failures−5), 15 min)`. The count persists across restarts, resets on success, and a wrong code never deletes anything.
- Disguised alert: channel id `puzzles_daily`, name "Daily challenges", IMPORTANCE_LOW, silent. Title "Puzzles". Text rotates through "New daily challenge", "Your daily puzzle is ready", "New challenge unlocked". One fixed notification id `7001`. Tapping it opens `PuzzlesActivity`.
- 2048: 4×4 board, spawn 2 with p=0.9 and 4 with p=0.1, only after a move that changed the board. One-step undo. Reaching 2048 offers keep going / new game.
- Minesweeper: Easy 9×9 / 10 mines, Medium 16×16 / 40, Hard 30 rows × 16 cols / 99 (the spec's 16×30 board, in portrait). Mines are placed after the first tap, never in the tapped cell or its 8 neighbors.
- Release APK (`direct`) stays ≤ 5 MB, hard limit 6 MB.

## Review Focus

1. **Process killed while a disguised user is inside Rewind (or while the folder picker is open)** → on return, the user sees the game, never the archive without a fresh code. Test in Task 9.
2. **A notification posted before the disguise was turned on is tapped afterwards** → it opens the game, not the archive. Turning on cancels all posted alerts, and `VaultActivity` refuses entry without a token. Tests in Tasks 9 and 10.
3. **Rapid repeated taps on "Enter" with a wrong code** → each attempt is counted, and the lockout can't be skipped by restarting the app. Test in Task 3.
4. **App data cleared while disguised** → the launcher returns to Rewind on next start, with no stranded Puzzles icon. Test in Task 4.
5. **Screen rotation inside Rewind during a disguised session** → the user stays in Rewind and isn't kicked back to the game. Test in Task 9.

---

## File Structure

```
app/src/main/java/com/zynkart/rewind/
  VaultActivity.kt                 (renamed from MainActivity.kt; gains the disguise guard)
  EchoVaultApp.kt                  (modify: creates DisguisePreferences, reconciles the launcher)
  disguise/
    ChallengeCode.kt               validation + PBKDF2 hashing
    AttemptLimiter.kt              pure lockout math
    DisguisePreferences.kt         DataStore "disguise_prefs": hash, salt, failures, lockout
    EntryToken.kt                  single-use in-memory token
    LauncherSwitcher.kt            alias enable/disable + reconcile
    DisguiseAlerts.kt              channel swap + disguised alert content
    DisguiseController.kt          turn on / turn off / change code orchestration
  puzzles/
    PuzzlesActivity.kt
    PuzzlesTheme.kt
    PuzzlesHome.kt, PuzzlesSettings.kt
    GameStore.kt                   DataStore "puzzles_prefs"
    g2048/Game2048.kt, g2048/Game2048Screen.kt
    mines/MinesEngine.kt, mines/MinesScreen.kt
  service/VaultAlertNotifier.kt    (modify)
  ui/screens/DisguiseSettings.kt   (new section + setup flow, used by VaultSettingsScreen)
app/src/main/res/drawable/ic_puzzles_*.xml, mipmap-anydpi-v26/ic_puzzles.xml
```

---

### Task 1: 2048 engine

**Files:**
- Create: `puzzles/g2048/Game2048.kt`
- Test: `app/src/test/java/com/zynkart/rewind/puzzles/g2048/Game2048Test.kt`

**Interfaces:**
- Produces:
  - `enum class Direction { Up, Down, Left, Right }`
  - `data class Game2048State(val cells: List<Int>, val score: Int, val best: Int, val undo: Game2048State?, val won: Boolean, val keepPlaying: Boolean)`. `cells` has 16 values, row-major, 0 = empty. `val isOver: Boolean` is a property: no empty cell and no adjacent equal pair.
  - `object Game2048 { fun newGame(best: Int, random: Random): Game2048State; fun move(state: Game2048State, dir: Direction, random: Random): Game2048State; fun undo(state: Game2048State): Game2048State; fun encode(state: Game2048State): String; fun decode(s: String): Game2048State? }`
  - `move` returns the same instance when nothing moved. Otherwise it returns a state with the merged board plus one spawned tile, `score += merged values`, `best = max(best, score)`, `undo` = the previous state with its own `undo` set to null (one step only), and `won = true` once any tile ≥ 2048.

- [ ] **Step 1: Write the failing tests**

```kotlin
private fun st(vararg c: Int) = Game2048State(c.toList(), 0, 0, null, false, false)
private fun row(s: Game2048State) = s.cells.take(4)

@Test fun mergesPairsOncePerMove() {           // [2,2,2,2] left → [4,4,_,_]
    val r = Game2048.move(st(2,2,2,2, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Left, Random(1))
    assertEquals(listOf(4,4,0,0), row(r)); assertEquals(8, r.score)
}
@Test fun noDoubleMerge() {                     // [2,2,4,0] left → [4,4,_,_], not [8]
    assertEquals(listOf(4,4,0,0), row(Game2048.move(st(2,2,4,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Left, Random(1))))
}
@Test fun mergePrefersLeadingEdge() {           // [2,2,2,0] right → [_,_,2,4]
    assertEquals(listOf(0,0,2,4), row(Game2048.move(st(2,2,2,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Right, Random(1))))
}
@Test fun noSpawnWhenNothingMoves() {
    val s = st(2,4,8,16, 0,0,0,0, 0,0,0,0, 0,0,0,0)
    assertSame(s, Game2048.move(s, Direction.Left, Random(1)))
}
@Test fun spawnsExactlyOneTwoOrFourInEmptyCell() {
    val r = Game2048.move(st(2,0,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0), Direction.Right, Random(7))
    assertEquals(2, r.cells.count { it != 0 }); assertTrue(r.cells.filter { it != 0 }.all { it in setOf(2,4) })
}
@Test fun spawnDistributionIsAboutNinetyTen() { /* 10 000 newGame(Random(seed++)) tiles: share of 4s in 0.08..0.12 */ }
@Test fun undoRestoresBoardAndScoreOnlyOnce() {
    val s0 = st(2,2,0,0, 0,0,0,0, 0,0,0,0, 0,0,0,0)
    val s1 = Game2048.move(s0, Direction.Left, Random(1))
    val back = Game2048.undo(s1)
    assertEquals(s0.cells, back.cells); assertEquals(0, back.score); assertNull(back.undo)
}
@Test fun reaching2048SetsWon() { /* [1024,1024,...] left → won == true */ }
@Test fun isOverOnlyWhenFullAndNoPairs() { /* full checkerboard 2/4 → true; same with one adjacent pair → false */ }
@Test fun encodeDecodeRoundTrip() { /* state incl. undo → decode(encode(s)) == s; decode("garbage") == null */ }
```

- [ ] **Step 2: Run, expect FAIL** (unresolved references): `./gradlew testDirectDebugUnitTest --tests '*Game2048Test'`
- [ ] **Step 3: Implement `Game2048`.** Slide each line toward the move direction, then merge adjacent equal tiles from the leading edge, with each tile merging at most once. `encode` is a flat `;`-separated string. It nests only one undo level.
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Commit** `feat(puzzles): add 2048 game engine`

---

### Task 2: Minesweeper engine

**Files:**
- Create: `puzzles/mines/MinesEngine.kt`
- Test: `app/src/test/java/com/zynkart/rewind/puzzles/mines/MinesEngineTest.kt`

**Interfaces:**
- Produces:
  - `enum class Difficulty(val rows: Int, val cols: Int, val mines: Int) { Easy(9,9,10), Medium(16,16,40), Hard(30,16,99) }`
  - `enum class CellState { Hidden, Revealed, Flagged }`, `enum class MinesStatus { Ready, Playing, Won, Lost }`
  - `data class MinesBoard(val difficulty: Difficulty, val mines: Set<Int>, val adjacent: List<Int>, val states: List<CellState>, val status: MinesStatus, val elapsedMs: Long, val explodedAt: Int?)`. Indexes are `row * cols + col`. `val flagsLeft: Int` is a property.
  - `object MinesEngine { fun newBoard(d: Difficulty): MinesBoard; fun reveal(b: MinesBoard, index: Int, random: Random): MinesBoard; fun toggleFlag(b: MinesBoard, index: Int): MinesBoard; fun chord(b: MinesBoard, index: Int): MinesBoard; fun withElapsed(b: MinesBoard, ms: Long): MinesBoard; fun encode(b: MinesBoard): String; fun decode(s: String): MinesBoard? }`
  - Every operation on a `Won`/`Lost` board returns it unchanged. `reveal` on a `Ready` board places the mines first (status → `Playing`).

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun firstRevealIsNeverAMineAndOpensAnArea() {
    repeat(200) { seed ->
        val b = MinesEngine.reveal(MinesEngine.newBoard(Difficulty.Easy), 40, Random(seed))
        assertFalse(40 in b.mines); assertEquals(0, b.adjacent[40])
        assertTrue(b.states.count { it == CellState.Revealed } > 1)
        assertEquals(10, b.mines.size)
    }
}
@Test fun hardFirstTapInCornerStillSafe() { /* Hard, index 0, 100 seeds: 0 and its neighbours not in mines, mines.size == 99 */ }
@Test fun flaggedCellCannotBeRevealed() { /* flag then reveal same index → state stays Flagged */ }
@Test fun revealMineLoses() { /* reveal a known mine index → status Lost, explodedAt == index */ }
@Test fun chordRevealsNeighboursWhenFlagsMatch() { /* number cell with its single mine flagged → chord reveals remaining hidden neighbours */ }
@Test fun chordDoesNothingWhenFlagsDontMatch() { /* no flags placed → board unchanged */ }
@Test fun wrongFlagChordLoses() { /* flag a safe neighbour, chord → Lost */ }
@Test fun winWhenAllSafeCellsRevealed() { /* reveal every non-mine index → Won; flags not required */ }
@Test fun flagsLeftCountsDown() { /* Easy, two flags → flagsLeft == 8 */ }
@Test fun encodeDecodeRoundTrip() { /* mid-game board survives round trip; decode("x") == null */ }
```

Build fixed-mine boards for the chord, lose and win tests with an `internal fun boardWithMines(d: Difficulty, mines: Set<Int>): MinesBoard` test hook, status `Playing`.

- [ ] **Step 2: Run, expect FAIL**: `./gradlew testDirectDebugUnitTest --tests '*MinesEngineTest'`
- [ ] **Step 3: Implement.** Use an iterative flood fill (`ArrayDeque`), not recursion, because a Hard board could overflow the stack. Revealing 0 cells spreads to neighbors, and flagged cells are never auto-revealed.
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Commit** `feat(puzzles): add minesweeper engine`

---

### Task 3: Challenge code, lockout and disguise storage

**Files:**
- Create: `disguise/ChallengeCode.kt`, `disguise/AttemptLimiter.kt`, `disguise/DisguisePreferences.kt`
- Test: `app/src/test/java/com/zynkart/rewind/disguise/ChallengeCodeTest.kt`, `AttemptLimiterTest.kt`, `DisguisePreferencesTest.kt` (Robolectric)

**Interfaces:**
- Produces:
  - `object ChallengeCode { fun isValid(code: String): Boolean; fun hash(code: String, salt: ByteArray): ByteArray; fun newSalt(): ByteArray; fun matches(code: String, salt: ByteArray, expected: ByteArray): Boolean }`
  - `object AttemptLimiter { fun lockoutMillis(consecutiveFailures: Int): Long }`
  - `sealed interface CodeCheck { object Correct; object Wrong; data class LockedOut(val untilMillis: Long) }`
  - `class DisguisePreferences(context: Context, clock: () -> Long = System::currentTimeMillis) { val isEnabledFlow: Flow<Boolean>; suspend fun isEnabled(): Boolean; suspend fun setCode(code: String); suspend fun clear(); suspend fun check(code: String): CodeCheck }`. Enabled means a hash is stored. `check` reads the lockout first and returns `LockedOut` without hashing while it's active. On a wrong code it increments the failure count and stores `lockoutUntil = now + lockoutMillis(failures)`. On success it resets both. DataStore name: `disguise_prefs`.

- [ ] **Step 1: Write the failing tests**

```kotlin
// ChallengeCodeTest
@Test fun validCodes() {
    assertTrue(ChallengeCode.isValid("1234")); assertTrue(ChallengeCode.isValid("12345678"))
    listOf("123", "123456789", "12a4", "", " 1234").forEach { assertFalse(it, ChallengeCode.isValid(it)) }
}
@Test fun hashMatchesOnlySameCodeAndSalt() { /* matches("2580", s, hash("2580", s)) true; "2581" false; other salt false */ }

// AttemptLimiterTest
@Test fun lockoutSchedule() {
    assertEquals(0L, AttemptLimiter.lockoutMillis(4))
    assertEquals(30_000L, AttemptLimiter.lockoutMillis(5))
    assertEquals(60_000L, AttemptLimiter.lockoutMillis(6))
    assertEquals(480_000L, AttemptLimiter.lockoutMillis(9))
    assertEquals(900_000L, AttemptLimiter.lockoutMillis(10))
    assertEquals(900_000L, AttemptLimiter.lockoutMillis(50))
}

// DisguisePreferencesTest (Robolectric, fake clock)
@Test fun disabledUntilCodeSetAndAfterClear()
@Test fun correctCodeResetsFailures()
@Test fun fifthWrongCodeLocksOutEvenForCorrectCode() { /* 5× Wrong, then check(correct) → LockedOut(now+30_000) */ }
@Test fun lockoutSurvivesNewInstance() { /* fail 5×, new DisguisePreferences(ctx, clock) → still LockedOut */ }
@Test fun lockoutExpires() { /* advance clock 30_001 → check(correct) == Correct */ }
```

- [ ] **Step 2: Run, expect FAIL**: `./gradlew testDirectDebugUnitTest --tests '*disguise*'`
- [ ] **Step 3: Implement.** Store the hash and salt as Base64 strings. Run hashing on `Dispatchers.Default`.
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Commit** `feat(disguise): add challenge code storage and lockout`

---

### Task 4: Manifest, labels, icon and launcher switching

**Files:**
- Rename: `MainActivity.kt` → `VaultActivity.kt` (class `VaultActivity`). Update the reference in `service/VaultAlertNotifier.kt`.
- Modify: `AndroidManifest.xml`, `res/values/strings.xml`, `EchoVaultApp.kt`
- Create: `disguise/LauncherSwitcher.kt`, `disguise/EntryToken.kt`, `res/drawable/ic_puzzles_foreground.xml`, `ic_puzzles_background.xml`, `ic_puzzles_monochrome.xml`, `res/mipmap-anydpi-v26/ic_puzzles.xml`, and a placeholder `puzzles/PuzzlesActivity.kt` (empty `ComponentActivity`, filled in by Task 5)
- Test: `app/src/test/java/com/zynkart/rewind/disguise/LauncherSwitcherTest.kt`, `EntryTokenTest.kt`

**Interfaces:**
- Consumes: `DisguisePreferences.isEnabled()` (Task 3)
- Produces:
  - `object LauncherSwitcher { fun apply(context: Context, disguised: Boolean); fun isPuzzlesLauncherEnabled(context: Context): Boolean; suspend fun reconcile(context: Context, prefs: DisguisePreferences) }`. It uses `setComponentEnabledSetting(..., DONT_KILL_APP)`. `.MainActivity` gets `ENABLED`/`DISABLED`; `.PuzzlesLauncher` gets `ENABLED`/`DISABLED` (its manifest default is `enabled="false"`). `reconcile` calls `apply(context, prefs.isEnabled())` only when the current state differs.
  - `object EntryToken { fun issue(nowMs: Long = SystemClock.elapsedRealtime()): String; fun consume(token: String?, nowMs: Long = SystemClock.elapsedRealtime()): Boolean }`. A token is valid once, for 30 s. Issuing a new token invalidates the previous one. Use a random UUID.
  - Extra key `const val EXTRA_ENTRY_TOKEN = "com.zynkart.rewind.ENTRY_TOKEN"` in `EntryToken`.

Manifest result:
- `<application android:label="Replay">` (via `@string/system_app_name`)
- `VaultActivity`: `exported="false"`, `label="@string/app_name"` (Rewind), no intent filter.
- `<activity-alias android:name=".MainActivity" android:targetActivity=".VaultActivity" android:exported="true" android:label="@string/app_name" android:icon="@mipmap/ic_launcher" android:roundIcon="@mipmap/ic_launcher_round">` with the MAIN/LAUNCHER filter.
- `PuzzlesActivity`: `exported="false"`, `label="@string/puzzles_name"`.
- `<activity-alias android:name=".PuzzlesLauncher" android:targetActivity=".puzzles.PuzzlesActivity" android:enabled="false" android:exported="true" android:label="@string/puzzles_name" android:icon="@mipmap/ic_puzzles" android:roundIcon="@mipmap/ic_puzzles">` with the MAIN/LAUNCHER filter.
- Strings: `system_app_name`="Replay", `notification_listener_label`="Replay", `puzzles_name`="Puzzles".

- [ ] **Step 1: Write the failing tests**

```kotlin
// LauncherSwitcherTest (Robolectric)
@Test fun defaultIsRewind() { assertFalse(LauncherSwitcher.isPuzzlesLauncherEnabled(ctx)) }
@Test fun applyTogglesBothAliases() { /* apply(true) → puzzles ENABLED, .MainActivity DISABLED; apply(false) → reverse; check via packageManager.getComponentEnabledSetting */ }
@Test fun reconcileRevertsWhenNoCodeStored() { /* apply(true); prefs has no code; reconcile → isPuzzlesLauncherEnabled false */ }  // Review Focus 4
@Test fun reconcileEnablesWhenCodeStored() { /* setCode("2580"); reconcile → true */ }

// EntryTokenTest
@Test fun tokenWorksOnce() { val t = EntryToken.issue(0); assertTrue(EntryToken.consume(t, 1)); assertFalse(EntryToken.consume(t, 2)) }
@Test fun tokenExpiresAfter30s() { val t = EntryToken.issue(0); assertFalse(EntryToken.consume(t, 30_001)) }
@Test fun newTokenInvalidatesOld() { val a = EntryToken.issue(0); EntryToken.issue(1); assertFalse(EntryToken.consume(a, 2)) }
@Test fun nullOrUnknownRejected() { assertFalse(EntryToken.consume(null, 0)); assertFalse(EntryToken.consume("x", 0)) }
```

- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement the rename, manifest, strings, icon and both objects.** The icon is a simple 3×3 rounded-square grid with one accent tile, on a plain background, with no resemblance to Rewind's icon. `EchoVaultApp` gains `lateinit var disguisePreferences: DisguisePreferences` (private set, like its siblings); `onCreate` creates it and launches `LauncherSwitcher.reconcile(this, disguisePreferences)` on `appScope`.
- [ ] **Step 4: Run all tests, expect PASS**, and `./gradlew assembleDirectDebug` succeeds.
- [ ] **Step 5: Manual check.** Install with `./gradlew installDirectDebug`: the launcher still shows "Rewind" and it opens Rewind. App info shows "Replay". An existing pinned home-screen icon still works.
- [ ] **Step 6: Commit** `refactor: launch Rewind through a launcher alias and add the Puzzles alias`

---

### Task 5: Puzzles shell (activity, theme, home, settings, code entry, game storage)

**Files:**
- Modify: `puzzles/PuzzlesActivity.kt`
- Create: `puzzles/PuzzlesTheme.kt`, `puzzles/PuzzlesHome.kt`, `puzzles/PuzzlesSettings.kt`, `puzzles/GameStore.kt`
- Test: `app/src/test/java/com/zynkart/rewind/puzzles/PuzzlesSettingsTest.kt`, `GameStoreTest.kt`, `PuzzlesHomeTest.kt`

**Interfaces:**
- Consumes: `DisguisePreferences.check` (Task 3); `EntryToken.issue`, `EXTRA_ENTRY_TOKEN` (Task 4); `Game2048.encode/decode` (Task 1); `MinesEngine.encode/decode` (Task 2)
- Produces:
  - `class GameStore(context: Context)`, DataStore `puzzles_prefs`, with `best2048: Flow<Int>`, `saved2048: Flow<Game2048State?>`, `suspend fun save2048(s: Game2048State?)`, `minesBestMs: Flow<Map<Difficulty, Long>>`, `savedMines: Flow<MinesBoard?>`, `suspend fun saveMines(b: MinesBoard?)`, `suspend fun recordMinesWin(d: Difficulty, ms: Long)`, `haptics: Flow<Boolean>` (default true), `theme: Flow<PuzzlesThemeMode>` (`System|Light|Dark`), setters for both, and `suspend fun resetStats()`, which clears bests and saved games and nothing else.
  - `@Composable fun PuzzlesSettings(onSubmitCode: suspend (String) -> CodeCheck, onUnlocked: () -> Unit, ...)`. The Challenge code field uses a number keyboard and accepts up to 8 characters. Its "Enter" button calls `onSubmitCode`: `Correct` → clear the field and call `onUnlocked`; `Wrong` → "Invalid code"; `LockedOut` → "Too many attempts, try again later". Disable the button while a check is running, so double taps can't race.
  - Routes in `PuzzlesActivity`: `home`, `settings`, `2048`, `mines`. `onUnlocked` starts `VaultActivity` with `EXTRA_ENTRY_TOKEN = EntryToken.issue()`.
  - `PuzzlesActivity` calls `setTaskDescription(TaskDescription("Puzzles", ...))` in `onCreate`.

Theme: its own light and dark palettes (warm off-white / deep slate, one coral accent), and rounded tiles. Follow the system theme unless the setting overrides it. Don't reuse `RewindTheme`.

Home: a title "Puzzles", a ⚙ button, and two cards: "2048" with "Best {n}", and "Minesweeper" with the best Easy time formatted `m:ss`, or "Not played yet". No other cards.

Settings rows: Haptics, Theme, Challenge code, Reset statistics (confirm dialog), About ("Puzzles · version {versionName}").

- [ ] **Step 1: Write the failing tests**

```kotlin
// PuzzlesSettingsTest (Robolectric + compose)
@Test fun wrongCodeShowsInvalid()            // onSubmitCode returns Wrong → "Invalid code" displayed, onUnlocked not called
@Test fun lockedOutShowsTryLater()           // "Too many attempts, try again later"
@Test fun correctCodeUnlocksAndClearsField() // onUnlocked called once, field text empty
@Test fun doubleTapSubmitsOnce()             // two performClick while check suspends → onSubmitCode invoked once
@Test fun noForbiddenWords() { /* onAllNodes text never contains Rewind|deleted|edited|message|archive|vault (case-insensitive) */ }

// GameStoreTest (Robolectric)
@Test fun resetStatsClearsGamesButKeepsHapticsAndTheme()
@Test fun minesBestKeepsFastest()            // recordMinesWin(Easy, 90_000) then 120_000 → 90_000

// PuzzlesHomeTest
@Test fun showsTwoGameCardsOnly()            // "2048", "Minesweeper"; no "Sudoku", no "coming soon"
@Test fun notPlayedYetWhenNoBest()
```

- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement** the shell. Game routes show a placeholder until Tasks 6–7.
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Commit** `feat(puzzles): add Puzzles home, settings and challenge-code entry`

---

### Task 6: 2048 screen

**Files:**
- Create: `puzzles/g2048/Game2048Screen.kt`
- Modify: `puzzles/PuzzlesActivity.kt` (route `2048`)
- Test: `app/src/test/java/com/zynkart/rewind/puzzles/g2048/Game2048ScreenTest.kt`

**Interfaces:**
- Consumes: `Game2048` (Task 1), `GameStore.saved2048/save2048/best2048` (Task 5)
- Produces: `@Composable fun Game2048Screen(state: Game2048State, onMove: (Direction) -> Unit, onUndo: () -> Unit, onNewGame: () -> Unit, onKeepPlaying: () -> Unit, onBack: () -> Unit)`

A swipe is a drag of at least 48 dp. The dominant axis picks the direction. Header: Score, Best, Undo (disabled when `undo == null`), New game (confirm if score > 0). Tile slide and merge-pop animations run for about 120 ms. Tile colors scale with the value, from the Puzzles palette. When `won && !keepPlaying`, an overlay says "You made 2048!" with "Keep going" / "New game". When `isOver`, an overlay says "No moves left" with "Try again". Save the state after every move. On open, restore the saved game or start a new one. Haptic tick on a merge when haptics are on.

- [ ] **Step 1: Write the failing tests**: `swipeLeftCallsOnMoveLeft`, `undoDisabledWithoutHistory`, `wonOverlayOffersKeepGoing`, `gameOverOverlayShown`
- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Manual check** on a device: play to a merge, kill the app, reopen, and the board is restored.
- [ ] **Step 6: Commit** `feat(puzzles): add 2048 screen`

---

### Task 7: Minesweeper screen

**Files:**
- Create: `puzzles/mines/MinesScreen.kt`
- Modify: `puzzles/PuzzlesActivity.kt` (route `mines`)
- Test: `app/src/test/java/com/zynkart/rewind/puzzles/mines/MinesScreenTest.kt`

**Interfaces:**
- Consumes: `MinesEngine`, `Difficulty` (Task 2), `GameStore.savedMines/saveMines/recordMinesWin/minesBestMs` (Task 5)
- Produces: `@Composable fun MinesScreen(board: MinesBoard, onReveal: (Int) -> Unit, onFlag: (Int) -> Unit, onChord: (Int) -> Unit, onNewGame: (Difficulty) -> Unit, onBack: () -> Unit)`

Interaction: tap a hidden cell → reveal. Long-press → flag. Tap a revealed number → chord. Header: difficulty selector (Easy/Medium/Hard), mine counter (`flagsLeft`), timer (`m:ss`; starts on the first reveal and pauses when the app is backgrounded), and a new-game button. The Hard board pans and pinch-zooms inside its own area, while Easy and Medium fit the width. Show the end state on a win or loss: reveal all mines on a loss and mark the exploded one. A win shows the time and "New best!" when it beats the stored best. Save after every action and on `onStop`.

- [ ] **Step 1: Write the failing tests**: `tapRevealsLongPressFlags`, `revealedNumberTapChords`, `difficultySwitchStartsNewBoard`, `winShowsNewBest`
- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Manual check:** a Hard board is playable on a phone. Panning doesn't trigger reveals.
- [ ] **Step 6: Commit** `feat(puzzles): add minesweeper screen`

---

### Task 8: Disguised alerts and channels

**Files:**
- Create: `disguise/DisguiseAlerts.kt`
- Modify: `service/VaultAlertNotifier.kt`, `service/EchoNotificationListenerService.kt` (pass the disguise state)
- Test: `app/src/test/java/com/zynkart/rewind/disguise/DisguiseAlertsTest.kt` (Robolectric)

**Interfaces:**
- Consumes: `DisguisePreferences.isEnabled()` (Task 3); `PuzzlesActivity` (Task 5)
- Produces:
  - `object DisguiseAlerts { const val CHANNEL_ID = "puzzles_daily"; const val NOTIFICATION_ID = 7001; fun applyChannels(context: Context, disguised: Boolean); fun content(index: Int): Pair<String, String>; fun cancelAllAlerts(context: Context) }`. `applyChannels(true)` deletes `rewind_quiet_alerts` and creates `puzzles_daily`, and `false` does the reverse. `content` returns `"Puzzles"` with the rotating text from Global Constraints.
  - `VaultAlertNotifier.postQuietEventAlert(context, event, disguised: Boolean)`. When disguised, it posts on `puzzles_daily` with id `7001`, the Puzzles monochrome small icon, and a content intent to `PuzzlesActivity`. It must not read any `event` field. When not disguised, the behavior is unchanged.

- [ ] **Step 1: Write the failing tests**

```kotlin
@Test fun disguisedAlertHasNoEventDetails() { /* post with event(title="Mum", sender="Ada", preview="secret") disguised=true; shadow NotificationManager: one notification, id 7001, channel puzzles_daily, title "Puzzles", no extras text contains Mum|Ada|secret|deleted|edited|Rewind */ }
@Test fun disguisedAlertOpensPuzzles() { /* contentIntent's saved intent component == PuzzlesActivity */ }
@Test fun burstCollapsesToOne() { /* post 5 disguised → activeNotifications.size == 1 */ }
@Test fun channelSwap() { /* applyChannels(true): getNotificationChannel("rewind_quiet_alerts") == null, "puzzles_daily" name "Daily challenges"; applyChannels(false) reverse */ }
@Test fun undisguisedAlertUnchanged() { /* disguised=false → title starts with "Deleted message saved" */ }
```

- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement.** In the listener service, read `app.disguisePreferences.isEnabled()` alongside `prefs` and pass it on.
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Commit** `feat(disguise): post game-style alerts while disguised`

---

### Task 9: Entry guard in VaultActivity

**Files:**
- Modify: `VaultActivity.kt`, `ui/EchoVaultViewModel.kt`
- Test: `app/src/test/java/com/zynkart/rewind/disguise/VaultEntryGuardTest.kt` (Robolectric `ActivityScenario`)

**Interfaces:**
- Consumes: `DisguisePreferences.isEnabled()`, `EntryToken.consume`, `EXTRA_ENTRY_TOKEN`
- Produces:
  - `EchoVaultViewModel.disguiseEntryGranted: Boolean`, which survives configuration changes and not process death.
  - `EchoVaultViewModel.isExternalLaunchPending(): Boolean`, which reads `suppressNextAutoLock` without consuming it.
  - Pure decision helper `object VaultEntryGuard { fun allow(disguised: Boolean, alreadyGranted: Boolean, tokenValid: Boolean): Boolean; fun finishOnStop(disguised: Boolean, changingConfig: Boolean, externalLaunchPending: Boolean): Boolean }`

Behavior:
- In `onCreate` and `onNewIntent`: while settings load, keep the existing black splash. If `disguised`, then `allow` = `alreadyGranted || EntryToken.consume(intent extra)`. If not allowed, start `PuzzlesActivity` (`FLAG_ACTIVITY_CLEAR_TOP or SINGLE_TOP`) and `finish()`. Don't render `EchoVaultRoot` for even one frame.
- While disguised and granted: force `FLAG_SECURE`, and call `setTaskDescription("Puzzles", puzzles icon)`.
- In `onStop`: if `finishOnStop(...)` returns true, call `finish()`.
- The existing lock flow runs after the grant (a new activity instance has `hasUnlockedThisSession=false`).

- [ ] **Step 1: Write the failing tests**

```kotlin
// pure
@Test fun guardDecisions() {
    assertTrue(VaultEntryGuard.allow(disguised = false, alreadyGranted = false, tokenValid = false))
    assertFalse(VaultEntryGuard.allow(true, false, false))
    assertTrue(VaultEntryGuard.allow(true, false, true))
    assertTrue(VaultEntryGuard.allow(true, true, false))
    assertTrue(VaultEntryGuard.finishOnStop(true, changingConfig = false, externalLaunchPending = false))
    assertFalse(VaultEntryGuard.finishOnStop(true, true, false))
    assertFalse(VaultEntryGuard.finishOnStop(true, false, true))
    assertFalse(VaultEntryGuard.finishOnStop(false, false, false))
}
// ActivityScenario
@Test fun disguisedLaunchWithoutTokenRedirectsToPuzzles()            // Review Focus 2: next started activity == PuzzlesActivity, scenario state DESTROYED
@Test fun disguisedLaunchWithTokenStays()
@Test fun rotationKeepsUserInside()                                   // Review Focus 5: recreate() → not redirected
@Test fun processDeathRecreationRedirects()                           // Review Focus 1: new scenario from saved state, no token, empty EntryToken → redirected
@Test fun notDisguisedNeedsNoToken()
```

- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Commit** `feat(disguise): guard Rewind behind the challenge code while disguised`

---

### Task 10: Disguise section in Rewind settings

**Files:**
- Create: `disguise/DisguiseController.kt`, `ui/screens/DisguiseSettings.kt`
- Modify: `ui/screens/VaultSettingsScreen.kt` (add the section after "Privacy & Biometric Lock"), `ui/EchoVaultViewModel.kt`, `VaultActivity.kt` (lock-guard the on/off/change actions with `launchGuardedBiometric` when the lock is enabled)
- Test: `app/src/test/java/com/zynkart/rewind/disguise/DisguiseControllerTest.kt`, `app/src/test/java/com/zynkart/rewind/ui/DisguiseSettingsTest.kt`

**Interfaces:**
- Consumes: `DisguisePreferences` (Task 3), `LauncherSwitcher.apply` (Task 4), `DisguiseAlerts.applyChannels/cancelAllAlerts` (Task 8)
- Produces: `class DisguiseController(context: Context, prefs: DisguisePreferences) { suspend fun turnOn(code: String); suspend fun turnOff(); suspend fun changeCode(code: String) }`
  - `turnOn`: in this order: `prefs.setCode` → `cancelAllAlerts` → `applyChannels(true)` → `LauncherSwitcher.apply(true)`. The caller then starts `PuzzlesActivity` and finishes `VaultActivity`.
  - `turnOff`: `applyChannels(false)` → `LauncherSwitcher.apply(false)` → `prefs.clear()`.

UI copy (exact):
- Switch title "Disguise as a puzzle game". Subtitle: "Rewind will look like a puzzle game called Puzzles. You'll open Rewind by typing a secret code in the game's settings."
- Setup step 1 "Choose a code" (4–8 digits; the "Continue" button stays disabled until `ChallengeCode.isValid`). Step 2 "Enter it again" (on a mismatch: "Codes don't match"). Step 3 shows the code large, then "Type it in Puzzles → ⚙ → Challenge code.", then "If you forget this code, the only way back into Rewind is clearing the app's data, which erases your archive.", then "Your home screen icon may disappear; find Puzzles in your app list." Checkbox "I've saved it". Button "Turn on", disabled until the box is checked.
- While on: rows "Change code" (steps 1–2) and the switch, which turns it off (confirm dialog: "Turn off disguise? Rewind's normal icon comes back.").

- [ ] **Step 1: Write the failing tests**

```kotlin
// DisguiseControllerTest (Robolectric)
@Test fun turnOnStoresCodeSwapsChannelsAndLauncher()
@Test fun turnOnCancelsPostedAlerts()            // Review Focus 2
@Test fun turnOffRestoresEverythingAndForgetsCode()
// DisguiseSettingsTest
@Test fun notShownAsOnByDefault()
@Test fun continueDisabledForInvalidCode()       // "123", "12a4"
@Test fun mismatchShowsError()
@Test fun turnOnRequiresSavedCheckbox()
```

- [ ] **Step 2: Run, expect FAIL**
- [ ] **Step 3: Implement**
- [ ] **Step 4: Run, expect PASS**
- [ ] **Step 5: Manual end-to-end** on a device, with the app lock both on and off: turn on → the launcher shows Puzzles → play → wrong code shows "Invalid code" → right code (+ lock) opens Rewind → home button → reopen shows the game → recent apps show "Puzzles" with a blank thumbnail → backup export still works while disguised → trigger a deletion, and the alert reads "Puzzles / New daily challenge" and opens the game → turn off → the Rewind icon returns.
- [ ] **Step 6: Commit** `feat(disguise): add disguise setting and setup flow`

---

### Task 11: Release notes, listing and size check

**Files:**
- Modify: `README.md` (one paragraph under the intro: "Optional disguise"), `distribution/fdroid/metadata/com.zynkart.rewind.yml` (description: add "Optional disguise as a puzzle game"), and create the F-Droid changelog `distribution/fdroid/metadata/com.zynkart.rewind/en-US/changelogs/<next versionCode>.txt` (the repo has no changelog yet; the version bump itself is part of the normal release, not this task)
- No tests

- [ ] **Step 1:** Add the release note line, verbatim: "Rewind now shows as 'Replay' in Android's system settings and notifications. New: an optional disguise as a puzzle game, in Settings."
- [ ] **Step 2:** Run `scripts/release.sh apk`, then check the size: `ls -l app/build/outputs/apk/direct/release/*.apk`. Expected ≤ 5 242 880 bytes. Over 6 MB is a blocker.
- [ ] **Step 3:** Run `aapt2 dump permissions` on the APK. Expected: no `android.permission.INTERNET`, and no permissions beyond those on `main` today.
- [ ] **Step 4:** Confirm backups leave the disguise out. `VaultBackupManager` doesn't touch DataStore today. Check that it still doesn't, and that the new `disguise_prefs` / `puzzles_prefs` aren't backed up through `data_extraction_rules.xml` / `backup_rules.xml` (`allowBackup` is already false).
- [ ] **Step 5: Commit** `docs: describe the Puzzles disguise and the Replay system name`
