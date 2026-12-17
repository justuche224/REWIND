package com.zynkart.rewind.puzzles

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.core.handlers.ReplaceFileCorruptionHandler
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.emptyPreferences
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.longPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.zynkart.rewind.puzzles.g2048.Game2048
import com.zynkart.rewind.puzzles.g2048.Game2048State
import com.zynkart.rewind.puzzles.mines.Difficulty
import com.zynkart.rewind.puzzles.mines.MinesBoard
import com.zynkart.rewind.puzzles.mines.MinesEngine
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map

/**
 * The challenge code is entered inside the game, so a damaged scores file must never stop it opening:
 * corruption resets the game's own data (scores, saved games, display settings) and nothing else.
 */
internal fun puzzlesCorruptionHandler() = ReplaceFileCorruptionHandler { emptyPreferences() }

private val Context.puzzlesDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "puzzles_prefs",
    corruptionHandler = puzzlesCorruptionHandler(),
)

/** Scores, saved games and display preferences for the Puzzles app. */
class GameStore internal constructor(private val store: DataStore<Preferences>) {
    constructor(context: Context) : this(context.applicationContext.puzzlesDataStore)

    // A read error shows defaults instead of crashing the game (and with it the way into the archive).
    private val data: Flow<Preferences> = store.data.catch { emit(emptyPreferences()) }

    val best2048: Flow<Int> = data.map { it[BEST_2048] ?: 0 }
    val saved2048: Flow<Game2048State?> = data.map { p -> p[SAVED_2048]?.let(Game2048::decode) }
    suspend fun save2048(s: Game2048State?) {
        store.edit {
            if (s == null) it.remove(SAVED_2048) else it[SAVED_2048] = Game2048.encode(s)
            if (s != null && s.best > (it[BEST_2048] ?: 0)) it[BEST_2048] = s.best
        }
    }

    val minesBestMs: Flow<Map<Difficulty, Long>> = data.map { p ->
        Difficulty.entries.mapNotNull { d -> p[minesKey(d)]?.let { d to it } }.toMap()
    }
    val savedMines: Flow<MinesBoard?> = data.map { p -> p[SAVED_MINES]?.let(MinesEngine::decode) }
    suspend fun saveMines(b: MinesBoard?) {
        store.edit { if (b == null) it.remove(SAVED_MINES) else it[SAVED_MINES] = MinesEngine.encode(b) }
    }
    suspend fun recordMinesWin(d: Difficulty, ms: Long) {
        store.edit {
            val key = minesKey(d)
            val old = it[key]
            if (old == null || ms < old) it[key] = ms
        }
    }

    val haptics: Flow<Boolean> = data.map { it[HAPTICS] ?: true }
    suspend fun setHaptics(on: Boolean) { store.edit { it[HAPTICS] = on } }

    val theme: Flow<PuzzlesThemeMode> = data.map { p ->
        PuzzlesThemeMode.entries.firstOrNull { it.name == p[THEME] } ?: PuzzlesThemeMode.System
    }
    suspend fun setTheme(mode: PuzzlesThemeMode) { store.edit { it[THEME] = mode.name } }

    /** Clears bests and saved games; display preferences are kept. */
    suspend fun resetStats() {
        store.edit {
            it.remove(BEST_2048)
            it.remove(SAVED_2048)
            it.remove(SAVED_MINES)
            Difficulty.entries.forEach { d -> it.remove(minesKey(d)) }
        }
    }

    /** Test hook: wipes every stored value. */
    internal suspend fun clearAll() { store.edit { it.clear() } }

    private fun minesKey(d: Difficulty) = longPreferencesKey("mines_best_${d.name}")

    private companion object {
        val BEST_2048 = intPreferencesKey("best_2048")
        val SAVED_2048 = stringPreferencesKey("saved_2048")
        val SAVED_MINES = stringPreferencesKey("saved_mines")
        val HAPTICS = booleanPreferencesKey("haptics")
        val THEME = stringPreferencesKey("theme")
    }
}
