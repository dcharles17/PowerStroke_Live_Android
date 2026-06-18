package com.powerstrokelive.app.shared.pid

import com.google.gson.Gson
import com.google.gson.GsonBuilder

/**
 * Export format for DID discovery results.
 * Designed to be easily parsed later for analysis.
 */
data class DiscoveryExport(
    /** Export metadata */
    val exportVersion: Int = 1,
    val exportTimestamp: Long = System.currentTimeMillis(),
    val exportType: String, // "smart_discovery", "did_scan", "live_poll"

    /** Vehicle/session info */
    val vehicleYear: Int? = null,
    val vehicleNotes: String? = null,
    val sessionId: String = System.currentTimeMillis().toString(36),

    /** Scan configuration */
    val scanConfig: ScanConfigExport? = null,

    /** Results */
    val results: List<DiscoveryResultExport>,

    /** Summary stats */
    val totalScanned: Int = 0,
    val totalFound: Int = 0,
    val tempCandidates: Int = 0,
    val scanDurationMs: Long = 0
)

data class ScanConfigExport(
    val rangeStart: String,
    val rangeEnd: String,
    val intervalMs: Long,
    val requireEngineRunning: Boolean
)

data class DiscoveryResultExport(
    /** DID info */
    val did: String,
    val command: String, // "22XXXX"

    /** Raw data */
    val rawResponse: String,
    val dataBytes: String, // Hex string of payload
    val payloadLen: Int,

    /** Classification */
    val classification: String,

    /** Decoded values (if applicable) */
    val decodedTempC: Double? = null,
    val decodedTempF: Double? = null,

    /** For live polling: min/max tracking */
    val minValue: Int? = null,
    val maxValue: Int? = null,
    val changeCount: Int? = null,
    val pollCount: Int? = null,
    val errorCount: Int? = null,

    /** Timestamp when this result was captured */
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Utilities for exporting discovery data.
 */
object DiscoveryExporter {

    private val gson: Gson = GsonBuilder()
        .setPrettyPrinting()
        .serializeNulls()
        .create()

    /**
     * Convert DiscoveryResult list to exportable format.
     */
    fun fromDiscoveryResults(
        results: List<DiscoveryResult>,
        config: DiscoveryConfig? = null,
        totalScanned: Int = 0,
        scanDurationMs: Long = 0,
        vehicleYear: Int? = null,
        vehicleNotes: String? = null
    ): DiscoveryExport {
        val exportResults = results.map { result ->
            DiscoveryResultExport(
                did = result.did,
                command = "22${result.did}",
                rawResponse = result.rawResponse,
                dataBytes = result.dataPreview,
                payloadLen = result.payloadLen,
                classification = result.classification.name,
                decodedTempC = result.decodedTempC,
                decodedTempF = result.decodedTempF,
                timestamp = result.timestamp
            )
        }

        val scanConfigExport = config?.let {
            ScanConfigExport(
                rangeStart = "%04X".format(it.didRange.first),
                rangeEnd = "%04X".format(it.didRange.last),
                intervalMs = it.intervalMs,
                requireEngineRunning = it.requireEngineRunning
            )
        }

        return DiscoveryExport(
            exportType = "smart_discovery",
            vehicleYear = vehicleYear,
            vehicleNotes = vehicleNotes,
            scanConfig = scanConfigExport,
            results = exportResults,
            totalScanned = totalScanned,
            totalFound = results.size,
            tempCandidates = results.count { it.classification == DidClassification.TEMPERATURE_CANDIDATE },
            scanDurationMs = scanDurationMs
        )
    }

    /**
     * Create export from DID scan results (legacy DidScannerCard format).
     */
    fun fromDidScanResults(
        results: List<DidScanResultExport>,
        rangeStart: String,
        rangeEnd: String,
        scanDurationMs: Long = 0,
        vehicleYear: Int? = null,
        vehicleNotes: String? = null
    ): DiscoveryExport {
        val exportResults = results.map { result ->
            DiscoveryResultExport(
                did = result.did,
                command = "22${result.did}",
                rawResponse = result.responseHex,
                dataBytes = result.responseHex,
                payloadLen = result.byteCount,
                classification = "UNKNOWN", // Legacy scanner doesn't classify
                decodedTempC = result.decodedTempC,
                decodedTempF = result.decodedTempF,
                timestamp = result.timestamp
            )
        }

        return DiscoveryExport(
            exportType = "did_scan",
            vehicleYear = vehicleYear,
            vehicleNotes = vehicleNotes,
            scanConfig = ScanConfigExport(
                rangeStart = rangeStart,
                rangeEnd = rangeEnd,
                intervalMs = 0,
                requireEngineRunning = false
            ),
            results = exportResults,
            totalScanned = 0,
            totalFound = results.size,
            tempCandidates = 0,
            scanDurationMs = scanDurationMs
        )
    }

    /**
     * Create export from live polling results.
     */
    fun fromLivePollingResults(
        results: Map<String, LivePollExport>,
        vehicleYear: Int? = null,
        vehicleNotes: String? = null
    ): DiscoveryExport {
        val exportResults = results.map { (pid, data) ->
            DiscoveryResultExport(
                did = pid,
                command = "22$pid",
                rawResponse = "",
                dataBytes = "",
                payloadLen = 0,
                classification = if (data.changeCount > 0) "CHANGING" else "STATIC",
                decodedTempC = data.lastTempC,
                decodedTempF = data.lastTempF,
                minValue = data.minValue,
                maxValue = data.maxValue,
                changeCount = data.changeCount,
                pollCount = data.pollCount,
                errorCount = data.errorCount,
                timestamp = data.lastUpdateTime
            )
        }

        return DiscoveryExport(
            exportType = "live_poll",
            vehicleYear = vehicleYear,
            vehicleNotes = vehicleNotes,
            results = exportResults,
            totalFound = results.size,
            tempCandidates = 0
        )
    }

    /**
     * Serialize export to JSON string.
     */
    fun toJson(export: DiscoveryExport): String {
        return gson.toJson(export)
    }

    /**
     * Generate a filename for the export.
     */
    fun generateFilename(prefix: String = "discovery"): String {
        val timestamp = java.text.SimpleDateFormat("yyyyMMdd_HHmmss", java.util.Locale.US)
            .format(java.util.Date())
        return "${prefix}_${timestamp}.json"
    }
}

/**
 * Helper data class for DID scan results export.
 */
data class DidScanResultExport(
    val did: String,
    val responseHex: String,
    val byteCount: Int,
    val decodedTempC: Double? = null,
    val decodedTempF: Double? = null,
    val timestamp: Long = System.currentTimeMillis()
)

/**
 * Helper data class for live polling export.
 */
data class LivePollExport(
    val minValue: Int?,
    val maxValue: Int?,
    val lastTempC: Double?,
    val lastTempF: Double?,
    val changeCount: Int,
    val pollCount: Int,
    val errorCount: Int,
    val lastUpdateTime: Long
)
