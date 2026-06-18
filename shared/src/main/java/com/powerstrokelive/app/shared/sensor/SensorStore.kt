package com.powerstrokelive.app.shared.sensor

import com.powerstrokelive.app.shared.model.AlertThreshold
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.SensorStatus
import com.powerstrokelive.app.shared.model.SessionStats
import com.powerstrokelive.app.shared.model.UnitSystem
import com.powerstrokelive.app.shared.model.Unit as MeasurementUnit
import com.powerstrokelive.app.shared.util.UnitConverter
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update

/**
 * Central store for sensor readings and session statistics
 */
class SensorStore(
    private val unitSystem: UnitSystem = UnitSystem.DEFAULT
) {
    // Current sensor readings
    private val _readings = MutableStateFlow<Map<SensorId, SensorReading>>(emptyMap())
    val readings: StateFlow<Map<SensorId, SensorReading>> = _readings.asStateFlow()

    // Session statistics
    private val _stats = MutableStateFlow<Map<SensorId, SessionStats>>(emptyMap())
    val stats: StateFlow<Map<SensorId, SessionStats>> = _stats.asStateFlow()

    // Alert thresholds
    private var thresholds: Map<SensorId, AlertThreshold> = AlertThreshold.getDefaults()

    // Regen detection state
    private val _isRegenActive = MutableStateFlow(false)
    val isRegenActive: StateFlow<Boolean> = _isRegenActive.asStateFlow()

    /**
     * Update a sensor reading
     */
    fun updateReading(sensorId: SensorId, value: Double, nativeUnit: MeasurementUnit) {
        // Convert to user's preferred unit system
        val targetUnit = when (nativeUnit) {
            MeasurementUnit.CELSIUS, MeasurementUnit.FAHRENHEIT -> unitSystem.temperatureUnit()
            MeasurementUnit.KPA, MeasurementUnit.PSI -> unitSystem.pressureUnit()
            else -> nativeUnit
        }

        val convertedValue = if (nativeUnit != targetUnit) {
            UnitConverter.convert(value, nativeUnit, targetUnit)
        } else {
            value
        }

        // Evaluate status based on threshold
        val threshold = thresholds[sensorId]
        val status = threshold?.evaluateStatus(convertedValue) ?: SensorStatus.NORMAL

        // Create reading
        val reading = SensorReading(
            sensorId = sensorId,
            value = convertedValue,
            unit = targetUnit,
            status = status
        )

        // Update readings map
        _readings.update { current ->
            current + (sensorId to reading)
        }

        // Update session stats
        updateStats(sensorId, convertedValue, targetUnit)

        // Check for regen conditions
        detectRegen()
    }

    /**
     * Update session statistics for a sensor
     */
    private fun updateStats(sensorId: SensorId, value: Double, unit: MeasurementUnit) {
        _stats.update { current ->
            val existing = current[sensorId] ?: SessionStats(
                sensorId = sensorId,
                unit = unit
            )
            current + (sensorId to existing.update(value))
        }
    }

    /**
     * Detect if diesel particulate filter regeneration is active
     * Indicated by elevated exhaust gas temps or DPF regen status
     */
    private fun detectRegen() {
        // Check DPF regen status PID if available
        val regenStatus = _readings.value[SensorId.DPF_REGEN_STATUS]
        if (regenStatus != null) {
            _isRegenActive.value = regenStatus.value > 0.5 // Binary: 1.0 = active
            return
        }

        // Fallback: Check EGT post turbo temperature
        val egtTemp = _readings.value[SensorId.EGT_POST_TURBO]
        if (egtTemp != null) {
            // Regen typically occurs when EGT temps exceed ~1000°F (538°C)
            val isRegen = when (egtTemp.unit) {
                MeasurementUnit.FAHRENHEIT -> egtTemp.value > 1000.0
                MeasurementUnit.CELSIUS -> egtTemp.value > 538.0
                else -> false
            }
            _isRegenActive.value = isRegen
        }
    }

    /**
     * Get the current reading for a sensor
     */
    fun getReading(sensorId: SensorId): SensorReading? {
        return _readings.value[sensorId]
    }

    /**
     * Get session stats for a sensor
     */
    fun getStats(sensorId: SensorId): SessionStats? {
        return _stats.value[sensorId]
    }

    /**
     * Reset session statistics
     */
    fun resetStats() {
        _stats.update { current ->
            current.mapValues { (sensorId, stats) ->
                stats.reset()
            }
        }
    }

    /**
     * Update alert thresholds
     */
    fun updateThresholds(newThresholds: Map<SensorId, AlertThreshold>) {
        thresholds = newThresholds

        // Re-evaluate all current readings with new thresholds
        _readings.update { current ->
            current.mapValues { (sensorId, reading) ->
                val threshold = thresholds[sensorId]
                val newStatus = threshold?.evaluateStatus(reading.value) ?: SensorStatus.NORMAL
                reading.copy(status = newStatus)
            }
        }
    }

    /**
     * Check if any sensor has a warning or critical status
     */
    fun hasActiveAlerts(): Boolean {
        return _readings.value.values.any { it.status.requiresAttention() }
    }

    /**
     * Get all sensors with active alerts, sorted by priority
     */
    fun getActiveAlerts(): List<SensorReading> {
        return _readings.value.values
            .filter { it.status.requiresAttention() }
            .sortedByDescending { it.status.priority() }
    }
}
