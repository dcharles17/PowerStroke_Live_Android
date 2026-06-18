package com.powerstrokelive.app.shared.trip

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.google.protobuf.InvalidProtocolBufferException
import com.powerstrokelive.app.shared.model.AlertLevel
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.proto.AlertEvent
import com.powerstrokelive.app.shared.proto.TripLog
import com.powerstrokelive.app.shared.proto.TripLogsPreferences
import kotlinx.coroutines.flow.*
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Serializer for TripLogsPreferences protobuf
 */
object TripLogsSerializer : Serializer<TripLogsPreferences> {
    override val defaultValue: TripLogsPreferences = TripLogsPreferences.getDefaultInstance()

    override suspend fun readFrom(input: InputStream): TripLogsPreferences {
        try {
            return TripLogsPreferences.parseFrom(input)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read trip logs proto.", exception)
        }
    }

    override suspend fun writeTo(t: TripLogsPreferences, output: OutputStream) {
        t.writeTo(output)
    }
}

/**
 * DataStore instance for trip logs
 */
private val Context.tripLogsDataStore: DataStore<TripLogsPreferences> by dataStore(
    fileName = "trip_logs.pb",
    serializer = TripLogsSerializer
)

/**
 * Repository for managing trip logs using Proto DataStore
 *
 * Handles trip lifecycle:
 * - Starting new trips (auto or manual)
 * - Tracking running min/max/avg stats per sensor
 * - Logging alert events
 * - Ending trips and saving statistics
 * - Managing trip history (max 100 trips)
 */
class TripLoggingRepository(private val context: Context) {

    companion object {
        private const val MAX_TRIPS_DEFAULT = 100
    }

