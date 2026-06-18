package com.powerstrokelive.app

import android.util.Log
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.compose.rememberNavController
import com.android.billingclient.api.ProductDetails
import com.powerstrokelive.app.billing.BillingRepository
import com.powerstrokelive.app.navigation.Route
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.ble.BleManager
import com.powerstrokelive.app.shared.layout.LayoutRepository
import com.powerstrokelive.app.shared.model.DashboardLayout
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.UnitSystem
import com.powerstrokelive.app.shared.preferences.PreferencesRepository
import com.powerstrokelive.app.shared.sensor.SensorStore
import com.powerstrokelive.app.shared.trip.TripLoggingRepository
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import com.powerstrokelive.app.shared.diagnostics.DiagnosticsRepository
import com.powerstrokelive.app.ui.screens.*
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Bottom Navigation Items
 */
enum class BottomNavItem(
    val route: String,
    val label: String,
    val selectedIcon: ImageVector,
    val unselectedIcon: ImageVector
) {
    DASHBOARD(Route.Dashboard.path, "Dashboard", Icons.Filled.Home, Icons.Outlined.Home),
    TRIPS(Route.TripHistory.path, "Trips", Icons.Filled.Build, Icons.Outlined.Build),
    ALERTS(Route.Alerts.path, "Alerts", Icons.Filled.Notifications, Icons.Outlined.Notifications),
    SETTINGS(Route.Settings.path, "Settings", Icons.Filled.Settings, Icons.Outlined.Settings)
}

/**
 * Main App Composable with Bottom Navigation
 */
