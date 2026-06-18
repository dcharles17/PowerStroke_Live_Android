package com.powerstrokelive.app.shared.model

/**
 * Dashboard layout configuration
 * Defines which sensors to display and how they're arranged
 */
data class DashboardLayout(
    val id: String,
    val name: String,
    val sensors: List<SensorId>,
    val columnCount: Int = 2,
    val isCustom: Boolean = false,
    val lastModified: Long = System.currentTimeMillis()
) {
    companion object {
        /**
         * Default layout - essential sensors for monitoring
         */
        val DEFAULT = DashboardLayout(
            id = "default",
            name = "Default",
            sensors = listOf(
                SensorId.OIL_TEMP,
                SensorId.COOLANT_TEMP,
                SensorId.INTAKE_AIR_TEMP_1,
                SensorId.TRANS_TEMP,
                SensorId.BOOST
            ),
            columnCount = 2,
            isCustom = false
        )

        /**
         * Performance layout - boost, EGT, fuel pressure
         */
        val PERFORMANCE = DashboardLayout(
            id = "performance",
            name = "Performance",
            sensors = listOf(
                SensorId.BOOST,
                SensorId.EGT_POST_TURBO,
                SensorId.FUEL_RAIL_PRESSURE,
                SensorId.INTAKE_AIR_TEMP_1,
                SensorId.EXHAUST_BACK_PRESSURE,
                SensorId.ACCELERATOR_PEDAL_POSITION
            ),
            columnCount = 2,
            isCustom = false
        )

        /**
         * Temperatures layout - all temperature sensors
         */
        val TEMPERATURES = DashboardLayout(
            id = "temperatures",
            name = "Temperatures",
            sensors = listOf(
                SensorId.COOLANT_TEMP,
                SensorId.OIL_TEMP,
                SensorId.TRANS_TEMP,
                SensorId.INTAKE_AIR_TEMP_1,
                SensorId.INTAKE_AIR_TEMP_2,
                SensorId.AMBIENT_AIR_TEMP,
                SensorId.EGT_POST_TURBO,
                SensorId.EGT_POST_SCR_PRE_DPF,
                SensorId.EGT_PRE_DPF,
                SensorId.EGT_POST_DPF
            ),
            columnCount = 2,
            isCustom = false
        )

        /**
         * Diesel Monitor - DPF, regen, and diesel-specific sensors
         */
        val DIESEL_MONITOR = DashboardLayout(
            id = "diesel",
            name = "Diesel Monitor",
            sensors = listOf(
                SensorId.DPF_REGEN_STATUS,
                SensorId.DPF_SOOT_LEVEL,
                SensorId.DPF_PRESSURE,
                SensorId.DPF_DISTANCE_SINCE_REGEN,
                SensorId.EGT_POST_TURBO,
                SensorId.OIL_TEMP,
                SensorId.TRANS_TEMP,
                SensorId.FUEL_RAIL_PRESSURE,
                SensorId.BOOST
            ),
            columnCount = 2,
            isCustom = false
        )

        /**
         * Compact layout - single column, essential sensors only
         */
        val COMPACT = DashboardLayout(
            id = "compact",
            name = "Compact",
            sensors = listOf(
                SensorId.COOLANT_TEMP,
                SensorId.OIL_TEMP,
                SensorId.TRANS_TEMP,
                SensorId.BOOST,
                SensorId.FUEL_RAIL_PRESSURE
            ),
            columnCount = 1,
            isCustom = false
        )

        /**
         * All preset layouts
         */
        val PRESETS = listOf(
            DEFAULT,
            PERFORMANCE,
            TEMPERATURES,
            DIESEL_MONITOR,
            COMPACT
        )

        /**
         * Get preset by ID
         */
        fun getPresetById(id: String): DashboardLayout? {
            return PRESETS.find { it.id == id }
        }
    }

    /**
     * Create a copy with updated sensors
     */
    fun withSensors(newSensors: List<SensorId>): DashboardLayout {
        return copy(
            sensors = newSensors,
            isCustom = true,
            lastModified = System.currentTimeMillis()
        )
    }

    /**
     * Create a copy with updated column count
     */
    fun withColumnCount(count: Int): DashboardLayout {
        require(count in 1..3) { "Column count must be between 1 and 3" }
        return copy(
            columnCount = count,
            isCustom = true,
            lastModified = System.currentTimeMillis()
        )
    }

    /**
     * Check if this layout is valid
     */
    fun isValid(): Boolean {
        return sensors.isNotEmpty() && columnCount in 1..3
    }
}
