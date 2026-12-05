package com.example

import android.Manifest
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Radar
import androidx.compose.material.icons.filled.Terminal
import androidx.compose.material.icons.filled.Wifi
import androidx.compose.material.icons.outlined.Radar
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.Wifi
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.NavigationRail
import androidx.compose.material3.NavigationRailItem
import androidx.compose.material3.NavigationRailItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavDestination.Companion.hierarchy
import androidx.navigation.NavGraph.Companion.findStartDestination
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import androidx.navigation.navArgument
import com.example.ui.screens.DeviceInspectorScreen
import com.example.ui.screens.NetworkInfoScreen
import com.example.ui.screens.RadarScreen
import com.example.ui.screens.TerminalScreen
import com.example.ui.theme.CyberSurface
import com.example.ui.theme.CyberVoid
import com.example.ui.theme.MatrixGreen
import com.example.ui.theme.NetReconTheme
import com.example.viewmodel.NetReconViewModel
import java.net.URLDecoder
import java.net.URLEncoder
import kotlinx.coroutines.launch

private const val ROUTE_RADAR = "radar"
private const val ROUTE_TERMINAL = "terminal"
private const val ROUTE_NETWORK = "network"
private const val ROUTE_INSPECTOR = "inspector/{ip}"

private data class TopLevelTab(
    val route: String,
    val labelRes: Int,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector,
    val testTag: String,
)

private val TOP_TABS = listOf(
    TopLevelTab(
        route = ROUTE_RADAR,
        labelRes = R.string.tab_radar,
        selectedIcon = Icons.Filled.Radar,
        unselectedIcon = Icons.Outlined.Radar,
        testTag = "nav_tab_radar",
    ),
    TopLevelTab(
        route = ROUTE_TERMINAL,
        labelRes = R.string.tab_terminal,
        selectedIcon = Icons.Filled.Terminal,
        unselectedIcon = Icons.Outlined.Terminal,
        testTag = "nav_tab_terminal",
    ),
    TopLevelTab(
        route = ROUTE_NETWORK,
        labelRes = R.string.tab_network,
        selectedIcon = Icons.Filled.Wifi,
        unselectedIcon = Icons.Outlined.Wifi,
        testTag = "nav_tab_network",
    ),
)

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            NetReconTheme {
                NetReconApp()
            }
        }
    }
}

