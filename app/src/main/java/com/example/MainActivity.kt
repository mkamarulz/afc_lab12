package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Assessment
import androidx.compose.material.icons.filled.Badge
import androidx.compose.material.icons.filled.Sensors
import androidx.compose.material.icons.outlined.Assessment
import androidx.compose.material.icons.outlined.Badge
import androidx.compose.material.icons.outlined.Sensors
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.ui.AfcViewModel
import com.example.ui.AppRole
import com.example.ui.components.StationCodeBadge
import com.example.ui.screens.GateScreen
import com.example.ui.screens.OperatorScreen
import com.example.ui.screens.PassengerScreen
import com.example.ui.theme.PyAfcTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            PyAfcTheme {
                PyAfcApp()
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PyAfcApp(viewModel: AfcViewModel = viewModel()) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val pendingSyncCount = uiState.operatorSnapshot.pendingSyncCount

    LaunchedEffect(uiState.snackbarMessage) {
        val message = uiState.snackbarMessage ?: return@LaunchedEffect
        snackbarHostState.showSnackbar(message)
        viewModel.clearSnackbar()
    }

    // Return to Passenger home when pressing system Back from secondary role tabs
    BackHandler(enabled = uiState.currentRole != AppRole.PASSENGER) {
        viewModel.selectRole(AppRole.PASSENGER)
    }

    BoxWithConstraints(modifier = Modifier.fillMaxSize()) {
        val useRail = maxWidth >= 600.dp

        Scaffold(
            modifier = Modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
            topBar = {
                TopAppBar(
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = MaterialTheme.colorScheme.surface,
                        titleContentColor = MaterialTheme.colorScheme.onSurface
                    ),
                    title = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            StationCodeBadge(code = "PY", compact = true)
                            Spacer(modifier = Modifier.width(10.dp))
                            Column {
                                Text(
                                    text = stringResource(R.string.app_name),
                                    style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Bold)
                                )
                                Text(
                                    text = when (uiState.currentRole) {
                                        AppRole.PASSENGER -> "Passenger Wallet · Demo fare, not official"
                                        AppRole.GATE -> "Fare Gate Simulator · 36 Stations"
                                        AppRole.OPERATOR -> "Operator Console · Offline Sync & Audit"
                                    },
                                    style = MaterialTheme.typography.labelMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                )
            },
            bottomBar = {
                if (!useRail) {
                    NavigationBar(
                        windowInsets = WindowInsets.navigationBars,
                        containerColor = MaterialTheme.colorScheme.surface
                    ) {
                        AppRole.entries.forEach { role ->
                            val selected = uiState.currentRole == role
                            val icon = when (role) {
                                AppRole.PASSENGER -> if (selected) Icons.Filled.Badge else Icons.Outlined.Badge
                                AppRole.GATE -> if (selected) Icons.Filled.Sensors else Icons.Outlined.Sensors
                                AppRole.OPERATOR -> if (selected) Icons.Filled.Assessment else Icons.Outlined.Assessment
                            }
                            NavigationBarItem(
                                selected = selected,
                                onClick = { viewModel.selectRole(role) },
                                modifier = Modifier.testTag("nav_${role.name.lowercase()}"),
                                icon = {
                                    if (role == AppRole.OPERATOR && pendingSyncCount > 0) {
                                        BadgedBox(
                                            badge = {
                                                Badge { Text("$pendingSyncCount") }
                                            }
                                        ) {
                                            Icon(icon, contentDescription = role.label)
                                        }
                                    } else {
                                        Icon(icon, contentDescription = role.label)
                                    }
                                },
                                label = { Text(role.label) }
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
                    Surface(color = MaterialTheme.colorScheme.surface) {
                        NavigationRail(
                            modifier = Modifier.padding(top = 8.dp),
                            containerColor = MaterialTheme.colorScheme.surface
                        ) {
                            AppRole.entries.forEach { role ->
                                val selected = uiState.currentRole == role
                                val icon = when (role) {
                                    AppRole.PASSENGER -> if (selected) Icons.Filled.Badge else Icons.Outlined.Badge
                                    AppRole.GATE -> if (selected) Icons.Filled.Sensors else Icons.Outlined.Sensors
                                    AppRole.OPERATOR -> if (selected) Icons.Filled.Assessment else Icons.Outlined.Assessment
                                }
                                NavigationRailItem(
                                    selected = selected,
                                    onClick = { viewModel.selectRole(role) },
                                    modifier = Modifier.testTag("nav_rail_${role.name.lowercase()}"),
                                    icon = {
                                        if (role == AppRole.OPERATOR && pendingSyncCount > 0) {
                                            BadgedBox(
                                                badge = { Badge { Text("$pendingSyncCount") } }
                                            ) {
                                                Icon(icon, contentDescription = role.label)
                                            }
                                        } else {
                                            Icon(icon, contentDescription = role.label)
                                        }
                                    },
                                    label = { Text(role.label) }
                                )
                            }
                        }
                    }
                }

                Box(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxSize(),
                    contentAlignment = Alignment.TopCenter
                ) {
                    Crossfade(
                        targetState = uiState.currentRole,
                        modifier = Modifier
                            .fillMaxWidth()
                            .widthIn(max = 760.dp),
                        label = "role_screen_crossfade"
                    ) { role ->
                        when (role) {
                            AppRole.PASSENGER -> PassengerScreen(
                                uiState = uiState,
                                onRegisterCredential = viewModel::registerCredential,
                                onTopUp = viewModel::topUpCard,
                                onSettleAccount = viewModel::settleAccount,
                                onQuickGoToGate = { credId ->
                                    viewModel.selectCredential(credId)
                                    viewModel.selectRole(AppRole.GATE)
                                }
                            )
                            AppRole.GATE -> GateScreen(
                                uiState = uiState,
                                onStationChange = viewModel::setGateStation,
                                onDirectionChange = viewModel::setGateDirection,
                                onOutcomeChange = viewModel::setOpenPaymentOutcome,
                                onCredentialSelected = viewModel::selectCredential,
                                onTapGate = viewModel::tapGate,
                                onSettleBlocked = viewModel::settleAccount
                            )
                            AppRole.OPERATOR -> OperatorScreen(
                                uiState = uiState,
                                onDateFilterChange = viewModel::setDateFilter,
                                onStationFilterChange = viewModel::setStationFilter,
                                onSyncNow = viewModel::syncQueue,
                                onReplayDuplicate = viewModel::replayDuplicateTest,
                                onSettleAccount = viewModel::settleAccount,
                                onResetDemo = viewModel::resetDemo
                            )
                        }
                    }
                }
            }
        }
    }
}
