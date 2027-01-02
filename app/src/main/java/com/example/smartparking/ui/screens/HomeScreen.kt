package com.example.smartparking.ui.screens

import androidx.compose.foundation.background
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
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.DirectionsCar
import androidx.compose.material.icons.filled.Engineering
import androidx.compose.material.icons.filled.HourglassTop
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.smartparking.data.remote.CloudSyncManager
import com.example.smartparking.ui.components.AccessDeniedDialog
import com.example.smartparking.ui.components.ExpandableFabMenu
import com.example.smartparking.ui.components.VehicleCard
import com.example.smartparking.ui.theme.DangerRed
import com.example.smartparking.ui.theme.SuccessGreen
import com.example.smartparking.ui.theme.WarningOrange
import com.example.smartparking.ui.viewmodel.ParkingViewModel
import com.example.smartparking.util.AppUpdateInfo
import com.example.smartparking.util.DeviceManager
import com.example.smartparking.util.NewUpdateDialog
import com.example.smartparking.util.UpdateChecker

@Composable
fun HomeScreen(
    viewModel: ParkingViewModel,
    onNavigateToScan: () -> Unit,
    onNavigateToPending: () -> Unit,
    onNavigateToCompleted: () -> Unit,
    onNavigateToDetail: (Long) -> Unit,
    onNavigateToContractor: () -> Unit = {}
) {
    val context = LocalContext.current
    val stats by viewModel.dashboardStats.collectAsState()
    val pendingList by viewModel.pendingSessions.collectAsState()
    val overdueThreshold by viewModel.overdueThresholdDays.collectAsState()

    val allowParking by DeviceManager.allowParking.collectAsState()
    val allowContractor by DeviceManager.allowContractor.collectAsState()

    var availableUpdateInfo by remember { mutableStateOf<AppUpdateInfo?>(null) }
    var deniedModuleName by remember { mutableStateOf<String?>(null) }

    LaunchedEffect(Unit) {
        CloudSyncManager.forceSync(context)
        val info = UpdateChecker.checkForUpdate(context)
        if (info.hasUpdate) {
            availableUpdateInfo = info
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .background(MaterialTheme.colorScheme.background)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // CARD 1: SCAN VEHICLE (Primary)
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            if (!allowParking) {
                                deniedModuleName = "Parking Module"
                            } else {
                                onNavigateToScan()
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.primary),
                    elevation = CardDefaults.cardElevation(defaultElevation = 4.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(20.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(56.dp)
                                .clip(RoundedCornerShape(14.dp))
                                .background(MaterialTheme.colorScheme.secondary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.QrCodeScanner,
                                contentDescription = "Scan",
                                tint = Color.White,
                                modifier = Modifier.size(32.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(16.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Scan New Vehicle",
                                color = Color.White,
                                fontSize = 19.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Scan QR code or plate to register parked vehicle",
                                color = Color.White.copy(alpha = 0.8f),
                                fontSize = 13.sp
                            )
                        }
                    }
                }
            }

            // CONTRACTOR ENTRY QUICK CARD
            item {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(18.dp))
                        .clickable {
                            if (!allowContractor) {
                                deniedModuleName = "Contractor Module"
                            } else {
                                onNavigateToContractor()
                            }
                        },
                    colors = CardDefaults.cardColors(containerColor = Color(0xFF1E293B)),
                    elevation = CardDefaults.cardElevation(defaultElevation = 3.dp)
                ) {
                    Row(
                        modifier = Modifier.padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Box(
                            modifier = Modifier
                                .size(48.dp)
                                .clip(RoundedCornerShape(12.dp))
                                .background(Color(0xFF0284C7).copy(alpha = 0.2f)),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Default.Engineering,
                                contentDescription = "Contractor Entry",
                                tint = Color(0xFF38BDF8),
                                modifier = Modifier.size(26.dp)
                            )
                        }

                        Spacer(modifier = Modifier.width(14.dp))

                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "Contractor Entry & Passes",
                                color = Color.White,
                                fontSize = 16.sp,
                                fontWeight = FontWeight.Bold
                            )
                            Spacer(modifier = Modifier.height(2.dp))
                            Text(
                                text = "Register contractors, workers & focal person",
                                color = Color.LightGray,
                                fontSize = 12.sp
                            )
                        }
                    }
                }
            }

            // CARDS 2 & 3: PENDING & COMPLETED
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    // CARD 2: PENDING
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (!allowParking) {
                                    deniedModuleName = "Parking Module"
                                } else {
                                    onNavigateToPending()
                                }
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(WarningOrange.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.HourglassTop,
                                        contentDescription = null,
                                        tint = WarningOrange,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Text(
                                    text = "${stats.currentlyParkedPending}",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Pending",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Currently Parked",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }

                    // CARD 3: COMPLETED
                    Card(
                        modifier = Modifier
                            .weight(1f)
                            .clip(RoundedCornerShape(16.dp))
                            .clickable {
                                if (!allowParking) {
                                    deniedModuleName = "Parking Module"
                                } else {
                                    onNavigateToCompleted()
                                }
                            },
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
                    ) {
                        Column(modifier = Modifier.padding(16.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Box(
                                    modifier = Modifier
                                        .size(40.dp)
                                        .clip(RoundedCornerShape(10.dp))
                                        .background(SuccessGreen.copy(alpha = 0.15f)),
                                    contentAlignment = Alignment.Center
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.CheckCircle,
                                        contentDescription = null,
                                        tint = SuccessGreen,
                                        modifier = Modifier.size(22.dp)
                                    )
                                }

                                Text(
                                    text = "${stats.removedCompleted}",
                                    fontSize = 26.sp,
                                    fontWeight = FontWeight.Black,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }

                            Spacer(modifier = Modifier.height(12.dp))

                            Text(
                                text = "Completed",
                                fontSize = 15.sp,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.onSurface
                            )
                            Text(
                                text = "Vehicles Removed",
                                fontSize = 12.sp,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // STATS SUMMARY GRID
            item {
                Text(
                    text = "Dashboard Summary",
                    fontSize = 16.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }

            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    StatMiniBox(
                        modifier = Modifier.weight(1f),
                        title = "Total Registered",
                        count = stats.totalRegisteredVehicles,
                        icon = Icons.Default.DirectionsCar,
                        accentColor = MaterialTheme.colorScheme.primary
                    )

                    StatMiniBox(
                        modifier = Modifier.weight(1f),
                        title = "Overdue (> $overdueThreshold Days)",
                        count = stats.overdueVehicles,
                        icon = Icons.Default.Warning,
                        accentColor = DangerRed
                    )
                }
            }

            // RECENT PENDING VEHICLES PREVIEW
            item {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        text = "Recently Parked Pending",
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onSurface
                    )

                    TextButton(onClick = {
                        if (!allowParking) {
                            deniedModuleName = "Parking Module"
                        } else {
                            onNavigateToPending()
                        }
                    }) {
                        Text(text = "See All", color = MaterialTheme.colorScheme.primary)
                    }
                }
            }

            if (pendingList.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            contentAlignment = Alignment.Center
                        ) {
                            Text(
                                text = "No pending vehicles currently parked.",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                fontSize = 14.sp
                            )
                        }
                    }
                }
            } else {
                items(pendingList.take(3)) { fullSession ->
                    VehicleCard(
                        fullSession = fullSession,
                        overdueThresholdDays = overdueThreshold,
                        onRemoveClick = {
                            if (!allowParking) {
                                deniedModuleName = "Parking Module"
                            } else {
                                viewModel.markVehicleAsCompleted(fullSession.session.id)
                            }
                        },
                        onShareWhatsAppClick = { viewModel.shareSessionOnWhatsApp(context, fullSession) },
                        onCardClick = {
                            if (!allowParking) {
                                deniedModuleName = "Parking Module"
                            } else {
                                onNavigateToDetail(fullSession.session.id)
                            }
                        }
                    )
                }
            }
        }

        // Quick Action Expandable Floating Action Button (FAB Menu)
        Box(
            modifier = Modifier
                .align(Alignment.BottomEnd)
                .padding(16.dp)
        ) {
            ExpandableFabMenu(
                onTakePhotoClick = {
                    if (!allowParking) {
                        deniedModuleName = "Parking Module"
                    } else {
                        onNavigateToScan()
                    }
                },
                onManualEntryClick = {
                    if (!allowParking) {
                        deniedModuleName = "Parking Module"
                    } else {
                        onNavigateToScan()
                    }
                }
            )
        }
    }

    // Access Denied Dialog Modal
    val deniedModule = deniedModuleName
    if (deniedModule != null) {
        AccessDeniedDialog(
            moduleName = deniedModule,
            onDismiss = { deniedModuleName = null }
        )
    }

    // Auto In-App Update Dialog
    val updateInfo = availableUpdateInfo
    if (updateInfo != null) {
        NewUpdateDialog(
            updateInfo = updateInfo,
            onUpdateClick = {},
            onDismiss = { availableUpdateInfo = null }
        )
    }
}

@Composable
private fun StatMiniBox(
    modifier: Modifier = Modifier,
    title: String,
    count: Int,
    icon: ImageVector,
    accentColor: Color
) {
    Card(
        modifier = modifier,
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        elevation = CardDefaults.cardElevation(defaultElevation = 1.dp)
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(
                modifier = Modifier
                    .size(36.dp)
                    .clip(RoundedCornerShape(8.dp))
                    .background(accentColor.copy(alpha = 0.15f)),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = accentColor,
                    modifier = Modifier.size(20.dp)
                )
            }

            Spacer(modifier = Modifier.width(10.dp))

            Column {
                Text(
                    text = "$count",
                    fontSize = 20.sp,
                    fontWeight = FontWeight.Bold,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = title,
                    fontSize = 11.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}