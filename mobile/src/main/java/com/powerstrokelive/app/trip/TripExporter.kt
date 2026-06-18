package com.powerstrokelive.app.trip

import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.core.content.FileProvider
import com.google.gson.Gson
import com.google.gson.GsonBuilder
import com.powerstrokelive.app.shared.proto.TripLog
import java.io.File
import java.text.SimpleDateFormat
import java.util.*

/**
 * Utility for exporting trip logs as JSON
 *
 * Features:
 * - Convert protobuf TripLog to JSON
 * - Share via Android ShareSheet
 * - Export single trip or all trips
 */
object TripExporter {

    private const val TAG = "TripExporter"
    private val gson: Gson = GsonBuilder().setPrettyPrinting().create()

    /**
     * Data class representation of TripLog for JSON export
     */
    data class TripLogJson(
        val id: String,
        val startTime: Long,
        val endTime: Long,
        val durationMinutes: Double,
        val maxValues: MaxValues,
        val averageValues: AverageValues,
        val context: TripContext,
        val statistics: TripStatistics,
        val snapshots: List<SnapshotJson>,
        val alertEvents: List<AlertEventJson>
    )

    data class MaxValues(
        val speed: Double?,
        val rpm: Double?,
        val coolantTemp: Double?,
        val oilTemp: Double?,
        val boost: Double?,
        val egt: Double?,
        val intakeAirTemp: Double?,
        val transTemp: Double?
    )

    data class AverageValues(
        val speed: Double?,
        val rpm: Double?,
        val coolantTemp: Double?,
        val oilTemp: Double?,
        val boost: Double?
    )

    data class TripContext(
        val vehicleId: String?,
        val obdDeviceName: String
    )

    data class TripStatistics(
        val snapshotCount: Int,
        val alertCount: Int,
        val startTimeFormatted: String,
        val endTimeFormatted: String
    )

    data class SnapshotJson(
        val timestamp: Long,
        val timestampFormatted: String,
        val sensorValues: Map<String, Double>
    )

    data class AlertEventJson(
        val timestamp: Long,
        val timestampFormatted: String,
        val sensorId: String,
        val severity: String,
        val value: Double,
        val threshold: Double
    )

    /**
     * Convert TripLog protobuf to JSON string
     */
    fun exportAsJson(trip: TripLog): String {
        val tripJson = toTripLogJson(trip)
        return gson.toJson(tripJson)
    }

    /**
     * Convert TripLog protobuf to data class
     */
    private fun toTripLogJson(trip: TripLog): TripLogJson {
        val dateFormat = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)

        return TripLogJson(
            id = trip.id,
            startTime = trip.startTime,
            endTime = trip.endTime,
            durationMinutes = trip.durationMinutes,
            maxValues = MaxValues(
                speed = trip.maxSpeed.takeIf { it > 0.0 },
                rpm = trip.maxRpm.takeIf { it > 0.0 },
                coolantTemp = trip.maxCoolantTemp.takeIf { it > 0.0 },
                oilTemp = trip.maxOilTemp.takeIf { it > 0.0 },
                boost = trip.maxBoost.takeIf { it > 0.0 },
                egt = trip.maxEgt.takeIf { it > 0.0 },
                intakeAirTemp = trip.maxIntakeAirTemp.takeIf { it > 0.0 },
                transTemp = trip.maxTransTemp.takeIf { it > 0.0 }
            ),
            averageValues = AverageValues(
                speed = trip.avgSpeed.takeIf { it > 0.0 },
                rpm = trip.avgRpm.takeIf { it > 0.0 },
                coolantTemp = trip.avgCoolantTemp.takeIf { it > 0.0 },
                oilTemp = trip.avgOilTemp.takeIf { it > 0.0 },
                boost = trip.avgBoost.takeIf { it > 0.0 }
            ),
            context = TripContext(
                vehicleId = trip.vehicleId.takeIf { it.isNotEmpty() },
                obdDeviceName = trip.obdDeviceName
            ),
            statistics = TripStatistics(
                snapshotCount = trip.snapshotCount,
                alertCount = trip.alertCount,
                startTimeFormatted = dateFormat.format(Date(trip.startTime)),
                endTimeFormatted = dateFormat.format(Date(trip.endTime))
            ),
            snapshots = trip.snapshotsList.map { snapshot ->
                SnapshotJson(
                    timestamp = snapshot.timestamp,
                    timestampFormatted = dateFormat.format(Date(snapshot.timestamp)),
                    sensorValues = snapshot.sensorValuesMap
                )
            },
            alertEvents = trip.alertEventsList.map { event ->
                AlertEventJson(
                    timestamp = event.timestamp,
                    timestampFormatted = dateFormat.format(Date(event.timestamp)),
                    sensorId = event.sensorId,
                    severity = event.severity,
                    value = event.value,
                    threshold = event.threshold
                )
            }
        )
    }

    /**
     * Share a trip as JSON file via ShareSheet
     */
    fun shareTrip(context: Context, trip: TripLog) {
        try {
            val json = exportAsJson(trip)
            val fileName = "trip_${trip.id}.json"

            // Write JSON to cache directory
            val file = File(context.cacheDir, fileName)
            file.writeText(json)

            // Get URI from FileProvider
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )

            // Create share intent
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "Trip Log - ${SimpleDateFormat("yyyy-MM-dd", Locale.US).format(Date(trip.startTime))}")
                putExtra(Intent.EXTRA_TEXT, "WideOpen Live trip log export")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            // Launch ShareSheet
            context.startActivity(Intent.createChooser(shareIntent, "Export Trip"))

            Log.d(TAG, "Trip shared successfully: ${trip.id}")
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing trip", e)
            throw e
        }
    }

    /**
     * Export all trips as single JSON array
     */
    fun exportAllTrips(trips: List<TripLog>): String {
        val tripsJson = trips.map { toTripLogJson(it) }
        return gson.toJson(tripsJson)
    }

    /**
     * Share all trips as JSON file via ShareSheet
     */
    fun shareAllTrips(context: Context, trips: List<TripLog>) {
        try {
            val json = exportAllTrips(trips)
            val fileName = "all_trips_${System.currentTimeMillis()}.json"

            // Write JSON to cache directory
            val file = File(context.cacheDir, fileName)
            file.writeText(json)

            // Get URI from FileProvider
            val uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.provider",
                file
            )

            // Create share intent
            val shareIntent = Intent(Intent.ACTION_SEND).apply {
                type = "application/json"
                putExtra(Intent.EXTRA_STREAM, uri)
                putExtra(Intent.EXTRA_SUBJECT, "All Trip Logs (${trips.size} trips)")
                putExtra(Intent.EXTRA_TEXT, "WideOpen Live trip logs export")
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }

            // Launch ShareSheet
            context.startActivity(Intent.createChooser(shareIntent, "Export All Trips"))

            Log.d(TAG, "All trips shared successfully: ${trips.size} trips")
        } catch (e: Exception) {
            Log.e(TAG, "Error sharing all trips", e)
            throw e
        }
    }
}
