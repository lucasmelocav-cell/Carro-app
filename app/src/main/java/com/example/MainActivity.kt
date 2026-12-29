package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Bolt
import androidx.compose.material.icons.outlined.Dashboard
import androidx.compose.material.icons.outlined.SettingsEthernet
import androidx.compose.material.icons.outlined.TireRepair
import androidx.compose.material.icons.rounded.Bolt
import androidx.compose.material.icons.rounded.Dashboard
import androidx.compose.material.icons.rounded.SettingsEthernet
import androidx.compose.material.icons.rounded.TireRepair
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
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.components.LogChargeDialog
import com.example.ui.components.LogFuelDialog
import com.example.ui.components.NewSnapshotDialog
import com.example.ui.screens.ConnectionScreen
import com.example.ui.screens.DashboardScreen
import com.example.ui.screens.EnergyScreen
import com.example.ui.screens.TiresStatusScreen
import com.example.ui.theme.Ex5PulseTheme
import com.example.ui.viewmodel.AppTab
import com.example.ui.viewmodel.TelemetryViewModel

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            val viewModel: TelemetryViewModel = viewModel()
            val state by viewModel.uiState.collectAsStateWithLifecycle()

            LaunchedEffect(state.settings.darkTheme) {
                val style = if (state.settings.darkTheme) {
                    SystemBarStyle.dark(Color.Transparent.toArgb())
                } else {
                    SystemBarStyle.light(Color.Transparent.toArgb(), Color.Transparent.toArgb())
                }
                enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
            }

            Ex5PulseTheme(darkTheme = state.settings.darkTheme) {
                Ex5PulseApp(viewModel = viewModel)
            }
        }
    }
}

@Composable
private fun Ex5PulseApp(viewModel: TelemetryViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    var currentTab by remember { mutableStateOf(AppTab.DASHBOARD) }
    var showSnapshotDialog by remember { mutableStateOf(false) }
    var showChargeDialog by remember { mutableStateOf(false) }
    var showFuelDialog by remember { mutableStateOf(false) }

    val snackbarHostState = remember { SnackbarHostState() }

    LaunchedEffect(state.feedback) {
        state.feedback?.let { fb ->
            snackbarHostState.showSnackbar(fb.message)
            viewModel.clearFeedback()
        }
    }

    // Back press on secondary tabs returns cleanly to the main Dashboard
    BackHandler(enabled = currentTab != AppTab.DASHBOARD) {
        currentTab = AppTab.DASHBOARD
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationBarItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("nav_${tab.name.lowercase()}")
                            )
                        }
                    }
                }
            }
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding)
            ) {
                if (useRail) {
                    NavigationRail(
                        containerColor = MaterialTheme.colorScheme.surface,
                        modifier = Modifier.windowInsetsPadding(WindowInsets.navigationBars)
                    ) {
                        AppTab.entries.forEach { tab ->
                            val selected = currentTab == tab
                            NavigationRailItem(
                                selected = selected,
                                onClick = { currentTab = tab },
                                icon = {
                                    Icon(
                                        imageVector = tabIcon(tab, selected),
                                        contentDescription = tab.label
                                    )
                                },
                                label = { Text(tab.label, maxLines = 1) },
                                modifier = Modifier.testTag("rail_${tab.name.lowercase()}")
                            )
                        }
                    }
                }

                Box(
                    modifier = Modifier.fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    val contentModifier = Modifier.widthIn(max = 680.dp)
                    when (currentTab) {
                        AppTab.DASHBOARD -> DashboardScreen(
                            state = state,
                            onRefresh = viewModel::refreshFromBridge,
                            onOpenNewSnapshot = { showSnapshotDialog = true },
                            onOpenLogCharge = { showChargeDialog = true },
                            onOpenLogFuel = { showFuelDialog = true },
                            onOpenTires = { currentTab = AppTab.TIRES },
                            onOpenEnergy = { currentTab = AppTab.ENERGY },
                            modifier = contentModifier
                        )
                        AppTab.ENERGY -> EnergyScreen(
                            state = state,
                            onOpenNewSnapshot = { showSnapshotDialog = true },
                            onOpenLogCharge = { showChargeDialog = true },
                            onOpenLogFuel = { showFuelDialog = true },
                            onDeleteSnapshot = viewModel::deleteSnapshot,
                            onDeleteCharge = viewModel::deleteCharge,
                            onDeleteFuel = viewModel::deleteFuelLog,
                            modifier = contentModifier
                        )
                        AppTab.TIRES -> TiresStatusScreen(
                            state = state,
                            onSelectUnit = viewModel::setPressureUnit,
                            onSendCommand = viewModel::sendRemoteCommand,
                            onGoToConnection = { currentTab = AppTab.CONNECTION },
                            modifier = contentModifier
                        )
                        AppTab.CONNECTION -> ConnectionScreen(
                            state = state,
                            onSelectMode = viewModel::setConnectionMode,
                            onLoginPassword = viewModel::loginGeelyWithPassword,
                            onRequestGeelyOtp = viewModel::requestGeelyOtp,
                            onVerifyGeelyOtp = viewModel::verifyGeelyOtp,
                            onSaveDirectToken = viewModel::saveDirectTokenSession,
                            onImportCert = viewModel::importClientCertificate,
                            onLogoutGeely = viewModel::logoutGeely,
                            onToggleTheme = viewModel::toggleTheme,
                            onSaveBridge = viewModel::saveBridgeConfig,
                            onTestSync = viewModel::refreshFromBridge,
                            onSaveProfile = viewModel::saveVehicleProfile,
                            onResetHistory = viewModel::resetHistory,
                            modifier = contentModifier
                        )
                    }
                }
            }
        }
    }

    if (showSnapshotDialog) {
        NewSnapshotDialog(
            latest = state.latest,
            onDismiss = { showSnapshotDialog = false },
            onSave = viewModel::saveSnapshot
        )
    }

    if (showChargeDialog) {
        LogChargeDialog(
            latest = state.latest,
            settings = state.settings,
            onDismiss = { showChargeDialog = false },
            onSave = viewModel::saveCharge
        )
    }

    if (showFuelDialog) {
        LogFuelDialog(
            latest = state.latest,
            settings = state.settings,
            onDismiss = { showFuelDialog = false },
            onSave = viewModel::saveFuelLog
        )
    }
}

private fun tabIcon(tab: AppTab, selected: Boolean) = when (tab) {
    AppTab.DASHBOARD -> if (selected) Icons.Rounded.Dashboard else Icons.Outlined.Dashboard
    AppTab.ENERGY -> if (selected) Icons.Rounded.Bolt else Icons.Outlined.Bolt
    AppTab.TIRES -> if (selected) Icons.Rounded.TireRepair else Icons.Outlined.TireRepair
    AppTab.CONNECTION -> if (selected) Icons.Rounded.SettingsEthernet else Icons.Outlined.SettingsEthernet
}
