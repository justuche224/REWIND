package com.zynkart.rewind.puzzles

import android.app.ActivityManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.zynkart.rewind.EchoVaultApp
import com.zynkart.rewind.VaultActivity
import com.zynkart.rewind.disguise.EXTRA_ENTRY_TOKEN
import com.zynkart.rewind.disguise.EntryToken
import com.zynkart.rewind.puzzles.g2048.Game2048Route
import com.zynkart.rewind.puzzles.mines.Difficulty
import kotlinx.coroutines.launch

internal const val ROUTE_HOME = "home"
internal const val ROUTE_SETTINGS = "settings"
internal const val ROUTE_2048 = "2048"
internal const val ROUTE_MINES = "mines"

/** The game app shown when the disguise is on. */
class PuzzlesActivity : ComponentActivity() {
    private val store by lazy { GameStore(applicationContext) }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        @Suppress("DEPRECATION") // the label-only constructor is the only one that works on API 24-27
        setTaskDescription(ActivityManager.TaskDescription("Puzzles"))
        enableEdgeToEdge()
        val prefs = (application as EchoVaultApp).disguisePreferences
        val version = runCatching { packageManager.getPackageInfo(packageName, 0).versionName }.getOrNull() ?: ""

        setContent {
            val themeMode by store.theme.collectAsState(initial = PuzzlesThemeMode.System)
            val haptics by store.haptics.collectAsState(initial = true)
            val best2048 by store.best2048.collectAsState(initial = 0)
            val minesBest by store.minesBestMs.collectAsState(initial = emptyMap())
            val scope = rememberCoroutineScope()
            var route by rememberSaveable { mutableStateOf(ROUTE_HOME) }

            BackHandler(enabled = route != ROUTE_HOME) {
                route = ROUTE_HOME
            }

            PuzzlesTheme(themeMode) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    when (route) {
                        ROUTE_SETTINGS -> PuzzlesSettings(
                            haptics = haptics,
                            theme = themeMode,
                            version = version,
                            onSetHaptics = { scope.launch { store.setHaptics(it) } },
                            onSetTheme = { scope.launch { store.setTheme(it) } },
                            onResetStats = { scope.launch { store.resetStats() } },
                            onSubmitCode = { prefs.check(it) },
                            onUnlocked = ::openVault,
                            onBack = { route = ROUTE_HOME },
                        )
                        ROUTE_2048 -> Game2048Route(store, haptics, onBack = { route = ROUTE_HOME })
                        ROUTE_MINES -> GamePlaceholder(
                            title = "Minesweeper",
                            onBack = { route = ROUTE_HOME },
                        )
                        else -> PuzzlesHome(
                            best2048 = best2048,
                            minesEasyBestMs = minesBest[Difficulty.Easy],
                            onOpen = { route = it },
                            onSettings = { route = ROUTE_SETTINGS },
                        )
                    }
                }
            }
        }
    }

    private fun openVault() {
        startActivity(
            Intent(this, VaultActivity::class.java).putExtra(EXTRA_ENTRY_TOKEN, EntryToken.issue()),
        )
    }
}

/** Stand-in until the game screens land. */
@Composable
private fun GamePlaceholder(title: String, onBack: () -> Unit) {
    Box(Modifier.fillMaxSize().safeDrawingPadding()) {
        IconButton(onClick = onBack, modifier = Modifier.align(Alignment.TopStart).padding(8.dp)) {
            Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
        }
        Text(title, style = MaterialTheme.typography.headlineMedium, modifier = Modifier.align(Alignment.Center))
    }
}
