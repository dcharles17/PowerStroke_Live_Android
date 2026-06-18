package com.powerstrokelive.app.ui.components

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import com.powerstrokelive.app.shared.model.DashboardLayout

/**
 * Dialog for selecting a dashboard layout
 */
@Composable
fun LayoutPickerDialog(
    layouts: List<DashboardLayout>,
    activeLayoutId: String,
    onLayoutSelected: (String) -> Unit,
    onCreateCustom: () -> Unit = {},
    onEditCustom: (String) -> Unit = {},
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    Dialog(onDismissRequest = onDismiss) {
        Card(
            modifier = modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = MaterialTheme.shapes.large
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(16.dp)
            ) {
                // Title
                Text(
                    text = "Select Dashboard Layout",
                    style = MaterialTheme.typography.headlineSmall,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                // Create custom layout button
                Button(
                    onClick = {
                        onCreateCustom()
                        onDismiss()
                    },
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 16.dp)
                ) {
                    Icon(Icons.Default.Add, contentDescription = null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Create Custom Layout")
                }

                // Preset layouts section
                Text(
                    text = "PRESETS",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier.padding(bottom = 8.dp)
                )

                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f, fill = false),
                    verticalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    // Preset layouts
                    val presets = layouts.filter { !it.isCustom }
                    items(presets) { layout ->
                        LayoutListItem(
                            layout = layout,
                            isActive = layout.id == activeLayoutId,
                            onClick = {
                                onLayoutSelected(layout.id)
                                onDismiss()
                            }
                        )
                    }

                    // Custom layouts section (if any)
                    val customLayouts = layouts.filter { it.isCustom }
                    if (customLayouts.isNotEmpty()) {
                        item {
                            Spacer(modifier = Modifier.height(16.dp))
                            Text(
                                text = "CUSTOM",
                                style = MaterialTheme.typography.labelMedium,
                                color = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.padding(bottom = 8.dp)
                            )
                        }

                        items(customLayouts) { layout ->
                            LayoutListItem(
                                layout = layout,
                                isActive = layout.id == activeLayoutId,
                                onClick = {
                                    onLayoutSelected(layout.id)
                                    onDismiss()
                                },
                                onEdit = {
                                    onEditCustom(layout.id)
                                    onDismiss()
                                }
                            )
                        }
                    }
                }

                // Cancel button
                TextButton(
                    onClick = onDismiss,
                    modifier = Modifier
                        .align(Alignment.End)
                        .padding(top = 8.dp)
                ) {
                    Text("Cancel")
                }
            }
        }
    }
}

@Composable
private fun LayoutListItem(
    layout: DashboardLayout,
    isActive: Boolean,
    onClick: () -> Unit,
    onEdit: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick),
        color = if (isActive) {
            MaterialTheme.colorScheme.primaryContainer
        } else {
            MaterialTheme.colorScheme.surface
        },
        shape = MaterialTheme.shapes.medium
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(
                modifier = Modifier.weight(1f)
            ) {
                Text(
                    text = layout.name,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = if (isActive) FontWeight.Bold else FontWeight.Normal
                )
                Text(
                    text = "${layout.sensors.size} sensors • ${layout.columnCount} ${if (layout.columnCount == 1) "column" else "columns"}",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }

            // Show edit button for custom layouts
            if (onEdit != null) {
                IconButton(onClick = onEdit) {
                    Icon(
                        imageVector = Icons.Default.Edit,
                        contentDescription = "Edit layout",
                        tint = MaterialTheme.colorScheme.primary
                    )
                }
            }

            if (isActive) {
                Icon(
                    imageVector = Icons.Default.Check,
                    contentDescription = "Active layout",
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        }
    }
}
