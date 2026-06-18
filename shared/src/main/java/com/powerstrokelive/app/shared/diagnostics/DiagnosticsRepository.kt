package com.powerstrokelive.app.shared.diagnostics

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.google.protobuf.InvalidProtocolBufferException
import com.powerstrokelive.app.shared.proto.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.io.InputStream
import java.io.OutputStream
import java.util.UUID

/**
 * Serializer for DiagnosticsData proto
 */
object DiagnosticsDataSerializer : Serializer<DiagnosticsData> {
    override val defaultValue: DiagnosticsData = DiagnosticsData.newBuilder()
        .setMaxHistory(50)
        .build()

    override suspend fun readFrom(input: InputStream): DiagnosticsData {
        try {
            return DiagnosticsData.parseFrom(input)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read proto.", exception)
        }
    }

    override suspend fun writeTo(t: DiagnosticsData, output: OutputStream) {
        t.writeTo(output)
    }
}

/**
 * DataStore extension for diagnostics data
 */
private val Context.diagnosticsDataStore: DataStore<DiagnosticsData> by dataStore(
    fileName = "diagnostics_data.pb",
    serializer = DiagnosticsDataSerializer
)

/**
 * Repository for managing diagnostic trouble codes and scans (Pro Feature)
 *
 * Handles:
 * - Reading DTCs (Mode 03, 07, 0A)
 * - Clearing DTCs (Mode 04)
 * - Freeze frame data (Mode 02)
 * - Readiness monitors (Mode 01 PID 01)
 * - DTC history tracking
 */
class DiagnosticsRepository(private val context: Context) {

    private val dataStore = context.diagnosticsDataStore

    /**
     * Flow of current diagnostic scan
     */
    val currentScanFlow: Flow<DiagnosticScan?> = dataStore.data.map { data ->
        data.currentScan.takeIf { it.scanId.isNotEmpty() }
    }

    /**
     * Flow of scan history (most recent first)
     */
    val scanHistoryFlow: Flow<List<DiagnosticScan>> = dataStore.data.map { data ->
        data.scanHistoryList.sortedByDescending { it.timestamp }
    }

    /**
     * Flow of all confirmed DTCs from current scan
     */
    val confirmedDtcsFlow: Flow<List<DiagnosticTroubleCode>> = currentScanFlow.map { scan ->
        scan?.confirmedDtcsList ?: emptyList()
    }

    /**
     * Flow of all pending DTCs from current scan
     */
    val pendingDtcsFlow: Flow<List<DiagnosticTroubleCode>> = currentScanFlow.map { scan ->
        scan?.pendingDtcsList ?: emptyList()
    }

    /**
     * Flow of MIL (Check Engine Light) status
     */
    val milStatusFlow: Flow<Boolean> = currentScanFlow.map { scan ->
        scan?.milOn ?: false
    }

    /**
     * Flow of readiness monitors
     */
    val readinessMonitorsFlow: Flow<ReadinessMonitors?> = currentScanFlow.map { scan ->
        scan?.readiness
    }

    /**
     * Save a new diagnostic scan
     *
     * @param milOn MIL (Check Engine Light) status
     * @param confirmedDtcs List of confirmed DTCs from Mode 03
     * @param pendingDtcs List of pending DTCs from Mode 07
     * @param permanentDtcs List of permanent DTCs from Mode 0A
     * @param readiness Readiness monitors status
     * @param vehicleId Optional vehicle profile ID
     * @return The scan ID
     */
    suspend fun saveScan(
        milOn: Boolean,
        confirmedDtcs: List<DiagnosticTroubleCode>,
        pendingDtcs: List<DiagnosticTroubleCode>,
        permanentDtcs: List<DiagnosticTroubleCode>,
        readiness: ReadinessMonitors?,
        vehicleId: String? = null
    ): String {
        val scanId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        val newScan = DiagnosticScan.newBuilder()
            .setScanId(scanId)
            .setTimestamp(now)
            .setMilOn(milOn)
            .setConfirmedDtcCount(confirmedDtcs.size)
            .setPendingDtcCount(pendingDtcs.size)
            .addAllConfirmedDtcs(confirmedDtcs)
            .addAllPendingDtcs(pendingDtcs)
            .addAllPermanentDtcs(permanentDtcs)
            .apply {
                vehicleId?.let { setVehicleId(it) }
                readiness?.let { setReadiness(it) }
            }
            .build()

        dataStore.updateData { currentData ->
            val builder = currentData.toBuilder()
                .setCurrentScan(newScan)

            // Add to history
            builder.addScanHistory(newScan)

            // Trim history to max size
            val maxHistory = currentData.maxHistory.takeIf { it > 0 } ?: 50
            if (builder.scanHistoryCount > maxHistory) {
                // Keep most recent scans
                val sortedHistory = builder.scanHistoryList.sortedByDescending { it.timestamp }
                builder.clearScanHistory()
                sortedHistory.take(maxHistory).forEach { builder.addScanHistory(it) }
            }

            builder.build()
        }

        return scanId
    }

