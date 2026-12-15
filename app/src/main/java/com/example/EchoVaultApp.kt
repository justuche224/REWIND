package com.example

import android.app.Application
import com.example.data.local.EchoVaultDatabase
import com.example.data.prefs.VaultPreferences
import com.example.data.repository.VaultRepository
import com.example.data.storage.VaultFileManager
import com.example.worker.SafMediaSyncEngine
import com.example.worker.WorkScheduler
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class EchoVaultApp : Application() {

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    lateinit var database: EchoVaultDatabase
        private set
    lateinit var preferences: VaultPreferences
        private set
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
            val hasEnabledFolders = database.dao().getEnabledWatchedFolders().isNotEmpty()
            WorkScheduler.syncPeriodicSafSchedule(this@EchoVaultApp, hasEnabledFolders)
            repository.syncInstalledApps()
        }
    }
}
