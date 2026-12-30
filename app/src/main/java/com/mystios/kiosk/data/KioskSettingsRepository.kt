package com.mystios.kiosk.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.core.stringSetPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

private val Context.kioskDataStore: DataStore<Preferences> by preferencesDataStore(name = "kiosk_settings")

class KioskSettingsRepository(private val context: Context) {

    private object Keys {
        val IS_KIOSK_ACTIVE = booleanPreferencesKey("is_kiosk_active")
        val TARGET_PACKAGE = stringPreferencesKey("target_package")
        val ALLOWLISTED_PACKAGES = stringSetPreferencesKey("allowlisted_packages")
        val LOCK_FEATURE_SYSTEM_INFO = booleanPreferencesKey("lock_feature_system_info")
        val LOCK_FEATURE_GLOBAL_ACTIONS = booleanPreferencesKey("lock_feature_global_actions")
        val LOCK_FEATURE_HOME = booleanPreferencesKey("lock_feature_home")
        val AUTO_START_ON_BOOT = booleanPreferencesKey("auto_start_on_boot")
        val AUTO_RELAUNCH_ON_CRASH = booleanPreferencesKey("auto_relaunch_on_crash")
        val FAB_SIZE_SMALL = booleanPreferencesKey("fab_size_small")
        val FAB_IDLE_OPACITY = floatPreferencesKey("fab_idle_opacity")
        val FAB_LONG_PRESS_TO_TRIGGER = booleanPreferencesKey("fab_long_press_to_trigger")
        val FAB_MARGIN_END_DP = intPreferencesKey("fab_margin_end_dp")
        val FAB_MARGIN_BOTTOM_DP = intPreferencesKey("fab_margin_bottom_dp")
        val FORCED_BRIGHTNESS_ENABLED = booleanPreferencesKey("forced_brightness_enabled")
        val FORCED_BRIGHTNESS_LEVEL = floatPreferencesKey("forced_brightness_level")
        val KEEP_SCREEN_ON = booleanPreferencesKey("keep_screen_on")
        val IDLE_SCREENSAVER_ENABLED = booleanPreferencesKey("idle_screensaver_enabled")
        val FRP_ACCOUNTS = stringSetPreferencesKey("frp_accounts")
        val BIOMETRIC_ENABLED = booleanPreferencesKey("biometric_enabled")
        val HIGH_CONTRAST_MODE = booleanPreferencesKey("high_contrast_mode")
        val PIN_HASH = stringPreferencesKey("pin_hash")
    }

    val settingsFlow: Flow<KioskSettings> = context.kioskDataStore.data.map { prefs ->
        KioskSettings(
            isKioskActive = prefs[Keys.IS_KIOSK_ACTIVE] ?: false,
            targetPackage = prefs[Keys.TARGET_PACKAGE] ?: "",
            allowlistedPackages = prefs[Keys.ALLOWLISTED_PACKAGES] ?: emptySet(),
            lockFeatureSystemInfo = prefs[Keys.LOCK_FEATURE_SYSTEM_INFO] ?: false,
            lockFeatureGlobalActions = prefs[Keys.LOCK_FEATURE_GLOBAL_ACTIONS] ?: false,
            lockFeatureHome = prefs[Keys.LOCK_FEATURE_HOME] ?: false,
            autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
            autoRelaunchOnCrash = prefs[Keys.AUTO_RELAUNCH_ON_CRASH] ?: true,
            fabSizeSmall = prefs[Keys.FAB_SIZE_SMALL] ?: false,
            fabIdleOpacity = prefs[Keys.FAB_IDLE_OPACITY] ?: 0.65f,
            fabLongPressToTrigger = prefs[Keys.FAB_LONG_PRESS_TO_TRIGGER] ?: false,
            fabMarginEndDp = prefs[Keys.FAB_MARGIN_END_DP] ?: 16,
            fabMarginBottomDp = prefs[Keys.FAB_MARGIN_BOTTOM_DP] ?: 16,
            forcedBrightnessEnabled = prefs[Keys.FORCED_BRIGHTNESS_ENABLED] ?: false,
            forcedBrightnessLevel = prefs[Keys.FORCED_BRIGHTNESS_LEVEL] ?: 0.8f,
            keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
            idleScreensaverEnabled = prefs[Keys.IDLE_SCREENSAVER_ENABLED] ?: false,
            frpAccounts = prefs[Keys.FRP_ACCOUNTS] ?: emptySet(),
            biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
            highContrastMode = prefs[Keys.HIGH_CONTRAST_MODE] ?: false,
            pinHash = prefs[Keys.PIN_HASH] ?: ""
        )
    }