@Composable
fun NetReconApp(
    viewModel: NetReconViewModel = viewModel(),
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val navController = rememberNavController()
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentDestination = navBackStackEntry?.destination
    val isInspectorScreen = currentDestination?.route == ROUTE_INSPECTOR

    val snackbarHostState = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    val locationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestMultiplePermissions(),
    ) { grants ->
        val granted = grants[Manifest.permission.ACCESS_FINE_LOCATION] == true ||
            grants[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        viewModel.refreshNetworkInfo()
        scope.launch {
            if (granted) {
                snackbarHostState.showSnackbar("Permission accordée : lecture du SSID activée.")
            } else {
                snackbarHostState.showSnackbar("Permission refusée : le scan LAN reste fonctionnel sans SSID.")
            }
        }
    }

    val requestSsidPermission = {
        locationPermissionLauncher.launch(
            arrayOf(
                Manifest.permission.ACCESS_FINE_LOCATION,
                Manifest.permission.ACCESS_COARSE_LOCATION,
            ),
        )
    }

    BoxWithConstraints(
        modifier = Modifier
            .fillMaxSize()
            .background(CyberVoid),
    ) {
        val useNavRail = maxWidth >= 700.dp && !isInspectorScreen

        Scaffold(
            containerColor = CyberVoid,
            contentWindowInsets = WindowInsets.safeDrawing,
            snackbarHost = { SnackbarHost(snackbarHostState) },
            bottomBar = {
                if (!useNavRail && !isInspectorScreen) {
                    NavigationBar(
                        containerColor = CyberSurface,
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationBarItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationBarItemDefaults.colors(
                                    selectedIconColor = MatrixGreen,
                                    selectedTextColor = MatrixGreen,
                                    indicatorColor = MatrixGreen.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }
            },
        ) { innerPadding ->
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(innerPadding),
            ) {
                if (useNavRail) {
                    NavigationRail(
                        containerColor = CyberSurface,
                    ) {
                        TOP_TABS.forEach { tab ->
                            val selected = currentDestination?.hierarchy?.any { it.route == tab.route } == true
                            NavigationRailItem(
                                selected = selected,
                                onClick = {
                                    navController.navigate(tab.route) {
                                        popUpTo(navController.graph.findStartDestination().id) {
                                            saveState = true
                                        }
                                        launchSingleTop = true
                                        restoreState = true
                                    }
                                },
                                icon = {
                                    Icon(
                                        imageVector = if (selected) tab.selectedIcon else tab.unselectedIcon,
                                        contentDescription = stringResource(tab.labelRes),
                                    )
                                },
                                label = {
                                    Text(
                                        text = stringResource(tab.labelRes),
                                        style = MaterialTheme.typography.labelSmall,
                                    )
                                },
                                modifier = Modifier.testTag(tab.testTag),
                                colors = NavigationRailItemDefaults.colors(
                                    selectedIconColor = MatrixGreen,
                                    selectedTextColor = MatrixGreen,
                                    indicatorColor = MatrixGreen.copy(alpha = 0.16f),
                                    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant,
                                ),
                            )
                        }
                    }
                }

                Box(modifier = Modifier.weight(1f)) {
                    NavHost(
                        navController = navController,
                        startDestination = ROUTE_RADAR,
                    ) {
                        composable(ROUTE_RADAR) {
                            RadarScreen(
                                state = state,
                                onToggleScan = {
                                    if (state.isScanning) {
                                        viewModel.stopLanScan()
                                    } else {
                                        viewModel.startLanScan()
                                    }
                                },
                                onRequestSsidPermission = requestSsidPermission,
                                onSearchChange = viewModel::updateSearchQuery,
                                onSelectFilter = viewModel::selectFilter,
                                onDeviceClick = { device ->
                                    val encoded = URLEncoder.encode(device.ipAddress, "UTF-8")
                                    navController.navigate("inspector/$encoded")
                                },
                            )
                        }

                        composable(ROUTE_TERMINAL) {
                            TerminalScreen(
                                logs = state.logs,
                                onPingTarget = viewModel::pingManualTarget,
                                onClearLogs = viewModel::clearLogs,
                                onFormatExport = viewModel::formatLogsForExport,
                            )
                        }

                        composable(ROUTE_NETWORK) {
                            NetworkInfoScreen(
                                wifiInfo = state.wifiInfo,
                                onRefreshNetwork = viewModel::refreshNetworkInfo,
                                onRequestSsidPermission = requestSsidPermission,
                            )
                        }

                        composable(
                            route = ROUTE_INSPECTOR,
                            arguments = listOf(navArgument("ip") { type = NavType.StringType }),
                        ) { backStackEntry ->
                            val rawIp = backStackEntry.arguments?.getString("ip").orEmpty()
                            val ip = URLDecoder.decode(rawIp, "UTF-8")
                            val device = state.devices.firstOrNull { it.ipAddress == ip }

                            if (device != null) {
                                DeviceInspectorScreen(
                                    device = device,
                                    isPortScanning = state.isPortScanning,
                                    isPinging = state.isPinging && state.pingTargetIp == device.ipAddress,
                                    pingSamples = if (state.pingTargetIp == device.ipAddress) state.pingSamples else emptyList(),
                                    onBack = {
                                        viewModel.stopPing()
                                        navController.popBackStack()
                                    },
                                    onScanPorts = { viewModel.scanPortsForDevice(device.ipAddress) },
                                    onTogglePing = { viewModel.toggleContinuousPing(device.ipAddress) },
                                    onSaveAlias = { alias -> viewModel.saveDeviceAlias(device, alias) },
                                )
                            } else {
                                androidx.compose.runtime.LaunchedEffect(Unit) {
                                    navController.popBackStack()
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
