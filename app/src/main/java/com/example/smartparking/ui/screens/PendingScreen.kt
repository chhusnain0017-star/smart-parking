package com.example.smartparking.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.HourglassEmpty
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartparking.data.model.FullParkingSession
import com.example.smartparking.ui.components.VehicleCard
import com.example.smartparking.ui.theme.SuccessGreen
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DateTimeFormatter
import java.util.Calendar

@Composable
fun PendingScreen(
    viewModel: ParkingViewModel,
    onNavigateToDetail: (Long) -> Unit
) {
    val context = LocalContext.current
    val pendingList by viewModel.pendingSessions.collectAsState()
    val searchQuery by viewModel.searchQuery.collectAsState()
    val overdueThreshold by viewModel.overdueThresholdDays.collectAsState()

    var filterState by remember { mutableStateOf("ALL") } // ALL, OVERDUE, TODAY
    var sessionToRemove by remember { mutableStateOf<FullParkingSession?>(null) }
    var removalNotesInput by remember { mutableStateOf("") }

    val filteredList = remember(pendingList, filterState) {
        val now = System.currentTimeMillis()
        val startOfDay = Calendar.getInstance().apply {
            set(Calendar.HOUR_OF_DAY, 0)
            set(Calendar.MINUTE, 0)
            set(Calendar.SECOND, 0)
            set(Calendar.MILLISECOND, 0)
        }.timeInMillis

        when (filterState) {
            "OVERDUE" -> pendingList.filter {
                DateTimeFormatter.calculateDays(it.session.entryDateTime, now) >= overdueThreshold
            }
            "TODAY" -> pendingList.filter {
                it.session.entryDateTime >= startOfDay
            }
            else -> pendingList
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .padding(16.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Pending Vehicles (${filteredList.size})",
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }

        Spacer(modifier = Modifier.height(12.dp))

        // Search Input
        OutlinedTextField(
            value = searchQuery,
            onValueChange = { viewModel.setSearchQuery(it) },
            placeholder = { Text("Search by plate, slot, location...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = "Search") },
            singleLine = true,
            modifier = Modifier.fillMaxWidth(),
            shape = RoundedCornerShape(12.dp)
        )

        Spacer(modifier = Modifier.height(10.dp))

        // Filter Chips (Scrollable LazyRow to prevent text wrapping on small screens)
        LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            item {
                FilterChip(
                    selected = filterState == "ALL",
                    onClick = { filterState = "ALL" },
                    label = { Text("All Pending (${pendingList.size})", fontSize = 11.sp) }
                )
            }
            item {
                FilterChip(
                    selected = filterState == "OVERDUE",
                    onClick = { filterState = "OVERDUE" },
                    label = { Text("Overdue ($overdueThreshold+ Days)", fontSize = 11.sp) }
                )
            }
            item {
                FilterChip(
                    selected = filterState == "TODAY",
                    onClick = { filterState = "TODAY" },
                    label = { Text("Parked Today", fontSize = 11.sp) }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        if (filteredList.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .weight(1f),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Icon(
                        imageVector = Icons.Default.HourglassEmpty,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(48.dp)
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "No pending vehicles found.",
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        fontSize = 15.sp
                    )
                }
            }
        } else {
            LazyColumn(
                verticalArrangement = Arrangement.spacedBy(14.dp),
                modifier = Modifier.weight(1f)
            ) {
                items(filteredList, key = { it.session.id }) { item ->
                    VehicleCard(
                        fullSession = item,
                        overdueThresholdDays = overdueThreshold,
                        onRemoveClick = {
                            sessionToRemove = item
                            removalNotesInput = ""
                        },
                        onStillPendingClick = {
                            Toast.makeText(context, "Vehicle ${item.vehicle.displayVehicleNumber} marked still pending.", Toast.LENGTH_SHORT).show()
                        },
                        onShareWhatsAppClick = {
                            viewModel.shareSessionOnWhatsApp(context, item)
                        },
                        onCardClick = {
                            onNavigateToDetail(item.session.id)
                        }
                    )
                }
            }
        }
    }

    // Removal Confirmation Dialog
    val targetSession = sessionToRemove
    if (targetSession != null) {
        AlertDialog(
            onDismissRequest = { sessionToRemove = null },
            title = {
                Text("Confirm Vehicle Removal", fontWeight = FontWeight.Bold)
            },
            text = {
                Column {
                    Text(
                        text = "Are you sure vehicle ${targetSession.vehicle.displayVehicleNumber} has been removed from slot ${targetSession.session.slotNumber.ifEmpty { "N/A" }}?",
                        fontSize = 14.sp
                    )
                    Spacer(modifier = Modifier.height(12.dp))
                    OutlinedTextField(
                        value = removalNotesInput,
                        onValueChange = { removalNotesInput = it },
                        placeholder = { Text("Optional removal note (e.g. Exit Gate 2)") },
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(8.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.markVehicleAsCompleted(targetSession.session.id, removalNotesInput)
                        Toast.makeText(context, "Vehicle removed and moved to Completed!", Toast.LENGTH_SHORT).show()
                        sessionToRemove = null
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Text("Confirm Removal")
                }
            },
            dismissButton = {
                TextButton(onClick = { sessionToRemove = null }) {
                    Text("Cancel")
                }
            }
        )
    }
}