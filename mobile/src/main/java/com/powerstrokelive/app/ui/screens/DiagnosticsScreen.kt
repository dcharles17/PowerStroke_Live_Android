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
import com.powerstrokelive.app.shared.diagnostics.DiagnosticsRepository
import com.powerstrokelive.app.shared.proto.DiagnosticScan
import com.powerstrokelive.app.shared.proto.DiagnosticTroubleCode
import com.powerstrokelive.app.shared.proto.ReadinessMonitors
import com.powerstrokelive.app.ui.components.ProFeaturePaywall
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

/**
 * Diagnostics Screen (Pro Feature)
 *
 * Shows paywall for free users or diagnostics for Pro users
 */
@Composable
fun DiagnosticsScreen(
    isProUser: Boolean,
    onUpgradeClick: () -> Unit,
    onDebugTogglePro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    diagnosticsRepository: DiagnosticsRepository? = null,
    onScanClick: (() -> Unit)? = null,
    onClearCodesClick: (() -> Unit)? = null
) {
    if (!isProUser) {
        // Show paywall for free users
        ProFeaturePaywall(
            featureName = "Diagnostics",
            featureDescription = "Read and clear diagnostic trouble codes (DTCs). View Check Engine Light status, freeze frame data, and emission system readiness monitors. Track DTC history with timestamps.",
            onUpgradeClick = onUpgradeClick,
            isProUser = isProUser,
            onDebugToggle = onDebugTogglePro,
            modifier = modifier
        )
    } else {
        // Show diagnostics for Pro users
        if (diagnosticsRepository != null && onScanClick != null && onClearCodesClick != null) {
            DiagnosticsContent(
                diagnosticsRepository = diagnosticsRepository,
                onScanClick = onScanClick,
                onClearCodesClick = onClearCodesClick,
                modifier = modifier
            )
        } else {
            Text(
                "Diagnostics requires repository and callbacks",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/**
 * Diagnostics Content for Pro users
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DiagnosticsContent(
    diagnosticsRepository: DiagnosticsRepository,
    onScanClick: () -> Unit,
    onClearCodesClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val currentScan by diagnosticsRepository.currentScanFlow.collectAsState(initial = null)
    val confirmedDtcs by diagnosticsRepository.confirmedDtcsFlow.collectAsState(initial = emptyList())
    val pendingDtcs by diagnosticsRepository.pendingDtcsFlow.collectAsState(initial = emptyList())
    val milOn by diagnosticsRepository.milStatusFlow.collectAsState(initial = false)
    val readiness by diagnosticsRepository.readinessMonitorsFlow.collectAsState(initial = null)

    var showClearDialog by remember { mutableStateOf(false) }
    var showHistoryDialog by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Diagnostics") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                ),
                actions = {
                    // History button
                    IconButton(onClick = { showHistoryDialog = true }) {
                        Icon(Icons.Filled.Info, "Scan History")
                    }
                    // Scan button
                    IconButton(onClick = onScanClick) {
                        Icon(Icons.Filled.Info, "Scan for DTCs")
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

            // Status Card
            item {
                DiagnosticStatusCard(
                    currentScan = currentScan,
                    milOn = milOn,
                    confirmedCount = confirmedDtcs.size,
                    pendingCount = pendingDtcs.size
                )
            }

            // Empty state
            if (currentScan == null) {
                item {
                    EmptyDiagnosticsState()
                }
            } else {
                // Confirmed DTCs
                if (confirmedDtcs.isNotEmpty()) {
                    item {
                        SectionHeader(title = "Confirmed Codes (${confirmedDtcs.size})")
                    }
                    items(confirmedDtcs) { dtc ->
                        DtcCard(dtc = dtc)
                    }
                }

                // Pending DTCs
                if (pendingDtcs.isNotEmpty()) {
                    item {
                        SectionHeader(title = "Pending Codes (${pendingDtcs.size})")
                    }
                    items(pendingDtcs) { dtc ->
                        DtcCard(dtc = dtc, isPending = true)
                    }
                }

                // Readiness Monitors
                if (readiness != null) {
                    item {
                        SectionHeader(title = "Emission Readiness")
                    }
                    item {
                        ReadinessMonitorsCard(readiness = readiness!!)
                    }
                }

                // Clear codes button
                if (confirmedDtcs.isNotEmpty() || pendingDtcs.isNotEmpty()) {
                    item {
                        Button(
                            onClick = { showClearDialog = true },
                            modifier = Modifier.fillMaxWidth(),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = MaterialTheme.colorScheme.error
                            )
                        ) {
                            Icon(Icons.Filled.Delete, "Clear Codes")
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Clear Trouble Codes")
                        }
                    }
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }

    // Clear codes confirmation dialog
    if (showClearDialog) {
        ClearCodesDialog(
            onConfirm = {
                onClearCodesClick()
                showClearDialog = false
            },
            onDismiss = { showClearDialog = false }
        )
    }

    // History dialog
    if (showHistoryDialog) {
        ScanHistoryDialog(
            diagnosticsRepository = diagnosticsRepository,
            onDismiss = { showHistoryDialog = false }
        )
    }
}

/**
 * Diagnostic status card
 */
@Composable
private fun DiagnosticStatusCard(
    currentScan: DiagnosticScan?,
    milOn: Boolean,
    confirmedCount: Int,
    pendingCount: Int
) {
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy • h:mm a", Locale.US) }

    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (milOn) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.errorContainer)
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // MIL Status
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Icon(
                    imageVector = if (milOn) Icons.Filled.Warning else Icons.Filled.CheckCircle,
                    contentDescription = "MIL Status",
                    modifier = Modifier.size(32.dp),
                    tint = if (milOn) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.primary
                )
                Column {
                    Text(
                        text = "Check Engine Light",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (milOn) "ON - Faults Detected" else "OFF - No Faults",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            Divider()

            // DTC counts
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceEvenly
            ) {
                DiagnosticStat(
                    label = "Confirmed",
                    value = confirmedCount.toString(),
                    color = if (confirmedCount > 0) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
                )
                DiagnosticStat(
                    label = "Pending",
                    value = pendingCount.toString(),
                    color = if (pendingCount > 0) MaterialTheme.colorScheme.tertiary else MaterialTheme.colorScheme.onSurface
                )
            }

            // Last scan timestamp
            if (currentScan != null) {
                Text(
                    text = "Last scan: ${dateFormat.format(Date(currentScan.timestamp))}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }
}

/**
 * Diagnostic stat display
 */
@Composable
private fun DiagnosticStat(
    label: String,
    value: String,
    color: androidx.compose.ui.graphics.Color
) {
    Column(
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = value,
            style = MaterialTheme.typography.headlineLarge,
            fontWeight = FontWeight.Bold,
            color = color
        )
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/**
 * Empty state when no scan
 */
@Composable
private fun EmptyDiagnosticsState() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 48.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        Icon(
            imageVector = Icons.Filled.Info,
            contentDescription = null,
            modifier = Modifier.size(64.dp),
            tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
        )
        Text(
            text = "No diagnostic scan yet",
            style = MaterialTheme.typography.titleLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "Tap the scan button to read trouble codes from your vehicle",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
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
 * DTC card
 */
@Composable
private fun DtcCard(dtc: DiagnosticTroubleCode, isPending: Boolean = false) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors = if (isPending) {
            CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.tertiaryContainer)
        } else {
            CardDefaults.cardColors()
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = dtc.code,
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = dtc.description,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (isPending) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        text = "PENDING - Not yet confirmed",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }
            }
        }
    }
}

/**
 * Readiness monitors card
 */
@Composable
private fun ReadinessMonitorsCard(readiness: ReadinessMonitors) {
    Card(modifier = Modifier.fillMaxWidth()) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = if (readiness.allMonitorsReady) "All monitors ready ✓" else "Some monitors not ready",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = if (readiness.allMonitorsReady) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )

            Spacer(modifier = Modifier.height(4.dp))

            ReadinessRow("Misfire", readiness.misfireMonitor)
            ReadinessRow("Fuel System", readiness.fuelSystemMonitor)
            ReadinessRow("Components", readiness.componentsMonitor)
            ReadinessRow("Catalyst", readiness.catalystMonitor)
            ReadinessRow("EVAP System", readiness.evapSystemMonitor)
            ReadinessRow("O2 Sensor", readiness.oxygenSensorMonitor)
            ReadinessRow("EGR System", readiness.egrSystemMonitor)

            // Diesel-specific monitors
            if (readiness.pmFilterMonitor || readiness.noxScrMonitor) {
                Divider(modifier = Modifier.padding(vertical = 4.dp))
                Text(
                    text = "Diesel Monitors",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                ReadinessRow("PM Filter", readiness.pmFilterMonitor)
                ReadinessRow("NOx/SCR", readiness.noxScrMonitor)
                ReadinessRow("Boost Pressure", readiness.boostPressureMonitor)
            }
        }
    }
}

/**
 * Readiness monitor row
 */
@Composable
private fun ReadinessRow(label: String, ready: Boolean) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium
        )
        Row(
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = if (ready) Icons.Filled.CheckCircle else Icons.Filled.Warning,
                contentDescription = if (ready) "Ready" else "Not Ready",
                modifier = Modifier.size(16.dp),
                tint = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )
            Text(
                text = if (ready) "Ready" else "Not Ready",
                style = MaterialTheme.typography.bodySmall,
                color = if (ready) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.tertiary
            )
        }
    }
}