    /**
     * Mark current scan as cleared
     *
     * Updates the current scan to indicate codes were cleared.
     */
    suspend fun markCodesCleared() {
        dataStore.updateData { currentData ->
            val currentScan = currentData.currentScan
            if (currentScan.scanId.isEmpty()) {
                return@updateData currentData
            }

            val clearedScan = currentScan.toBuilder()
                .setCodesClearedAfter(true)
                .setClearedAt(System.currentTimeMillis())
                .build()

            currentData.toBuilder()
                .setCurrentScan(clearedScan)
                .build()
        }
    }

    /**
     * Clear current scan (after successful code clear)
     *
     * Creates a new empty scan to represent cleared state.
     */
    suspend fun clearCurrentScan(vehicleId: String? = null) {
        val scanId = UUID.randomUUID().toString()
        val now = System.currentTimeMillis()

        val emptyScan = DiagnosticScan.newBuilder()
            .setScanId(scanId)
            .setTimestamp(now)
            .setMilOn(false)
            .setConfirmedDtcCount(0)
            .setPendingDtcCount(0)
            .setCodesClearedAfter(true)
            .setClearedAt(now)
            .apply {
                vehicleId?.let { setVehicleId(it) }
            }
            .build()

        dataStore.updateData { currentData ->
            currentData.toBuilder()
                .setCurrentScan(emptyScan)
                .addScanHistory(emptyScan)
                .build()
        }
    }

    /**
     * Get a specific scan by ID
     */
    suspend fun getScanById(scanId: String): DiagnosticScan? {
        val data = dataStore.data.first()
        return data.scanHistoryList.find { it.scanId == scanId }
    }

    /**
     * Delete a scan from history
     */
    suspend fun deleteScan(scanId: String) {
        dataStore.updateData { currentData ->
            val builder = currentData.toBuilder()
            val updatedHistory = currentData.scanHistoryList.filter { it.scanId != scanId }
            builder.clearScanHistory()
            updatedHistory.forEach { builder.addScanHistory(it) }

            // If deleted scan was current, clear current
            if (currentData.currentScan.scanId == scanId) {
                builder.clearCurrentScan()
            }

            builder.build()
        }
    }

    /**
     * Export scan as human-readable text
     */
    fun exportScanAsText(scan: DiagnosticScan): String {
        return buildString {
            appendLine("=== Diagnostic Scan Report ===")
            appendLine("Scan ID: ${scan.scanId}")
            appendLine("Timestamp: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(scan.timestamp))}")
            if (scan.vehicleId.isNotEmpty()) {
                appendLine("Vehicle ID: ${scan.vehicleId}")
            }
            appendLine()

            appendLine("MIL Status: ${if (scan.milOn) "ON (Check Engine Light)" else "OFF"}")
            appendLine("Confirmed DTCs: ${scan.confirmedDtcCount}")
            appendLine("Pending DTCs: ${scan.pendingDtcCount}")
            appendLine()

            if (scan.confirmedDtcsList.isNotEmpty()) {
                appendLine("--- Confirmed Codes ---")
                scan.confirmedDtcsList.forEach { dtc ->
                    appendLine("${dtc.code}: ${dtc.description}")
                }
                appendLine()
            }

            if (scan.pendingDtcsList.isNotEmpty()) {
                appendLine("--- Pending Codes ---")
                scan.pendingDtcsList.forEach { dtc ->
                    appendLine("${dtc.code}: ${dtc.description}")
                }
                appendLine()
            }

            if (scan.permanentDtcsList.isNotEmpty()) {
                appendLine("--- Permanent Codes ---")
                scan.permanentDtcsList.forEach { dtc ->
                    appendLine("${dtc.code}: ${dtc.description}")
                }
                appendLine()
            }

            if (scan.hasReadiness()) {
                appendLine("--- Readiness Monitors ---")
                val r = scan.readiness
                appendLine("All Monitors Ready: ${if (r.allMonitorsReady) "YES" else "NO"}")
                appendLine("Misfire: ${monitorStatus(r.misfireMonitor)}")
                appendLine("Fuel System: ${monitorStatus(r.fuelSystemMonitor)}")
                appendLine("Components: ${monitorStatus(r.componentsMonitor)}")
                appendLine("Catalyst: ${monitorStatus(r.catalystMonitor)}")
                appendLine("EVAP System: ${monitorStatus(r.evapSystemMonitor)}")
                appendLine("EGR System: ${monitorStatus(r.egrSystemMonitor)}")
                appendLine("O2 Sensor: ${monitorStatus(r.oxygenSensorMonitor)}")
                // Diesel-specific
                if (r.pmFilterMonitor || r.noxScrMonitor) {
                    appendLine("PM Filter: ${monitorStatus(r.pmFilterMonitor)}")
                    appendLine("NOx/SCR: ${monitorStatus(r.noxScrMonitor)}")
                }
            }

            if (scan.codesClearedAfter) {
                appendLine()
                appendLine("Codes cleared at: ${java.text.SimpleDateFormat("yyyy-MM-dd HH:mm:ss", java.util.Locale.US).format(java.util.Date(scan.clearedAt))}")
            }
        }
    }

    private fun monitorStatus(ready: Boolean): String = if (ready) "Ready" else "Not Ready"
}
