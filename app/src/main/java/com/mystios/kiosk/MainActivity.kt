package com.mystios.kiosk

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.fragment.app.FragmentActivity
import com.mystios.kiosk.ui.KioskApp
import com.mystios.kiosk.ui.KioskViewModel
import com.mystios.kiosk.ui.theme.FreezeTheme

class MainActivity : FragmentActivity() {

    private val viewModel: KioskViewModel by viewModels()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        setContent {
            val state by viewModel.uiState.collectAsState()
            FreezeTheme(highContrast = state.settings.highContrastMode) {
                KioskApp(
                    state = state,
                    viewModel = viewModel
                )
            }
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.refreshDeviceStatus()
    }
}
