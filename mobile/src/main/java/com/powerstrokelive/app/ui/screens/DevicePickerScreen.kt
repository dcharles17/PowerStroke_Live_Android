package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.ble.BleManagerAndroid
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.ble.BleDevice
import com.powerstrokelive.app.ui.theme.PowerstrokeLiveTheme
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.launch

/**
 * Device picker screen for scanning and selecting BLE OBD devices
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DevicePickerScreen(
    bleManager: BleManagerAndroid?,
    connectionState: BleConnectionState,
    onDeviceSelected: (String) -> Unit = {},
    onBackClick: () -> Unit = {},
    modifier: Modifier = Modifier
) {
    var isScanning by remember { mutableStateOf(false) }
    var discoveredDevices by remember { mutableStateOf<List<BleDevice>>(emptyList()) }
    val scope = rememberCoroutineScope()

    // Note: We don't auto-start scanning here anymore
    // Scan is only started when user clicks the scan button
    LaunchedEffect(bleManager) {
        if (bleManager != null) {
            android.util.Log.d("Dillon", "BleManager is now available")
        } else {
            android.util.Log.e("Dillon", "BleManager is NULL!")
        }
    }

    // Stop scanning when screen is disposed
    DisposableEffect(Unit) {
        onDispose {
            bleManager?.stopScan()
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Select OBD Device") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back"
                        )
                    }
                },
                actions = {
                    // Scan button
                    IconButton(
                        onClick = {
                            android.util.Log.d("Dillon", "=== SCAN BUTTON CLICKED ===")
                            if (isScanning) {
                                android.util.Log.d("Dillon", "Stopping scan")
                                bleManager?.stopScan()
                                isScanning = false
                            } else {
                                android.util.Log.d("Dillon", "Starting new scan")
                                discoveredDevices = emptyList()
                                isScanning = true
                                scope.launch {
                                    android.util.Log.d("Dillon", "Calling bleManager.startScan()")
                                    bleManager?.startScan(10000)?.collect { device ->
                                        android.util.Log.d("Dillon", "Scan button collector received device: ${device.address}")
                                        if (!discoveredDevices.any { it.address == device.address }) {
                                            android.util.Log.d("Dillon", "Adding device from button collector: ${device.address}")
                                            discoveredDevices = discoveredDevices + device
                                        }
                                    }
                                    android.util.Log.d("Dillon", "Scan completed, setting isScanning = false")
                                    isScanning = false
                                }
                            }
                        }
                    ) {
                        Icon(
                            imageVector = if (isScanning) Icons.Default.Search else Icons.Default.Settings,
                            contentDescription = if (isScanning) "Stop Scan" else "Start Scan",
                            tint = if (isScanning) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface
                        )
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
        ) {
            // Connection status
            if (connectionState is BleConnectionState.Connected) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column {
                            Text(
                                text = "Connected",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold
                            )
                            Text(
                                text = connectionState.deviceName,
                                style = MaterialTheme.typography.bodyMedium
                            )
                            Text(
                                text = connectionState.deviceAddress,
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            // Scan status
            if (isScanning) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                    Spacer(modifier = Modifier.width(12.dp))
                    Text(
                        text = "Scanning for OBD devices...",
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }

            // Device list
            if (discoveredDevices.isEmpty() && !isScanning) {
                // Empty state
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(32.dp),
                    contentAlignment = Alignment.Center
                ) {
                    Column(
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Icon(
                            imageVector = Icons.Default.Settings,
                            contentDescription = null,
                            modifier = Modifier.size(64.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "No devices found",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(
                            text = "Tap the Bluetooth icon to scan",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }
            } else {
                LazyColumn(
                    modifier = Modifier.fillMaxSize(),
                    contentPadding = PaddingValues(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    items(discoveredDevices) { device ->
                        DeviceListItem(
                            device = device,
                            isConnecting = connectionState is BleConnectionState.Connecting,
                            onClick = { onDeviceSelected(device.address) }
                        )
                    }
                }
            }
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DeviceListItem(
    device: BleDevice,
    isConnecting: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        onClick = onClick,
        modifier = modifier.fillMaxWidth(),
        enabled = !isConnecting
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                imageVector = Icons.Default.Settings,
                contentDescription = null,
                tint = if (device.isKnownObd) {
                    MaterialTheme.colorScheme.primary
                } else {
                    MaterialTheme.colorScheme.onSurfaceVariant
                }
            )
            Spacer(modifier = Modifier.width(16.dp))
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = device.displayName,
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                Text(
                    text = device.address,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                if (device.isKnownObd) {
                    Text(
                        text = "Compatible OBD Device",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }
            Spacer(modifier = Modifier.width(8.dp))
            // Signal strength indicator
            Text(
                text = "${device.rssi} dBm",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun DevicePickerScreenPreview() {
    PowerstrokeLiveTheme {
        DevicePickerScreen(
            bleManager = null,
            connectionState = BleConnectionState.Disconnected
        )
    }
}
