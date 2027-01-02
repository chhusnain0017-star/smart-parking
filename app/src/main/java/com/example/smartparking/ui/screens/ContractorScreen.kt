package com.example.smartparking.ui.screens

import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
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
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Business
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.Event
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Login
import androidx.compose.material.icons.filled.Logout
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FloatingActionButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartparking.data.local.AppDatabase
import com.example.smartparking.data.model.ContractorEntity
import com.example.smartparking.data.remote.FirebaseSyncManager
import com.example.smartparking.ui.components.AccessDeniedDialog
import com.example.smartparking.util.DeviceManager
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ContractorScreen(
    onNavigateBack: () -> Unit
) {
    val allowContractor by DeviceManager.allowContractor.collectAsState()

    if (!allowContractor) {
        AccessDeniedDialog(
            moduleName = "Contractor Module",
            onDismiss = onNavigateBack
        )
        return
    }

    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val db = remember { AppDatabase.getInstance(context) }
    val contractors by db.contractorDao().getAllContractorsFlow().collectAsState(initial = emptyList())

    var showForm by remember { mutableStateOf(false) }
    var searchQuery by remember { mutableStateOf("") }

    // Form fields
    val todayDate = remember { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date()) }
    var entryDate by remember { mutableStateOf(todayDate) }
    var companyName by remember { mutableStateOf("") }
    var noOfWorkers by remember { mutableStateOf("1") }
    var workDescription by remember { mutableStateOf("") }
    var workLocation by remember { mutableStateOf("") }
    var focalPerson by remember { mutableStateOf("") }
    var contactNumber by remember { mutableStateOf("") }

    val filteredContractors = contractors.filter { c ->
        c.companyName.contains(searchQuery, ignoreCase = true) ||
                c.focalPerson.contains(searchQuery, ignoreCase = true) ||
                c.workLocation.contains(searchQuery, ignoreCase = true) ||
                c.entryDateStr.contains(searchQuery, ignoreCase = true)
    }

    val activeCount = contractors.count { it.status == ContractorEntity.STATUS_ACTIVE }

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Column {
                        Text(
                            "Contractor Entry & Passes",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold,
                            color = Color.White
                        )
                        Text(
                            "$activeCount Active On Site",
                            style = MaterialTheme.typography.labelSmall,
                            color = Color(0xFF10B981)
                        )
                    }
                },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.Default.ArrowBack, contentDescription = "Back", tint = Color.White)
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(containerColor = Color(0xFF131C38))
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = { showForm = !showForm },
                containerColor = if (showForm) Color(0xFFEF4444) else Color(0xFF0284C7),
                contentColor = Color.White,
                shape = CircleShape
            ) {
                Icon(if (showForm) Icons.Default.Close else Icons.Default.Add, contentDescription = "Toggle Form")
            }
        },
        containerColor = Color(0xFF0B1329)
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(horizontal = 16.dp, vertical = 12.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Search Bar Item
            item {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    modifier = Modifier.fillMaxWidth(),
                    placeholder = { Text("Search contractor, company, date, location...", color = Color.Gray, fontSize = 12.sp) },
                    leadingIcon = { Icon(Icons.Default.Search, contentDescription = null, tint = Color.Gray) },
                    shape = RoundedCornerShape(16.dp),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = Color(0xFF0284C7),
                        unfocusedBorderColor = Color(0xFF1E293B),
                        focusedContainerColor = Color(0xFF131C38),
                        unfocusedContainerColor = Color(0xFF131C38),
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White
                    ),
                    singleLine = true
                )
            }

            // Registration Form Card Item
            if (showForm) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(24.dp),
                        colors = CardDefaults.cardColors(containerColor = Color(0xFF131C38)),
                        elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Text(
                                "New Contractor Entry Registration",
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White,
                                fontSize = 15.sp
                            )
                            Spacer(modifier = Modifier.height(12.dp))

                            // ENTRY DATE FIELD
                            ContractorTextField(
                                value = entryDate,
                                onValueChange = { entryDate = it },
                                label = "Entry Date (YYYY-MM-DD)",
                                icon = Icons.Default.Event
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            ContractorTextField(
                                value = companyName,
                                onValueChange = { companyName = it },
                                label = "Company Name",
                                icon = Icons.Default.Business
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            ContractorTextField(
                                value = noOfWorkers,
                                onValueChange = { noOfWorkers = it },
                                label = "No. of Workers",
                                icon = Icons.Default.Engineering,
                                keyboardType = KeyboardType.Number
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            ContractorTextField(
                                value = workDescription,
                                onValueChange = { workDescription = it },
                                label = "Work Description",
                                icon = Icons.Default.Description
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            ContractorTextField(
                                value = workLocation,
                                onValueChange = { workLocation = it },
                                label = "Work Location",
                                icon = Icons.Default.LocationOn
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            ContractorTextField(
                                value = focalPerson,
                                onValueChange = { focalPerson = it },
                                label = "Focal Person",
                                icon = Icons.Default.Person
                            )
                            Spacer(modifier = Modifier.height(8.dp))

                            ContractorTextField(
                                value = contactNumber,
                                onValueChange = { contactNumber = it },
                                label = "Contact Number",
                                icon = Icons.Default.Phone,
                                keyboardType = KeyboardType.Phone
                            )
                            Spacer(modifier = Modifier.height(16.dp))

                            Button(
                                onClick = {
                                    if (companyName.isBlank() || focalPerson.isBlank()) {
                                        Toast.makeText(context, "Please fill Company Name and Focal Person", Toast.LENGTH_SHORT).show()
                                        return@Button
                                    }
                                    val now = System.currentTimeMillis()
                                    val finalDateStr = entryDate.trim().ifBlank { SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(now)) }
                                    val workers = noOfWorkers.toIntOrNull() ?: 1
                                    val firestoreId = now.toString()

                                    val entity = ContractorEntity(
                                        firestoreId = firestoreId,
                                        companyName = companyName.trim(),
                                        noOfWorkers = workers,
                                        workDescription = workDescription.trim(),
                                        workLocation = workLocation.trim(),
                                        focalPerson = focalPerson.trim(),
                                        contactNumber = contactNumber.trim(),
                                        timeIn = now,
                                        status = ContractorEntity.STATUS_ACTIVE,
                                        entryDateStr = finalDateStr
                                    )

                                    scope.launch(Dispatchers.IO) {
                                        db.contractorDao().insertContractor(entity)
                                        FirebaseSyncManager.syncContractorToFirestore(
                                            firestoreId = firestoreId,
                                            companyName = entity.companyName,
                                            noOfWorkers = entity.noOfWorkers,
                                            workDescription = entity.workDescription,
                                            workLocation = entity.workLocation,
                                            focalPerson = entity.focalPerson,
                                            contactNumber = entity.contactNumber,
                                            timeIn = entity.timeIn,
                                            status = entity.status,
                                            entryDateStr = entity.entryDateStr
                                        )
                                    }

                                    Toast.makeText(context, "Contractor Entry Registered!", Toast.LENGTH_SHORT).show()
                                    companyName = ""
                                    noOfWorkers = "1"
                                    workDescription = ""
                                    workLocation = ""
                                    focalPerson = ""
                                    contactNumber = ""
                                    entryDate = todayDate
                                    showForm = false
                                },
                                modifier = Modifier.fillMaxWidth().height(48.dp),
                                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF10B981)),
                                shape = RoundedCornerShape(16.dp)
                            ) {
                                Icon(Icons.Default.CheckCircle, contentDescription = null, tint = Color.White)
                                Spacer(modifier = Modifier.width(8.dp))
                                Text("SAVE CONTRACTOR ENTRY", fontWeight = FontWeight.ExtraBold, color = Color.White, fontSize = 13.sp)
                            }
                        }
                    }
                }
            }

            // List of Contractors Header
            item {
                Text(
                    text = "Registered Contractor Passes",
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color.White
                )
            }

            // Contractor List Cards
            if (filteredContractors.isEmpty()) {
                item {
                    Box(modifier = Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                        Text("No contractors on record.", color = Color.Gray, fontSize = 13.sp)
                    }
                }
            } else {
                items(filteredContractors, key = { it.id }) { c ->
                    ContractorCardItem(
                        contractor = c,
                        onCheckOut = {
                            val now = System.currentTimeMillis()
                            scope.launch(Dispatchers.IO) {
                                val updated = c.copy(
                                    status = ContractorEntity.STATUS_CHECKED_OUT,
                                    timeOut = now
                                )
                                db.contractorDao().updateContractor(updated)
                                FirebaseSyncManager.syncContractorToFirestore(
                                    firestoreId = c.firestoreId,
                                    companyName = c.companyName,
                                    noOfWorkers = c.noOfWorkers,
                                    workDescription = c.workDescription,
                                    workLocation = c.workLocation,
                                    focalPerson = c.focalPerson,
                                    contactNumber = c.contactNumber,
                                    timeIn = c.timeIn,
                                    timeOut = now,
                                    status = ContractorEntity.STATUS_CHECKED_OUT,
                                    entryDateStr = c.entryDateStr
                                )
                            }
                            Toast.makeText(context, "Contractor Checked Out!", Toast.LENGTH_SHORT).show()
                        }
                    )
                }
            }
        }
    }
}

