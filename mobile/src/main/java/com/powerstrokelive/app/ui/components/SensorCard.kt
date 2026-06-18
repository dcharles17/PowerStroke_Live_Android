package com.powerstrokelive.app.ui.components

import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.SensorStatus
import com.powerstrokelive.app.ui.theme.*

/**
 * Card displaying a single sensor reading
 */
@Composable
fun SensorCard(
    reading: SensorReading?,
    modifier: Modifier = Modifier,
    onClick: () -> Unit = {}
) {
    Card(
        modifier = modifier
            .fillMaxWidth()
            .aspectRatio(1f),
        colors = CardDefaults.cardColors(
            containerColor = getStatusColor(reading?.status)
        ),
        onClick = onClick
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            // Sensor name
            Text(
                text = reading?.sensorId?.displayName ?: "—",
                style = MaterialTheme.typography.titleMedium,
                color = getTextColor(reading?.status),
                textAlign = TextAlign.Center
            )

            // Sensor value
            if (reading != null) {
                Text(
                    text = reading.formattedValue(1),
                    style = MaterialTheme.typography.headlineLarge,
                    color = getTextColor(reading.status),
                    textAlign = TextAlign.Center
                )
            } else {
                Text(
                    text = "—",
                    style = MaterialTheme.typography.headlineLarge,
                    color = StatusError,
                    textAlign = TextAlign.Center
                )
            }

            // Unit
            Text(
                text = reading?.unit?.symbol ?: "",
                style = MaterialTheme.typography.labelLarge,
                color = getTextColor(reading?.status),
                textAlign = TextAlign.Center
            )
        }
    }
}

/**
 * Get background color based on sensor status
 */
@Composable
private fun getStatusColor(status: SensorStatus?): androidx.compose.ui.graphics.Color {
    return when (status) {
        SensorStatus.NORMAL -> Surface
        SensorStatus.WARNING -> StatusWarning.copy(alpha = 0.2f)
        SensorStatus.CRITICAL -> StatusCritical.copy(alpha = 0.3f)
        SensorStatus.REGEN -> StatusRegen.copy(alpha = 0.2f)
        SensorStatus.ERROR -> Surface
        null -> Surface
    }
}

/**
 * Get text color based on sensor status
 */
@Composable
private fun getTextColor(status: SensorStatus?): androidx.compose.ui.graphics.Color {
    return when (status) {
        SensorStatus.NORMAL -> StatusNormal
        SensorStatus.WARNING -> StatusWarning
        SensorStatus.CRITICAL -> StatusCritical
        SensorStatus.REGEN -> StatusRegen
        SensorStatus.ERROR -> StatusError
        null -> StatusError
    }
}
