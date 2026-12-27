package com.example.smartparking.ui.screens

import android.widget.Toast
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.smartparking.data.model.ParkingSessionEntity
import com.example.smartparking.ui.components.LightboxPhotoDialog
import com.example.smartparking.ui.theme.DangerRed
import com.example.smartparking.ui.theme.SuccessGreen
import com.example.smartparking.ui.theme.WarningOrange
import com.example.smartparking.ui.theme.WarningOrangeLight
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DateTimeFormatter
import java.io.File

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleDetailScreen(
    sessionId: Long,
    viewModel: ParkingViewModel,
    onNavigateBack: () -> Unit
) {
    val context = LocalContext.current

    LaunchedEffect(sessionId) {
        viewModel.setSelectedSessionId(sessionId)
    }

    val item by viewModel.selectedSessionDetail.collectAsState()
    val overdueThreshold by viewModel.overdueThresholdDays.collectAsState()

    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var selectedPhotoForLightbox by remember { mutableStateOf<String?>(null) }

    val fullSession = item
    if (fullSession == null) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Text("Session not found or deleted.", color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        return
    }

    val session = fullSession.session
    val vehicle = fullSession.vehicle
    val photos = fullSession.photos

    val isPending = session.status == ParkingSessionEntity.STATUS_PENDING
    val daysParked = DateTimeFormatter.calculateDays(session.entryDateTime, session.removalDateTime ?: System.currentTimeMillis())
    val isOverdue = isPending && daysParked >= overdueThreshold

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vehicle Details", fontWeight = FontWeight.Bold) },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.surface
                )
            )
        }
    ) { innerPadding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
                .verticalScroll(rememberScrollState())
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {

            // Overdue Warning Card
            if (isOverdue) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = WarningOrangeLight),
                    modifier = Modifier
                        .fillMaxWidth()
                        .border(1.5.dp, WarningOrange, RoundedCornerShape(12.dp)),
                    shape = RoundedCornerShape(12.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(Icons.Default.Warning, contentDescription = null, tint = WarningOrange, modifier = Modifier.size(24.dp))
                        Spacer(modifier = Modifier.width(10.dp))
                        Column {
                            Text("OVERDUE VEHICLE ALERT", fontWeight = FontWeight.Black, color = WarningOrange, fontSize = 13.sp)
                            Text("Vehicle has been parked for $daysParked days (Exceeds $overdueThreshold days limit)", fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurface)
                        }
                    }
                }
            }

            // Photos Carousel Section
            if (photos.isNotEmpty()) {
                Card(
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    shape = RoundedCornerShape(16.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text("Vehicle Photos (${photos.size})", fontWeight = FontWeight.Bold, fontSize = 14.sp)
                        Spacer(modifier = Modifier.height(10.dp))

                        LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            items(photos) { photo ->
                                val photoPath = photo.localImagePath
                                val photoModel = when {
                                    photoPath.startsWith("http://") || photoPath.startsWith("https://") -> photoPath
                                    File(photoPath).exists() -> File(photoPath)
                                    else -> null
                                }

                                if (photoModel != null) {
                                    AsyncImage(
                                        model = photoModel,
                                        contentDescription = "Vehicle Photo",
                                        contentScale = ContentScale.Crop,
                                        modifier = Modifier
                                            .size(120.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                            .clickable { selectedPhotoForLightbox = photoPath }
                                    )
                                }
                            }
                        }
                    }
                }
            }

            // Plate Badge Header Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(20.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Box(
                        modifier = Modifier
                            .clip(RoundedCornerShape(8.dp))
                            .background(Color(0xFFFFFAEC))
                            .border(2.dp, Color(0xFF1E293B), RoundedCornerShape(8.dp))
                            .padding(horizontal = 20.dp, vertical = 8.dp)
                    ) {
                        Text(
                            text = vehicle.displayVehicleNumber,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.Black,
                            color = Color(0xFF0F172A),
                            letterSpacing = 2.sp
                        )
                    }

                    Spacer(modifier = Modifier.height(10.dp))

                    Text(
                        text = if (isPending) "PARKED CURRENTLY" else "REMOVED FROM PARKING",
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (isPending) SuccessGreen else MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            // Details Table Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    DetailRow(
                        icon = Icons.Default.LocationOn,
                        label = "Parking Location",
                        value = session.parkingLocation.ifEmpty { "General Floor" }
                    )

                    DetailRow(
                        icon = Icons.Default.DirectionsCar,
                        label = "Slot Number",
                        value = session.slotNumber.ifEmpty { "N/A" }
                    )

                    DetailRow(
                        icon = Icons.Default.AccessTime,
                        label = "Entry Time",
                        value = DateTimeFormatter.formatDateTime(session.entryDateTime)
                    )

                    if (!isPending && session.removalDateTime != null) {
                        DetailRow(
                            icon = Icons.Default.Check,
                            label = "Removal Time",
                            value = DateTimeFormatter.formatDateTime(session.removalDateTime)
                        )
                    }

                    val duration = DateTimeFormatter.formatDuration(session.entryDateTime, session.removalDateTime ?: System.currentTimeMillis())
                    DetailRow(
                        icon = Icons.Default.AccessTime,
                        label = "Total Duration",
                        value = duration
                    )

                    if (session.notes.isNotBlank()) {
                        DetailRow(
                            icon = Icons.Default.Notes,
                            label = "Additional Notes",
                            value = session.notes
                        )
                    }

                    if (session.ownerInfo.isNotBlank()) {
                        DetailRow(
                            icon = Icons.Default.Person,
                            label = "Owner Info / Manager Remark",
                            value = session.ownerInfo
                        )
                    }
                }
            }

            // Actions Card
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    if (isPending) {
                        Button(
                            onClick = {
                                viewModel.markVehicleAsCompleted(session.id)
                                Toast.makeText(context, "Vehicle removed successfully!", Toast.LENGTH_SHORT).show()
                            },
                            colors = ButtonDefaults.buttonColors(containerColor = SuccessGreen),
                            modifier = Modifier.fillMaxWidth(),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Check, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("REMOVE VEHICLE", fontWeight = FontWeight.Bold)
                        }
                    }

                    Button(
                        onClick = { viewModel.shareSessionOnWhatsApp(context, fullSession) },
                        colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF25D366)),
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, tint = Color.White)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("SHARE ON WHATSAPP", color = Color.White, fontWeight = FontWeight.Bold)
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        OutlinedButton(
                            onClick = { showEditDialog = true },
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Edit Info")
                        }

                        OutlinedButton(
                            onClick = { showDeleteConfirmDialog = true },
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = DangerRed),
                            modifier = Modifier.weight(1f),
                            shape = RoundedCornerShape(10.dp)
                        ) {
                            Icon(Icons.Default.Delete, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Delete")
                        }
                    }
                }
            }
        }
    }

    // Edit Info Dialog
    if (showEditDialog && fullSession != null) {
        var editPlate by remember { mutableStateOf(fullSession.vehicle.displayVehicleNumber) }
        var editLocation by remember { mutableStateOf(fullSession.session.parkingLocation) }
        var editSlot by remember { mutableStateOf(fullSession.session.slotNumber) }
        var editNotes by remember { mutableStateOf(fullSession.session.notes) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Vehicle Details", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editPlate,
                        onValueChange = { editPlate = it },
                        label = { Text("Vehicle Plate") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editLocation,
                        onValueChange = { editLocation = it },
                        label = { Text("Parking Location") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editSlot,
                        onValueChange = { editSlot = it },
                        label = { Text("Slot Number") },
                        singleLine = true,
                        shape = RoundedCornerShape(10.dp)
                    )

                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Notes") },
                        shape = RoundedCornerShape(10.dp)
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateParkingSession(
                            sessionId = fullSession.session.id,
                            vehicleNumber = editPlate,
                            location = editLocation,
                            slotNumber = editSlot,
                            entryDateTime = fullSession.session.entryDateTime,
                            notes = editNotes
                        )
                        showEditDialog = false
                        Toast.makeText(context, "Details updated!", Toast.LENGTH_SHORT).show()
                    }
                ) {
                    Text("Save Changes")
                }
            },
            dismissButton = {
                TextButton(onClick = { showEditDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Delete Confirmation Dialog
    if (showDeleteConfirmDialog && fullSession != null) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Record?", fontWeight = FontWeight.Bold) },
            text = { Text("Are you sure you want to delete this parking session? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteParkingSession(fullSession.session.id)
                        showDeleteConfirmDialog = false
                        onNavigateBack()
                        Toast.makeText(context, "Record deleted.", Toast.LENGTH_SHORT).show()
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = DangerRed)
                ) {
                    Text("Delete Permanently")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDeleteConfirmDialog = false }) {
                    Text("Cancel")
                }
            }
        )
    }

    // Lightbox Dialog for Full Size Photo
    if (selectedPhotoForLightbox != null) {
        LightboxPhotoDialog(
            photoPath = selectedPhotoForLightbox!!,
            onDismiss = { selectedPhotoForLightbox = null }
        )
    }
}

@Composable
private fun DetailRow(
    icon: ImageVector,
    label: String,
    value: String
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = label,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(20.dp)
        )
        Spacer(modifier = Modifier.width(12.dp))
        Column(modifier = Modifier.weight(1f)) {
            Text(text = label, fontSize = 11.sp, color = MaterialTheme.colorScheme.onSurfaceVariant)
            Text(text = value, fontSize = 14.sp, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onSurface)
        }
    }
}