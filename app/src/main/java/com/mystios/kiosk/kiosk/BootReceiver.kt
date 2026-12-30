package com.mystios.kiosk.kiosk

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import com.mystios.kiosk.KioskApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class BootReceiver : BroadcastReceiver() {

    override fun onReceive(context: Context, intent: Intent) {
        val action = intent.action ?: return
        if (action != Intent.ACTION_BOOT_COMPLETED && action != Intent.ACTION_LOCKED_BOOT_COMPLETED) {
            return
        }

        val pendingResult = goAsync()
        CoroutineScope(Dispatchers.IO).launch {
            try {
                val app = context.applicationContext as? KioskApplication ?: return@launch
                val settings = app.container.settingsRepository.getSettings()
                if (settings.isKioskActive && settings.autoStartOnBoot) {
                    app.container.kioskManager.launchKioskApp(settings)
                }
            } finally {
                pendingResult.finish()
            }
        }
    }
}
