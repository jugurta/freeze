package com.mystios.kiosk.kiosk

import android.app.Activity
import android.app.ActivityManager
import android.app.ActivityOptions
import android.app.admin.DevicePolicyManager
import android.app.admin.FactoryResetProtectionPolicy
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.provider.Settings
import com.mystios.kiosk.MainActivity
import com.mystios.kiosk.data.KioskSettings

data class InstalledAppInfo(
    val packageName: String,
    val label: String
)

class KioskManager(private val context: Context) {

    private val dpm: DevicePolicyManager =
        context.getSystemService(Context.DEVICE_POLICY_SERVICE) as DevicePolicyManager
    private val activityManager: ActivityManager =
        context.getSystemService(Context.ACTIVITY_SERVICE) as ActivityManager
    private val adminComponent = KioskDeviceAdminReceiver.getComponentName(context)

    @Volatile
    var isAdminAuthActive: Boolean = false

    fun isDeviceOwner(): Boolean = dpm.isDeviceOwnerApp(context.packageName)

    fun isAdminActive(): Boolean = dpm.isAdminActive(adminComponent)

    fun canDrawOverlays(): Boolean = Settings.canDrawOverlays(context)

    fun isAccessibilityServiceEnabled(): Boolean {
        val enabledServices = Settings.Secure.getString(
            context.contentResolver,
            Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES
        ) ?: return false
        val component = ComponentName(context, KioskAccessibilityService::class.java)
        val fullName = component.flattenToString()
        val shortName = component.flattenToShortString()
        return enabledServices.split(':')
            .any { it.equals(fullName, ignoreCase = true) || it.equals(shortName, ignoreCase = true) }
    }

    fun hasLockEnforcement(): Boolean = isDeviceOwner() || isAccessibilityServiceEnabled()

    fun bringTargetAppToFront(targetPkg: String): Boolean {
        if (targetPkg.isBlank()) return false
        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg) ?: return false
        val explicitIntent = Intent(launchIntent).apply {
            setPackage(targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REORDER_TO_FRONT)
        }
        return try {
            context.startActivity(explicitIntent)
            true
        } catch (_: Exception) {
            false
        }
    }

    fun isLockTaskPermitted(packageName: String): Boolean =
        dpm.isLockTaskPermitted(packageName)

    fun getLockTaskModeState(): Int = activityManager.lockTaskModeState

    fun lockTaskModeLabel(): String = when (getLockTaskModeState()) {
        ActivityManager.LOCK_TASK_MODE_LOCKED -> "LOCKED (Device Owner)"
        ActivityManager.LOCK_TASK_MODE_PINNED -> "PINNED (Screen Pinning)"
        else -> "NONE"
    }

    fun applyLockTaskPolicy(settings: KioskSettings): Boolean {
        if (!isDeviceOwner()) return false
        val packages = buildSet {
            add(context.packageName)
            if (settings.targetPackage.isNotBlank()) add(settings.targetPackage)
            addAll(settings.allowlistedPackages.filter { it.isNotBlank() })
        }.toTypedArray()

        dpm.setLockTaskPackages(adminComponent, packages)
        dpm.setLockTaskFeatures(adminComponent, settings.computeLockTaskFeatures())
        return true
    }

    fun launchKioskApp(settings: KioskSettings): Result<Unit> {
        val targetPkg = settings.targetPackage.ifBlank {
            return Result.failure(IllegalStateException("No target kiosk app selected."))
        }

        val launchIntent = context.packageManager.getLaunchIntentForPackage(targetPkg)
            ?: return Result.failure(IllegalStateException("Target app '$targetPkg' has no launchable activity."))

        val explicitIntent = Intent(launchIntent).apply {
            setPackage(targetPkg)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP)
        }

        val isOwner = isDeviceOwner()
        if (isOwner) {
            applyLockTaskPolicy(settings)
        }

        startWatchdogService()

        return try {
            val options = ActivityOptions.makeBasic()
            if (isOwner && isLockTaskPermitted(targetPkg)) {
                options.setLockTaskEnabled(true)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                options.setPendingIntentBackgroundActivityStartMode(
                    ActivityOptions.MODE_BACKGROUND_ACTIVITY_START_ALLOWED
                )
            }
            context.startActivity(explicitIntent, options.toBundle())
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun exitKioskMode(activity: Activity? = null) {
        stopWatchdogService()

        try {
            activity?.stopLockTask()
        } catch (_: IllegalStateException) {
            // Not currently in lock task mode.
        }

        if (isDeviceOwner()) {
            try {
                dpm.setLockTaskPackages(adminComponent, emptyArray())
            } catch (_: SecurityException) {
                // Ignore if admin state changed externally.
            }
        }

        val adminIntent = Intent(context, MainActivity::class.java).apply {
            setPackage(context.packageName)
            addFlags(
                Intent.FLAG_ACTIVITY_NEW_TASK or
                    Intent.FLAG_ACTIVITY_CLEAR_TOP or
                    Intent.FLAG_ACTIVITY_SINGLE_TOP
            )
        }
        context.startActivity(adminIntent)
    }

    fun startWatchdogService() {
        val serviceIntent = Intent(context, KioskWatchdogService::class.java).apply {
            setPackage(context.packageName)
        }
        context.startForegroundService(serviceIntent)
    }

    fun stopWatchdogService() {
        val serviceIntent = Intent(context, KioskWatchdogService::class.java).apply {
            setPackage(context.packageName)
        }
        context.stopService(serviceIntent)
    }

    fun configureFrpAccounts(accounts: Set<String>): Result<Unit> {
        if (!isDeviceOwner()) {
            return Result.failure(IllegalStateException("Device Owner privilege required for FRP."))
        }
        return try {
            val cleaned = accounts.map { it.trim() }.filter { it.isNotEmpty() }
            if (cleaned.isEmpty()) {
                dpm.setFactoryResetProtectionPolicy(adminComponent, null)
            } else {
                val policy = FactoryResetProtectionPolicy.Builder()
                    .setFactoryResetProtectionAccounts(cleaned)
                    .setFactoryResetProtectionEnabled(true)
                    .build()
                dpm.setFactoryResetProtectionPolicy(adminComponent, policy)
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun getInstalledLaunchableApps(): List<InstalledAppInfo> {
        val pm = context.packageManager
        val intent = Intent(Intent.ACTION_MAIN, null).apply {
            addCategory(Intent.CATEGORY_LAUNCHER)
        }
        val resolveInfos = pm.queryIntentActivities(intent, PackageManager.ResolveInfoFlags.of(0))
        return resolveInfos
            .asSequence()
            .mapNotNull { ri ->
                val pkg = ri.activityInfo?.packageName ?: return@mapNotNull null
                if (pkg == context.packageName) return@mapNotNull null
                val label = ri.loadLabel(pm).toString().ifBlank { pkg }
                InstalledAppInfo(packageName = pkg, label = label)
            }
            .distinctBy { it.packageName }
            .sortedBy { it.label.lowercase() }
            .toList()
    }
}
