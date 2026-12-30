package com.mystios.kiosk

import android.app.admin.DevicePolicyManager
import com.mystios.kiosk.data.KioskSettings
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KioskSettingsTest {

    @Test
    fun defaultSettings_useLockTaskFeatureNoneAndSafeDefaults() {
        val settings = KioskSettings()
        assertEquals(DevicePolicyManager.LOCK_TASK_FEATURE_NONE, settings.computeLockTaskFeatures())
        assertTrue(settings.autoStartOnBoot)
        assertTrue(settings.autoRelaunchOnCrash)
        assertFalse(settings.isKioskActive)
        assertEquals(16, settings.fabMarginEndDp)
        assertEquals(16, settings.fabMarginBottomDp)
    }

    @Test
    fun computeLockTaskFeatures_combinesSelectedFlags() {
        val settings = KioskSettings(
            lockFeatureSystemInfo = true,
            lockFeatureGlobalActions = true,
            lockFeatureHome = true
        )
        val expected = DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO or
            DevicePolicyManager.LOCK_TASK_FEATURE_GLOBAL_ACTIONS or
            DevicePolicyManager.LOCK_TASK_FEATURE_HOME
        assertEquals(expected, settings.computeLockTaskFeatures())
    }

    @Test
    fun computeLockTaskFeatures_singleSystemInfoFlag() {
        val settings = KioskSettings(lockFeatureSystemInfo = true)
        assertEquals(
            DevicePolicyManager.LOCK_TASK_FEATURE_SYSTEM_INFO,
            settings.computeLockTaskFeatures()
        )
    }
}
