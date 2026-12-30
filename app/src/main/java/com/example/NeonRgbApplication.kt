package com.example

import android.app.Application
import com.example.data.audio.MusicSyncEngine
import com.example.data.ble.BleControllerService
import com.example.data.local.NeonPreferencesRepository

class AppContainer(application: Application) {
    val preferencesRepository = NeonPreferencesRepository(application)
    val bleService = BleControllerService(application)
    val musicSyncEngine = MusicSyncEngine(application)
}

class NeonRgbApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
