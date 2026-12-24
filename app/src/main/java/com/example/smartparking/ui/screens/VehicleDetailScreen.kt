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
import androidx.compose.material.icons.filled.AccessTime
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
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
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DateTimeFormatter
import java.io.File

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

    val fullSession by viewModel.selectedSessionDetail.collectAsState()
    var showEditDialog by remember { mutableStateOf(false) }
    var showDeleteConfirmDialog by remember { mutableStateOf(false) }
    var activeLightboxPhoto by remember { mutableStateOf<String?>(null) }

    if (fullSession == null) {
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            Text("Loading vehicle details...")
        }
        return
    }

    val item = fullSession!!
    val session = item.session
    val vehicle = item.vehicle
    val photos = item.photos
    val isPending = session.status == ParkingSessionEntity.STATUS_PENDING

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // License Plate Header Box
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(8.dp))
                        .background(Color(0xFFFFFAEC))
                        .border(2.dp, Color(0xFF0F172A), RoundedCornerShape(8.dp))
                        .padding(horizontal = 16.dp, vertical = 8.dp)
                ) {
                    Text(
                        text = vehicle.displayVehicleNumber,
                        fontSize = 24.sp,
                        fontWeight = FontWeight.Black,
                        color = Color(0xFF0F172A),
                        letterSpacing = 2.sp
                    )
                }

                Spacer(modifier = Modifier.height(12.dp))

                // Status Badge
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(20.dp))
                        .background(if (isPending) WarningOrange else SuccessGreen)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
                ) {
                    Text(
                        text = if (isPending) "STATUS: PENDING" else "STATUS: COMPLETED",
                        color = Color.White,
                        fontSize = 12.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
        }

        // Photos Gallery Carousel (Supports Local Files AND Remote HTTPS Storage URLs)
        if (photos.isNotEmpty()) {
            Card(
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                shape = RoundedCornerShape(16.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    Text(
                        text = "Vehicle Photo Gallery (${photos.size}) • Tap photo to zoom",
                        fontSize = 13.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    LazyRow(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        items(photos) { photo ->
                            val path = photo.localImagePath
                            val photoModel: Any? = when {
                                path.isBlank() -> null
                                path.startsWith("http://") || path.startsWith("https://") -> path
                                File(path).exists() -> File(path)
                                else -> null
                            }

                            if (photoModel != null) {
                                AsyncImage(
                                    model = photoModel,
                                    contentDescription = "Vehicle Photo",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(160.dp, 120.dp)
                                        .clip(RoundedCornerShape(12.dp))
                                        .clickable { activeLightboxPhoto = path }
                                )
                            }
                        }
                    }
                }
            }
        }

        // Details Card
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(16.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier.padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Text(
                    text = "Parking Details",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )

                DetailRow(
                    icon = Icons.Default.LocationOn,
                    label = "Parking Location",
                    value = session.parkingLocation.ifEmpty { "General Parking" }
                )

                DetailRow(
                    icon = Icons.Default.DirectionsCar,
                    label = "Slot Number",
                    value = session.slotNumber.ifEmpty { "Unassigned" }
                )

                DetailRow(
                    icon = Icons.Default.AccessTime,
                    label = "Entry Date & Time",
                    value = DateTimeFormatter.formatDateTime(session.entryDateTime)
                )

                if (session.removalDateTime != null) {
                    DetailRow(
                        icon = Icons.Default.Check,
                        label = "Removal Date & Time",
                        value = DateTimeFormatter.formatDateTime(session.removalDateTime)
                    )
                }

                val duration = DateTimeFormatter.formatDuration(
                    session.entryDateTime,
                    session.removalDateTime ?: System.currentTimeMillis()
                )
                DetailRow(
                    icon = Icons.Default.AccessTime,
                    label = "Total Parking Duration",
                    value = duration
                )

                if (session.notes.isNotBlank()) {
                    DetailRow(
                        icon = Icons.Default.Notes,
                        label = "Additional Notes",
                        value = session.notes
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
                    onClick = { viewModel.shareSessionOnWhatsApp(context, item) },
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

    // Lightbox Full Screen Photo Dialog
    val photoToZoom = activeLightboxPhoto
    if (photoToZoom != null) {
        LightboxPhotoDialog(
            photoPath = photoToZoom,
            onDismiss = { activeLightboxPhoto = null }
        )
    }

    // Edit Dialog (Supports Editing Registration Plate Number, Location, Slot, & Notes)
    if (showEditDialog) {
        var editVehicleNumber by remember { mutableStateOf(vehicle.displayVehicleNumber) }
        var editLocation by remember { mutableStateOf(session.parkingLocation) }
        var editSlot by remember { mutableStateOf(session.slotNumber) }
        var editNotes by remember { mutableStateOf(session.notes) }

        AlertDialog(
            onDismissRequest = { showEditDialog = false },
            title = { Text("Edit Vehicle Details", fontWeight = FontWeight.Bold) },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    OutlinedTextField(
                        value = editVehicleNumber,
                        onValueChange = { editVehicleNumber = it.uppercase() },
                        label = { Text("Vehicle Registration Plate") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editLocation,
                        onValueChange = { editLocation = it },
                        label = { Text("Parking Location") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editSlot,
                        onValueChange = { editSlot = it },
                        label = { Text("Slot Number") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                    OutlinedTextField(
                        value = editNotes,
                        onValueChange = { editNotes = it },
                        label = { Text("Additional Notes") },
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.updateParkingSession(
                            sessionId = session.id,
                            vehicleNumber = editVehicleNumber,
                            location = editLocation,
                            slotNumber = editSlot,
                            entryDateTime = session.entryDateTime,
                            notes = editNotes
                        )
                        Toast.makeText(context, "Details updated!", Toast.LENGTH_SHORT).show()
                        showEditDialog = false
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
    if (showDeleteConfirmDialog) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirmDialog = false },
            title = { Text("Delete Vehicle Record", fontWeight = FontWeight.Bold, color = DangerRed) },
            text = { Text("Are you sure you want to permanently delete this parking session record? This action cannot be undone.") },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.deleteParkingSession(session.id) {
                            Toast.makeText(context, "Record deleted", Toast.LENGTH_SHORT).show()
                            showDeleteConfirmDialog = false
                            onNavigateBack()
                        }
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
            contentDescription = null,
            tint = MaterialTheme.colorScheme.primary,
            modifier = Modifier.size(18.dp)
        )

        Spacer(modifier = Modifier.width(10.dp))

        Column {
            Text(
                text = label,
                fontSize = 11.sp,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = value,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold,
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}