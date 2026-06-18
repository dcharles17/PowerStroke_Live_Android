package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.proto.VehicleProfile
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import com.powerstrokelive.app.ui.components.ProFeaturePaywall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Vehicle Profiles Screen (Pro Feature 8)
 *
 * Shows paywall for free users or vehicle profile management for Pro users
 */
@Composable
fun VehicleProfilesScreen(
    isProUser: Boolean,
    onUpgradeClick: () -> Unit,
    onDebugTogglePro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    vehicleProfileRepository: VehicleProfileRepository? = null,
    onAddVehicleClick: (() -> Unit)? = null,
    onEditVehicleClick: ((String) -> Unit)? = null
) {
    if (!isProUser) {
        // Show paywall for free users
        ProFeaturePaywall(
            featureName = "Multi-Vehicle Profiles",
            featureDescription = "Save different configurations for each vehicle you own. Automatically detect supported sensors and restore settings when switching between vehicles. Custom layouts and alert thresholds per vehicle.",
            onUpgradeClick = onUpgradeClick,
            isProUser = isProUser,
            onDebugToggle = onDebugTogglePro,
            modifier = modifier
        )
    } else {
        // Show vehicle profiles for Pro users
        if (vehicleProfileRepository != null && onAddVehicleClick != null && onEditVehicleClick != null) {
            VehicleProfilesContent(
                vehicleProfileRepository = vehicleProfileRepository,
                onAddVehicleClick = onAddVehicleClick,
                onEditVehicleClick = onEditVehicleClick,
                modifier = modifier
            )
        } else {
            Text(
                "Vehicle profiles require repository and navigation callbacks",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/**
 * Vehicle Profiles Content for Pro users
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehicleProfilesContent(
    vehicleProfileRepository: VehicleProfileRepository,
    onAddVehicleClick: () -> Unit,
    onEditVehicleClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val vehicles by vehicleProfileRepository.vehiclesFlow.collectAsState(initial = emptyList())
    val activeVehicleId by vehicleProfileRepository.activeVehicleIdFlow.collectAsState(initial = null)

    var showDeleteDialog by remember { mutableStateOf<VehicleProfile?>(null) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Vehicle Profiles") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
            )
        },
        floatingActionButton = {
            FloatingActionButton(
                onClick = onAddVehicleClick,
                containerColor = MaterialTheme.colorScheme.primary
            ) {
                Icon(Icons.Filled.Add, "Add Vehicle")
            }
        },
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Empty state
            if (vehicles.isEmpty()) {
                item {
                    EmptyVehiclesState()
                }
            }

            // Vehicle cards
            items(vehicles) { vehicle ->
                VehicleProfileCard(
                    vehicle = vehicle,
                    isActive = vehicle.id == activeVehicleId,
                    onSetActive = {
                        CoroutineScope(Dispatchers.IO).launch {
                            vehicleProfileRepository.setActiveVehicle(vehicle.id)
                        }
                    },
                    onEdit = { onEditVehicleClick(vehicle.id) },
                    onDelete = { showDeleteDialog = vehicle }
                )
            }

            item { Spacer(modifier = Modifier.height(80.dp)) } // Space for FAB
        }
    }

    // Delete confirmation dialog
    showDeleteDialog?.let { vehicle ->
        DeleteVehicleDialog(
            vehicle = vehicle,
            onConfirm = {
                CoroutineScope(Dispatchers.IO).launch {
                    vehicleProfileRepository.deleteProfile(vehicle.id)
                }
                showDeleteDialog = null
            },
            onDismiss = { showDeleteDialog = null }
        )
    }
}

/**
 * Empty state when no vehicles
 */
@Composable
private fun EmptyVehiclesState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Build, // DirectionsCar not available, using Build
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Text(
            text = "No vehicles yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Add your first vehicle to save custom settings and layouts",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Individual vehicle profile card
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun VehicleProfileCard(
    vehicle: VehicleProfile,
    isActive: Boolean,
    onSetActive: () -> Unit,
    onEdit: () -> Unit,
    onDelete: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    Card(
        onClick = { if (!isActive) onSetActive() },
        modifier = Modifier.fillMaxWidth(),
        colors = if (isActive) {
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.primaryContainer
            )
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Nickname and active indicator
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    if (isActive) {
                        Icon(
                            imageVector = Icons.Filled.CheckCircle,
                            contentDescription = "Active Vehicle",
                            tint = MaterialTheme.colorScheme.primary
                        )
                    }
                    Column {
                        Text(
                            text = vehicle.nickname,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${vehicle.year} ${vehicle.make} ${vehicle.model}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onEdit) {
                        Icon(Icons.Filled.Edit, "Edit Vehicle")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(
                            Icons.Filled.Delete,
                            "Delete Vehicle",
                            tint = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Vehicle details
            Column(
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                if (vehicle.vin.isNotEmpty()) {
                    VehicleDetailRow(
                        icon = Icons.Filled.Info,
                        label = "VIN",
                        value = vehicle.vin
                    )
                }

                VehicleDetailRow(
                    icon = Icons.Filled.Settings,
                    label = "Supported Sensors",
                    value = if (vehicle.supportedSensorIdsCount > 0) {
                        "${vehicle.supportedSensorIdsCount} sensors"
                    } else {
                        "Not detected yet"
                    }
                )

                if (vehicle.customLayoutId.isNotEmpty()) {
                    VehicleDetailRow(
                        icon = Icons.Filled.Star,
                        label = "Custom Layout",
                        value = "Enabled"
                    )
                }

                if (vehicle.lastUsed > 0) {
                    VehicleDetailRow(
                        icon = Icons.Filled.Info,
                        label = "Last Used",
                        value = dateFormat.format(Date(vehicle.lastUsed))
                    )
                }
            }
        }
    }
}

/**
 * Vehicle detail row with icon
 */
@Composable
private fun VehicleDetailRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String
) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            imageVector = icon,
            contentDescription = null,
            modifier = Modifier.size(16.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "$label: ",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = value,
            style = MaterialTheme.typography.bodySmall,
            fontWeight = FontWeight.Medium
        )
    }
}

/**
 * Delete vehicle confirmation dialog
 */
@Composable
private fun DeleteVehicleDialog(
    vehicle: VehicleProfile,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Vehicle?") },
        text = {
            Text("Are you sure you want to delete \"${vehicle.nickname}\"? This will remove all saved settings, layouts, and alert thresholds for this vehicle. This action cannot be undone.")
        },
        confirmButton = {
            TextButton(onClick = onConfirm) {
                Text("Delete", color = MaterialTheme.colorScheme.error)
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
