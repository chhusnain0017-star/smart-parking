package com.example.smartparking

import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.viewModels
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Text
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.setValue
import androidx.navigation.compose.rememberNavController
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.ui.screens.StaffSignInScreen
import com.example.smartparking.ui.navigation.SmartParkingNavGraph
import com.example.smartparking.ui.theme.SmartParkingTheme
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DeviceManager
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FirebaseFirestore
import kotlinx.coroutines.launch
import kotlinx.coroutines.tasks.await
import androidx.lifecycle.lifecycleScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp

class MainActivity : ComponentActivity() {

    private val app by lazy { application as SmartParkingApplication }
    private val auth by lazy { FirebaseAuth.getInstance() }
    private val viewModel: ParkingViewModel by viewModels {
        ParkingViewModel.Factory(app.repository, app.preferencesManager)
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            var signedInUser by remember { mutableStateOf(auth.currentUser) }
            var hasAccess by remember { mutableStateOf(false) }
            var isCheckingAccess by remember { mutableStateOf(auth.currentUser != null) }
            var isSigningIn by remember { mutableStateOf(false) }
            var authError by remember { mutableStateOf<String?>(null) }
            val themeMode by viewModel.themeMode.collectAsState()
            val closeRequested by DeviceManager.closeRequested.collectAsState()
            val isDarkTheme = when (themeMode) {
                PreferencesManager.THEME_LIGHT -> false
                PreferencesManager.THEME_DARK -> true
                else -> isSystemInDarkTheme()
            }

            DisposableEffect(auth) {
                val listener = FirebaseAuth.AuthStateListener { firebaseAuth ->
                    val user = firebaseAuth.currentUser
                    signedInUser = user
                    hasAccess = false
                    if (user == null) {
                        isCheckingAccess = false
                        app.stopAuthenticatedServices()
                    } else {
                        isCheckingAccess = true
                        lifecycleScope.launch {
                            try {
                                val firestore = FirebaseFirestore.getInstance()
                                val roleCollections = listOf("admin_users", "manager_users", "operator_users")
                                var authorized = false
                                for (collection in roleCollections) {
                                    if (firestore.collection(collection).document(user.uid).get().await().exists()) {
                                        authorized = true
                                        break
                                    }
                                }
                                if (auth.currentUser?.uid != user.uid) return@launch
                                if (!authorized) {
                                    authError = "This account is not enabled for Smartparking."
                                    auth.signOut()
                                } else {
                                    app.startAuthenticatedServices()
                                    hasAccess = true
                                    authError = null
                                }
                            } catch (error: Exception) {
                                Log.e("MainActivity", "Could not verify staff account access.", error)
                                if (auth.currentUser?.uid == user.uid) {
                                    authError = "Could not verify access. Check your connection and sign in again."
                                    auth.signOut()
                                }
                            } finally {
                                if (auth.currentUser?.uid == user.uid) {
                                    isCheckingAccess = false
                                }
                            }
                        }
                    }
                }
                auth.addAuthStateListener(listener)
                onDispose { auth.removeAuthStateListener(listener) }
            }

            androidx.compose.runtime.LaunchedEffect(closeRequested) {
                if (closeRequested) {
                    finish()
                }
            }

            SmartParkingTheme(darkTheme = isDarkTheme) {
                when {
                    signedInUser != null && isCheckingAccess -> {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            horizontalAlignment = Alignment.CenterHorizontally,
                            verticalArrangement = Arrangement.Center
                        ) {
                            CircularProgressIndicator()
                            Text(
                                text = "Verifying staff access...",
                                modifier = Modifier.padding(top = 12.dp)
                            )
                        }
                    }
                    signedInUser == null || !hasAccess -> {
                        StaffSignInScreen(
                            errorMessage = authError,
                            isLoading = isSigningIn || isCheckingAccess,
                            onSignIn = { email, password ->
                                authError = null
                                isSigningIn = true
                                lifecycleScope.launch {
                                    try {
                                        auth.signInWithEmailAndPassword(email, password).await()
                                    } catch (error: Exception) {
                                        Log.e("MainActivity", "Staff sign-in failed.", error)
                                        authError = "Sign-in failed. Check your account, password, and connection."
                                    } finally {
                                        isSigningIn = false
                                    }
                                }
                            }
                        )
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