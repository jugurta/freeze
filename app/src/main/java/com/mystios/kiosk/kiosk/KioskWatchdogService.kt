package com.mystios.kiosk.kiosk

import android.annotation.SuppressLint
import android.app.ActivityManager
import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.Service
import android.content.Intent
import android.content.pm.ServiceInfo
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.os.IBinder
import android.os.PowerManager
import android.provider.Settings
import android.util.TypedValue
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewConfiguration
import android.view.WindowInsets
import android.view.WindowManager
import android.widget.ImageButton
import androidx.core.app.NotificationCompat
import kotlin.math.abs
import com.mystios.kiosk.AdminAuthActivity
import com.mystios.kiosk.KioskApplication
import com.mystios.kiosk.R
import com.mystios.kiosk.data.KioskSettings
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

class KioskWatchdogService : Service() {

    private companion object {
        const val CHANNEL_ID = "kiosk_watchdog_channel"
        const val NOTIFICATION_ID = 1001
        const val WATCHDOG_INTERVAL_MS = 3000L
    }

    private val serviceScope = CoroutineScope(SupervisorJob() + Dispatchers.Main.immediate)
    private lateinit var windowManager: WindowManager
    private lateinit var powerManager: PowerManager
    private var wakeLock: PowerManager.WakeLock? = null
    private var overlayButton: ImageButton? = null
    private var overlayParams: WindowManager.LayoutParams? = null
    private var currentSettings: KioskSettings = KioskSettings()

    private var lastInsetRight = 0
    private var lastInsetBottom = 0
    private var hasCustomPosition = false

    override fun onBind(intent: Intent?): IBinder? = null

    override fun onCreate() {
        super.onCreate()
        windowManager = getSystemService(WINDOW_SERVICE) as WindowManager
        powerManager = getSystemService(POWER_SERVICE) as PowerManager
        createNotificationChannel()
        startForegroundWithType()

        val container = (application as KioskApplication).container

        serviceScope.launch {
            container.settingsRepository.settingsFlow.collectLatest { settings ->
                currentSettings = settings
                updateWakeLock(settings.keepScreenOn)
                attachOrUpdateOverlay(settings)
            }
        }

        serviceScope.launch {
            while (isActive) {
                delay(WATCHDOG_INTERVAL_MS)
                val settings = currentSettings
                if (settings.isKioskActive && settings.autoRelaunchOnCrash && settings.targetPackage.isNotBlank()) {
                    val am = getSystemService(ACTIVITY_SERVICE) as ActivityManager
                    val locked = am.lockTaskModeState != ActivityManager.LOCK_TASK_MODE_NONE
                    if (!locked && container.kioskManager.isDeviceOwner()) {
                        container.kioskManager.launchKioskApp(settings)
                    }
                }
            }
        }
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        return START_STICKY
    }

    override fun onDestroy() {
        removeOverlay()
        releaseWakeLock()
        serviceScope.cancel()
        super.onDestroy()
    }

    private fun startForegroundWithType() {
        val notification = buildNotification()
        startForeground(
            NOTIFICATION_ID,
            notification,
            ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE
        )
    }

