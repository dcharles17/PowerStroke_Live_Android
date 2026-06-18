package com.powerstrokelive.app.ui.screens

import android.widget.Toast
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.layout.LayoutRepository
import com.powerstrokelive.app.shared.proto.TripLog
import com.powerstrokelive.app.shared.trip.TripLoggingRepository
import com.powerstrokelive.app.trip.TripExporter
import com.powerstrokelive.app.ui.components.ProFeaturePaywall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Trip History Screen (Pro Feature)
 *
 * Shows paywall for free users or trip history for Pro users
 */
@Composable
fun TripHistoryScreen(
    isProUser: Boolean,
    onUpgradeClick: () -> Unit,
    onDebugTogglePro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    tripLoggingRepository: TripLoggingRepository? = null,
    layoutRepository: LayoutRepository? = null,
    onTripClick: ((String) -> Unit)? = null
) {
    if (!isProUser) {
        // Show paywall for free users
        ProFeaturePaywall(
            featureName = "Trip Logging",
            featureDescription = "Record driving sessions with telemetry snapshots every 10 seconds. Track max values, averages, and alert events. Export trip data as JSON for analysis.",
            onUpgradeClick = onUpgradeClick,
            isProUser = isProUser,
            onDebugToggle = onDebugTogglePro,
            modifier = modifier
        )
    } else {
        // Show trip history for Pro users
        if (tripLoggingRepository != null && onTripClick != null) {
            TripHistoryContent(
                tripLoggingRepository = tripLoggingRepository,
                layoutRepository = layoutRepository,
                onTripClick = onTripClick,
                modifier = modifier
            )
        } else {
            Text(
                "Trip history requires TripLoggingRepository",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/**
 * Trip History Content for Pro users
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripHistoryContent(
    tripLoggingRepository: TripLoggingRepository,
    layoutRepository: LayoutRepository?,
    onTripClick: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val trips by tripLoggingRepository.tripsFlow.collectAsState(initial = emptyList())
    val isTripActive by tripLoggingRepository.isTripActive.collectAsState(initial = false)
    val activeTrip by tripLoggingRepository.activeTripFlow.collectAsState(initial = null)

    var showDeleteDialog by remember { mutableStateOf<TripLog?>(null) }
    var showManualControlDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trip History") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    // Export all button
                    if (trips.isNotEmpty()) {
                        IconButton(onClick = {
                            try {
                                TripExporter.shareAllTrips(context, trips)
                            } catch (e: Exception) {
                                Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                            }
                        }) {
                            Icon(Icons.Filled.Share, "Export All Trips")
                        }
                    }
                }
            )
        },
        floatingActionButton = {
            // Manual start/stop FAB
            FloatingActionButton(
                onClick = { showManualControlDialog = true },
                containerColor = if (isTripActive) {
                    MaterialTheme.colorScheme.error
                } else {
                    MaterialTheme.colorScheme.primary
                }
            ) {
                Icon(
                    imageVector = if (isTripActive) Icons.Filled.Close else Icons.Filled.PlayArrow,
                    contentDescription = if (isTripActive) "Stop Trip" else "Start Trip"
                )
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

            // Active trip indicator
            if (isTripActive && activeTrip != null) {
                item {
                    ActiveTripCard(activeTrip = activeTrip!!)
                }
            }

            // Empty state
            if (trips.isEmpty() && !isTripActive) {
                item {
                    EmptyState()
                }
            }

            // Trip cards
            items(trips) { trip ->
                TripCard(
                    trip = trip,
                    onClick = { onTripClick(trip.id) },
                    onDelete = { showDeleteDialog = trip },
                    onShare = {
                        try {
                            TripExporter.shareTrip(context, trip)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }
                )
            }

            item { Spacer(modifier = Modifier.height(80.dp)) } // Space for FAB
        }
    }

    // Delete confirmation dialog
    showDeleteDialog?.let { trip ->
        DeleteConfirmationDialog(
            trip = trip,
            onConfirm = {
                CoroutineScope(Dispatchers.IO).launch {
                    tripLoggingRepository.deleteTrip(trip.id)
                }
                showDeleteDialog = null
            },
            onDismiss = { showDeleteDialog = null }
        )
    }

    // Manual trip control dialog
    if (showManualControlDialog) {
        ManualTripControlDialog(
            isTripActive = isTripActive,
            onStartTrip = {
                CoroutineScope(Dispatchers.IO).launch {
                    // Get sensors from current dashboard layout
                    val sensorsToLog = layoutRepository?.getActiveLayout()?.sensors
                        ?: com.powerstrokelive.app.shared.model.SensorId.defaultDashboard()
                    tripLoggingRepository.startTrip("Manual Trip", null, sensorsToLog)
                }
                showManualControlDialog = false
            },
            onEndTrip = {
                CoroutineScope(Dispatchers.IO).launch {
                    tripLoggingRepository.endTrip()
                }
                showManualControlDialog = false
            },
            onDismiss = { showManualControlDialog = false }
        )
    }
}

/**
 * Active trip indicator card
 */
@Composable
private fun ActiveTripCard(activeTrip: TripLog) {
    val durationMinutes = remember(activeTrip.startTime) {
        (System.currentTimeMillis() - activeTrip.startTime) / 60000.0
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        ),
        modifier = Modifier.fillMaxWidth()
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = Icons.Filled.Info,
                    contentDescription = "Recording",
                    tint = MaterialTheme.colorScheme.error
                )
                Column {
                    Text(
                        text = "Trip in Progress",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format("%.1f", durationMinutes)} min • ${activeTrip.snapshotCount} snapshots",
                        style = MaterialTheme.typography.bodySmall
                    )
                }
            }
        }
    }
}

