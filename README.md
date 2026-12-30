<p align="center">
  <img src="docs/images/logo.png" alt="Freeze App Icon" width="120" />
</p>

<h1 align="center">Freeze</h1>

**Freeze** is a minimal Android single-app lock (kiosk) utility that keeps a selected app locked in the foreground until you unlock it through a draggable floating button protected by PIN or biometric authentication.

## Screenshot

<p align="center">
  <img src="docs/images/screenshot-home.png" alt="Freeze Home Screen" width="320" />
</p>

---

## Functional Documentation

### Features
- **Single-App Lock:** Locks the device to the selected app on standard Android devices (via Accessibility Service) and supports Device Owner Lock Task Mode when provisioned.
- **Draggable Floating Unlock Button:** Displays a Glacier-styled floating button over the locked app. Press and drag to move it anywhere on screen; tap (or long-press, if enabled) to open the unlock prompt.
- **PIN & Biometric Unlock:** Exits Lock Mode only after verifying the Admin PIN (default: `1234`) or device biometric/credential authentication.
- **Minimal 3-Tab Interface:**
  - **Home:** Displays the Freeze status pill (`STANDBY` / `LOCKED`), the selected target app with **Lock** / **Stop** controls, and a minimal **Setup** card for the two required permissions (**Lock Service** and **Overlay Permission**).
  - **Apps:** Searchable list of launchable apps; tap any row to select the app to lock.
  - **Settings:** Only the essentials—**Biometric unlock**, **New Admin PIN** (`4–8` digits), and **Long-press to unlock**.
- **Boot Recovery:** Automatically re-launches the locked app after device reboot when Lock Mode is active.

### How to Use
1. Open **Freeze** and go to the **Apps** tab to select the app you want to lock.
2. Return to **Home** and complete the **Setup** card:
   - Tap **Enable** on **Lock Service** and turn on **Freeze Kiosk Lock** in Android Accessibility settings (not required if using Device Owner mode).
   - Tap **Grant** on **Overlay Permission** so the floating unlock button can appear.
3. Tap **Lock** on **Home** to launch and lock the selected app.
4. To move the floating unlock button, press and drag it to any edge/position on screen.
5. To unlock, tap (or long-press, if enabled in **Settings**) the floating button, authenticate with your PIN (default `1234`) or biometric, and tap **Exit Lock Mode**.

---

## Technical Documentation

### Requirements & Stack
- **Language:** Kotlin
- **UI:** Jetpack Compose, Material 3 (custom Glacier Ice light/dark theme in `ui/theme/`)
- **Persistence:** AndroidX DataStore Preferences
- **Authentication:** AndroidX Biometric (`BiometricPrompt`) + Android Keystore HMAC-SHA256 PIN hashing
- **Android SDK:** `minSdk = 35`, `compileSdk = 37`, `targetSdk = 37`
- **Build Toolchain:** Gradle wrapper (`gradlew` / `gradlew.bat`), JDK 21

### Project Structure
```text
app/src/main/
├── AndroidManifest.xml
├── java/com/mystios/kiosk/
│   ├── AdminAuthActivity.kt              # PIN & Biometric unlock overlay modal
│   ├── KioskApplication.kt               # Application container (repo, pinManager, kioskManager)
│   ├── MainActivity.kt                   # Edge-to-edge host activity
│   ├── data/
│   │   ├── KioskSettings.kt              # Settings data class & Lock Task feature flags
│   │   └── KioskSettingsRepository.kt    # DataStore Preferences persistence
│   ├── kiosk/
│   │   ├── BootReceiver.kt               # Restores lock mode on BOOT_COMPLETED
│   │   ├── KioskAccessibilityService.kt  # Enforces foreground lock without Device Owner
│   │   ├── KioskDeviceAdminReceiver.kt   # DevicePolicyManager admin receiver
│   │   ├── KioskManager.kt               # Lock Task, Accessibility check, app launching
│   │   └── KioskWatchdogService.kt       # Foreground service + draggable overlay button
│   ├── security/
│   │   └── PinManager.kt                 # Keystore-backed HMAC-SHA256 PIN hashing/verification
│   └── ui/
│       ├── KioskApp.kt                   # 3-tab navigation (Home, Apps, Settings) + tablet rail
│       ├── KioskViewModel.kt             # UI state, permission checks, launch/exit logic
│       ├── screens/
│       │   ├── AllowlistScreen.kt        # Searchable single-app picker
│       │   ├── DeviceControlsScreen.kt   # Minimal Settings (Biometric, PIN, Long-press)
│       │   └── StatusScreen.kt           # Home screen (hero Lock card + Setup checks)
│       └── theme/                        # Glacier Ice Color, Theme, and Typography
└── res/
    ├── drawable-nodpi/                   # Freeze logo & adaptive icon foreground PNG
    ├── mipmap-*/                         # Legacy launcher icons (mdpi–xxxhdpi)
    └── xml/
        ├── device_admin_receiver.xml
        └── kiosk_accessibility_service.xml
```