    suspend fun getSettings(): KioskSettings = settingsFlow.first()

    suspend fun update(transform: (KioskSettings) -> KioskSettings) {
        context.kioskDataStore.edit { prefs ->
            val current = KioskSettings(
                isKioskActive = prefs[Keys.IS_KIOSK_ACTIVE] ?: false,
                targetPackage = prefs[Keys.TARGET_PACKAGE] ?: "",
                allowlistedPackages = prefs[Keys.ALLOWLISTED_PACKAGES] ?: emptySet(),
                lockFeatureSystemInfo = prefs[Keys.LOCK_FEATURE_SYSTEM_INFO] ?: false,
                lockFeatureGlobalActions = prefs[Keys.LOCK_FEATURE_GLOBAL_ACTIONS] ?: false,
                lockFeatureHome = prefs[Keys.LOCK_FEATURE_HOME] ?: false,
                autoStartOnBoot = prefs[Keys.AUTO_START_ON_BOOT] ?: true,
                autoRelaunchOnCrash = prefs[Keys.AUTO_RELAUNCH_ON_CRASH] ?: true,
                fabSizeSmall = prefs[Keys.FAB_SIZE_SMALL] ?: false,
                fabIdleOpacity = prefs[Keys.FAB_IDLE_OPACITY] ?: 0.65f,
                fabLongPressToTrigger = prefs[Keys.FAB_LONG_PRESS_TO_TRIGGER] ?: false,
                fabMarginEndDp = prefs[Keys.FAB_MARGIN_END_DP] ?: 16,
                fabMarginBottomDp = prefs[Keys.FAB_MARGIN_BOTTOM_DP] ?: 16,
                forcedBrightnessEnabled = prefs[Keys.FORCED_BRIGHTNESS_ENABLED] ?: false,
                forcedBrightnessLevel = prefs[Keys.FORCED_BRIGHTNESS_LEVEL] ?: 0.8f,
                keepScreenOn = prefs[Keys.KEEP_SCREEN_ON] ?: true,
                idleScreensaverEnabled = prefs[Keys.IDLE_SCREENSAVER_ENABLED] ?: false,
                frpAccounts = prefs[Keys.FRP_ACCOUNTS] ?: emptySet(),
                biometricEnabled = prefs[Keys.BIOMETRIC_ENABLED] ?: true,
                highContrastMode = prefs[Keys.HIGH_CONTRAST_MODE] ?: false,
                pinHash = prefs[Keys.PIN_HASH] ?: ""
            )
            val updated = transform(current)
            prefs[Keys.IS_KIOSK_ACTIVE] = updated.isKioskActive
            prefs[Keys.TARGET_PACKAGE] = updated.targetPackage
            prefs[Keys.ALLOWLISTED_PACKAGES] = updated.allowlistedPackages
            prefs[Keys.LOCK_FEATURE_SYSTEM_INFO] = updated.lockFeatureSystemInfo
            prefs[Keys.LOCK_FEATURE_GLOBAL_ACTIONS] = updated.lockFeatureGlobalActions
            prefs[Keys.LOCK_FEATURE_HOME] = updated.lockFeatureHome
            prefs[Keys.AUTO_START_ON_BOOT] = updated.autoStartOnBoot
            prefs[Keys.AUTO_RELAUNCH_ON_CRASH] = updated.autoRelaunchOnCrash
            prefs[Keys.FAB_SIZE_SMALL] = updated.fabSizeSmall
            prefs[Keys.FAB_IDLE_OPACITY] = updated.fabIdleOpacity
            prefs[Keys.FAB_LONG_PRESS_TO_TRIGGER] = updated.fabLongPressToTrigger
            prefs[Keys.FAB_MARGIN_END_DP] = updated.fabMarginEndDp
            prefs[Keys.FAB_MARGIN_BOTTOM_DP] = updated.fabMarginBottomDp
            prefs[Keys.FORCED_BRIGHTNESS_ENABLED] = updated.forcedBrightnessEnabled
            prefs[Keys.FORCED_BRIGHTNESS_LEVEL] = updated.forcedBrightnessLevel
            prefs[Keys.KEEP_SCREEN_ON] = updated.keepScreenOn
            prefs[Keys.IDLE_SCREENSAVER_ENABLED] = updated.idleScreensaverEnabled
            prefs[Keys.FRP_ACCOUNTS] = updated.frpAccounts
            prefs[Keys.BIOMETRIC_ENABLED] = updated.biometricEnabled
            prefs[Keys.HIGH_CONTRAST_MODE] = updated.highContrastMode
            prefs[Keys.PIN_HASH] = updated.pinHash
        }
    }
}