    // Flow of all trip logs preferences
    private val tripLogsFlow: Flow<TripLogsPreferences> = context.tripLogsDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(TripLogsPreferences.getDefaultInstance())
            } else {
                throw exception
            }
        }

    // Flow of all trips (most recent first)
    val tripsFlow: Flow<List<TripLog>> = tripLogsFlow.map { it.tripsList }

    // StateFlow of active trip (null if no active trip)
    private val _activeTripFlow = MutableStateFlow<TripLog?>(null)
    val activeTripFlow: StateFlow<TripLog?> = _activeTripFlow.asStateFlow()

    // Track whether a trip is currently active
    val isTripActive: StateFlow<Boolean> = _activeTripFlow.map { it != null }
        .stateIn(
            scope = kotlinx.coroutines.CoroutineScope(kotlinx.coroutines.Dispatchers.IO),
            started = SharingStarted.Eagerly,
            initialValue = false
        )

    // In-memory running stats for the active trip
    private val runningStats = mutableMapOf<String, SensorStats>()
    private var readingCount = 0

    /**
     * Tracks running statistics for a single sensor
     */
    private data class SensorStats(
        var min: Double = Double.MAX_VALUE,
        var max: Double = Double.MIN_VALUE,
        var sum: Double = 0.0,
        var count: Int = 0
    ) {
        fun update(value: Double) {
            if (value < min) min = value
            if (value > max) max = value
            sum += value
            count++
        }

        val avg: Double get() = if (count > 0) sum / count else 0.0
    }

    /**
     * Start a new trip
     *
     * @param deviceName Name of the OBD device connected
     * @param vehicleId Optional vehicle profile ID
     * @param sensorsToLog List of sensors to log for this trip (from dashboard layout)
     * @return The newly created trip ID
     */
    suspend fun startTrip(
        deviceName: String,
        vehicleId: String? = null,
        sensorsToLog: List<SensorId> = SensorId.defaultDashboard()
    ): String {
        // Don't start if already active
        if (_activeTripFlow.value != null) {
            return _activeTripFlow.value!!.id
        }

        // Reset running stats
        runningStats.clear()
        readingCount = 0

        val tripId = UUID.randomUUID().toString()
        val currentTime = System.currentTimeMillis()

        val newTrip = TripLog.newBuilder()
            .setId(tripId)
            .setStartTime(currentTime)
            .setObdDeviceName(deviceName)
            .addAllLoggedSensorIds(sensorsToLog.map { it.name })
            .apply {
                vehicleId?.let { setVehicleId(it) }
            }
            .build()

        _activeTripFlow.value = newTrip
        return tripId
    }

    /**
     * Update running statistics with new sensor readings
     *
     * Called periodically during an active trip (every ~3 seconds)
     * Tracks min, max, and running average for each sensor
     *
     * @param readings Map of current sensor readings
     */
    suspend fun updateStats(readings: Map<SensorId, SensorReading>) {
        val activeTrip = _activeTripFlow.value ?: return

        // Get the list of sensors we should log for this trip
        val loggedSensors = activeTrip.loggedSensorIdsList.toSet()

        // Filter readings to only include logged sensors
        val filteredReadings = if (loggedSensors.isNotEmpty()) {
            readings.filterKeys { it.name in loggedSensors }
        } else {
            readings
        }

        // Update running stats for each sensor
        filteredReadings.forEach { (sensorId, reading) ->
            val value = reading.value
            val stats = runningStats.getOrPut(sensorId.name) { SensorStats() }
            stats.update(value)
        }

        readingCount++

        // Update the reading count in the active trip
        val updatedTrip = activeTrip.toBuilder()
            .setReadingCount(readingCount)
            .build()

        _activeTripFlow.value = updatedTrip
    }

    /**
     * Legacy method - redirects to updateStats
     * Kept for compatibility with existing ObdService code
     */
    suspend fun captureSnapshot(readings: Map<SensorId, SensorReading>) {
        updateStats(readings)
    }

    /**
     * Log an alert event during the trip
     *
     * @param sensorId Sensor that triggered the alert
     * @param severity Alert severity (WARNING or CRITICAL)
     * @param value Sensor value when alert triggered
     * @param threshold Threshold that was exceeded
     */
    suspend fun logAlert(
        sensorId: String,
        severity: AlertLevel,
        value: Double,
        threshold: Double
    ) {
        val activeTrip = _activeTripFlow.value ?: return

        val alertEvent = AlertEvent.newBuilder()
            .setTimestamp(System.currentTimeMillis())
            .setSensorId(sensorId)
            .setSeverity(severity.name)
            .setValue(value)
            .setThreshold(threshold)
            .build()

        val updatedTrip = activeTrip.toBuilder()
            .addAlertEvents(alertEvent)
            .setAlertCount(activeTrip.alertCount + 1)
            .build()

        _activeTripFlow.value = updatedTrip
    }

    /**
     * End the active trip and save it to DataStore
     *
     * Writes final min/max/avg statistics for all logged sensors
     */
    suspend fun endTrip() {
        val activeTrip = _activeTripFlow.value ?: return

        val endTime = System.currentTimeMillis()
        val durationMinutes = (endTime - activeTrip.startTime) / 60000.0

        // Build the final trip with all statistics
        val tripBuilder = activeTrip.toBuilder()
            .setEndTime(endTime)
            .setDurationMinutes(durationMinutes)
            .setReadingCount(readingCount)

        // Add dynamic per-sensor stats
        runningStats.forEach { (sensorId, stats) ->
            if (stats.count > 0) {
                tripBuilder.putSensorMinValues(sensorId, stats.min)
                tripBuilder.putSensorMaxValues(sensorId, stats.max)
                tripBuilder.putSensorAvgValues(sensorId, stats.avg)
            }
        }

        // Also populate legacy hardcoded fields for backwards compatibility
        populateLegacyStats(tripBuilder)

        val finalTrip = tripBuilder.build()

        // Save trip to DataStore
        saveTrip(finalTrip)

        // Clear active trip and running stats
        _activeTripFlow.value = null
        runningStats.clear()
        readingCount = 0
    }

    /**
     * Populate legacy hardcoded stat fields for backwards compatibility
     */
    private fun populateLegacyStats(tripBuilder: TripLog.Builder) {
        runningStats["COOLANT_TEMP"]?.let { stats ->
            tripBuilder.setMaxCoolantTemp(stats.max)
            tripBuilder.setAvgCoolantTemp(stats.avg)
        }
        runningStats["OIL_TEMP"]?.let { stats ->
            tripBuilder.setMaxOilTemp(stats.max)
            tripBuilder.setAvgOilTemp(stats.avg)
        }
        runningStats["BOOST"]?.let { stats ->
            tripBuilder.setMaxBoost(stats.max)
            tripBuilder.setAvgBoost(stats.avg)
        }
        runningStats["EGT_POST_TURBO"]?.let { stats ->
            tripBuilder.setMaxEgt(stats.max)
        }
        runningStats["INTAKE_AIR_TEMP_1"]?.let { stats ->
            tripBuilder.setMaxIntakeAirTemp(stats.max)
        }
        runningStats["TRANS_TEMP"]?.let { stats ->
            tripBuilder.setMaxTransTemp(stats.max)
        }
    }

    /**
     * Save a trip to DataStore and enforce max trips limit
     */
    private suspend fun saveTrip(trip: TripLog) {
        context.tripLogsDataStore.updateData { prefs ->
            val maxTrips = if (prefs.maxTrips > 0) prefs.maxTrips else MAX_TRIPS_DEFAULT
            val currentTrips = prefs.tripsList.toMutableList()

            // Add new trip at the beginning (most recent first)
            currentTrips.add(0, trip)

            // Enforce max trips limit
            while (currentTrips.size > maxTrips) {
                currentTrips.removeAt(currentTrips.size - 1)
            }

            prefs.toBuilder()
                .clearTrips()
                .addAllTrips(currentTrips)
                .setMaxTrips(maxTrips)
                .build()
        }
    }

    /**
     * Delete a trip by ID
     */
    suspend fun deleteTrip(tripId: String) {
        context.tripLogsDataStore.updateData { prefs ->
            val updatedTrips = prefs.tripsList.filter { it.id != tripId }
            prefs.toBuilder()
                .clearTrips()
                .addAllTrips(updatedTrips)
                .build()
        }
    }

    /**
     * Get a specific trip by ID
     */
    suspend fun getTripById(tripId: String): TripLog? {
        return tripsFlow.first().find { it.id == tripId }
    }
}
