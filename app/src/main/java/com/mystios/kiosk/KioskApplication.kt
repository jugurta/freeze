package com.mystios.kiosk

import android.app.Application
import com.mystios.kiosk.data.KioskSettingsRepository
import com.mystios.kiosk.kiosk.KioskManager
import com.mystios.kiosk.security.PinManager

class AppContainer(application: Application) {
    val settingsRepository = KioskSettingsRepository(application)
    val pinManager = PinManager()
    val kioskManager = KioskManager(application)
}

class KioskApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
