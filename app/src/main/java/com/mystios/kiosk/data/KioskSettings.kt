package com.mystios.kiosk.data

import android.app.admin.DevicePolicyManager

data class KioskSettings(
    val isKioskActive: Boolean = false,
    val targetPackage: String = "",
    val allowlistedPackages: Set<String> = emptySet(),
    val lockFeatureSystemInfo: Boolean = false,
    val lockFeatureGlobalActions: Boolean = false,
    val lockFeatureHome: Boolean = false,
    val autoStartOnBoot: Boolean = true,
    val autoRelaunchOnCrash: Boolean = true,
    val fabSizeSmall: Boolean = false,
    val fabIdleOpacity: Float = 0.65f,
    val fabLongPressToTrigger: Boolean = false,
    val fabMarginEndDp: Int = 16,
    val fabMarginBottomDp: Int = 16,
    val forcedBrightnessEnabled: Boolean = false,
    val forcedBrightnessLevel: Float = 0.8f,
    val keepScreenOn: Boolean = true,
    val idleScreensaverEnabled: Boolean = false,
    val frpAccounts: Set<String> = emptySet(),
    val biometricEnabled: Boolean = true,
    val highContrastMode: Boolean = false,
    val pinHash: String = ""
) {
    fun computeLockTaskFeatures(): Int {
        var flags = DevicePolicyManager.LOCK_TASK_FEATURE_NONE
        if (lockFeatureSystemInfo) {
            flags = flags or DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO
        }
        if (lockFeatureGlobalActions) {
            flags = flags or DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS
        }
        if (lockFeatureHome) {
            flags = flags or DevicePolicyManager.LOCK_TASK_FEATURE_HOME
        }
        return flags
    }
}
