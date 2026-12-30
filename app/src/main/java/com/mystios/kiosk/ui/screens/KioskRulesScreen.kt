package com.mystios.kiosk.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Card
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.mystios.kiosk.data.KioskSettings
import kotlin.math.roundToInt

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun KioskRulesScreen(
    settings: KioskSettings,
    onUpdateSettings: ((KioskSettings) -> KioskSettings) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Kiosk Rules", style = MaterialTheme.typography.headlineSmall)

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Lock Task System UI Flags", style = MaterialTheme.typography.titleMedium)
                Text(
                    "Default preset is LOCK_TASK_FEATURE_NONE (hides Home, Recents, notifications, and keyguard).",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = settings.lockFeatureSystemInfo,
                        onClick = {
                            onUpdateSettings { it.copy(lockFeatureSystemInfo = !it.lockFeatureSystemInfo) }
                        },
                        label = { Text("System Info") }
                    )
                    FilterChip(
                        selected = settings.lockFeatureGlobalActions,
                        onClick = {
                            onUpdateSettings { it.copy(lockFeatureGlobalActions = !it.lockFeatureGlobalActions) }
                        },
                        label = { Text("Global Actions") }
                    )
                    FilterChip(
                        selected = settings.lockFeatureHome,
                        onClick = {
                            onUpdateSettings { it.copy(lockFeatureHome = !it.lockFeatureHome) }
                        },
                        label = { Text("Home Button") }
                    )
                }
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column {
                ListItem(
                    headlineContent = { Text("Auto-start on reboot") },
                    supportingContent = { Text("Restore kiosk app and floating exit button on BOOT_COMPLETED") },
                    trailingContent = {
                        Switch(
                            checked = settings.autoStartOnBoot,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(autoStartOnBoot = checked) }
                            }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Auto-relaunch on crash") },
                    supportingContent = { Text("Watchdog service restarts the target app if stopped") },
                    trailingContent = {
                        Switch(
                            checked = settings.autoRelaunchOnCrash,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(autoRelaunchOnCrash = checked) }
                            }
                        )
                    }
                )
            }
        }

        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("Floating Exit Button (Bottom-Right)", style = MaterialTheme.typography.titleMedium)

                ListItem(
                    headlineContent = { Text("Compact size (40dp)") },
                    supportingContent = { Text("Off = standard 56dp FAB") },
                    trailingContent = {
                        Switch(
                            checked = settings.fabSizeSmall,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(fabSizeSmall = checked) }
                            }
                        )
                    }
                )
                ListItem(
                    headlineContent = { Text("Long-press to trigger") },
                    supportingContent = { Text("Prevents accidental taps by end users") },
                    trailingContent = {
                        Switch(
                            checked = settings.fabLongPressToTrigger,
                            onCheckedChange = { checked ->
                                onUpdateSettings { it.copy(fabLongPressToTrigger = checked) }
                            }
                        )
                    }
                )

                Text("Idle opacity: ${(settings.fabIdleOpacity * 100).roundToInt()}%")
                Slider(
                    value = settings.fabIdleOpacity,
                    onValueChange = { value ->
                        onUpdateSettings { it.copy(fabIdleOpacity = value) }
                    },
                    valueRange = 0.2f..1f
                )

                Text("End margin offset: ${settings.fabMarginEndDp} dp")
                Slider(
                    value = settings.fabMarginEndDp.toFloat(),
                    onValueChange = { value ->
                        onUpdateSettings { it.copy(fabMarginEndDp = value.roundToInt()) }
                    },
                    valueRange = 0f..96f
                )

                Text("Bottom margin offset: ${settings.fabMarginBottomDp} dp")
                Slider(
                    value = settings.fabMarginBottomDp.toFloat(),
                    onValueChange = { value ->
                        onUpdateSettings { it.copy(fabMarginBottomDp = value.roundToInt()) }
                    },
                    valueRange = 0f..96f
                )
            }
        }
    }
}
