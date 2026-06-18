package com.powerstrokelive.app.shared.model

/**
 * Represents a single sensor reading with value, timestamp, and status
 */
data class SensorReading(
    val sensorId: SensorId,
    val value: Double,
    val unit: Unit,
    val status: SensorStatus,
    val timestamp: Long = System.currentTimeMillis()
) {
    /**
     * Check if the reading is stale (older than threshold)
     */
    fun isStale(thresholdMs: Long = 2000): Boolean {
        return System.currentTimeMillis() - timestamp > thresholdMs
    }

    /**
     * Format the value for display
     */
    fun formattedValue(decimals: Int = 1): String {
        return "%.${decimals}f".format(value)
    }
}

/**
 * Units of measurement for sensor readings
 */
enum class Unit(val symbol: String) {
    // Temperature
    CELSIUS("°C"),
    FAHRENHEIT("°F"),

    // Pressure
    PSI("PSI"),
    KPA("kPa"),
    BAR("BAR"),

    // Percentage
    PERCENT("%"),

    // Distance
    MILES("mi"),
    KILOMETERS("km"),

    // Speed
    MPH("mph"),
    KMH("km/h"),

    // Volume
    LITERS("L"),
    GALLONS("gal"),

    // Mass
    MILLIGRAMS("mg"),
    GRAMS("g"),

    // Special
    BINARY(""),  // On/Off status (0 or 1)
    NONE(""),    // No unit (like gear number)
    UNKNOWN("");

    companion object {
        fun fromSymbol(symbol: String): Unit {
            return entries.find { it.symbol == symbol } ?: UNKNOWN
        }
    }
}
