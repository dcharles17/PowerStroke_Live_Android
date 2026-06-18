package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Notifications

import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.layout.LayoutRepository
import com.powerstrokelive.app.shared.model.DashboardLayout
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorThresholdConfig
import com.powerstrokelive.app.shared.preferences.PreferencesRepository
import com.powerstrokelive.app.ui.components.ProFeaturePaywall
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Alerts Screen (Pro Feature)
 *
 * Shows paywall for free users or alert configuration for Pro users
 */
@Composable
fun AlertsScreen(
    isProUser: Boolean,
    onUpgradeClick: () -> Unit,
    onDebugTogglePro: (() -> Unit)? = null,
    modifier: Modifier = Modifier,
    preferencesRepository: PreferencesRepository? = null,
    layoutRepository: LayoutRepository? = null
) {
    if (!isProUser) {
        // Show paywall for free users
        ProFeaturePaywall(
            featureName = "Dashboard Alerts",
            featureDescription = "Get notified when any of your dashboard sensors exceed custom thresholds. Configure alerts for temperatures, pressures, exhaust, DPF, and more.",
            onUpgradeClick = onUpgradeClick,
            isProUser = isProUser,
            onDebugToggle = onDebugTogglePro,
            modifier = modifier
        )
    } else {
        // Show alert configuration for Pro users
        if (preferencesRepository != null) {
            AlertConfigurationScreen(
                preferencesRepository = preferencesRepository,
                layoutRepository = layoutRepository,
                modifier = modifier
            )
        } else {
            // Fallback if repository not provided
            Text(
                "Alert configuration requires preferences repository",
                modifier = Modifier.padding(16.dp)
            )
        }
    }
}

/**
 * Alert Configuration Screen for Pro users
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun AlertConfigurationScreen(
    preferencesRepository: PreferencesRepository,
    layoutRepository: LayoutRepository?,
    modifier: Modifier = Modifier
) {
    val alertSettings by preferencesRepository.alertSettingsFlow.collectAsState(
        initial = com.powerstrokelive.app.shared.proto.AlertNotificationSettings.getDefaultInstance()
    )
    // Custom thresholds from proto - map of sensor ID string to AlertThresholds
    val customThresholds by preferencesRepository.preferencesFlow.collectAsState(
        initial = com.powerstrokelive.app.shared.proto.AppPreferences.getDefaultInstance()
    )

    // Collect active dashboard layout
    val activeLayout by layoutRepository?.activeLayoutFlow?.collectAsState(
        initial = DashboardLayout.DEFAULT
    ) ?: remember { mutableStateOf(DashboardLayout.DEFAULT) }

    val scope = rememberCoroutineScope()

    // Use sensors from active dashboard layout instead of hardcoded list
    val dashboardSensors = activeLayout.sensors

    // Group sensors by category for better organization
    val sensorsByCategory = remember(dashboardSensors) {
        dashboardSensors.groupBy { it.category }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("Dashboard Alerts") },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = MaterialTheme.colorScheme.primaryContainer,
                    titleContentColor = MaterialTheme.colorScheme.onPrimaryContainer
                )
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

            // Global notification toggle
            item {
                GlobalNotificationToggle(
                    enabled = alertSettings.notificationsEnabled,
                    onToggle = { enabled ->
                        scope.launch(Dispatchers.IO) {
                            preferencesRepository.setAlertNotificationsEnabled(enabled)
                        }
                    }
                )
            }

            // Cooldown period slider
            item {
                CooldownPeriodSlider(
                    cooldownMinutes = alertSettings.cooldownMinutes,
                    enabled = alertSettings.notificationsEnabled,
                    onValueChange = { minutes ->
                        scope.launch(Dispatchers.IO) {
                            preferencesRepository.setAlertCooldown(minutes)
                        }
                    }
                )
            }

            // Section header with sensor count
            item {
                Text(
                    text = "Dashboard Sensor Alerts (${dashboardSensors.size})",
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(top = 8.dp)
                )
            }

            // Empty state if no sensors in dashboard
            if (dashboardSensors.isEmpty()) {
                item {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(
                            containerColor = MaterialTheme.colorScheme.surfaceVariant
                        )
                    ) {
                        Text(
                            text = "Add sensors to your dashboard to configure alerts",
                            style = MaterialTheme.typography.bodyMedium,
                            modifier = Modifier.padding(16.dp)
                        )
                    }
                }
            }

            // Alert configuration cards grouped by category
            sensorsByCategory.forEach { (category, sensors) ->
                item {
                    Text(
                        text = category.displayName,
                        style = MaterialTheme.typography.labelLarge,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(top = 12.dp, bottom = 4.dp)
                    )
                }

                items(sensors) { sensorId ->
                    SensorAlertCard(
                        sensorId = sensorId,
                        isMuted = alertSettings.mutedSensorsList.contains(sensorId.name),
                        customThreshold = customThresholds.customThresholdsMap[sensorId.name],
                        globalEnabled = alertSettings.notificationsEnabled,
                        onMuteToggle = { muted ->
                            scope.launch(Dispatchers.IO) {
                                preferencesRepository.toggleSensorAlertMuted(sensorId.name, muted)
                            }
                        },
                        onThresholdChange = { warning, critical ->
                            scope.launch(Dispatchers.IO) {
                                preferencesRepository.setCustomThreshold(sensorId.name, warning, critical)
                            }
                        }
                    )
                }
            }

            item { Spacer(modifier = Modifier.height(16.dp)) }
        }
    }
}

/**
 * Global notification toggle card
 */
