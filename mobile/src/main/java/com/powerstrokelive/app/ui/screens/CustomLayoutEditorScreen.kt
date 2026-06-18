package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.model.SensorCategory
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.DashboardLayout
import java.util.UUID

/**
 * Screen for creating/editing custom dashboard layouts
 * Allows users to select sensors from all 70 available PIDs
 *
 * This is intended as a PRO/PAID feature
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CustomLayoutEditorScreen(
    existingLayout: DashboardLayout? = null,
    onSave: (DashboardLayout) -> Unit,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Layout configuration state
    var layoutName by remember { mutableStateOf(existingLayout?.name ?: "") }
    var selectedSensors by remember { mutableStateOf(existingLayout?.sensors?.toSet() ?: emptySet()) }
    var columnCount by remember { mutableStateOf(existingLayout?.columnCount ?: 2) }

    // Validation
    val isValid = layoutName.isNotBlank() && selectedSensors.isNotEmpty()

    Scaffold(
        topBar = {
            TopAppBar(
                title = {
                    Text(if (existingLayout != null) "Edit Layout" else "Create Custom Layout")
                },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    TextButton(
                        onClick = {
                            if (isValid) {
                                val layout = DashboardLayout(
                                    id = existingLayout?.id ?: "custom_${UUID.randomUUID()}",
                                    name = layoutName,
                                    sensors = selectedSensors.toList(),
                                    columnCount = columnCount,
                                    isCustom = true,
                                    lastModified = System.currentTimeMillis()
                                )
                                onSave(layout)
                            }
                        },
                        enabled = isValid
                    ) {
                        Text("SAVE", fontWeight = FontWeight.Bold)
                    }
                }
            )
        }
    ) { paddingValues ->
        LazyColumn(
            modifier = modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Layout name input
            item {
                Column(modifier = Modifier.padding(top = 16.dp)) {
                    Text(
                        text = "Layout Name",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    OutlinedTextField(
                        value = layoutName,
                        onValueChange = { layoutName = it },
                        label = { Text("e.g., 'Towing Mode', 'Winter Temps'") },
                        modifier = Modifier.fillMaxWidth(),
                        singleLine = true
                    )
                }
            }

            // Column count selector
            item {
                Column {
                    Text(
                        text = "Grid Columns",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Spacer(modifier = Modifier.height(8.dp))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        for (count in 1..3) {
                            FilterChip(
                                selected = columnCount == count,
                                onClick = { columnCount = count },
                                label = {
                                    Text(
                                        "$count ${if (count == 1) "Column" else "Columns"}",
                                        modifier = Modifier.padding(horizontal = 8.dp)
                                    )
                                },
                                modifier = Modifier.weight(1f)
                            )
                        }
                    }
                }
            }

            // Selected sensors summary
            item {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.primaryContainer
                    )
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            text = "Selected Sensors",
                            style = MaterialTheme.typography.titleMedium,
                            fontWeight = FontWeight.Bold
                        )
                        Text(
                            text = "${selectedSensors.size} / ${SensorId.entries.size}",
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    }
                }
            }

            // Sensor selection by category
            SensorCategory.entries.forEach { category ->
                val categorySensors = SensorId.byCategory(category)

                item {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(
                        text = category.displayName.uppercase(),
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        fontWeight = FontWeight.Bold
                    )
                }

                items(categorySensors) { sensor ->
                    SensorCheckboxItem(
                        sensor = sensor,
                        isSelected = selectedSensors.contains(sensor),
                        onToggle = {
                            selectedSensors = if (selectedSensors.contains(sensor)) {
                                selectedSensors - sensor
                            } else {
                                selectedSensors + sensor
                            }
                        }
                    )
                }
            }

            // Bottom padding
            item {
                Spacer(modifier = Modifier.height(16.dp))
            }
        }
    }
}

/**
 * Checkbox list item for sensor selection
 */
@Composable
private fun SensorCheckboxItem(
    sensor: SensorId,
    isSelected: Boolean,
    onToggle: () -> Unit,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        onClick = onToggle,
        color = if (isSelected) {
            MaterialTheme.colorScheme.secondaryContainer.copy(alpha = 0.3f)
        } else {
            MaterialTheme.colorScheme.surface
        }
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp, horizontal = 12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Checkbox(
                checked = isSelected,
                onCheckedChange = { onToggle() }
            )

            Spacer(modifier = Modifier.width(12.dp))

            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = sensor.displayName,
                    style = MaterialTheme.typography.bodyLarge
                )
                Text(
                    text = "${sensor.mode.name} • PID ${sensor.pidCode}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            if (isSelected) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Selected",
                    tint = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.size(20.dp)
                )
            }
        }
    }
}
