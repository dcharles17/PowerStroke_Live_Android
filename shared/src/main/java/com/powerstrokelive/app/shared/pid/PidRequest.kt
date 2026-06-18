package com.powerstrokelive.app.shared.pid

import com.powerstrokelive.app.shared.model.PidMode
import com.powerstrokelive.app.shared.model.SensorId

/**
 * Represents an OBD-II PID request
 */
data class PidRequest(
    val mode: PidMode,
    val pid: String,
    val sensorId: SensorId? = null
) {
    /**
     * Format the request as an OBD-II command string
     */
    fun toCommandString(): String {
        return "${mode.code} $pid\r"
    }

    companion object {
        /**
         * Create a PID request for a specific sensor
         */
        fun forSensor(sensorId: SensorId): PidRequest {
            return PidRequest(
                mode = sensorId.mode,
                pid = sensorId.pidCode,
                sensorId = sensorId
            )
        }

        /**
         * Parse a command string into a PID request
         */
        fun fromCommandString(command: String): PidRequest? {
            val parts = command.trim().split(" ")
            if (parts.size < 2) return null

            val mode = when (parts[0]) {
                "01" -> PidMode.MODE_01
                "22" -> PidMode.MODE_22
                else -> return null
            }

            return PidRequest(
                mode = mode,
                pid = parts[1]
            )
        }
    }
}
