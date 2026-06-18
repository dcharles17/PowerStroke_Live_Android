package com.powerstrokelive.app.shared.util

import com.powerstrokelive.app.shared.model.Unit as MeasurementUnit
import com.powerstrokelive.app.shared.model.UnitSystem

/**
 * Utility for converting between different units of measurement
 */
object UnitConverter {
    /**
     * Convert Celsius to Fahrenheit
     */
    fun celsiusToFahrenheit(celsius: Double): Double {
        return celsius * 9.0 / 5.0 + 32.0
    }

    /**
     * Convert Fahrenheit to Celsius
     */
    fun fahrenheitToCelsius(fahrenheit: Double): Double {
        return (fahrenheit - 32.0) * 5.0 / 9.0
    }

    /**
     * Convert kPa to PSI
     */
    fun kpaToPsi(kpa: Double): Double {
        return kpa * 0.145038
    }

    /**
     * Convert PSI to kPa
     */
    fun psiToKpa(psi: Double): Double {
        return psi / 0.145038
    }

    /**
     * Convert a value from one unit to another
     */
    fun convert(value: Double, fromUnit: MeasurementUnit, toUnit: MeasurementUnit): Double {
        if (fromUnit == toUnit) return value

        return when {
            fromUnit == MeasurementUnit.CELSIUS && toUnit == MeasurementUnit.FAHRENHEIT -> celsiusToFahrenheit(value)
            fromUnit == MeasurementUnit.FAHRENHEIT && toUnit == MeasurementUnit.CELSIUS -> fahrenheitToCelsius(value)
            fromUnit == MeasurementUnit.KPA && toUnit == MeasurementUnit.PSI -> kpaToPsi(value)
            fromUnit == MeasurementUnit.PSI && toUnit == MeasurementUnit.KPA -> psiToKpa(value)
            else -> throw IllegalArgumentException("Cannot convert from $fromUnit to $toUnit")
        }
    }

    /**
     * Get the appropriate unit for a sensor reading based on unit system
     */
    fun getUnitForSensor(
        sensorType: SensorType,
        unitSystem: UnitSystem
    ): MeasurementUnit {
        return when (sensorType) {
            SensorType.TEMPERATURE -> unitSystem.temperatureUnit()
            SensorType.PRESSURE -> unitSystem.pressureUnit()
        }
    }
}

/**
 * Categories of sensor measurements
 */
enum class SensorType {
    TEMPERATURE,
    PRESSURE
}
