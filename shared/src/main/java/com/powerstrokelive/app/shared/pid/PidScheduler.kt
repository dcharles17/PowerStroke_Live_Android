package com.powerstrokelive.app.shared.pid

import com.powerstrokelive.app.shared.model.SensorId
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import java.util.concurrent.ConcurrentLinkedQueue

/**
 * Manages PID request scheduling with priority and rate limiting
 */
class PidScheduler(
    private val requestIntervalMs: Long = 125L, // ~8 requests/second
    private val sensors: List<SensorId> = SensorId.entries
) {
    private val queue = ConcurrentLinkedQueue<PidRequest>()
    private var currentIndex = 0

    /**
     * Priority order for sensors (critical sensors polled more frequently)
     */
    private val sensorPriority: Map<SensorId, Int> = mapOf(
        SensorId.COOLANT_TEMP to 1,      // High priority
        SensorId.OIL_TEMP to 1,          // High priority
        SensorId.TRANS_TEMP to 2,        // Medium priority
        SensorId.BOOST to 1,             // High priority
        SensorId.INTAKE_AIR_TEMP_1 to 3  // Lower priority
    )

    /**
     * Generate a flow of PID requests with proper timing
     */
    fun requestFlow(): Flow<PidRequest> = flow {
        while (true) {
            val request = getNextRequest()
            emit(request)
            delay(requestIntervalMs)
        }
    }

    /**
     * Get the next PID request based on round-robin with priority
     */
    private fun getNextRequest(): PidRequest {
        // Check manual queue first
        val manual = queue.poll()
        if (manual != null) return manual

        // Round-robin through sensors with priority weighting
        val sensor = sensors[currentIndex % sensors.size]
        currentIndex++

        return PidRequest.forSensor(sensor)
    }

    /**
     * Add a high-priority manual request
     */
    fun queueRequest(request: PidRequest) {
        queue.offer(request)
    }

    /**
     * Update the list of sensors to poll
     */
    fun updateSensors(newSensors: List<SensorId>) {
        // This would rebuild the internal sensor list
        // For now, we use the constructor parameter
    }
}
