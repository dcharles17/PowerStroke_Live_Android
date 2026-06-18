package com.powerstrokelive.app.automotive

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.car.app.model.GridTemplate
import androidx.core.graphics.drawable.IconCompat
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.SensorStatus

/**
 * Dashboard screen for Android Auto
 *
 * Displays live sensor data in a 5-tile grid format
 * Complies with Android Auto IoT guidelines:
 * - Read-only interface
 * - No user input while driving
 * - Large, readable text
 * - Color-coded status indicators
 */
class DashboardScreen(carContext: CarContext) : Screen(carContext) {

    // TODO: Get real sensor data from bound service
    // For now, use simulated data
    private val sensorReadings: Map<SensorId, SensorReading> = emptyMap()
    private val isRegenActive: Boolean = false

    override fun onGetTemplate(): Template {
        return buildDashboardTemplate()
    }

    private fun buildDashboardTemplate(): GridTemplate {
        val gridItems = mutableListOf<GridItem>()

        // Define sensors to display (in order)
        val sensors = listOf(
            SensorId.OIL_TEMP,
            SensorId.COOLANT_TEMP,
            SensorId.INTAKE_AIR_TEMP_1,
            SensorId.TRANS_TEMP,
            SensorId.BOOST
        )

        // Create grid item for each sensor
        for (sensorId in sensors) {
            val reading = sensorReadings[sensorId]
            gridItems.add(createSensorGridItem(sensorId, reading))
        }

        // Build the grid template
        val itemListBuilder = ItemList.Builder()
        for (item in gridItems) {
            itemListBuilder.addItem(item)
        }

        return GridTemplate.Builder()
            .setTitle("WideOpen Live")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(itemListBuilder.build())
            .build()
    }

    private fun createSensorGridItem(
        sensorId: SensorId,
        reading: SensorReading?
    ): GridItem {
        val value: String
        val unit: String
        val textColor: CarColor

        if (reading != null) {
            value = String.format("%.1f", reading.value)
            unit = reading.unit.symbol

            // Color-code based on status
            textColor = when (reading.status) {
                SensorStatus.CRITICAL -> CarColor.createCustom(
                    0xFFF44336.toInt(), // Red
                    0xFFF44336.toInt()
                )
                SensorStatus.WARNING, SensorStatus.REGEN -> CarColor.createCustom(
                    0xFFFFB74D.toInt(), // Amber
                    0xFFFFB74D.toInt()
                )
                else -> CarColor.createCustom(
                    0xFFFFFFFF.toInt(), // White
                    0xFFFFFFFF.toInt()
                )
            }
        } else {
            value = "--"
            unit = ""
            textColor = CarColor.createCustom(
                0xFF757575.toInt(), // Gray
                0xFF757575.toInt()
            )
        }

        // Build the text to display
        val displayText = CarText.Builder("$value $unit")
            .addVariant(value) // Large variant
            .build()

        // Create a simple app icon for the grid item
        val icon = CarIcon.APP_ICON

        // Create grid item
        return GridItem.Builder()
            .setTitle(sensorId.displayName)
            .setText(displayText)
            .setImage(icon)
            .setOnClickListener {
                // Navigate to sensor detail screen
                screenManager.push(SensorDetailScreen(carContext, sensorId, reading))
            }
            .build()
    }
}
