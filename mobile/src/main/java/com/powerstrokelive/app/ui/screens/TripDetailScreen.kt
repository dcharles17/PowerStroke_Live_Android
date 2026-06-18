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
import com.powerstrokelive.app.shared.proto.TripLog
import com.powerstrokelive.app.shared.trip.TripLoggingRepository
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import com.powerstrokelive.app.trip.TripExporter
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Trip Detail Screen
 *
 * Shows detailed statistics and data for a specific trip
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun TripDetailScreen(
    tripId: String,
    tripLoggingRepository: TripLoggingRepository,
    vehicleProfileRepository: VehicleProfileRepository,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    var trip by remember { mutableStateOf<TripLog?>(null) }
    var vehicleNickname by remember { mutableStateOf<String?>(null) }
    var showDeleteDialog by remember { mutableStateOf(false) }

    // Load trip data and vehicle info
    LaunchedEffect(tripId) {
        trip = tripLoggingRepository.getTripById(tripId)

        // Load vehicle nickname if trip has a vehicle ID
        trip?.let { currentTrip ->
            if (currentTrip.vehicleId.isNotEmpty()) {
                val vehicle = vehicleProfileRepository.getVehicleById(currentTrip.vehicleId)
                vehicleNickname = vehicle?.nickname
            }
        }
    }

    val currentTrip = trip
    if (currentTrip == null) {
        // Loading state
        Box(
            modifier = Modifier.fillMaxSize(),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator()
        }
        return
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Trip Details") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    // Share button
                    IconButton(onClick = {
                        try {
                            TripExporter.shareTrip(context, currentTrip)
                        } catch (e: Exception) {
                            Toast.makeText(context, "Export failed: ${e.message}", Toast.LENGTH_SHORT).show()
                        }
                    }) {
                        Icon(Icons.Filled.Share, "Export Trip")
                    }
                    // Delete button
                    IconButton(onClick = { showDeleteDialog = true }) {
                        Icon(Icons.Filled.Delete, "Delete Trip", tint = MaterialTheme.colorScheme.error)
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            item { Spacer(modifier = Modifier.height(8.dp)) }

            // Trip header
            item {
                TripHeader(trip = currentTrip)
            }

            // Max values section
            item {
                SectionHeader(title = "Maximum Values")
            }

            item {
                MaxValuesGrid(trip = currentTrip)
            }

            // Min values section (only show if we have dynamic data)
            if (currentTrip.sensorMinValuesMap.isNotEmpty()) {
                item {
                    SectionHeader(title = "Minimum Values")
                }

                item {
                    MinValuesGrid(trip = currentTrip)
                }
            }

            // Average values section
            item {
                SectionHeader(title = "Average Values")
            }

            item {
                AverageValuesGrid(trip = currentTrip)
            }

            // Alert events section
            if (currentTrip.alertCount > 0) {
                item {
                    SectionHeader(title = "Alert Events (${currentTrip.alertCount})")
                }

                items(currentTrip.alertEventsList) { event ->
                    AlertEventCard(event = event)
                }
            }

            // Trip statistics
            item {
                SectionHeader(title = "Trip Statistics")
            }

            item {
                TripStatisticsCard(trip = currentTrip, vehicleNickname = vehicleNickname)
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Delete confirmation dialog
    if (showDeleteDialog) {
        DeleteTripDialog(
            trip = currentTrip,
            onConfirm = {
                CoroutineScope(Dispatchers.IO).launch {
                    tripLoggingRepository.deleteTrip(currentTrip.id)
                }
                showDeleteDialog = false
                onBackClick()
            },
            onDismiss = { showDeleteDialog = false }
        )
    }
}

/**
 * Trip header with date and duration
 */
@Composable
private fun TripHeader(trip: TripLog) {
    val dateFormat = remember { SimpleDateFormat("EEEE, MMM dd, yyyy", Locale.US) }
    val timeFormat = remember { SimpleDateFormat("h:mm a", Locale.US) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = dateFormat.format(Date(trip.startTime)),
                style = MaterialTheme.typography.headlineSmall,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${timeFormat.format(Date(trip.startTime))} - ${timeFormat.format(Date(trip.endTime))}",
                style = MaterialTheme.typography.bodyLarge,
                color = MaterialTheme.colorScheme.onPrimaryContainer
            )
            Text(
                text = "${String.format("%.1f", trip.durationMinutes)} minutes",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Medium,
                color = MaterialTheme.colorScheme.primary
            )
            if (trip.obdDeviceName.isNotEmpty()) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(
                        imageVector = Icons.Filled.Settings,
                        contentDescription = null,
                        modifier = Modifier.size(16.dp)
                    )
                    Text(
                        text = trip.obdDeviceName,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

/**
 * Section header
 */
@Composable
private fun SectionHeader(title: String) {
    Text(
        text = title,
        style = MaterialTheme.typography.titleLarge,
        fontWeight = FontWeight.Bold,
        modifier = Modifier.padding(top = 8.dp)
    )
}

/**
 * Dynamic sensor stats grid - shows min/max/avg for all logged sensors
 */
@Composable
private fun MaxValuesGrid(trip: TripLog) {
    // Use dynamic map fields if available, otherwise fall back to legacy fields
    val maxValues = trip.sensorMaxValuesMap
    val loggedSensors = trip.loggedSensorIdsList

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (maxValues.isNotEmpty()) {
                // Dynamic display from new map fields
                loggedSensors.chunked(2).forEach { rowSensors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowSensors.forEach { sensorId ->
                            val maxVal = maxValues[sensorId]
                            val unit = getSensorUnit(sensorId)
                            StatItem(
                                label = sensorId.replace("_", " ").lowercase()
                                    .replaceFirstChar { it.uppercase() },
                                value = maxVal?.toInt()?.toString() ?: "-",
                                unit = unit,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        // Fill remaining space if odd number of sensors
                        if (rowSensors.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // Legacy fallback for old trip data
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem(
                        label = "Coolant Temp",
                        value = trip.maxCoolantTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "°C",
                        modifier = Modifier.weight(1f)
                    )
                    StatItem(
                        label = "Oil Temp",
                        value = trip.maxOilTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "°C",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem(
                        label = "Boost",
                        value = trip.maxBoost.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "PSI",
                        modifier = Modifier.weight(1f)
                    )
                    StatItem(
                        label = "Trans Temp",
                        value = trip.maxTransTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "°C",
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/**
 * Dynamic minimum values grid
 */
@Composable
private fun MinValuesGrid(trip: TripLog) {
    val minValues = trip.sensorMinValuesMap
    val loggedSensors = trip.loggedSensorIdsList

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            loggedSensors.chunked(2).forEach { rowSensors ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    rowSensors.forEach { sensorId ->
                        val minVal = minValues[sensorId]
                        val unit = getSensorUnit(sensorId)
                        StatItem(
                            label = sensorId.replace("_", " ").lowercase()
                                .replaceFirstChar { it.uppercase() },
                            value = minVal?.toInt()?.toString() ?: "-",
                            unit = unit,
                            modifier = Modifier.weight(1f)
                        )
                    }
                    if (rowSensors.size == 1) {
                        Spacer(modifier = Modifier.weight(1f))
                    }
                }
            }
        }
    }
}

/**
 * Dynamic average values grid
 */
@Composable
private fun AverageValuesGrid(trip: TripLog) {
    val avgValues = trip.sensorAvgValuesMap
    val loggedSensors = trip.loggedSensorIdsList

    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            if (avgValues.isNotEmpty()) {
                // Dynamic display from new map fields
                loggedSensors.chunked(2).forEach { rowSensors ->
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        rowSensors.forEach { sensorId ->
                            val avgVal = avgValues[sensorId]
                            val unit = getSensorUnit(sensorId)
                            StatItem(
                                label = sensorId.replace("_", " ").lowercase()
                                    .replaceFirstChar { it.uppercase() },
                                value = avgVal?.toInt()?.toString() ?: "-",
                                unit = unit,
                                modifier = Modifier.weight(1f)
                            )
                        }
                        if (rowSensors.size == 1) {
                            Spacer(modifier = Modifier.weight(1f))
                        }
                    }
                }
            } else {
                // Legacy fallback
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem(
                        label = "Coolant Temp",
                        value = trip.avgCoolantTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "°C",
                        modifier = Modifier.weight(1f)
                    )
                    StatItem(
                        label = "Oil Temp",
                        value = trip.avgOilTemp.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "°C",
                        modifier = Modifier.weight(1f)
                    )
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    StatItem(
                        label = "Boost",
                        value = trip.avgBoost.takeIf { it > 0.0 }?.toInt()?.toString() ?: "-",
                        unit = "PSI",
                        modifier = Modifier.weight(1f)
                    )
                    Spacer(modifier = Modifier.weight(1f))
                }
            }
        }
    }
}

/**
 * Get unit string for a sensor ID
 */
private fun getSensorUnit(sensorId: String): String {
    return when {
        sensorId.contains("TEMP") -> "°C"
        sensorId.contains("BOOST") -> "PSI"
        sensorId.contains("PRESSURE") -> "PSI"
        sensorId.contains("SPEED") -> "MPH"
        sensorId.contains("RPM") -> ""
        sensorId.contains("PERCENT") || sensorId.contains("LEVEL") || sensorId.contains("SOOT") -> "%"
        else -> ""
    }
}

/**
 * Stat item for displaying sensor values
 */
@Composable
private fun StatItem(
    label: String,
    value: String,
    unit: String,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Spacer(modifier = Modifier.height(4.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineMedium,
                fontWeight = FontWeight.Bold
            )
            if (unit.isNotEmpty()) {
                Text(
                    text = unit,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Alert event card
 */
@Composable
private fun AlertEventCard(event: com.powerstrokelive.app.shared.proto.AlertEvent) {
    val timeFormat = remember { SimpleDateFormat("h:mm:ss a", Locale.US) }
    val isCritical = event.severity == "CRITICAL"

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (isCritical) {
                MaterialTheme.colorScheme.errorContainer
            } else {
                MaterialTheme.colorScheme.tertiaryContainer
            }
        )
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
                    imageVector = if (isCritical) Icons.Filled.Warning else Icons.Filled.Warning,
                    contentDescription = event.severity,
                    tint = if (isCritical) {
                        MaterialTheme.colorScheme.onErrorContainer
                    } else {
                        MaterialTheme.colorScheme.onTertiaryContainer
                    }
                )
                Column {
                    Text(
                        text = event.sensorId.replace("_", " "),
                        style = MaterialTheme.typography.titleSmall,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = timeFormat.format(Date(event.timestamp)),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Column(horizontalAlignment = Alignment.End) {
                Text(
                    text = "${event.value.toInt()}°F",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Limit: ${event.threshold.toInt()}°F",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Trip statistics card
 */
@Composable
private fun TripStatisticsCard(trip: TripLog, vehicleNickname: String?) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Show reading count for new trips, snapshot count for legacy trips
            val dataPoints = if (trip.readingCount > 0) trip.readingCount else trip.snapshotCount
            StatRow(
                icon = Icons.Filled.Info,
                label = "Data Points",
                value = dataPoints.toString()
            )
            if (trip.alertCount > 0) {
                StatRow(
                    icon = Icons.Filled.Warning,
                    label = "Alert Events",
                    value = trip.alertCount.toString(),
                    valueColor = MaterialTheme.colorScheme.error
                )
            }
            StatRow(
                icon = Icons.Filled.Info,
                label = "Duration",
                value = "${String.format("%.1f", trip.durationMinutes)} min"
            )
            if (trip.vehicleId.isNotEmpty()) {
                StatRow(
                    icon = Icons.Filled.Build,
                    label = "Vehicle",
                    value = vehicleNickname ?: trip.vehicleId.take(8) + "..."
                )
            }

            // Show which sensors were logged
            if (trip.loggedSensorIdsList.isNotEmpty()) {
                HorizontalDivider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Logged Sensors",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Text(
                    text = trip.loggedSensorIdsList.joinToString(", ") { it.replace("_", " ") },
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
            }
        }
    }
}

/**
 * Stat row with icon
 */
@Composable
private fun StatRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    value: String,
    valueColor: androidx.compose.ui.graphics.Color = MaterialTheme.colorScheme.onSurface
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                modifier = Modifier.size(20.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
            Text(
                text = label,
                style = MaterialTheme.typography.bodyLarge
            )
        }
        Text(
            text = value,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = valueColor
        )
    }
}

/**
 * Delete trip confirmation dialog
 */
@Composable
private fun DeleteTripDialog(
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
