package com.mystios.kiosk.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.mystios.kiosk.KioskApplication
import com.mystios.kiosk.data.KioskSettings
import com.mystios.kiosk.kiosk.InstalledAppInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.LocalTime
import java.time.format.DateTimeFormatter

data class DeviceStatusSnapshot(
    val isDeviceOwner: Boolean = false,
    val isAdminActive: Boolean = false,
    val canDrawOverlays: Boolean = false,
    val isAccessibilityEnabled: Boolean = false,
    val lockTaskModeLabel: String = "NONE",
    val isTargetPermitted: Boolean = false
)

data class KioskUiState(
    val settings: KioskSettings = KioskSettings(),
    val deviceStatus: DeviceStatusSnapshot = DeviceStatusSnapshot(),
    val installedApps: List<InstalledAppInfo> = emptyList(),
    val eventLogs: List<String> = emptyList(),
    val testModeSecondsRemaining: Int? = null,
    val statusMessage: String? = null
)

class KioskViewModel(application: Application) : AndroidViewModel(application) {

    private val container = (application as KioskApplication).container
    private val settingsRepo = container.settingsRepository
    private val kioskManager = container.kioskManager
    private val pinManager = container.pinManager
    private val timeFormatter = DateTimeFormatter.ofPattern("HH:mm:ss")

    private val _uiState = MutableStateFlow(KioskUiState())
    val uiState: StateFlow<KioskUiState> = _uiState.asStateFlow()

    private var testModeJob: Job? = null

    init {
        viewModelScope.launch {
            settingsRepo.settingsFlow.collect { settings ->
                _uiState.update { it.copy(settings = settings) }
                refreshDeviceStatus(settings)
            }
        }
        loadInstalledApps()
        appendLog("Admin console initialized (Android 15+)")
    }

    fun refreshDeviceStatus(settings: KioskSettings = _uiState.value.settings) {
        val snapshot = DeviceStatusSnapshot(
            isDeviceOwner = kioskManager.isDeviceOwner(),
            isAdminActive = kioskManager.isAdminActive(),
            canDrawOverlays = kioskManager.canDrawOverlays(),
            isAccessibilityEnabled = kioskManager.isAccessibilityServiceEnabled(),
            lockTaskModeLabel = kioskManager.lockTaskModeLabel(),
            isTargetPermitted = settings.targetPackage.isNotBlank() &&
                kioskManager.isLockTaskPermitted(settings.targetPackage)
        )
        _uiState.update { it.copy(deviceStatus = snapshot) }
    }

    fun loadInstalledApps() {
        viewModelScope.launch {
            val apps = withContext(Dispatchers.IO) {
                kioskManager.getInstalledLaunchableApps()
            }
            _uiState.update { it.copy(installedApps = apps) }
        }
    }

    fun updateSettings(transform: (KioskSettings) -> KioskSettings) {
        viewModelScope.launch {
            settingsRepo.update(transform)
        }
    }

    fun setTargetPackage(packageName: String) {
        updateSettings { it.copy(targetPackage = packageName) }
        appendLog("Target kiosk app set to $packageName")
    }

    fun toggleAllowlistedPackage(packageName: String) {
        updateSettings { current ->
            val updated = current.allowlistedPackages.toMutableSet()
            if (!updated.add(packageName)) {
                updated.remove(packageName)
            }
            current.copy(allowlistedPackages = updated)
        }
        appendLog("Updated allowlist entry: $packageName")
    }

    fun launchKiosk() {
        val settings = _uiState.value.settings
        if (settings.targetPackage.isBlank()) {
            showMessage("Select a target app in Allowlist first.")
            return
        }
        if (!kioskManager.canDrawOverlays()) {
            showMessage("Grant Overlay permission first so the Unlock button can appear.")
            return
        }
        if (!kioskManager.hasLockEnforcement()) {
            showMessage("Enable the Freeze Kiosk Lock accessibility service (or Device Owner) first.")
            return
        }
        viewModelScope.launch {
            settingsRepo.update { it.copy(isKioskActive = true) }
            val result = kioskManager.launchKioskApp(settings.copy(isKioskActive = true))
            result.onSuccess {
                appendLog("Launched kiosk app: ${settings.targetPackage}")
                showMessage("Kiosk mode started.")
            }.onFailure { err ->
                settingsRepo.update { it.copy(isKioskActive = false) }
                appendLog("Launch failed: ${err.message}")
                showMessage("Launch failed: ${err.message}")
            }
            refreshDeviceStatus()
        }
    }

    fun startTestMode() {
        val settings = _uiState.value.settings
        if (settings.targetPackage.isBlank()) {
            showMessage("Select a target app before starting Test Mode.")
            return
        }
        testModeJob?.cancel()
        appendLog("Starting 60s Test Mode rollback timer")
        launchKiosk()

        testModeJob = viewModelScope.launch {
            for (secondsLeft in 60 downTo 1) {
                _uiState.update { it.copy(testModeSecondsRemaining = secondsLeft) }
                delay(1000L)
            }
            _uiState.update { it.copy(testModeSecondsRemaining = null) }
            exitKiosk()
            appendLog("Test Mode timer expired — auto-rollback executed")
        }
    }

    fun cancelTestModeAndExit() {
        testModeJob?.cancel()
        testModeJob = null
        _uiState.update { it.copy(testModeSecondsRemaining = null) }
        exitKiosk()
        appendLog("Test Mode cancelled by admin")
    }

    fun exitKiosk() {
        viewModelScope.launch {
            settingsRepo.update { it.copy(isKioskActive = false) }
            kioskManager.exitKioskMode()
            appendLog("Kiosk mode stopped")
            refreshDeviceStatus()
        }
    }

    fun applyFrpAccounts(rawAccounts: String) {
        val accounts = rawAccounts.split(",", ";", "\n")
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        updateSettings { it.copy(frpAccounts = accounts) }
        val result = kioskManager.configureFrpAccounts(accounts)
        result.onSuccess {
            appendLog("FRP policy updated (${accounts.size} account(s))")
            showMessage("FRP accounts applied.")
        }.onFailure { err ->
            appendLog("FRP update skipped: ${err.message}")
            showMessage(err.message ?: "FRP update failed.")
        }
    }

    fun updateAdminPin(newPin: String) {
        if (newPin.length < 4) {
            showMessage("PIN must be at least 4 digits.")
            return
        }
        val hash = pinManager.hashPin(newPin)
        updateSettings { it.copy(pinHash = hash) }
        appendLog("Admin PIN updated (Android Keystore HMAC-SHA256)")
        showMessage("Admin PIN saved.")
    }

    fun verifyPin(enteredPin: String): Boolean {
        return pinManager.verifyPin(enteredPin, _uiState.value.settings.pinHash)
    }

    fun isDefaultPinActive(): Boolean = pinManager.isDefaultPinActive(_uiState.value.settings.pinHash)

    fun clearMessage() {
        _uiState.update { it.copy(statusMessage = null) }
    }

    private fun showMessage(message: String) {
        _uiState.update { it.copy(statusMessage = message) }
    }

    private fun appendLog(entry: String) {
        val timestamp = LocalTime.now().format(timeFormatter)
        _uiState.update { state ->
            state.copy(eventLogs = (listOf("[$timestamp] $entry") + state.eventLogs).take(40))
        }
    }
}
