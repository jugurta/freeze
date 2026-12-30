package com.mystios.kiosk.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Apps
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.Settings
import androidx.compose.material3.Card
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.VerticalDivider
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.unit.dp
import com.mystios.kiosk.ui.screens.AllowlistScreen
import com.mystios.kiosk.ui.screens.DeviceControlsScreen
import com.mystios.kiosk.ui.screens.StatusScreen

enum class AdminDestination(val label: String, val icon: ImageVector) {
    HOME("Home", Icons.Rounded.Dashboard),
    APPS("Apps", Icons.Rounded.Apps),
    SETTINGS("Settings", Icons.Rounded.Settings)
}

@Composable
fun KioskApp(
    state: KioskUiState,
    viewModel: KioskViewModel
) {
    var selectedTab by rememberSaveable { mutableStateOf(AdminDestination.HOME) }
    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.statusMessage) {
        state.statusMessage?.let { msg ->
            snackbarHostState.showSnackbar(msg)
            viewModel.clearMessage()
        }
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val isExpanded = maxWidth >= 600.dp

        if (isExpanded) {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing
            ) { innerPadding ->
                Row(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    NavigationRail {
                        Spacer(modifier = Modifier.padding(top = 12.dp))
                        AdminDestination.entries.forEach { dest ->
                            NavigationRailItem(
                                selected = selectedTab == dest,
                                onClick = { selectedTab = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }

                    VerticalDivider()

                    Column(
                        modifier = Modifier
                            .weight(0.58f)
                            .fillMaxHeight()
                    ) {
                        AdminScreenContent(
                            destination = selectedTab,
                            state = state,
                            viewModel = viewModel
                        )
                    }

                    VerticalDivider()

                    InspectorPane(
                        state = state,
                        modifier = Modifier
                            .weight(0.42f)
                            .fillMaxHeight()
                    )
                }
            }
        } else {
            Scaffold(
                snackbarHost = { SnackbarHost(snackbarHostState) },
                contentWindowInsets = WindowInsets.safeDrawing,
                bottomBar = {
                    NavigationBar {
                        AdminDestination.entries.forEach { dest ->
                            NavigationBarItem(
                                selected = selectedTab == dest,
                                onClick = { selectedTab = dest },
                                icon = { Icon(dest.icon, contentDescription = dest.label) },
                                label = { Text(dest.label) }
                            )
                        }
                    }
                }
            ) { innerPadding ->
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    AdminScreenContent(
                        destination = selectedTab,
                        state = state,
                        viewModel = viewModel
                    )
                }
            }
        }
    }
}

@Composable
private fun AdminScreenContent(
    destination: AdminDestination,
    state: KioskUiState,
    viewModel: KioskViewModel
) {
    when (destination) {
        AdminDestination.HOME -> StatusScreen(
            state = state,
            onRefresh = { viewModel.refreshDeviceStatus() },
            onStartKiosk = viewModel::launchKiosk,
            onStopKiosk = viewModel::exitKiosk
        )
        AdminDestination.APPS -> AllowlistScreen(
            settings = state.settings,
            installedApps = state.installedApps,
            onSelectTarget = viewModel::setTargetPackage,
            onRefreshApps = viewModel::loadInstalledApps
        )
        AdminDestination.SETTINGS -> DeviceControlsScreen(
            settings = state.settings,
            isDefaultPin = viewModel.isDefaultPinActive(),
            onUpdateSettings = viewModel::updateSettings,
            onSavePin = viewModel::updateAdminPin
        )
    }
}

@Composable
private fun InspectorPane(
    state: KioskUiState,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text("Status", style = MaterialTheme.typography.titleMedium)
        Card(modifier = Modifier.fillMaxWidth()) {
            Column(modifier = Modifier.padding(12.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(
                    "Lock Status: ${if (state.settings.isKioskActive) "Locked" else "Standby"}",
                    style = MaterialTheme.typography.bodyMedium
                )
                Text(
                    "Target App: ${state.settings.targetPackage.ifBlank { "None" }}",
                    style = MaterialTheme.typography.bodyMedium
                )
            }
        }

        HorizontalDivider()
        Text("Recent Events", style = MaterialTheme.typography.titleMedium)
        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .windowInsetsPadding(WindowInsets(0, 0, 0, 0)),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                items(state.eventLogs) { entry ->
                    Text(
                        text = entry,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
        }
    }
}
