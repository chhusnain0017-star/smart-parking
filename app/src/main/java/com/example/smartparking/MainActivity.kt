package com.example.smartparking

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.navigation.compose.rememberNavController
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.ui.navigation.SmartParkingNavGraph
import com.example.smartparking.ui.theme.SmartParkingTheme
import com.example.smartparking.ui.viewmodel.ParkingViewModel

class MainActivity : ComponentActivity() {

    private val app by lazy { application as SmartParkingApplication }
    private val viewModel: ParkingViewModel by viewModels {
        ParkingViewModel.Factory(app.repository, app.preferencesManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            val themeMode by viewModel.themeMode.collectAsState()
            val isDarkTheme = when (themeMode) {
                PreferencesManager.THEME_LIGHT -> false
                PreferencesManager.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }

            SmartParkingTheme(darkTheme = isDarkTheme) {
                val navController = rememberNavController()
                SmartParkingNavGraph(
                    navController = navController,
                    viewModel = viewModel
                )
            }
        }
    }
}