@Composable
fun ContractorTextField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    icon: ImageVector,
    keyboardType: KeyboardType = KeyboardType.Text
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        label = { Text(label, fontSize = 11.sp, color = Color.Gray) },
        leadingIcon = { Icon(icon, contentDescription = null, tint = Color(0xFF0284C7), modifier = Modifier.size(18.dp)) },
        singleLine = true,
        keyboardOptions = KeyboardOptions(keyboardType = keyboardType),
        shape = RoundedCornerShape(14.dp),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = Color(0xFF0284C7),
            unfocusedBorderColor = Color(0xFF1E293B),
            focusedContainerColor = Color(0xFF0B1329),
            unfocusedContainerColor = Color(0xFF0B1329),
            focusedTextColor = Color.White,
            unfocusedTextColor = Color.White
        )
    )
}

@Composable
fun ContractorCardItem(
    contractor: ContractorEntity,
    onCheckOut: () -> Unit
) {
    val isActive = contractor.status == ContractorEntity.STATUS_ACTIVE
    val dateDisplay = remember(contractor.entryDateStr, contractor.timeIn) {
        if (contractor.entryDateStr.isNotBlank()) contractor.entryDateStr else SimpleDateFormat("yyyy-MM-dd", Locale.getDefault()).format(Date(contractor.timeIn))
    }
    val timeInStr = remember(contractor.timeIn) {
        SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(contractor.timeIn))
    }
    val timeOutStr = remember(contractor.timeOut) {
        contractor.timeOut?.let { SimpleDateFormat("hh:mm:ss a", Locale.getDefault()).format(Date(it)) } ?: "N/A"
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF131C38)),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            // Top Row: Company & Status Badge
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Box(
                        modifier = Modifier
                            .size(40.dp)
                            .clip(RoundedCornerShape(12.dp))
                            .background(if (isActive) Color(0xFF10B981).copy(alpha = 0.2f) else Color.Gray.copy(alpha = 0.2f)),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            Icons.Default.Engineering,
                            contentDescription = null,
                            tint = if (isActive) Color(0xFF10B981) else Color.Gray,
                            modifier = Modifier.size(22.dp)
                        )
                    }
                    Spacer(modifier = Modifier.width(10.dp))
                    Column {
                        Text(
                            contractor.companyName,
                            fontWeight = FontWeight.ExtraBold,
                            color = Color.White,
                            fontSize = 15.sp
                        )
                        Text(
                            "Workers: ${contractor.noOfWorkers} • Loc: ${contractor.workLocation}",
                            fontSize = 11.sp,
                            color = Color(0xFF38BDF8),
                            fontWeight = FontWeight.SemiBold
                        )
                    }
                }

                Surface(
                    color = if (isActive) Color(0xFF10B981).copy(alpha = 0.15f) else Color.Gray.copy(alpha = 0.15f),
                    shape = RoundedCornerShape(20.dp)
                ) {
                    Text(
                        if (isActive) "ACTIVE" else "CHECKED OUT",
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        fontSize = 9.sp,
                        fontWeight = FontWeight.ExtraBold,
                        color = if (isActive) Color(0xFF10B981) else Color.LightGray
                    )
                }
            }

            Spacer(modifier = Modifier.height(10.dp))

            // Details Container Box
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(Color(0xFF0B1329), RoundedCornerShape(16.dp))
                    .padding(12.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text("📝 Work: ${contractor.workDescription}", fontSize = 11.sp, color = Color.White, fontWeight = FontWeight.Medium)
                Text("👤 Focal Person: ${contractor.focalPerson} (${contractor.contactNumber})", fontSize = 11.sp, color = Color.White)

                Spacer(modifier = Modifier.height(2.dp))

                // PROMINENT ENTRY DATE & TIME IN / TIME OUT HIGHLIGHTED ROW
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Surface(
                        color = Color(0xFFF59E0B).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Event, contentDescription = null, tint = Color(0xFFF59E0B), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Date: $dateDisplay", fontSize = 10.sp, color = Color(0xFFF59E0B), fontWeight = FontWeight.ExtraBold)
                        }
                    }

                    Surface(
                        color = Color(0xFF0284C7).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Login, contentDescription = null, tint = Color(0xFF38BDF8), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("In: $timeInStr", fontSize = 10.sp, color = Color(0xFF38BDF8), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }

                if (!isActive) {
                    Surface(
                        color = Color(0xFF10B981).copy(alpha = 0.15f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(Icons.Default.Logout, contentDescription = null, tint = Color(0xFF10B981), modifier = Modifier.size(12.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Time Out: $timeOutStr", fontSize = 10.sp, color = Color(0xFF10B981), fontWeight = FontWeight.ExtraBold)
                        }
                    }
                }
            }

            if (isActive) {
                Spacer(modifier = Modifier.height(10.dp))
                Button(
                    onClick = onCheckOut,
                    modifier = Modifier.fillMaxWidth(),
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF0284C7)),
                    shape = RoundedCornerShape(14.dp)
                ) {
                    Icon(Icons.Default.CheckCircle, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("CHECK OUT CONTRACTOR", fontSize = 11.sp, fontWeight = FontWeight.ExtraBold)
                }
            }
        }
    }
}