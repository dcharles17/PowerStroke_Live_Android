package com.powerstrokelive.app.shared.model

/**
 * Dashboard configuration for the user's selected sensors and preferences
 */
data class DashboardConfig(
    val selectedSensors: List<SensorId> = DEFAULT_SENSORS,
    val sensorOrder: List<SensorId> = DEFAULT_SENSORS,
    val unitSystem: UnitSystem = UnitSystem.DEFAULT,
    val customThresholds: Map<SensorId, AlertThreshold> = emptyMap(),
    val lastUpdated: Long = System.currentTimeMillis()
) {
    /**
     * Get the alert threshold for a sensor (custom or default)
     */
    fun getThreshold(sensorId: SensorId): AlertThreshold {
        return customThresholds[sensorId]
            ?: AlertThreshold.getDefaults()[sensorId]
            ?: throw IllegalArgumentException("No threshold defined for $sensorId")
    }

    /**
     * Update sensor order
     */
    fun reorderSensors(newOrder: List<SensorId>): DashboardConfig {
        return copy(
            sensorOrder = newOrder,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Update unit system
     */
    fun updateUnitSystem(newSystem: UnitSystem): DashboardConfig {
        return copy(
            unitSystem = newSystem,
            lastUpdated = System.currentTimeMillis()
        )
    }

    /**
     * Set custom threshold for a sensor
     */
    fun setCustomThreshold(threshold: AlertThreshold): DashboardConfig {
        return copy(
            customThresholds = customThresholds + (threshold.sensorId to threshold),
            lastUpdated = System.currentTimeMillis()
        )
    }

    companion object {
        /**
         * Default 5 sensors for free tier
         */
        val DEFAULT_SENSORS = listOf(
            SensorId.OIL_TEMP,
            SensorId.COOLANT_TEMP,
            SensorId.INTAKE_AIR_TEMP_1,
            SensorId.TRANS_TEMP,
            SensorId.BOOST
        )
    }
}
