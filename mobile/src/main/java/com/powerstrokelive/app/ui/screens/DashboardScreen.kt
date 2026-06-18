package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.model.DashboardLayout
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.ui.components.ConnectionStatusBadge
import com.powerstrokelive.app.ui.components.LayoutPickerDialog
import com.powerstrokelive.app.ui.components.RegenStatusBadge
import com.powerstrokelive.app.ui.components.SensorCard

/**
 * Main dashboard screen showing sensor grid
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DashboardScreen(
    sensorReadings: Map<SensorId, SensorReading>,
    connectionState: BleConnectionState,
    isRegenActive: Boolean,
    activeLayout: DashboardLayout = DashboardLayout.DEFAULT,
    allLayouts: List<DashboardLayout> = DashboardLayout.PRESETS,
    onLayoutSelected: (String) -> Unit = {},
    onCreateCustomLayout: () -> Unit = {},
    onEditCustomLayout: (String) -> Unit = {},
    onSensorClick: (SensorId) -> Unit = {},
    onSettingsClick: () -> Unit = {},
    onDevicePickerClick: () -> Unit = {}
) {
    var showLayoutPicker by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("WideOpen Live") },
                actions = {
                    // Layout picker button
                    IconButton(onClick = { showLayoutPicker = true }) {
                        Icon(Icons.Default.MoreVert, "Change Layout")
                    }
                }
            )
        }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Status indicators and device picker button
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                ConnectionStatusBadge(
                    connectionState = connectionState
                )

                RegenStatusBadge(
                    isActive = isRegenActive
                )

                Spacer(modifier = Modifier.weight(1f))

                // Device picker button (show when disconnected)
                if (connectionState is BleConnectionState.Disconnected) {
                    TextButton(onClick = onDevicePickerClick) {
                        Text("Connect Device")
                    }
                }
            }

            // Current layout name
            Text(
                text = activeLayout.name,
                style = MaterialTheme.typography.titleSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Sensor grid with dynamic column count from layout
            LazyVerticalGrid(
                columns = GridCells.Fixed(activeLayout.columnCount),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                // Use sensors from active layout
                items(activeLayout.sensors) { sensorId ->
                    SensorCard(
                        reading = sensorReadings[sensorId],
                        onClick = { onSensorClick(sensorId) }
                    )
                }
            }
        }

        // Layout picker dialog
        if (showLayoutPicker) {
            LayoutPickerDialog(
                layouts = allLayouts,
                activeLayoutId = activeLayout.id,
                onLayoutSelected = onLayoutSelected,
                onCreateCustom = onCreateCustomLayout,
                onEditCustom = onEditCustomLayout,
                onDismiss = { showLayoutPicker = false }
            )
        }
    }
}

/**
 * Preview version with mock data
 */
@Composable
fun DashboardScreenPreview() {
    // Mock data for preview
    val mockReadings = mapOf(
        SensorId.OIL_TEMP to com.powerstrokelive.app.shared.model.SensorReading(
            sensorId = SensorId.OIL_TEMP,
            value = 210.0,
            unit = com.powerstrokelive.app.shared.model.Unit.FAHRENHEIT,
            status = com.powerstrokelive.app.shared.model.SensorStatus.NORMAL
        ),
        SensorId.COOLANT_TEMP to com.powerstrokelive.app.shared.model.SensorReading(
            sensorId = SensorId.COOLANT_TEMP,
            value = 195.0,
            unit = com.powerstrokelive.app.shared.model.Unit.FAHRENHEIT,
            status = com.powerstrokelive.app.shared.model.SensorStatus.NORMAL
        )
    )

    DashboardScreen(
        sensorReadings = mockReadings,
        connectionState = BleConnectionState.Connected("OBDLink", "00:11:22:33:44:55"),
        isRegenActive = false
    )
}