@Composable
fun MainApp(
    sensorStore: SensorStore,
    bleManager: BleManager?,
    preferencesRepository: PreferencesRepository,
    layoutRepository: LayoutRepository,
    billingRepository: BillingRepository,
    tripLoggingRepository: TripLoggingRepository,
    vehicleProfileRepository: VehicleProfileRepository,
    diagnosticsRepository: DiagnosticsRepository
) {
    val navController = rememberNavController()

    // Collect state
    val readings by sensorStore.readings.collectAsState()
    val isRegenActive by sensorStore.isRegenActive.collectAsState()
    val connectionState by (bleManager?.connectionState?.collectAsState()
        ?: remember { mutableStateOf(BleConnectionState.Disconnected) })

    val currentUnitSystem by preferencesRepository.unitSystemFlow.collectAsState(
        initial = UnitSystem.IMPERIAL
    )
    val onboardingCompleted by preferencesRepository.onboardingCompletedFlow.collectAsState(
        initial = true // Default to true to avoid flash on returning users
    )
    val activeLayout by layoutRepository.activeLayoutFlow.collectAsState(
        initial = DashboardLayout.DEFAULT
    )
    val allLayouts by layoutRepository.allLayoutsFlow.collectAsState(
        initial = DashboardLayout.PRESETS
    )
    val isProUser by preferencesRepository.isProUserFlow.collectAsState(initial = false)
    val billingProducts by billingRepository.products.collectAsState()

    // Determine if bottom bar should be shown
    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route
    val showBottomBar = BottomNavItem.entries.any { it.route == currentRoute } &&
        currentRoute?.startsWith("onboarding") != true

    // Determine start destination based on onboarding status
    val startDestination = if (onboardingCompleted) {
        Route.Dashboard.path
    } else {
        Route.Onboarding.path
    }

    Scaffold(
        bottomBar = {
            if (showBottomBar) {
                NavigationBar {
                    BottomNavItem.entries.forEach { item ->
                        NavigationBarItem(
                            selected = currentRoute == item.route,
                            onClick = {
                                navController.navigate(item.route) {
                                    // Pop up to start destination to avoid stack buildup
                                    popUpTo(Route.Dashboard.path) {
                                        saveState = true
                                    }
                                    launchSingleTop = true
                                    restoreState = true
                                }
                            },
                            icon = {
                                Icon(
                                    imageVector = if (currentRoute == item.route) item.selectedIcon else item.unselectedIcon,
                                    contentDescription = item.label
                                )
                            },
                            label = { Text(item.label) }
                        )
                    }
                }
            }
        }
    ) { paddingValues ->
        NavHost(
            navController = navController,
            startDestination = startDestination,
            modifier = Modifier.padding(paddingValues)
        ) {
            // Onboarding Screen
            composable(Route.Onboarding.path) {
                OnboardingScreen(
                    connectionState = connectionState,
                    preferencesRepository = preferencesRepository,
                    onComplete = {
                        navController.navigate(Route.Dashboard.path) {
                            popUpTo(Route.Onboarding.path) { inclusive = true }
                        }
                    },
                    onNavigateToDevicePicker = {
                        navController.navigate(Route.DevicePicker.path)
                    },
                    onNavigateToSubscription = {
                        navController.navigate(Route.Subscription.path)
                    }
                )
            }

            // Dashboard Tab
            composable(Route.Dashboard.path) {
                DashboardScreen(
                    sensorReadings = readings,
                    connectionState = connectionState,
                    isRegenActive = isRegenActive,
                    activeLayout = activeLayout,
                    allLayouts = allLayouts,
                    onLayoutSelected = { layoutId ->
                        CoroutineScope(Dispatchers.IO).launch {
                            layoutRepository.setActiveLayout(layoutId)
                        }
                    },
                    onCreateCustomLayout = {
                        navController.navigate(Route.CustomLayoutEditor.createRoute())
                    },
                    onEditCustomLayout = { layoutId ->
                        navController.navigate(Route.CustomLayoutEditor.createRoute(layoutId))
                    },
                    onSensorClick = { sensorId ->
                        navController.navigate(Route.SensorDetail.createRoute(sensorId))
                    },
                    onSettingsClick = {
                        navController.navigate(Route.Settings.path)
                    },
                    onDevicePickerClick = {
                        navController.navigate(Route.DevicePicker.path)
                    }
                )
            }

            // Trips Tab
            composable(Route.TripHistory.path) {
                TripHistoryScreen(
                    isProUser = isProUser,
                    onUpgradeClick = { navController.navigate(Route.Subscription.path) },
                    onDebugTogglePro = if (BuildConfig.DEBUG) {
                        {
                            CoroutineScope(Dispatchers.IO).launch {
                                preferencesRepository.toggleProUser()
                            }
                        }
                    } else null,
                    tripLoggingRepository = tripLoggingRepository,
                    layoutRepository = layoutRepository,
                    onTripClick = { tripId ->
                        navController.navigate(Route.TripDetail.createRoute(tripId))
                    }
                )
            }

            // Trip Detail Screen
            composable(Route.TripDetail.ROUTE_PATTERN) { backStackEntry ->
                val tripId = backStackEntry.arguments?.getString("tripId")
                if (tripId != null) {
                    TripDetailScreen(
                        tripId = tripId,
                        tripLoggingRepository = tripLoggingRepository,
                        vehicleProfileRepository = vehicleProfileRepository,
                        onBackClick = {
                            navController.popBackStack()
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        Log.e("MainApp", "Invalid trip ID")
                        navController.popBackStack()
                    }
                }
            }

            // Alerts Tab
            composable(Route.Alerts.path) {
                AlertsScreen(
                    isProUser = isProUser,
                    onUpgradeClick = { navController.navigate(Route.Subscription.path) },
                    onDebugTogglePro = if (BuildConfig.DEBUG) {
                        {
                            CoroutineScope(Dispatchers.IO).launch {
                                preferencesRepository.toggleProUser()
                            }
                        }
                    } else null,
                    preferencesRepository = preferencesRepository,
                    layoutRepository = layoutRepository
                )
            }

            // Settings Tab
            composable(Route.Settings.path) {
                SettingsScreen(
                    connectionState = connectionState,
                    currentUnitSystem = currentUnitSystem,
                    isProUser = isProUser,
                    onUnitSystemChange = { newUnitSystem ->
                        CoroutineScope(Dispatchers.IO).launch {
                            preferencesRepository.setUnitSystem(newUnitSystem)
                            Log.d("MainActivity", "Unit system changed to: $newUnitSystem")
                        }
                    },
                    onDisconnectClick = {
                        CoroutineScope(Dispatchers.Main).launch {
                            bleManager?.disconnect()
                            preferencesRepository.clearLastDevice()
                        }
                    },
                    onResetStats = {
                        sensorStore.resetStats()
                        Log.d("MainActivity", "All session statistics reset from Settings")
                    },
                    onSubscriptionClick = {
                        navController.navigate(Route.Subscription.path)
                    },
                    onDiagnosticsClick = {
                        navController.navigate(Route.Diagnostics.path)
                    },
                    onVehicleProfilesClick = {
                        navController.navigate(Route.VehicleProfiles.path)
                    },
                    onPidTestClick = {
                        navController.navigate(Route.PidTest.path)
                    },
                    // Always pass toggle function - secret PIN unlock works in all builds
                    onDebugToggleProClick = {
                        CoroutineScope(Dispatchers.IO).launch {
                            preferencesRepository.toggleProUser()
                        }
                    },
                    onResetOnboarding = if (BuildConfig.DEBUG) {
                        {
                            CoroutineScope(Dispatchers.IO).launch {
                                preferencesRepository.resetOnboarding()
                            }
                            navController.navigate(Route.Onboarding.path) {
                                popUpTo(Route.Dashboard.path) { inclusive = true }
                            }
                        }
                    } else null,
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            // Subscription Screen
            composable(Route.Subscription.path) {
                SubscriptionScreen(
                    isPro = isProUser,
                    products = billingProducts,
                    onPurchaseClick = { product ->
                        // Launch billing flow - requires activity context
                        // Will be handled in MainActivity
                    },
                    onRestorePurchases = {
                        CoroutineScope(Dispatchers.IO).launch {
                            billingRepository.restorePurchases()
                        }
                    },
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }

            // Device Picker
            composable(Route.DevicePicker.path) {
                DevicePickerScreen(
                    bleManager = bleManager as? com.powerstrokelive.app.ble.BleManagerAndroid,
                    connectionState = connectionState,
                    onDeviceSelected = { deviceAddress ->
                        CoroutineScope(Dispatchers.Main).launch {
                            bleManager?.connect(deviceAddress)
                            CoroutineScope(Dispatchers.IO).launch {
                                preferencesRepository.setLastDevice(deviceAddress, "OBD Device")
                            }
                            navController.popBackStack()
                        }
                    },
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            // Custom Layout Editor
            composable(Route.CustomLayoutEditor.ROUTE_PATTERN) { backStackEntry ->
                val layoutId = backStackEntry.arguments?.getString("layoutId")
                val existingLayout = if (layoutId != null) {
                    allLayouts.find { it.id == layoutId }
                } else {
                    null
                }

                CustomLayoutEditorScreen(
                    existingLayout = existingLayout,
                    onSave = { layout ->
                        CoroutineScope(Dispatchers.IO).launch {
                            layoutRepository.saveCustomLayout(layout)
                            layoutRepository.setActiveLayout(layout.id)
                        }
                        navController.popBackStack()
                    },
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            // Sensor Detail
            composable(Route.SensorDetail.ROUTE_PATTERN) { backStackEntry ->
                val sensorIdString = backStackEntry.arguments?.getString("sensorId")
                val sensorId = Route.parseSensorId(sensorIdString)
                if (sensorId != null) {
                    SensorDetailScreen(
                        sensorId = sensorId,
                        reading = readings[sensorId],
                        stats = sensorStore.getStats(sensorId),
                        onResetStats = {
                            sensorStore.resetStats()
                            Log.d("MainActivity", "Statistics reset for all sensors")
                        },
                        onBackClick = {
                            navController.popBackStack()
                        }
                    )
                } else {
                    LaunchedEffect(Unit) {
                        Log.e("MainActivity", "Invalid sensor ID: $sensorIdString")
                        navController.popBackStack()
                    }
                }
            }

            // Vehicle Profiles Screen
            composable(Route.VehicleProfiles.path) {
                VehicleProfilesScreen(
                    isProUser = isProUser,
                    onUpgradeClick = { navController.navigate(Route.Subscription.path) },
                    onDebugTogglePro = if (BuildConfig.DEBUG) {
                        {
                            CoroutineScope(Dispatchers.IO).launch {
                                preferencesRepository.toggleProUser()
                            }
                        }
                    } else null,
                    vehicleProfileRepository = vehicleProfileRepository,
                    onAddVehicleClick = {
                        navController.navigate(Route.VehicleEditor.createRoute(null))
                    },
                    onEditVehicleClick = { vehicleId ->
                        navController.navigate(Route.VehicleEditor.createRoute(vehicleId))
                    }
                )
            }

            // Vehicle Editor Screen
            composable(Route.VehicleEditor.ROUTE_PATTERN) { backStackEntry ->
                val vehicleId = backStackEntry.arguments?.getString("vehicleId")
                VehicleEditorScreen(
                    vehicleId = vehicleId,
                    vehicleProfileRepository = vehicleProfileRepository,
                    onBackClick = {
                        navController.popBackStack()
                    }
                )
            }

            // Diagnostics Screen
            composable(Route.Diagnostics.path) {
                DiagnosticsScreen(
                    isProUser = isProUser,
                    onUpgradeClick = { navController.navigate(Route.Subscription.path) },
                    onDebugTogglePro = if (BuildConfig.DEBUG) {
                        {
                            CoroutineScope(Dispatchers.IO).launch {
                                preferencesRepository.toggleProUser()
                            }
                        }
                    } else null,
                    diagnosticsRepository = diagnosticsRepository,
                    onScanClick = {
                        // TODO: Trigger OBD diagnostic scan
                        // This will call ObdService methods to read DTCs
                        android.widget.Toast.makeText(
                            navController.context,
                            "Diagnostic scan - OBD integration pending",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    },
                    onClearCodesClick = {
                        // TODO: Trigger OBD clear codes
                        // This will call ObdService Mode 04 command
                        android.widget.Toast.makeText(
                            navController.context,
                            "Clear codes - OBD integration pending",
                            android.widget.Toast.LENGTH_SHORT
                        ).show()
                    }
                )
            }

            // PID Test Screen (Debug Tool for testing OBD PIDs)
            composable(Route.PidTest.path) {
                PidTestScreen(
                    bleManager = bleManager as? com.powerstrokelive.app.ble.BleManagerAndroid,
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }
        }
    }
}