### Architecture & Core Components

#### Lock Enforcement
- **Accessibility Mode (Standard Devices):** `KioskAccessibilityService` listens for `TYPE_WINDOW_STATE_CHANGED` events. While `isKioskActive` is true and `kioskManager.isAdminAuthActive` is false, any transition to a non-allowed package (launcher, recents, settings, another app, or `com.android.systemui`) is throttled (`350ms`), dismisses the notification shade if applicable, and brings the target app back to the foreground. The default input method (keyboard), Freeze itself, and any allowlisted packages remain permitted.
- **Device Owner Mode (Optional):** When provisioned as Device Owner, `KioskManager.launchKioskApp()` configures `setLockTaskPackages()` and `setLockTaskFeatures()` and starts the target app with `ActivityOptions.setLockTaskEnabled(true)`.

#### Floating Unlock Overlay & Watchdog
- `KioskWatchdogService` runs as a `specialUse` foreground service and attaches a `TYPE_APPLICATION_OVERLAY` `ImageButton`.
- Drag gestures use `ViewConfiguration.scaledTouchSlop` to separate dragging from taps/long-presses, clamp coordinates to `windowManager.currentWindowMetrics.bounds`, and preserve the user's custom position across layout/inset updates via `hasCustomPosition`.
- In Device Owner mode, a periodic watchdog loop re-launches the target app if Lock Task Mode stops unexpectedly.

#### Authentication & Security
- `AdminAuthActivity` sets `kioskManager.isAdminAuthActive = true` while visible (`onCreate`/`onStart` → `onStop`/`onDestroy`) so `KioskAccessibilityService` never interrupts the PIN or `BiometricPrompt` dialog.
- `PinManager` verifies PINs using Android Keystore HMAC-SHA256 (`1234` default until changed in **Settings**).

#### Persistence & Boot Recovery
- `KioskSettingsRepository` stores settings reactively in DataStore Preferences.
- `BootReceiver` handles `BOOT_COMPLETED` and `LOCKED_BOOT_COMPLETED` and resumes the locked app when `isKioskActive && autoStartOnBoot` is true.

### Build, Test & CI

**Local Build & Unit Tests**
```powershell
# Windows (PowerShell)
.\gradlew.bat testDebugUnitTest assembleDebug
```
```bash
# macOS / Linux
./gradlew testDebugUnitTest assembleDebug
```
The debug APK is written to `app/build/outputs/apk/debug/`.

**GitHub Actions CI**
- Workflow: `.github/workflows/android-ci.yml`
- Runs on `push` / `pull_request` to `main` and `master`, and supports `workflow_dispatch`.
- Uses `ubuntu-latest`, JDK 21 (`temurin`), and `gradle/actions/setup-gradle@v4`.
- Runs `./gradlew testDebugUnitTest assembleDebug` and uploads `unit-test-report` and `freeze-debug-apk` artifacts.

**Optional Device Owner Provisioning**
On a freshly reset device without Google accounts:
```bash
adb shell dpm set-device-owner com.mystios.kiosk/.kiosk.KioskDeviceAdminReceiver
```
