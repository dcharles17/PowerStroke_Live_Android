package com.powerstrokelive.app.shared.model

/**
 * Configuration for alert threshold ranges by sensor type.
 * Provides default thresholds and slider ranges for the AlertsScreen UI.
 */
data class SensorThresholdConfig(
    val sensorId: SensorId,
    val defaultWarning: Double,
    val defaultCritical: Double,
    val minValue: Double,
    val maxValue: Double,
    val unit: Unit,
    val step: Int = 1,
    val isLowBad: Boolean = false  // True for sensors where LOW value triggers warning (DEF, Oil Life)
) {
    companion object {
        /**
         * Get threshold configuration for any sensor
         */
        fun forSensor(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId.category) {
                SensorCategory.TEMPERATURE -> getTemperatureConfig(sensorId)
                SensorCategory.PRESSURE -> getPressureConfig(sensorId)
                SensorCategory.EXHAUST -> getExhaustConfig(sensorId)
                SensorCategory.DPF_REGEN -> getDpfRegenConfig(sensorId)
                SensorCategory.FUEL -> getFuelConfig(sensorId)
                SensorCategory.CYLINDERS -> getCylinderConfig(sensorId)
                SensorCategory.ELECTRICAL -> getElectricalConfig(sensorId)
                SensorCategory.ENGINE -> getEngineConfig(sensorId)
                SensorCategory.MAINTENANCE -> getMaintenanceConfig(sensorId)
                SensorCategory.TPMS -> getTpmsConfig(sensorId)
                SensorCategory.ABS -> getAbsConfig(sensorId)
            }
        }

        /**
         * Temperature sensors: most common, ranges 100-300°F typical
         * EGR sensors can go up to 600°F
         */
        private fun getTemperatureConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.OIL_TEMP -> SensorThresholdConfig(
                    sensorId, 240.0, 260.0, 100.0, 300.0, Unit.FAHRENHEIT
                )
                SensorId.COOLANT_TEMP, SensorId.COOLANT_TEMP_2 -> SensorThresholdConfig(
                    sensorId, 220.0, 240.0, 100.0, 280.0, Unit.FAHRENHEIT
                )
                SensorId.TRANS_TEMP -> SensorThresholdConfig(
                    sensorId, 200.0, 220.0, 100.0, 280.0, Unit.FAHRENHEIT
                )
                SensorId.INTAKE_AIR_TEMP_1, SensorId.INTAKE_AIR_TEMP_2 -> SensorThresholdConfig(
                    sensorId, 150.0, 180.0, 50.0, 250.0, Unit.FAHRENHEIT
                )
                SensorId.AMBIENT_AIR_TEMP -> SensorThresholdConfig(
                    sensorId, 100.0, 120.0, -40.0, 150.0, Unit.FAHRENHEIT
                )
                // EGR sensors - higher temps (these run 350-600°F typically)
                SensorId.EGR_COOLER_INLET, SensorId.EGR_COOLER_INLET_055E,
                SensorId.EGR_INLET_F459, SensorId.EGR_INLET_F461 -> SensorThresholdConfig(
                    sensorId, 450.0, 500.0, 200.0, 700.0, Unit.FAHRENHEIT, step = 5
                )
                SensorId.EGR_COOLER_OUTLET -> SensorThresholdConfig(
                    sensorId, 350.0, 400.0, 150.0, 500.0, Unit.FAHRENHEIT, step = 5
                )
                else -> SensorThresholdConfig(
                    sensorId, 200.0, 250.0, 100.0, 300.0, Unit.FAHRENHEIT
                )
            }
        }

        /**
         * Exhaust sensors: EGT can go 600-1200°F during normal operation,
         * up to 1400°F during regen
         */
        private fun getExhaustConfig(sensorId: SensorId): SensorThresholdConfig {
            return SensorThresholdConfig(
                sensorId, 1100.0, 1300.0, 400.0, 1500.0, Unit.FAHRENHEIT, step = 10
            )
        }

        /**
         * Pressure sensors: PSI ranges vary significantly by sensor
         */
        private fun getPressureConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.BOOST -> SensorThresholdConfig(
                    sensorId, 30.0, 35.0, 0.0, 50.0, Unit.PSI
                )
                SensorId.FUEL_RAIL_PRESSURE -> SensorThresholdConfig(
                    sensorId, 25000.0, 28000.0, 10000.0, 35000.0, Unit.PSI, step = 500
                )
                SensorId.FUEL_RAIL_PRESSURE_LOW -> SensorThresholdConfig(
                    sensorId, 50.0, 60.0, 20.0, 100.0, Unit.PSI
                )
                SensorId.EXHAUST_BACK_PRESSURE, SensorId.DPF_PRESSURE -> SensorThresholdConfig(
                    sensorId, 10.0, 15.0, 0.0, 25.0, Unit.PSI
                )
                else -> SensorThresholdConfig(
                    sensorId, 30.0, 40.0, 0.0, 100.0, Unit.PSI
                )
            }
        }

        /**
         * DPF/Regen: percentages and distances
         */
        private fun getDpfRegenConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.DPF_SOOT_LEVEL -> SensorThresholdConfig(
                    sensorId, 75.0, 90.0, 0.0, 100.0, Unit.PERCENT
                )
                SensorId.DPF_DISTANCE_SINCE_REGEN, SensorId.DPF_REGEN_AVG_DISTANCE -> SensorThresholdConfig(
                    sensorId, 300.0, 400.0, 0.0, 500.0, Unit.MILES, step = 10
                )
                SensorId.DPF_REGEN_STATUS -> SensorThresholdConfig(
                    sensorId, 1.0, 1.0, 0.0, 1.0, Unit.NONE  // Binary - on/off
                )
                else -> SensorThresholdConfig(
                    sensorId, 75.0, 90.0, 0.0, 100.0, Unit.PERCENT
                )
            }
        }

        /**
         * Fuel system: percentages (DEF uses "low is bad" logic)
         */
        private fun getFuelConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.DEF_LEVEL -> SensorThresholdConfig(
                    sensorId = sensorId,
                    defaultWarning = 25.0,  // Warning when below 25%
                    defaultCritical = 10.0, // Critical when below 10%
                    minValue = 0.0,
                    maxValue = 100.0,
                    unit = Unit.PERCENT,
                    isLowBad = true
                )
                SensorId.FUEL_RAIL_PRESSURE_CONTROL -> SensorThresholdConfig(
                    sensorId, 80.0, 90.0, 0.0, 100.0, Unit.PERCENT
                )
                else -> SensorThresholdConfig(
                    sensorId, 80.0, 90.0, 0.0, 100.0, Unit.PERCENT
                )
            }
        }

        /**
         * Cylinder fuel balance: percentage deviation from normal
         */
        private fun getCylinderConfig(sensorId: SensorId): SensorThresholdConfig {
            return SensorThresholdConfig(
                sensorId, 10.0, 15.0, -20.0, 20.0, Unit.PERCENT
            )
        }

        /**
         * Electrical: voltage for alternators
         */
        private fun getElectricalConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.ALTERNATOR_1_MONITOR, SensorId.ALTERNATOR_2_MONITOR -> SensorThresholdConfig(
                    sensorId, 14.5, 15.0, 10.0, 16.0, Unit.NONE  // Volts - no Unit.VOLTS defined
                )
                SensorId.GLOW_PLUG_STATUS -> SensorThresholdConfig(
                    sensorId, 1.0, 1.0, 0.0, 1.0, Unit.NONE  // Binary
                )
                else -> SensorThresholdConfig(
                    sensorId, 14.0, 15.0, 10.0, 16.0, Unit.NONE
                )
            }
        }

        /**
         * Engine control: pedal position percentage, gear number
         */
        private fun getEngineConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.ACCELERATOR_PEDAL_POSITION -> SensorThresholdConfig(
                    sensorId, 90.0, 100.0, 0.0, 100.0, Unit.PERCENT
                )
                SensorId.TRANSMISSION_GEAR -> SensorThresholdConfig(
                    sensorId, 6.0, 7.0, 0.0, 10.0, Unit.NONE
                )
                else -> SensorThresholdConfig(
                    sensorId, 90.0, 100.0, 0.0, 100.0, Unit.PERCENT
                )
            }
        }

        /**
         * Maintenance: percentages and miles (oil life uses "low is bad")
         */
        private fun getMaintenanceConfig(sensorId: SensorId): SensorThresholdConfig {
            return when (sensorId) {
                SensorId.OIL_LIFE_PERCENT -> SensorThresholdConfig(
                    sensorId = sensorId,
                    defaultWarning = 20.0,  // Warning when below 20%
                    defaultCritical = 10.0, // Critical when below 10%
                    minValue = 0.0,
                    maxValue = 100.0,
                    unit = Unit.PERCENT,
                    isLowBad = true
                )
                SensorId.DISTANCE_SINCE_OIL_CHANGE -> SensorThresholdConfig(
                    sensorId, 7000.0, 9000.0, 0.0, 15000.0, Unit.MILES, step = 500
                )
                else -> SensorThresholdConfig(
                    sensorId, 20.0, 10.0, 0.0, 100.0, Unit.PERCENT, isLowBad = true
                )
            }
        }

        /**
         * TPMS: PSI for truck tires (typically 60-80 PSI)
         */
        private fun getTpmsConfig(sensorId: SensorId): SensorThresholdConfig {
            return SensorThresholdConfig(
                sensorId, 80.0, 90.0, 30.0, 120.0, Unit.PSI
            )
        }

        /**
         * ABS wheel speed: MPH
         */
        private fun getAbsConfig(sensorId: SensorId): SensorThresholdConfig {
            return SensorThresholdConfig(
                sensorId, 85.0, 95.0, 0.0, 120.0, Unit.MPH
            )
        }
    }
}