@Composable
private fun GlobalNotificationToggle(
    enabled: Boolean,
    onToggle: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (enabled) {
                MaterialTheme.colorScheme.primaryContainer
            } else {
                MaterialTheme.colorScheme.surfaceVariant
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
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Icon(
                    imageVector = if (enabled) Icons.Filled.Notifications else Icons.Filled.Notifications,
                    contentDescription = null,
                    tint = if (enabled) {
                        MaterialTheme.colorScheme.onPrimaryContainer
                    } else {
                        MaterialTheme.colorScheme.onSurfaceVariant
                    }
                )
                Column {
                    Text(
                        text = "Alert Notifications",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (enabled) "Notifications enabled" else "Notifications disabled",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle
            )
        }
    }
}

/**
 * Cooldown period slider
 */
@Composable
private fun CooldownPeriodSlider(
    cooldownMinutes: Int,
    enabled: Boolean,
    onValueChange: (Int) -> Unit,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.surfaceVariant
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            Text(
                text = "Notification Cooldown",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "Prevent notification spam by setting a cooldown period between alerts for the same sensor",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 4.dp)
            )

            Spacer(modifier = Modifier.height(16.dp))

            Text(
                text = "$cooldownMinutes minutes",
                style = MaterialTheme.typography.bodyLarge,
                fontWeight = FontWeight.Bold,
                color = MaterialTheme.colorScheme.primary
            )

            Slider(
                value = cooldownMinutes.toFloat(),
                onValueChange = { onValueChange(it.toInt()) },
                valueRange = 1f..30f,
                steps = 28,
                enabled = enabled,
                modifier = Modifier.fillMaxWidth()
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text("1 min", style = MaterialTheme.typography.labelSmall)
                Text("30 min", style = MaterialTheme.typography.labelSmall)
            }
        }
    }
}

/**
 * Individual sensor alert configuration card
 */
@Composable
private fun SensorAlertCard(
    sensorId: SensorId,
    isMuted: Boolean,
    customThreshold: com.powerstrokelive.app.shared.proto.AlertThresholds?,
    globalEnabled: Boolean,
    onMuteToggle: (Boolean) -> Unit,
    onThresholdChange: (Double, Double) -> Unit,
    modifier: Modifier = Modifier
) {
    var showThresholdDialog by remember { mutableStateOf(false) }

    val effectivelyEnabled = globalEnabled && !isMuted

    // Use SensorThresholdConfig for dynamic defaults (defined at function level for dialog access)
    val config = remember(sensorId) { SensorThresholdConfig.forSensor(sensorId) }

    Card(
        modifier = modifier.fillMaxWidth(),
        colors = CardDefaults.cardColors(
            containerColor = if (effectivelyEnabled) {
                MaterialTheme.colorScheme.surface
            } else {
                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f)
            }
        )
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp)
        ) {
            // Sensor name and mute toggle
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        text = sensorId.displayName,
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        text = if (isMuted) "Alerts muted" else "Alerts active",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                Switch(
                    checked = !isMuted,
                    onCheckedChange = { enabled -> onMuteToggle(!enabled) },
                    enabled = globalEnabled
                )
            }

            // Threshold display
            Spacer(modifier = Modifier.height(12.dp))

            val warningThreshold = customThreshold?.warningThreshold ?: config.defaultWarning
            val criticalThreshold = customThreshold?.criticalThreshold ?: config.defaultCritical
            val unitSymbol = config.unit.symbol

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                ThresholdBadge(
                    label = "Warning",
                    value = warningThreshold,
                    unit = unitSymbol,
                    color = MaterialTheme.colorScheme.tertiary
                )
                ThresholdBadge(
                    label = "Critical",
                    value = criticalThreshold,
                    unit = unitSymbol,
                    color = MaterialTheme.colorScheme.error
                )
            }

            // Configure button
            Spacer(modifier = Modifier.height(12.dp))

            OutlinedButton(
                onClick = { showThresholdDialog = true },
                modifier = Modifier.fillMaxWidth(),
                enabled = effectivelyEnabled
            ) {
                Text("Configure Thresholds")
            }
        }
    }

    // Threshold configuration dialog
    if (showThresholdDialog) {
        ThresholdConfigDialog(
            sensorId = sensorId,
            currentWarning = customThreshold?.warningThreshold ?: config.defaultWarning,
            currentCritical = customThreshold?.criticalThreshold ?: config.defaultCritical,
            onDismiss = { showThresholdDialog = false },
            onConfirm = { warning, critical ->
                onThresholdChange(warning, critical)
                showThresholdDialog = false
            }
        )
    }
}

