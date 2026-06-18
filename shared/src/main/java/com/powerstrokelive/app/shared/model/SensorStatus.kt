package com.powerstrokelive.app.shared.model

/**
 * Alert severity level for threshold-based alerts
 */
enum class AlertLevel {
    /**
     * Warning threshold exceeded (amber alert)
     */
    WARNING,

    /**
     * Critical threshold exceeded (red alert)
     */
    CRITICAL
}

/**
 * Status of a sensor reading
 */
enum class SensorStatus {
    /**
     * Normal operating range
     */
    NORMAL,

    /**
     * Diesel particulate filter regeneration in progress
     */
    REGEN,

    /**
     * Value approaching critical threshold
     */
    WARNING,

    /**
     * Value exceeded critical threshold
     */
    CRITICAL,

    /**
     * Sensor error or no data
     */
    ERROR;

    /**
     * Check if status requires user attention
     */
    fun requiresAttention(): Boolean {
        return this == WARNING || this == CRITICAL || this == ERROR
    }

    /**
     * Get priority for alert ordering (higher = more urgent)
     */
    fun priority(): Int {
        return when (this) {
            CRITICAL -> 4
            ERROR -> 3
            WARNING -> 2
            REGEN -> 1
            NORMAL -> 0
        }
    }
}
