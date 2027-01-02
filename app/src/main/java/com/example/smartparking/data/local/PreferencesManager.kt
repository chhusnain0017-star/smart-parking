package com.example.smartparking.data.local

import android.content.Context
import android.content.SharedPreferences

class PreferencesManager(context: Context) {

    private val prefs: SharedPreferences =
        context.getSharedPreferences("smart_parking_prefs", Context.MODE_PRIVATE)

    var overdueThresholdDays: Int
        get() = prefs.getInt(KEY_OVERDUE_DAYS, 10)
        set(value) = prefs.edit().putInt(KEY_OVERDUE_DAYS, value).apply()

    var notificationsEnabled: Boolean
        get() = prefs.getBoolean(KEY_NOTIFICATIONS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_NOTIFICATIONS_ENABLED, value).apply()

    var repeatAlertsEnabled: Boolean
        get() = prefs.getBoolean(KEY_REPEAT_ALERTS_ENABLED, true)
        set(value) = prefs.edit().putBoolean(KEY_REPEAT_ALERTS_ENABLED, value).apply()

    var themeMode: String
        get() = prefs.getString(KEY_THEME_MODE, THEME_SYSTEM) ?: THEME_SYSTEM
        set(value) = prefs.edit().putString(KEY_THEME_MODE, value).apply()

    var staffName: String
        get() = prefs.getString(KEY_STAFF_NAME, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STAFF_NAME, value).apply()

    var staffId: String
        get() = prefs.getString(KEY_STAFF_ID, "") ?: ""
        set(value) = prefs.edit().putString(KEY_STAFF_ID, value).apply()

    val isUserRegistered: Boolean
        get() = staffName.isNotBlank() && staffId.isNotBlank()

    companion object {
        private const val KEY_OVERDUE_DAYS = "key_overdue_days"
        private const val KEY_NOTIFICATIONS_ENABLED = "key_notifications_enabled"
        private const val KEY_REPEAT_ALERTS_ENABLED = "key_repeat_alerts_enabled"
        private const val KEY_THEME_MODE = "key_theme_mode"
        private const val KEY_STAFF_NAME = "key_staff_name"
        private const val KEY_STAFF_ID = "key_staff_id"

        const val THEME_SYSTEM = "SYSTEM"
        const val THEME_LIGHT = "LIGHT"
        const val THEME_DARK = "DARK"
    }
}