/**
 * Threshold badge display
 */
@Composable
private fun ThresholdBadge(
    label: String,
    value: Double,
    unit: String,
    color: androidx.compose.ui.graphics.Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        color = color.copy(alpha = 0.2f),
        shape = MaterialTheme.shapes.small
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = color
            )
            Text(
                text = "${value.toInt()}$unit",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                color = color
            )
        }
    }
}

/**
 * Dialog for configuring threshold values
 */
@Composable
private fun ThresholdConfigDialog(
    sensorId: SensorId,
    currentWarning: Double,
    currentCritical: Double,
    onDismiss: () -> Unit,
    onConfirm: (Double, Double) -> Unit
) {
    var warningValue by remember(currentWarning) { mutableStateOf(currentWarning) }
    var criticalValue by remember(currentCritical) { mutableStateOf(currentCritical) }

    // Get dynamic threshold config based on sensor type
    val config = remember(sensorId) { SensorThresholdConfig.forSensor(sensorId) }
    val unitSymbol = config.unit.symbol

    // Calculate slider steps based on range and step size
    val sliderSteps = ((config.maxValue - config.minValue) / config.step).toInt() - 1

    AlertDialog(
        onDismissRequest = onDismiss,
        title = {
            Text("Configure ${sensorId.displayName}")
        },
        text = {
            Column(
                verticalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    "Set custom alert thresholds for ${sensorId.displayName} (${sensorId.category.displayName})",
                    style = MaterialTheme.typography.bodyMedium
                )

                // Info text for "low is bad" sensors
                if (config.isLowBad) {
                    Text(
                        "Note: Alerts trigger when value drops BELOW threshold",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                }

                // Warning threshold slider with DYNAMIC range
                Column {
                    Text(
                        "Warning: ${warningValue.toInt()}$unitSymbol",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.tertiary
                    )
                    Slider(
                        value = warningValue.toFloat(),
                        onValueChange = { warningValue = it.toDouble() },
                        valueRange = config.minValue.toFloat()..config.maxValue.toFloat(),
                        steps = sliderSteps.coerceAtLeast(0)
                    )
                    // Show range labels
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${config.minValue.toInt()}$unitSymbol", style = MaterialTheme.typography.labelSmall)
                        Text("${config.maxValue.toInt()}$unitSymbol", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Critical threshold slider with DYNAMIC range
                Column {
                    Text(
                        "Critical: ${criticalValue.toInt()}$unitSymbol",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    Slider(
                        value = criticalValue.toFloat(),
                        onValueChange = { criticalValue = it.toDouble() },
                        valueRange = config.minValue.toFloat()..config.maxValue.toFloat(),
                        steps = sliderSteps.coerceAtLeast(0)
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text("${config.minValue.toInt()}$unitSymbol", style = MaterialTheme.typography.labelSmall)
                        Text("${config.maxValue.toInt()}$unitSymbol", style = MaterialTheme.typography.labelSmall)
                    }
                }

                // Validation error message
                val isValid = if (config.isLowBad) {
                    warningValue > criticalValue  // For "low is bad", warning should be higher
                } else {
                    warningValue < criticalValue  // Normal case: warning lower than critical
                }

                if (!isValid) {
                    Text(
                        if (config.isLowBad) {
                            "Warning threshold should be higher than critical for this sensor"
                        } else {
                            "Warning threshold must be lower than critical threshold"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        },
        confirmButton = {
            val isValid = if (config.isLowBad) warningValue > criticalValue else warningValue < criticalValue
            TextButton(
                onClick = { onConfirm(warningValue, criticalValue) },
                enabled = isValid
            ) {
                Text("Save")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel")
            }
        }
    )
}
