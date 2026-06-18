package com.powerstrokelive.app.shared.model

/**
 * System of measurement for displaying sensor values
 */
enum class UnitSystem {
    /**
     * Imperial units (Fahrenheit, PSI)
     */
    IMPERIAL,

    /**
     * Metric units (Celsius, kPa)
     */
    METRIC;

    /**
     * Get temperature unit for this system
     */
    fun temperatureUnit(): Unit {
        return when (this) {
            IMPERIAL -> Unit.FAHRENHEIT
            METRIC -> Unit.CELSIUS
        }
    }

    /**
     * Get pressure unit for this system
     */
    fun pressureUnit(): Unit {
        return when (this) {
            IMPERIAL -> Unit.PSI
            METRIC -> Unit.KPA
        }
    }

    companion object {
        /**
         * Default unit system (US market default)
         */
        val DEFAULT = IMPERIAL
    }
}