    private fun createNotificationChannel() {
        val manager = getSystemService(NOTIFICATION_SERVICE) as NotificationManager
        val channel = NotificationChannel(
            CHANNEL_ID,
            getString(R.string.kiosk_notification_channel_name),
            NotificationManager.IMPORTANCE_LOW
        ).apply {
            description = getString(R.string.kiosk_notification_channel_desc)
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun buildNotification(): Notification {
        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle(getString(R.string.kiosk_notification_title))
            .setContentText(getString(R.string.kiosk_notification_text))
            .setSmallIcon(R.drawable.ic_lock_open)
            .setOngoing(true)
            .setPriority(NotificationCompat.PRIORITY_LOW)
            .build()
    }

    @SuppressLint("ClickableViewAccessibility")
    private fun attachOrUpdateOverlay(settings: KioskSettings) {
        if (!Settings.canDrawOverlays(this)) {
            removeOverlay()
            return
        }

        val sizeDp = if (settings.fabSizeSmall) 40f else 56f
        val sizePx = dpToPx(sizeDp)
        val marginEndPx = dpToPx(settings.fabMarginEndDp.toFloat()) + lastInsetRight
        val marginBottomPx = dpToPx(settings.fabMarginBottomDp.toFloat()) + lastInsetBottom

        val existing = overlayButton
        if (existing != null && overlayParams != null) {
            val lp = overlayParams!!
            lp.width = sizePx
            lp.height = sizePx
            if (!hasCustomPosition) {
                lp.x = marginEndPx
                lp.y = marginBottomPx
            }
            existing.alpha = settings.fabIdleOpacity.coerceIn(0.15f, 1f)
            configureClickBehavior(existing, settings)
            try {
                windowManager.updateViewLayout(existing, lp)
            } catch (_: IllegalArgumentException) {
                removeOverlay()
            }
            return
        }

        val button = ImageButton(this).apply {
            setImageResource(R.drawable.ic_lock_open)
            imageTintList = ColorStateList.valueOf(Color.WHITE)
            contentDescription = getString(R.string.fab_exit_content_desc)
            elevation = dpToPx(6f).toFloat()
            val bg = GradientDrawable().apply {
                shape = GradientDrawable.OVAL
                setColor(Color.parseColor("#0284C7"))
                setStroke(dpToPx(2f), Color.parseColor("#7DD3FC"))
            }
            background = bg
            alpha = settings.fabIdleOpacity.coerceIn(0.15f, 1f)
            setPadding(dpToPx(8f), dpToPx(8f), dpToPx(8f), dpToPx(8f))
        }

        configureClickBehavior(button, settings)

        val touchSlop = ViewConfiguration.get(this).scaledTouchSlop
        var initialX = 0
        var initialY = 0
        var initialTouchX = 0f
        var initialTouchY = 0f
        var isDragging = false

        button.setOnTouchListener { v, event ->
            val lp = overlayParams ?: return@setOnTouchListener false
            when (event.actionMasked) {
                MotionEvent.ACTION_DOWN -> {
                    v.alpha = 1f
                    initialX = lp.x
                    initialY = lp.y
                    initialTouchX = event.rawX
                    initialTouchY = event.rawY
                    isDragging = false
                    false
                }
                MotionEvent.ACTION_MOVE -> {
                    val dx = event.rawX - initialTouchX
                    val dy = event.rawY - initialTouchY
                    if (!isDragging && (abs(dx) > touchSlop || abs(dy) > touchSlop)) {
                        isDragging = true
                        hasCustomPosition = true
                        v.cancelLongPress()
                        v.isPressed = false
                    }
                    if (isDragging) {
                        val bounds = windowManager.currentWindowMetrics.bounds
                        val maxX = (bounds.width() - lp.width).coerceAtLeast(0)
                        val maxY = (bounds.height() - lp.height).coerceAtLeast(0)
                        lp.x = (initialX - dx.toInt()).coerceIn(0, maxX)
                        lp.y = (initialY - dy.toInt()).coerceIn(0, maxY)
                        try {
                            windowManager.updateViewLayout(v, lp)
                        } catch (_: IllegalArgumentException) {
                            // View already detached.
                        }
                        true
                    } else {
                        false
                    }
                }
                MotionEvent.ACTION_UP, MotionEvent.ACTION_CANCEL -> {
                    v.alpha = currentSettings.fabIdleOpacity.coerceIn(0.15f, 1f)
                    if (isDragging) {
                        isDragging = false
                        true
                    } else {
                        false
                    }
                }
                else -> false
            }
        }

        button.setOnApplyWindowInsetsListener { _, insets ->
            val sysInsets = insets.getInsets(
                WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout()
            )
            if (sysInsets.right != lastInsetRight || sysInsets.bottom != lastInsetBottom) {
                lastInsetRight = sysInsets.right
                lastInsetBottom = sysInsets.bottom
                if (!hasCustomPosition) {
                    overlayParams?.let { lp ->
                        lp.x = dpToPx(currentSettings.fabMarginEndDp.toFloat()) + lastInsetRight
                        lp.y = dpToPx(currentSettings.fabMarginBottomDp.toFloat()) + lastInsetBottom
                        try {
                            windowManager.updateViewLayout(button, lp)
                        } catch (_: IllegalArgumentException) {
                            // View already detached.
                        }
                    }
                }
            }
            insets
        }

        val params = WindowManager.LayoutParams(
            sizePx,
            sizePx,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN or
                WindowManager.LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT
        ).apply {
            gravity = Gravity.BOTTOM or Gravity.END
            x = marginEndPx
            y = marginBottomPx
            layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        try {
            windowManager.addView(button, params)
            overlayButton = button
            overlayParams = params
        } catch (_: Exception) {
            overlayButton = null
            overlayParams = null
        }
    }

    private fun configureClickBehavior(button: View, settings: KioskSettings) {
        if (settings.fabLongPressToTrigger) {
            button.setOnClickListener(null)
            button.isLongClickable = true
            button.setOnLongClickListener {
                launchAdminAuthOverlay()
                true
            }
        } else {
            button.setOnLongClickListener(null)
            button.setOnClickListener {
                launchAdminAuthOverlay()
            }
        }
    }

    private fun launchAdminAuthOverlay() {
        val intent = Intent(this, AdminAuthActivity::class.java).apply {
            setPackage(packageName)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_SINGLE_TOP)
        }
        startActivity(intent)
    }

    private fun removeOverlay() {
        overlayButton?.let { view ->
            try {
                windowManager.removeView(view)
            } catch (_: IllegalArgumentException) {
                // Already removed.
            }
        }
        overlayButton = null
        overlayParams = null
        hasCustomPosition = false
    }

    @SuppressLint("WakelockTimeout")
    private fun updateWakeLock(keepOn: Boolean) {
        if (keepOn) {
            if (wakeLock?.isHeld != true) {
                wakeLock = powerManager.newWakeLock(
                    PowerManager.PARTIAL_WAKE_LOCK,
                    "Freeze::KioskWatchdogWakeLock"
                ).apply {
                    setReferenceCounted(false)
                    acquire()
                }
            }
        } else {
            releaseWakeLock()
        }
    }

    private fun releaseWakeLock() {
        wakeLock?.let { wl ->
            if (wl.isHeld) {
                wl.release()
            }
        }
        wakeLock = null
    }

    private fun dpToPx(dp: Float): Int {
        return TypedValue.applyDimension(
            TypedValue.COMPLEX_UNIT_DIP,
            dp,
            resources.displayMetrics
        ).toInt()
    }
}
