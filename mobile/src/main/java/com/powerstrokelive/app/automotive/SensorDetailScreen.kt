package com.powerstrokelive.app.automotive

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.SensorStatus

/**
 * Sensor detail screen for Android Auto
 *
 * Shows detailed information about a specific sensor
 */
class SensorDetailScreen(
    carContext: CarContext,
    private val sensorId: SensorId,
    private val reading: SensorReading?
) : Screen(carContext) {

    override fun onGetTemplate(): Template {
        return buildDetailTemplate()
    }

    private fun buildDetailTemplate(): PaneTemplate {
        val paneBuilder = Pane.Builder()

        // Add current value
        if (reading != null) {
            val value = String.format("%.1f", reading.value)
            val unit = reading.unit.symbol

            // Large value display
            val valueRow = Row.Builder()
                .setTitle(CarText.Builder("Current Value")
                    .addVariant(value) // Large variant
                    .build())
                .addText("$value $unit")
                .build()

            paneBuilder.addRow(valueRow)

            // Status row
            val statusText = when (reading.status) {
                SensorStatus.NORMAL -> "Normal"
                SensorStatus.WARNING -> "Warning"
                SensorStatus.CRITICAL -> "Critical"
                SensorStatus.REGEN -> "Regen Active"
                SensorStatus.ERROR -> "Error"
            }

            val statusRow = Row.Builder()
                .setTitle("Status")
                .addText(statusText)
                .build()

            paneBuilder.addRow(statusRow)
        } else {
            val noDataRow = Row.Builder()
                .setTitle("No Data")
                .addText("Sensor data not available")
                .build()

            paneBuilder.addRow(noDataRow)
        }

        // Add sensor info
        val sensorInfoRow = Row.Builder()
            .setTitle("Sensor")
            .addText(sensorId.displayName)
            .build()

        paneBuilder.addRow(sensorInfoRow)

        // Build template
        return PaneTemplate.Builder(paneBuilder.build())
            .setTitle(sensorId.displayName)
            .setHeaderAction(Action.BACK)
            .build()
    }
}
