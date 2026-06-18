package com.powerstrokelive.app.shared.model

/**
 * Statistical data for a sensor during the current session
 */
data class SessionStats(
    val sensorId: SensorId,
    val min: Double = Double.MAX_VALUE,
    val max: Double = Double.MIN_VALUE,
    val average: Double = 0.0,
    val sampleCount: Int = 0,
    val unit: Unit
) {
    /**
     * Update stats with a new reading
     */
    fun update(value: Double): SessionStats {
        val newMin = minOf(min, value)
        val newMax = maxOf(max, value)
        val newCount = sampleCount + 1
        val newAverage = (average * sampleCount + value) / newCount

        return copy(
            min = newMin,
            max = newMax,
            average = newAverage,
            sampleCount = newCount
        )
    }

    /**
     * Reset stats for a new session
     */
    fun reset(): SessionStats {
        return SessionStats(
            sensorId = sensorId,
            unit = unit
        )
    }

    /**
     * Check if stats contain valid data
     */
    fun hasData(): Boolean {
        return sampleCount > 0
    }
}
