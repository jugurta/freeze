package com.mystios.kiosk.kiosk

import android.accessibilityservice.AccessibilityService
import android.os.SystemClock
import android.provider.Settings
import android.view.accessibility.AccessibilityEvent
import com.mystios.kiosk.KioskApplication
import com.mystios.kiosk.data.KioskSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

class KioskAccessibilityService : AccessibilityService() {

    private companion object {
        const val RELAUNCH_THROTTLE_MS = 350L
        const val SYSTEM_UI_PACKAGE = "com.android.systemui"
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private var currentSettings: KioskSettings = KioskSettings()
    private var lastRelaunchMs: Long = 0L

    override fun onServiceConnected() {
        super.onServiceConnected()
        val container = (application as KioskApplication).container
        serviceScope.launch {
            container.settingsRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
            }
        }
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        val settings = currentSettings
        if (!settings.isKioskActive || settings.targetPackage.isBlank()) return

        val kioskManager = (application as KioskApplication).container.kioskManager
        if (kioskManager.isAdminAuthActive) return

        if (event?.eventType != AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) return
        val pkg = event.packageName?.toString() ?: return

        if (isAllowedPackage(pkg, settings)) return

        val now = SystemClock.elapsedRealtime()
        if (now - lastRelaunchMs < RELAUNCH_THROTTLE_MS) return
        lastRelaunchMs = now

        if (pkg == SYSTEM_UI_PACKAGE) {
            performGlobalAction(GLOBAL_ACTION_DISMISS_NOTIFICATION_SHADE)
        }

        kioskManager.bringTargetAppToFront(settings.targetPackage)
    }

    override fun onInterrupt() {
        // No continuous feedback to interrupt.
    }

    override fun onDestroy() {
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun isAllowedPackage(pkg: String, settings: KioskSettings): Boolean {
        if (pkg == settings.targetPackage) return true
        if (pkg == packageName) return true
        if (settings.allowlistedPackages.contains(pkg)) return true

        val defaultIme = Settings.Secure.getString(
            contentResolver,
            Settings.Secure.DEFAULT_INPUT_METHOD
        )
        val imePkg = defaultIme?.substringBefore('/')
        if (!imePkg.isNullOrBlank() && pkg == imePkg) return true

        return false
    }
}
