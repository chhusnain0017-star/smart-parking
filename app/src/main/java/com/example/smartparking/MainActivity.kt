package com.example.smartparking

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.lifecycleScope
import androidx.navigation.compose.rememberNavController
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.ui.navigation.SmartParkingNavGraph
import com.example.smartparking.ui.theme.SmartParkingTheme
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DeviceManager
import com.google.firebase.auth.FirebaseAuth
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await

class MainActivity : ComponentActivity() {

    private val app by lazy { application as SmartParkingApplication }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val viewModel: ParkingViewModel by viewModels {
        ParkingViewModel.Factory(app.repository, app.preferencesManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // REGISTER & ATTACH REALTIME SNAPSHOT LISTENER IMMEDIATELY ON CREATION
        DeviceManager.registerAndListenDevice(applicationContext)

        setContent {
            var isInitializing by remember { mutableStateOf(true) }
            val themeMode by viewModel.themeMode.collectAsState()
            val closeRequested by DeviceManager.closeRequested.collectAsState()
            val isDarkTheme = when (themeMode) {
                PreferencesManager.THEME_LIGHT -> false
                PreferencesManager.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }

            LaunchedEffect(Unit) {
                lifecycleScope.launch {
                    try {
                        if (auth.currentUser == null) {
                            auth.signInAnonymously().await()
                        }
                        app.startAuthenticatedServices()
                        DeviceManager.registerAndListenDevice(applicationContext)
                    } catch (e: Exception) {
                        Log.e("MainActivity", "Anonymous auth exception", e)
                        app.startAuthenticatedServices()
                    } finally {
                        isInitializing = false
                    }
                }
            }

            LaunchedEffect(closeRequested) {
                if (closeRequested) {
                    finish()
                }
            }

            SmartParkingTheme(darkTheme = isDarkTheme) {
                when {
                    isInitializing -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Initializing Smart Parking Tracker...",
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                    else -> {
                        val navController = rememberNavController()
                        SmartParkingNavGraph(
                            navController = navController,
                            viewModel = viewModel
                        )
                    }
                }
            }
        }
    }
}