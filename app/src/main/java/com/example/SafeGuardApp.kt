package com.example

import android.app.Application
import com.example.data.InstalledAppsProvider
import com.example.data.SafeGuardDatabase
import com.example.data.SafeGuardRepository
import com.example.data.SettingsRepository
import com.example.vpn.BlockEngine
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class SafeGuardApp : Application() {

    lateinit var blockEngine: BlockEngine
        private set

    lateinit var repository: SafeGuardRepository
        private set

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        val db = SafeGuardDatabase.getInstance(this)
        val settingsRepo = SettingsRepository(this)
        val appsProvider = InstalledAppsProvider(this)
        blockEngine = BlockEngine()
        repository = SafeGuardRepository(
            dao = db.dao(),
            settingsRepository = settingsRepo,
            blockEngine = blockEngine,
            appsProvider = appsProvider,
        )
        appScope.launch {
            repository.syncBlockEngine()
        }
    }
}
