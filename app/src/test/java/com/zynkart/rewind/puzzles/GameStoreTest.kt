package com.zynkart.rewind.puzzles

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.Preferences
import androidx.test.core.app.ApplicationProvider
import com.zynkart.rewind.puzzles.g2048.Game2048
import com.zynkart.rewind.puzzles.mines.Difficulty
import com.zynkart.rewind.puzzles.mines.MinesEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException
import kotlin.random.Random

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36], application = android.app.Application::class)
class GameStoreTest {
    private fun store() = GameStore(ApplicationProvider.getApplicationContext<Context>())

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

    @Test fun corruptFileResetsInsteadOfCrashing() = runBlocking {
        val file = File(ApplicationProvider.getApplicationContext<Context>().cacheDir, "corrupt_${System.nanoTime()}.preferences_pb")
        file.writeBytes(byteArrayOf(0x7f, 0x01, 0x02, 0x03, 0x04))
        val scope = CoroutineScope(Dispatchers.IO + SupervisorJob())
        try {
            val s = GameStore(
                PreferenceDataStoreFactory.create(
                    corruptionHandler = puzzlesCorruptionHandler(),
                    scope = scope,
                    produceFile = { file },
                )
            )
            assertEquals(0, s.best2048.first())
            s.setHaptics(false) // writes must work again, not only reads
            assertEquals(false, s.haptics.first())
        } finally {
            scope.cancel()
            file.delete()
        }
    }

    @Test fun readErrorFallsBackToDefaults() = runBlocking {
        val failing = object : DataStore<Preferences> {
            override val data: Flow<Preferences> = flow { throw IOException("disk") }
            override suspend fun updateData(transform: suspend (t: Preferences) -> Preferences): Preferences =
                throw IOException("disk")
        }
        val s = GameStore(failing)
        assertEquals(0, s.best2048.first())
        assertEquals(true, s.haptics.first())
        assertEquals(PuzzlesThemeMode.System, s.theme.first())
        assertEquals(emptyMap<Difficulty, Long>(), s.minesBestMs.first())
        assertNull(s.saved2048.first())
        assertNull(s.savedMines.first())
    }
}