/**
 * Clear codes confirmation dialog
 */
@Composable
private fun ClearCodesDialog(
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Clear Trouble Codes?") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                Text("This will:")
                Text("• Turn off the Check Engine Light")
                Text("• Clear all diagnostic trouble codes")
                Text("• Reset emission system readiness monitors")
                Text("")
                Text(
                    "⚠️ Only clear codes after repairs have been made. Codes may return if the problem persists.",
                    color = MaterialTheme.colorScheme.error
                )
            }
        },
        confirmButton = {
            Button(
                onClick = onConfirm,
                colors = ButtonDefaults.buttonColors(
                    containerColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Clear Codes")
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
 * Scan history dialog
 */
@Composable
private fun ScanHistoryDialog(
    diagnosticsRepository: DiagnosticsRepository,
    onDismiss: () -> Unit
) {
    val scanHistory by diagnosticsRepository.scanHistoryFlow.collectAsState(initial = emptyList())
    val dateFormat = remember { SimpleDateFormat("MMM dd, yyyy\nh:mm a", Locale.US) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Scan History") },
        text = {
            if (scanHistory.isEmpty()) {
                Text("No scan history yet")
            } else {
                LazyColumn(
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(scanHistory.take(10)) { scan ->
                        Card(
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column {
                                    Text(
                                        text = dateFormat.format(Date(scan.timestamp)),
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                                Column(horizontalAlignment = Alignment.End) {
                                    Text(
                                        text = "${scan.confirmedDtcCount} confirmed",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = if (scan.confirmedDtcCount > 0) {
                                            MaterialTheme.colorScheme.error
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    )
                                    Text(
                                        text = "${scan.pendingDtcCount} pending",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                            }
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close")
            }
        }
    )
}
