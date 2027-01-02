package com.example.smartparking.ui.navigation

import android.net.Uri

sealed class Screen(val route: String) {
    object Splash : Screen("splash")
    object Home : Screen("home")
    object Scan : Screen("scan")
    object AddVehicle : Screen("add_vehicle?rawNumber={rawNumber}&initialPhotoPath={initialPhotoPath}") {
        fun createRoute(rawNumber: String? = null, initialPhotoPath: String? = null): String {
            val params = mutableListOf<String>()
            if (!rawNumber.isNullOrBlank()) {
                params.add("rawNumber=${Uri.encode(rawNumber)}")
            }
            if (!initialPhotoPath.isNullOrBlank()) {
                params.add("initialPhotoPath=${Uri.encode(initialPhotoPath)}")
            }
            return if (params.isNotEmpty()) "add_vehicle?${params.joinToString("&")}" else "add_vehicle"
        }
    }
    object Pending : Screen("pending")
    object Completed : Screen("completed")
    object History : Screen("history?query={query}") {
        fun createRoute(query: String? = null): String {
            return if (!query.isNullOrBlank()) {
                "history?query=${Uri.encode(query)}"
            } else {
                "history"
            }
        }
    }
    object VehicleDetail : Screen("vehicle_detail/{sessionId}") {
        fun createRoute(sessionId: Long): String = "vehicle_detail/$sessionId"
    }
    object Settings : Screen("settings")
    object Contractor : Screen("contractor")
}