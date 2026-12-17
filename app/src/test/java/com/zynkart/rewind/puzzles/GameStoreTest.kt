package com.zynkart.rewind.puzzles

import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.puzzles.g2048.Game2048
import com.zynkart.rewind.puzzles.mines.Difficulty
import com.zynkart.rewind.puzzles.mines.MinesEngine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GameStoreTest {
    private fun store() = GameStore(ApplicationProvider.getApplicationContext())

    @Before fun wipe() = runBlocking { store().clearAll() }

    @Test fun resetStatsClearsGamesButKeepsHapticsAndTheme() = runBlocking {
        val s = store()
        s.save2048(Game2048.newGame(best = 512, random = Random(1)))
        s.saveMines(MinesEngine.newBoard(Difficulty.Easy))
        s.recordMinesWin(Difficulty.Easy, 90_000)
        s.setHaptics(false)
        s.setTheme(PuzzlesThemeMode.Dark)

        s.resetStats()

        assertEquals(0, s.best2048.first())
        assertNull(s.saved2048.first())
        assertNull(s.savedMines.first())
        assertEquals(emptyMap<Difficulty, Long>(), s.minesBestMs.first())
        assertEquals(false, s.haptics.first())
        assertEquals(PuzzlesThemeMode.Dark, s.theme.first())
    }

    @Test fun minesBestKeepsFastest() = runBlocking {
        val s = store()
        s.recordMinesWin(Difficulty.Easy, 90_000)
        s.recordMinesWin(Difficulty.Easy, 120_000)
        assertEquals(90_000L, s.minesBestMs.first()[Difficulty.Easy])
    }

    @Test fun defaultsAreHapticsOnAndSystemTheme() = runBlocking {
        val s = store()
        assertEquals(true, s.haptics.first())
        assertEquals(PuzzlesThemeMode.System, s.theme.first())
    }
}
