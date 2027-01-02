package com.example.smartparking.ui.navigation

import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Scaffold
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.navigation.NavHostController
import androidx.navigation.NavType
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.currentBackStackEntryAsState
import androidx.navigation.navArgument
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.ui.components.AppTopBar
import com.example.smartparking.ui.components.BottomNavBar
import com.example.smartparking.ui.screens.AddVehicleScreen
import com.example.smartparking.ui.screens.BlockedAccessScreen
import com.example.smartparking.ui.screens.CompletedScreen
import com.example.smartparking.ui.screens.ConnectingToInternetScreen
import com.example.smartparking.ui.screens.ContractorScreen
import com.example.smartparking.ui.screens.HistoryScreen
import com.example.smartparking.ui.screens.HomeScreen
import com.example.smartparking.ui.screens.PendingScreen
import com.example.smartparking.ui.screens.ScanScreen
import com.example.smartparking.ui.screens.SettingsScreen
import com.example.smartparking.ui.screens.SplashScreen
import com.example.smartparking.ui.screens.UserRegistrationScreen
import com.example.smartparking.ui.screens.VehicleDetailScreen
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DeviceManager
import com.example.smartparking.util.NetworkObserver

@Composable
fun SmartParkingNavGraph(
    navController: NavHostController,
    viewModel: ParkingViewModel
) {
    val context = LocalContext.current
    val prefs = remember { PreferencesManager(context) }
    var isUserRegistered by remember { mutableStateOf(prefs.isUserRegistered) }

    var isNetworkConnected by remember { mutableStateOf(NetworkObserver.isOnline(context)) }
    val isDeviceBlocked by DeviceManager.isDeviceBlocked.collectAsState()

    LaunchedEffect(Unit) {
        NetworkObserver.observeNetwork(context).collect { connected ->
            isNetworkConnected = connected
        }
    }

    if (isDeviceBlocked) {
        BlockedAccessScreen()
        return
    }

    if (!isUserRegistered) {
        UserRegistrationScreen(
            onRegistrationComplete = {
                isUserRegistered = true
            }
        )
        return
    }

    if (!isNetworkConnected) {
        ConnectingToInternetScreen(
            onRetryClick = {
                isNetworkConnected = NetworkObserver.isOnline(context)
            }
        )
        return
    }

    val navBackStackEntry by navController.currentBackStackEntryAsState()
    val currentRoute = navBackStackEntry?.destination?.route

    val pendingList by viewModel.pendingSessions.collectAsState()

    val showBottomBar = when {
        currentRoute == null -> false
        currentRoute.startsWith(Screen.Splash.route) -> false
        currentRoute.startsWith(Screen.Scan.route) -> false
        currentRoute.startsWith(Screen.Contractor.route) -> false
        else -> true
    }

    val showTopBar = when {
        currentRoute == null -> false
        currentRoute.startsWith(Screen.Splash.route) -> false
        currentRoute.startsWith(Screen.Scan.route) -> false
        currentRoute.startsWith(Screen.Contractor.route) -> false
        else -> true
    }

    Scaffold(
        topBar = {
            if (showTopBar) {
                AppTopBar(
                    onSettingsClick = {
                        navController.navigate(Screen.Settings.route)
                    }
                )
            }
        },
        bottomBar = {
            if (showBottomBar) {
                BottomNavBar(
                    currentRoute = currentRoute,
                    pendingBadgeCount = pendingList.size,
                    onNavigate = { route ->
                        navController.navigate(route) {
                            popUpTo(Screen.Home.route) {
                                saveState = true
                            }
                            launchSingleTop = true
                            restoreState = true
                        }
                    }
                )
            }
        }
    ) { innerPadding ->
        NavHost(
            navController = navController,
            startDestination = Screen.Splash.route,
            modifier = Modifier.padding(innerPadding)
        ) {
            // SPLASH SCREEN
            composable(Screen.Splash.route) {
                SplashScreen(
                    onSplashComplete = {
                        navController.navigate(Screen.Home.route) {
                            popUpTo(Screen.Splash.route) { inclusive = true }
                        }
                    }
                )
            }

            // HOME DASHBOARD
            composable(Screen.Home.route) {
                HomeScreen(
                    viewModel = viewModel,
                    onNavigateToScan = { navController.navigate(Screen.Scan.route) },
                    onNavigateToPending = { navController.navigate(Screen.Pending.route) },
                    onNavigateToCompleted = { navController.navigate(Screen.Completed.route) },
                    onNavigateToDetail = { sessionId ->
                        navController.navigate(Screen.VehicleDetail.createRoute(sessionId))
                    },
                    onNavigateToContractor = {
                        navController.navigate(Screen.Contractor.route)
                    }
                )
            }

            // CAMERA / SCANNER
            composable(Screen.Scan.route) {
                ScanScreen(
                    onVehicleScanned = { rawNumber, photoPath ->
                        navController.navigate(Screen.AddVehicle.createRoute(rawNumber, photoPath)) {
                            popUpTo(Screen.Scan.route) { inclusive = true }
                        }
                    }
                )
            }

            // ADD VEHICLE ENTRY FORM
            composable(
                route = Screen.AddVehicle.route,
                arguments = listOf(
                    navArgument("rawNumber") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    },
                    navArgument("initialPhotoPath") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val rawNumber = backStackEntry.arguments?.getString("rawNumber") ?: ""
                val initialPhotoPath = backStackEntry.arguments?.getString("initialPhotoPath")
                AddVehicleScreen(
                    initialVehicleNumber = rawNumber,
                    initialPhotoPath = initialPhotoPath,
                    viewModel = viewModel,
                    onSaveSuccess = {
                        navController.navigate(Screen.Pending.route) {
                            popUpTo(Screen.Home.route)
                        }
                    },
                    onNavigateToDetail = { sessionId ->
                        navController.navigate(Screen.VehicleDetail.createRoute(sessionId))
                    },
                    onNavigateToHistory = { query ->
                        navController.navigate(Screen.History.createRoute(query))
                    }
                )
            }

            // PENDING VEHICLES LIST
            composable(Screen.Pending.route) {
                PendingScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = { sessionId ->
                        navController.navigate(Screen.VehicleDetail.createRoute(sessionId))
                    }
                )
            }

            // COMPLETED VEHICLES LIST
            composable(Screen.Completed.route) {
                CompletedScreen(
                    viewModel = viewModel,
                    onNavigateToDetail = { sessionId ->
                        navController.navigate(Screen.VehicleDetail.createRoute(sessionId))
                    }
                )
            }

            // VEHICLE HISTORY
            composable(
                route = Screen.History.route,
                arguments = listOf(
                    navArgument("query") {
                        type = NavType.StringType
                        nullable = true
                        defaultValue = null
                    }
                )
            ) { backStackEntry ->
                val query = backStackEntry.arguments?.getString("query") ?: ""
                HistoryScreen(
                    initialQuery = query,
                    viewModel = viewModel,
                    onNavigateToDetail = { sessionId ->
                        navController.navigate(Screen.VehicleDetail.createRoute(sessionId))
                    }
                )
            }

            // VEHICLE DETAIL SCREEN
            composable(
                route = Screen.VehicleDetail.route,
                arguments = listOf(
                    navArgument("sessionId") {
                        type = NavType.LongType
                    }
                )
            ) { backStackEntry ->
                val sessionId = backStackEntry.arguments?.getLong("sessionId") ?: 0L
                VehicleDetailScreen(
                    sessionId = sessionId,
                    viewModel = viewModel,
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }

            // CONTRACTORS MANAGEMENT SCREEN
            composable(Screen.Contractor.route) {
                ContractorScreen(
                    onNavigateBack = {
                        navController.popBackStack()
                    }
                )
            }

            // SETTINGS
            composable(Screen.Settings.route) {
                SettingsScreen(
                    viewModel = viewModel
                )
            }
        }
    }
}