/**
 * Empty state when no trips
 */
@Composable
private fun EmptyState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Build,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Text(
            text = "No trips yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Trips are automatically logged when you connect to your OBD device",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Individual trip card
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun TripCard(
    trip: TripLog,
    onClick: () -> Unit,
    onDelete: () -> Unit,
    onShare: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.US) }

    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth()
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Header: Date and duration
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = dateFormat.format(Date(trip.startTime)),
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = "${String.format("%.1f", trip.durationMinutes)} minutes",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }

                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    IconButton(onClick = onShare) {
                        Icon(Icons.Filled.Share, "Share Trip")
                    }
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, "Delete Trip", tint = MaterialTheme.colorScheme.error)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Stats grid
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                TripStat(
                    label = "Max Coolant",
                    value = trip.maxCoolantTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                    unit = "°F"
                )
                TripStat(
                    label = "Max Oil",
                    value = trip.maxOilTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                    unit = "°F"
                )
                TripStat(
                    label = "Max Boost",
                    value = trip.maxBoost.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                    unit = "PSI"
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Snapshot and alert counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(4.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Info,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp),
                        tint = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "${trip.snapshotCount} snapshots",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (trip.alertCount > 0) {
                    Row(
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Filled.Warning,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.error
                        )
                        Text(
                            text = "${trip.alertCount} alerts",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.error
                        )
                    }
                }
            }
        }
    }
}

/**
 * Trip stat display
 */
@Composable
private fun TripStat(
    label: String,
    value: String,
    unit: String
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = unit,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/**
 * Delete confirmation dialog
 */
@Composable
private fun DeleteConfirmationDialog(
    trip: TripLog,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Delete Trip?") },
        text = {
            Text("Are you sure you want to delete the trip from ${dateFormat.format(Date(trip.startTime))}? This action cannot be undone.")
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

/**
 * Manual trip control dialog
 */
@Composable
private fun ManualTripControlDialog(
    isTripActive: Boolean,
    onStartTrip: () -> Unit,
    onEndTrip: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (isTripActive) "End Trip?" else "Start Trip?") },
        text = {
            Text(
                if (isTripActive) {
                    "End the current trip and save it to your trip history?"
                } else {
                    "Manually start a new trip? (Trips are normally started automatically when you connect to your OBD device)"
                }
            )
        },
        confirmButton = {
            Button(
                onClick = if (isTripActive) onEndTrip else onStartTrip,
                colors = if (isTripActive) {
                    ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error)
                } else {
                    ButtonDefaults.buttonColors()
                }
            ) {
                Text(if (isTripActive) "End Trip" else "Start Trip")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
