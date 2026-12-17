package com.zynkart.rewind

import android.app.Application
import android.util.Log
import androidx.annotation.VisibleForTesting
import com.zynkart.rewind.data.local.EchoVaultDatabase
import com.zynkart.rewind.data.prefs.VaultPreferences
import com.zynkart.rewind.data.repository.VaultRepository
import com.zynkart.rewind.data.storage.VaultFileManager
import com.zynkart.rewind.disguise.DisguisePreferences
import com.zynkart.rewind.disguise.LauncherSwitcher
import com.zynkart.rewind.worker.SafMediaSyncEngine
import com.zynkart.rewind.worker.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

open class EchoVaultApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: EchoVaultDatabase
        private set
    lateinit var preferences: VaultPreferences
        private set
    lateinit var disguisePreferences: DisguisePreferences
        @VisibleForTesting internal set
    lateinit var fileManager: VaultFileManager
        private set
    lateinit var repository: VaultRepository
        private set
    lateinit var safSyncEngine: SafMediaSyncEngine
        private set

    override fun onCreate() {
        super.onCreate()
        database = EchoVaultDatabase.getInstance(this)
        preferences = VaultPreferences(this)
        disguisePreferences = DisguisePreferences(this)
        fileManager = VaultFileManager(this)
        repository = VaultRepository(
            context = this,
            database = database,
            dao = database.dao(),
            preferences = preferences,
            fileManager = fileManager
        )
        safSyncEngine = SafMediaSyncEngine(
            context = this,
            dao = database.dao(),
            fileManager = fileManager,
            preferences = preferences
        )

        WorkScheduler.schedulePeriodicCleanup(this)

        appScope.launch {
            runCatching { LauncherSwitcher.reconcile(this@EchoVaultApp, disguisePreferences) }
                .onFailure { Log.w("Rewind", "Launcher reconcile failed", it) }
        }

        appScope.launch {
            val hasEnabledFolders = database.dao().getEnabledWatchedFolders().isNotEmpty()
            WorkScheduler.syncPeriodicSafSchedule(this@EchoVaultApp, hasEnabledFolders)
            repository.syncInstalledApps()
        }
    }
}
