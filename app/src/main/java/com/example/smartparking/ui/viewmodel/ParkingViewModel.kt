package com.example.smartparking.ui.viewmodel

import android.content.Context
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.smartparking.data.local.PreferencesManager
import com.example.smartparking.data.model.DashboardStats
import com.example.smartparking.data.model.FullParkingSession
import com.example.smartparking.data.model.RegisterCheckResult
import com.example.smartparking.data.remote.CloudSyncManager
import com.example.smartparking.data.remote.SyncState
import com.example.smartparking.data.repository.ParkingRepository
import com.example.smartparking.util.CsvExporter
import com.example.smartparking.util.WhatsAppSharer
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
class ParkingViewModel(
    private val repository: ParkingRepository,
    private val preferencesManager: PreferencesManager
) : ViewModel() {

    val searchQuery = MutableStateFlow("")

    val syncStatus: StateFlow<SyncState> = CloudSyncManager.syncStatus

    val dashboardStats: StateFlow<DashboardStats> = repository.getDashboardStatsFlow()
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = DashboardStats()
        )

    val pendingSessions: StateFlow<List<FullParkingSession>> = searchQuery
        .flatMapLatest { query -> repository.getPendingSessionsFlow(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val completedSessions: StateFlow<List<FullParkingSession>> = searchQuery
        .flatMapLatest { query -> repository.getCompletedSessionsFlow(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    val allSessions: StateFlow<List<FullParkingSession>> = searchQuery
        .flatMapLatest { query -> repository.getAllSessionsFlow(query) }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = emptyList()
        )

    private val _registrationCheckResult = MutableStateFlow<RegisterCheckResult?>(null)
    val registrationCheckResult: StateFlow<RegisterCheckResult?> = _registrationCheckResult.asStateFlow()

    private val _selectedSessionId = MutableStateFlow<Long?>(null)
    val selectedSessionDetail: StateFlow<FullParkingSession?> = _selectedSessionId
        .flatMapLatest { id ->
            if (id != null) {
                repository.getFullSessionByIdFlow(id)
            } else {
                MutableStateFlow(null)
            }
        }
        .stateIn(
            scope = viewModelScope,
            started = SharingStarted.WhileSubscribed(5000),
            initialValue = null
        )

    private val _vehicleHistory = MutableStateFlow<List<FullParkingSession>>(emptyList())
    val vehicleHistory: StateFlow<List<FullParkingSession>> = _vehicleHistory.asStateFlow()

    // Settings State
    val overdueThresholdDays = MutableStateFlow(preferencesManager.overdueThresholdDays)
    val notificationsEnabled = MutableStateFlow(preferencesManager.notificationsEnabled)
    val repeatAlertsEnabled = MutableStateFlow(preferencesManager.repeatAlertsEnabled)
    val themeMode = MutableStateFlow(preferencesManager.themeMode)

    fun setSearchQuery(query: String) {
        searchQuery.value = query
    }

    fun setSelectedSessionId(sessionId: Long?) {
        _selectedSessionId.value = sessionId
    }

    fun clearRegistrationCheck() {
        _registrationCheckResult.value = null
    }

    fun checkVehicleRegistration(
        rawVehicleNumber: String,
        bypassRepeatCheck: Boolean = false,
        onClearToProceed: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = repository.checkVehicleRegistration(rawVehicleNumber, bypassRepeatCheck)
            _registrationCheckResult.value = result
            if (result is RegisterCheckResult.Success) {
                onClearToProceed()
            }
        }
    }

    fun confirmNewParkingSession(
        rawVehicleNumber: String,
        location: String,
        slotNumber: String,
        entryDateTime: Long,
        notes: String,
        photoPaths: List<String>,
        onSuccess: (Long) -> Unit
    ) {
        viewModelScope.launch {
            val sessionId = repository.registerNewParkingSession(
                rawVehicleNumber = rawVehicleNumber,
                location = location,
                slotNumber = slotNumber,
                entryDateTime = entryDateTime,
                notes = notes,
                photoPaths = photoPaths
            )
            _registrationCheckResult.value = null
            onSuccess(sessionId)
        }
    }

    fun markVehicleAsCompleted(sessionId: Long, removalNotes: String? = null) {
        viewModelScope.launch {
            repository.markVehicleAsCompleted(sessionId, removalNotes)
        }
    }

    fun updateParkingSession(
        sessionId: Long,
        vehicleNumber: String,
        location: String,
        slotNumber: String,
        entryDateTime: Long,
        notes: String
    ) {
        viewModelScope.launch {
            repository.updateParkingSession(sessionId, vehicleNumber, location, slotNumber, entryDateTime, notes)
        }
    }

    fun deleteParkingSession(sessionId: Long, onSuccess: () -> Unit = {}) {
        viewModelScope.launch {
            repository.deleteParkingSession(sessionId)
            onSuccess()
        }
    }

    fun searchVehicleHistory(vehicleNumber: String) {
        viewModelScope.launch {
            _vehicleHistory.value = repository.getVehicleHistoryByNumber(vehicleNumber)
        }
    }

    fun shareSessionOnWhatsApp(context: Context, fullSession: FullParkingSession) {
        val s = fullSession.session
        val v = fullSession.vehicle
        val photoPaths = fullSession.photos.map { it.localImagePath }

        WhatsAppSharer.shareVehicleReport(
            context = context,
            vehicleNumber = v.displayVehicleNumber,
            status = s.status,
            location = s.parkingLocation,
            slotNumber = s.slotNumber,
            entryTimestamp = s.entryDateTime,
            notes = s.notes,
            photoPaths = photoPaths
        )
    }

    fun exportDataToCsv(context: Context, onResult: (File) -> Unit) {
        viewModelScope.launch {
            val sessions = repository.getAllSessionsFlow().stateIn(viewModelScope).value
            val csvFile = CsvExporter.exportSessionsToCsv(context, sessions)
            onResult(csvFile)
        }
    }

    fun updateOverdueThreshold(days: Int) {
        preferencesManager.overdueThresholdDays = days
        overdueThresholdDays.value = days
    }

    fun updateNotificationsEnabled(enabled: Boolean) {
        preferencesManager.notificationsEnabled = enabled
        notificationsEnabled.value = enabled
    }

    fun updateRepeatAlertsEnabled(enabled: Boolean) {
        preferencesManager.repeatAlertsEnabled = enabled
        repeatAlertsEnabled.value = enabled
    }

    fun updateThemeMode(mode: String) {
        preferencesManager.themeMode = mode
        themeMode.value = mode
    }

    class Factory(
        private val repository: ParkingRepository,
        private val preferencesManager: PreferencesManager
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return ParkingViewModel(repository, preferencesManager) as T
        }
    }
}