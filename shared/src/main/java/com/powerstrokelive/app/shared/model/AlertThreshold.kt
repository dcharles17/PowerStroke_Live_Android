package com.powerstrokelive.app.shared.model

/**
 * Alert threshold configuration for a sensor
 */
data class AlertThreshold(
    val sensorId: SensorId,
    val warningThreshold: Double,
    val criticalThreshold: Double,
    val unit: Unit
) {
    /**
     * Evaluate the status based on the current value
     */
    fun evaluateStatus(value: Double): SensorStatus {
        return when {
            value >= criticalThreshold -> SensorStatus.CRITICAL
            value >= warningThreshold -> SensorStatus.WARNING
            else -> SensorStatus.NORMAL
        }
    }

    companion object {
        /**
         * Get default threshold for a specific sensor using SensorThresholdConfig
         */
        fun getDefaultForSensor(sensorId: SensorId): AlertThreshold {
            val config = SensorThresholdConfig.forSensor(sensorId)
            return AlertThreshold(
                sensorId = sensorId,
                warningThreshold = config.defaultWarning,
                criticalThreshold = config.defaultCritical,
                unit = config.unit
            )
        }

        /**
         * Default thresholds for each sensor (Imperial units)
         * Now dynamically generates for any sensor
         */
        fun getDefaults(): Map<SensorId, AlertThreshold> {
            return mapOf(
                SensorId.OIL_TEMP to AlertThreshold(
                    sensorId = SensorId.OIL_TEMP,
                    warningThreshold = 240.0,  // °F
                    criticalThreshold = 260.0, // °F
                    unit = Unit.FAHRENHEIT
                ),
                SensorId.COOLANT_TEMP to AlertThreshold(
                    sensorId = SensorId.COOLANT_TEMP,
                    warningThreshold = 220.0,  // °F
                    criticalThreshold = 240.0, // °F
                    unit = Unit.FAHRENHEIT
                ),
                SensorId.INTAKE_AIR_TEMP_1 to AlertThreshold(
                    sensorId = SensorId.INTAKE_AIR_TEMP_1,
                    warningThreshold = 150.0,  // °F (intake air shouldn't get too hot)
                    criticalThreshold = 180.0, // °F
                    unit = Unit.FAHRENHEIT
                ),
                SensorId.TRANS_TEMP to AlertThreshold(
                    sensorId = SensorId.TRANS_TEMP,
                    warningThreshold = 200.0,  // °F
                    criticalThreshold = 220.0, // °F
                    unit = Unit.FAHRENHEIT
                ),
                SensorId.BOOST to AlertThreshold(
                    sensorId = SensorId.BOOST,
                    warningThreshold = 30.0,   // PSI
                    criticalThreshold = 35.0,  // PSI
                    unit = Unit.PSI
                )
            )
        }
    }
}
