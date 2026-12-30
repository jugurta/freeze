package com.mystios.kiosk

import android.os.Bundle
import android.view.WindowManager
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.biometric.BiometricManager
import androidx.biometric.BiometricPrompt
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ExitToApp
import androidx.compose.material.icons.rounded.Fingerprint
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.lifecycleScope
import com.mystios.kiosk.data.KioskSettings
import com.mystios.kiosk.ui.theme.FreezeTheme
import kotlinx.coroutines.launch

class AdminAuthActivity : FragmentActivity() {

    private var currentSettings = KioskSettings()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.attributes = window.attributes.apply {
            layoutInDisplayCutoutMode =
                WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
        }

        val container = (application as KioskApplication).container
        container.kioskManager.isAdminAuthActive = true

        lifecycleScope.launch {
            currentSettings = container.settingsRepository.getSettings()
            setContent {
                FreezeTheme(highContrast = currentSettings.highContrastMode) {
                    AdminAuthOverlay(
                        biometricAvailable = currentSettings.biometricEnabled && canUseBiometric(),
                        onVerifyPin = { entered ->
                            container.pinManager.verifyPin(entered, currentSettings.pinHash)
                        },
                        onRequestBiometric = { onSuccess, onError ->
                            showBiometricPrompt(onSuccess, onError)
                        },
                        onExitKiosk = {
                            lifecycleScope.launch {
                                container.settingsRepository.update { it.copy(isKioskActive = false) }
                                container.kioskManager.exitKioskMode(this@AdminAuthActivity)
                                finish()
                            }
                        },
                        onDismiss = { finish() }
                    )
                }
            }
        }
    }

    private fun canUseBiometric(): Boolean {
        val manager = BiometricManager.from(this)
        val result = manager.canAuthenticate(
            BiometricManager.Authenticators.BIOMETRIC_STRONG or
                BiometricManager.Authenticators.DEVICE_CREDENTIAL
        )
        return result == BiometricManager.BIOMETRIC_SUCCESS
    }

    private fun showBiometricPrompt(onSuccess: () -> Unit, onError: (String) -> Unit) {
        val executor = ContextCompat.getMainExecutor(this)
        val prompt = BiometricPrompt(
            this,
            executor,
            object : BiometricPrompt.AuthenticationCallback() {
                override fun onAuthenticationSucceeded(result: BiometricPrompt.AuthenticationResult) {
                    onSuccess()
                }

                override fun onAuthenticationError(errorCode: Int, errString: CharSequence) {
                    onError(errString.toString())
                }
            }
        )
        val info = BiometricPrompt.PromptInfo.Builder()
            .setTitle("Admin Authentication")
            .setSubtitle("Verify identity to unlock")
            .setAllowedAuthenticators(
                BiometricManager.Authenticators.BIOMETRIC_STRONG or
                    BiometricManager.Authenticators.DEVICE_CREDENTIAL
            )
            .build()
        prompt.authenticate(info)
    }

    override fun onStart() {
        super.onStart()
        (application as KioskApplication).container.kioskManager.isAdminAuthActive = true
    }

    override fun onStop() {
        (application as KioskApplication).container.kioskManager.isAdminAuthActive = false
        super.onStop()
    }

    override fun onDestroy() {
        (application as KioskApplication).container.kioskManager.isAdminAuthActive = false
        super.onDestroy()
    }
}

@Composable
private fun AdminAuthOverlay(
    biometricAvailable: Boolean,
    onVerifyPin: (String) -> Boolean,
    onRequestBiometric: (onSuccess: () -> Unit, onError: (String) -> Unit) -> Unit,
    onExitKiosk: () -> Unit,
    onDismiss: () -> Unit
) {
    var authenticated by remember { mutableStateOf(false) }
    var pinInput by remember { mutableStateOf("") }
    var errorText by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        if (biometricAvailable) {
            onRequestBiometric(
                { authenticated = true },
                { /* Fall back to PIN entry silently */ }
            )
        }
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color.Black.copy(alpha = 0.55f))
            .clickable(onClick = onDismiss)
            .safeDrawingPadding()
            .padding(24.dp),
        contentAlignment = Alignment.Center
    ) {
        Card(
            shape = RoundedCornerShape(24.dp),
            modifier = Modifier
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .clickable(enabled = false) {}
        ) {
            Column(
                modifier = Modifier.padding(24.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                if (!authenticated) {
                    Text("Admin Access", style = MaterialTheme.typography.headlineSmall)
                    Text(
                        "Enter Admin PIN (default: 1234) or use biometric verification.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    OutlinedTextField(
                        value = pinInput,
                        onValueChange = {
                            if (it.length <= 8 && it.all(Char::isDigit)) {
                                pinInput = it
                                errorText = null
                            }
                        },
                        label = { Text("Admin PIN") },
                        visualTransformation = PasswordVisualTransformation(),
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                        isError = errorText != null,
                        supportingText = errorText?.let { msg -> { Text(msg) } },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Button(
                            onClick = {
                                if (onVerifyPin(pinInput)) {
                                    authenticated = true
                                } else {
                                    errorText = "Incorrect PIN"
                                }
                            },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Unlock")
                        }
                        if (biometricAvailable) {
                            FilledTonalButton(
                                onClick = {
                                    onRequestBiometric(
                                        { authenticated = true },
                                        { err -> errorText = err }
                                    )
                                }
                            ) {
                                Icon(Icons.Rounded.Fingerprint, contentDescription = "Biometric")
                            }
                        }
                    }
                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Cancel")
                    }
                } else {
                    Text("Unlocked", style = MaterialTheme.typography.headlineSmall)

                    Button(
                        onClick = onExitKiosk,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.AutoMirrored.Rounded.ExitToApp, contentDescription = null)
                        Spacer(Modifier.padding(start = 6.dp))
                        Text("Exit Lock Mode")
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Text("Return to App")
                    }
                }
            }
        }
    }
}
