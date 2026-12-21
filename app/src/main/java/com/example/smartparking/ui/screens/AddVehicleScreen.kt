package com.example.smartparking.ui.screens

import android.app.DatePickerDialog
import android.app.TimePickerDialog
import android.net.Uri
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.CalendarToday
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Notes
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.Pin
import androidx.compose.material.icons.filled.Save
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.core.content.FileProvider
import coil.compose.AsyncImage
import com.example.smartparking.data.local.ImageStorageManager
import com.example.smartparking.data.model.RegisterCheckResult
import com.example.smartparking.ui.components.AlreadyParkedDialog
import com.example.smartparking.ui.components.RepeatVehicleDialog
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.DateTimeFormatter
import java.io.File
import java.util.Calendar

@Composable
fun AddVehicleScreen(
    initialVehicleNumber: String = "",
    initialPhotoPath: String? = null,
    viewModel: ParkingViewModel,
    onSaveSuccess: () -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToHistory: (String) -> Unit
) {
    val context = LocalContext.current

    var vehicleNumber by remember { mutableStateOf(initialVehicleNumber) }
    var photoPaths by remember {
        mutableStateOf(if (!initialPhotoPath.isNullOrBlank()) listOf(initialPhotoPath) else emptyList<String>())
    }
    var location by remember { mutableStateOf("Basement 1") }
    var slotNumber by remember { mutableStateOf("") }
    var entryTimestamp by remember { mutableLongStateOf(System.currentTimeMillis()) }
    var notes by remember { mutableStateOf("") }

    val registrationCheck by viewModel.registrationCheckResult.collectAsState()

    // Gallery Picker Launcher
    val galleryLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.GetMultipleContents(),
        onResult = { uris: List<Uri> ->
            val savedPaths = uris.mapNotNull { uri ->
                ImageStorageManager.saveImageFromUri(context, uri)
            }
            if (savedPaths.isNotEmpty()) {
                photoPaths = photoPaths + savedPaths
            }
        }
    )

    // Camera Capture Launcher
    var tempCameraUri by remember { mutableStateOf<Uri?>(null) }
    val cameraLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.TakePicture(),
        onResult = { success ->
            if (success && tempCameraUri != null) {
                val savedPath = ImageStorageManager.saveImageFromUri(context, tempCameraUri!!)
                if (savedPath != null) {
                    photoPaths = photoPaths + savedPath
                }
            }
        }
    )

    val quickLocations = listOf("Basement 1", "Basement 2", "Tower A", "Tower B", "Ground Floor", "Mall Parking")

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .verticalScroll(rememberScrollState())
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Text(
            text = "Register Parked Vehicle",
            fontSize = 20.sp,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )

        // FIELD 1: VEHICLE NUMBER PLATE
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.DirectionsCar,
                        contentDescription = null,
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "1. Vehicle Registration Plate *",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = vehicleNumber,
                    onValueChange = { vehicleNumber = it.uppercase() },
                    placeholder = { Text("e.g. ABC 12345 or UAE DUBAI B 54321") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        // FIELD 2: ADD PICTURES (MANDATORY)
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier
                .fillMaxWidth()
                .border(
                    width = if (photoPaths.isEmpty()) 1.5.dp else 0.dp,
                    color = if (photoPaths.isEmpty()) MaterialTheme.colorScheme.error else Color.Transparent,
                    shape = RoundedCornerShape(14.dp)
                )
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(
                        imageVector = Icons.Default.AddAPhoto,
                        contentDescription = null,
                        tint = if (photoPaths.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary,
                        modifier = Modifier.size(20.dp)
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "2. Vehicle Photos * (Mandatory)",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold,
                        color = if (photoPaths.isEmpty()) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                Text(
                    text = "A picture showing the vehicle number plate is required before saving.",
                    fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    OutlinedButton(
                        onClick = {
                            val file = File(context.cacheDir, "camera_photo_${System.currentTimeMillis()}.jpg")
                            val uri = FileProvider.getUriForFile(
                                context,
                                "${context.packageName}.fileprovider",
                                file
                            )
                            tempCameraUri = uri
                            cameraLauncher.launch(uri)
                        },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Take Photo", fontSize = 12.sp)
                    }

                    OutlinedButton(
                        onClick = { galleryLauncher.launch("image/*") },
                        modifier = Modifier.weight(1f),
                        shape = RoundedCornerShape(10.dp)
                    ) {
                        Icon(Icons.Default.PhotoLibrary, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Gallery", fontSize = 12.sp)
                    }
                }

                if (photoPaths.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(12.dp))
                    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        items(photoPaths) { path ->
                            Box(modifier = Modifier.size(90.dp)) {
                                AsyncImage(
                                    model = File(path),
                                    contentDescription = "Vehicle Preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(90.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                )

                                // Delete Photo Button Overlay
                                Box(
                                    modifier = Modifier
                                        .size(24.dp)
                                        .align(Alignment.TopEnd)
                                        .clip(CircleShape)
                                        .background(Color.Red)
                                        .clickable { photoPaths = photoPaths - path },
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.Close,
                                        contentDescription = "Delete Photo",
                                        tint = Color.White,
                                        modifier = Modifier.size(16.dp)
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }

        // FIELD 3: ADD LOCATION
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.LocationOn, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "3. Parking Location",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = location,
                    onValueChange = { location = it },
                    placeholder = { Text("e.g. Basement 1, Tower A") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Quick Chips
                LazyRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(quickLocations) { item ->
                        FilterChip(
                            selected = location == item,
                            onClick = { location = item },
                            label = { Text(item, fontSize = 11.sp) }
                        )
                    }
                }
            }
        }

        // FIELD 4: ADD SLOT NUMBER
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Pin, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "4. Parking Slot Number",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = slotNumber,
                    onValueChange = { slotNumber = it.uppercase() },
                    placeholder = { Text("e.g. A-102, B-205, Slot 45") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        // FIELD 5: ADD DATE AND TIME
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.CalendarToday, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "5. Parking Date & Time",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = DateTimeFormatter.formatDateTime(entryTimestamp),
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )

                    OutlinedButton(
                        onClick = {
                            val cal = Calendar.getInstance().apply { timeInMillis = entryTimestamp }
                            DatePickerDialog(
                                context,
                                { _, y, m, d ->
                                    val newCal = Calendar.getInstance().apply {
                                        timeInMillis = entryTimestamp
                                        set(Calendar.YEAR, y)
                                        set(Calendar.MONTH, m)
                                        set(Calendar.DAY_OF_MONTH, d)
                                    }
                                    TimePickerDialog(
                                        context,
                                        { _, hour, min ->
                                            newCal.set(Calendar.HOUR_OF_DAY, hour)
                                            newCal.set(Calendar.MINUTE, min)
                                            entryTimestamp = newCal.timeInMillis
                                        },
                                        cal.get(Calendar.HOUR_OF_DAY),
                                        cal.get(Calendar.MINUTE),
                                        false
                                    ).show()
                                },
                                cal.get(Calendar.YEAR),
                                cal.get(Calendar.MONTH),
                                cal.get(Calendar.DAY_OF_MONTH)
                            ).show()
                        },
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Text("Edit Time", fontSize = 12.sp)
                    }
                }
            }
        }

        // FIELD 6: NOTES
        Card(
            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
            shape = RoundedCornerShape(14.dp),
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(modifier = Modifier.padding(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Icon(Icons.Default.Notes, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = "6. Additional Notes",
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Bold
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = notes,
                    onValueChange = { notes = it },
                    placeholder = { Text("Optional notes or condition of vehicle") },
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(10.dp)
                )
            }
        }

        // SAVE VEHICLE BUTTON
        Button(
            onClick = {
                if (vehicleNumber.isBlank()) {
                    Toast.makeText(context, "Please enter a valid vehicle registration number.", Toast.LENGTH_SHORT).show()
                } else if (photoPaths.isEmpty()) {
                    Toast.makeText(
                        context,
                        "⚠️ Vehicle photo is mandatory! Please take or attach a photo showing the number plate.",
                        Toast.LENGTH_LONG
                    ).show()
                } else {
                    viewModel.checkVehicleRegistration(vehicleNumber)
                }
            },
            colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.secondary),
            modifier = Modifier
                .fillMaxWidth()
                .height(52.dp),
            shape = RoundedCornerShape(12.dp)
        ) {
            Icon(Icons.Default.Save, contentDescription = null)
            Spacer(modifier = Modifier.width(8.dp))
            Text(text = "SAVE VEHICLE", fontSize = 16.sp, fontWeight = FontWeight.Bold)
        }
    }

    // Handle Registration Checks & Modals
    when (val result = registrationCheck) {
        is RegisterCheckResult.Success -> {
            LaunchedEffect(result) {
                viewModel.confirmNewParkingSession(
                    rawVehicleNumber = vehicleNumber,
                    location = location,
                    slotNumber = slotNumber,
                    entryDateTime = entryTimestamp,
                    notes = notes,
                    photoPaths = photoPaths,
                    onSuccess = {
                        Toast.makeText(context, "Vehicle Saved Successfully!", Toast.LENGTH_SHORT).show()
                        onSaveSuccess()
                    }
                )
            }
        }

        is RegisterCheckResult.AlreadyPending -> {
            AlreadyParkedDialog(
                activeSession = result.activeSession,
                onViewSession = { sessionId ->
                    viewModel.clearRegistrationCheck()
                    onNavigateToDetail(sessionId)
                },
                onDismiss = { viewModel.clearRegistrationCheck() }
            )
        }

        is RegisterCheckResult.RepeatVehicleDetected -> {
            RepeatVehicleDialog(
                vehicle = result.vehicle,
                previousSessions = result.previousSessions,
                onRegisterNewParking = {
                    viewModel.checkVehicleRegistration(
                        rawVehicleNumber = vehicleNumber,
                        bypassRepeatCheck = true
                    )
                },
                onViewHistory = {
                    viewModel.clearRegistrationCheck()
                    onNavigateToHistory(vehicleNumber)
                },
                onDismiss = { viewModel.clearRegistrationCheck() }
            )
        }

        is RegisterCheckResult.Error -> {
            Toast.makeText(context, result.message, Toast.LENGTH_SHORT).show()
            viewModel.clearRegistrationCheck()
        }

        null -> {}
    }
}