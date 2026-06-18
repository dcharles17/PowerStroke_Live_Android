package com.powerstrokelive.app.shared.pid

import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.isActive
import java.util.zip.CRC32
import kotlin.coroutines.coroutineContext
import kotlin.math.abs

/**
 * Configuration for safe DID discovery scanning.
 *
 * Safety rules:
 * - Only scan narrow ranges at a time (recommended: 256 DIDs max per scan)
 * - Rate limit: 1 request every 400-600ms to avoid flooding the bus
 * - Stop after maxNoDataCount consecutive NO DATA responses
 * - Use same PCM context (ATSH7E0, ATCRA7E8)
 * - Engine should be running, vehicle stationary
 */
data class DiscoveryConfig(
    /** DID range to scan (e.g., 0xF400..0xF4FF) */
    val didRange: IntRange,

    /** Milliseconds between each request (rate limiting) */
    val intervalMs: Long = 500L,

    /** Stop after this many consecutive NO DATA responses */
    val maxNoDataCount: Int = 10,

    /** CAN TX header for requests */
    val headerTx: String = "7E0",

    /** CAN RX filter for responses */
    val headerRxFilter: String = "7E8",

    /** Maximum DIDs to scan in a single session (safety limit) */
    val maxDidsPerSession: Int = 256,

    /** Minimum voltage to allow discovery (safety) */
    val minVoltage: Double = 12.0,

    /** Require engine running (RPM > 0) for temp sensor discovery */
    val requireEngineRunning: Boolean = false,

    /** Cooldown period after NO DATA threshold (ms) before resume allowed */
    val cooldownMs: Long = 3000L,

    /** Verbose mode: emit Found even if hash matches previous */
    val verboseMode: Boolean = false
) {
    init {
        require(intervalMs >= 400) { "Interval must be >= 400ms to avoid bus flooding" }
        require(maxNoDataCount >= 1) { "maxNoDataCount must be at least 1" }
        require(didRange.count() <= maxDidsPerSession) {
            "DID range (${didRange.count()}) exceeds max per session ($maxDidsPerSession)"
        }
    }

    val rangeSize: Int get() = didRange.count()
}

/**
 * Classification of a discovered DID based on payload characteristics.
 */
enum class DidClassification {
    /** Same value across multiple samples - likely constant/status flag */
    STATIC,

    /** 2 bytes mapping to plausible temp using Ford scaling */
    TEMPERATURE_CANDIDATE,

    /** 1-4 bytes with small integers or repeating bit masks */
    BITFIELD_CANDIDATE,

    /** Value increments steadily - counter or timer */
    COUNTER,

    /** Couldn't classify based on available data */
    UNKNOWN
}

/**
 * Result of a successful DID discovery (responded with data, not NO DATA).
 *
 * Dedup keys: did + payloadHash
 * Only emit Found if payloadLen >= 1 and (hash differs from last OR verbose mode)
 */
data class DiscoveryResult(
    /** DID that responded (e.g., "F45C") */
    val did: String,

    /** Parsed payload bytes (after service + DID bytes stripped) */
    val payloadBytes: ByteArray,

    /** Number of data bytes in payload */
    val payloadLen: Int,

    /** CRC32 hash of payload bytes for dedup */
    val payloadHash: Long,

    /** Raw response string from adapter */
    val rawResponse: String,

    /** Timestamp when response was received */
    val timestamp: Long = System.currentTimeMillis(),

    /** First few data bytes as hex string for preview */
    val dataPreview: String = "",

    /** Classification based on payload characteristics */
    val classification: DidClassification = DidClassification.UNKNOWN,

    /** If temp candidate, decoded value using common Ford formulas */
    val decodedTempC: Double? = null,
    val decodedTempF: Double? = null
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DiscoveryResult) return false
        return did == other.did && payloadHash == other.payloadHash
    }

    override fun hashCode(): Int {
        var result = did.hashCode()
        result = 31 * result + payloadHash.hashCode()
        return result
    }

    /**
     * Check if this result is a duplicate of another (same DID + same payload hash)
     */
    fun isDuplicateOf(other: DiscoveryResult): Boolean {
        return did == other.did && payloadHash == other.payloadHash
    }
}

/**
 * Engine state requirements for discovery safety.
 */
data class EngineState(
    val voltage: Double?,
    val rpm: Int?,
    val ignitionOn: Boolean
) {
    fun meetsRequirements(config: DiscoveryConfig): EngineStateCheck {
        // Check voltage
        if (voltage != null && voltage < config.minVoltage) {
            return EngineStateCheck.VoltageTooLow(voltage, config.minVoltage)
        }

        // Check ignition
        if (!ignitionOn) {
            return EngineStateCheck.IgnitionOff
        }

        // Check engine running if required
        if (config.requireEngineRunning && (rpm == null || rpm <= 0)) {
            return EngineStateCheck.EngineNotRunning
        }

        return EngineStateCheck.Ready
    }
}

sealed class EngineStateCheck {
    data object Ready : EngineStateCheck()
    data class VoltageTooLow(val actual: Double, val required: Double) : EngineStateCheck()
    data object IgnitionOff : EngineStateCheck()
    data object EngineNotRunning : EngineStateCheck()
}

/**
 * Progress update during discovery scan.
 */
sealed class DiscoveryProgress {
    /** Scan started */
    data class Started(val config: DiscoveryConfig) : DiscoveryProgress()

    /** Engine state check result */
    data class EngineCheck(val check: EngineStateCheck) : DiscoveryProgress()

    /** Testing a specific DID */
    data class Testing(
        val did: String,
        val index: Int,
        val total: Int
    ) : DiscoveryProgress()

    /** Found a DID that responds (after dedup) */
    data class Found(val result: DiscoveryResult) : DiscoveryProgress()

    /** DID returned NO DATA */
    data class NoData(
        val did: String,
        val consecutiveCount: Int
    ) : DiscoveryProgress()

    /** Entering cooldown period */
    data class Cooldown(val durationMs: Long, val resumeAtDid: String?) : DiscoveryProgress()

    /** Scan completed */
    data class Completed(
        val totalScanned: Int,
        val totalFound: Int,
        val results: List<DiscoveryResult>,
        val stoppedEarly: Boolean = false,
        val stopReason: String? = null,
        val tempCandidates: List<DiscoveryResult> = emptyList()
    ) : DiscoveryProgress()

    /** Scan failed with error */
    data class Error(
        val message: String,
        val lastDid: String? = null
    ) : DiscoveryProgress()
}

/**
 * Safe DID discovery engine for finding unknown PIDs.
 *
 * Command format: Always sends "22XXXX" (no spaces) for consistency.
 * Parser must handle responses with/without spaces.
 *
 * Features:
 * - Dedup by payload hash (won't spam duplicates)
 * - Classification (static, temp candidate, bitfield, counter)
 * - Engine state gating (voltage, ignition, optionally RPM)
 * - Cooldown/resume after NO DATA threshold
 * - Rate limited (min 400ms between requests)
 */
class DidDiscoveryEngine(
    /** Function to send OBD command and receive response */
    private val sendCommand: suspend (String) -> String?,

    /** Function to get current engine state for safety checks */
    private val getEngineState: suspend () -> EngineState = { EngineState(null, null, true) }
) {
    @Volatile
    private var stopRequested = false

    /** Track last seen hash per DID for dedup */
    private val lastSeenHashes = mutableMapOf<String, Long>()

    /** Track sample history per DID for classification */
    private val sampleHistory = mutableMapOf<String, MutableList<ByteArray>>()

    /**
     * Start scanning the configured DID range.
     *
     * Emits DiscoveryProgress updates as the scan progresses.
     * Collect the flow to receive updates. Cancel the flow to stop the scan.
     */
    fun scan(config: DiscoveryConfig): Flow<DiscoveryProgress> = flow {
        stopRequested = false
        lastSeenHashes.clear()
        sampleHistory.clear()

        val results = mutableListOf<DiscoveryResult>()
        var consecutiveNoData = 0
        var index = 0

        emit(DiscoveryProgress.Started(config))

        // Engine state safety check
        val engineState = getEngineState()
        val stateCheck = engineState.meetsRequirements(config)
        emit(DiscoveryProgress.EngineCheck(stateCheck))

        if (stateCheck !is EngineStateCheck.Ready) {
            val reason = when (stateCheck) {
                is EngineStateCheck.VoltageTooLow ->
                    "Voltage too low: ${stateCheck.actual}V (need ${stateCheck.required}V)"
                is EngineStateCheck.IgnitionOff -> "Ignition is off"
                is EngineStateCheck.EngineNotRunning -> "Engine not running (required for temp discovery)"
                else -> "Engine state check failed"
            }
            emit(DiscoveryProgress.Error(reason))
            return@flow
        }

        // Set up Ford PCM context
        val contextResult = setupPcmContext(config)
        if (contextResult != null) {
            emit(DiscoveryProgress.Error(contextResult))
            return@flow
        }

        for (didInt in config.didRange) {
            // Check for cancellation
            if (!coroutineContext.isActive || stopRequested) {
                emit(completeWithResults(results, index, "User requested stop"))
                return@flow
            }

            val did = String.format("%04X", didInt)
            index++

            emit(DiscoveryProgress.Testing(did, index, config.rangeSize))

            // Rate limit
            if (index > 1) {
                delay(config.intervalMs)
            }

            // Send Mode 22 request - CANONICAL FORMAT: no spaces
            val command = "22$did"
            val response = try {
                sendCommand(command)
            } catch (e: Exception) {
                emit(DiscoveryProgress.Error("Command failed: ${e.message}", did))
                return@flow
            }

            // Parse response
            when {
                response == null -> {
                    consecutiveNoData++
                    emit(DiscoveryProgress.NoData(did, consecutiveNoData))
                }
                isNoDataResponse(response) -> {
                    consecutiveNoData++
                    emit(DiscoveryProgress.NoData(did, consecutiveNoData))
                }
                isErrorResponse(response) -> {
                    // Not NO DATA, but still an error - don't count against threshold
                }
                else -> {
                    // Got a valid response - parse and classify
                    consecutiveNoData = 0
                    val result = parseAndClassify(did, response, config.verboseMode)

                    if (result != null) {
                        results.add(result)
                        emit(DiscoveryProgress.Found(result))
                    }
                }
            }

            // Check consecutive NO DATA threshold
            if (consecutiveNoData >= config.maxNoDataCount) {
                // Enter cooldown
                val nextDid = if (didInt + 1 <= config.didRange.last) {
                    String.format("%04X", didInt + 1)
                } else null

                emit(DiscoveryProgress.Cooldown(config.cooldownMs, nextDid))
                delay(config.cooldownMs)

                // After cooldown, could resume - but for safety, stop this scan
                emit(completeWithResults(
                    results, index,
                    "Reached $consecutiveNoData consecutive NO DATA responses (cooldown completed)"
                ))
                return@flow
            }
        }

        // Scan completed normally
        emit(completeWithResults(results, index, null))
    }

    /**
     * Request the scan to stop at the next opportunity.
     */
    fun stop() {
        stopRequested = true
    }

    /**
     * Clear dedup/classification history for fresh scan.
     */
    fun clearHistory() {
        lastSeenHashes.clear()
        sampleHistory.clear()
    }

    private fun completeWithResults(
        results: List<DiscoveryResult>,
        scanned: Int,
        stopReason: String?
    ): DiscoveryProgress.Completed {
        val tempCandidates = results.filter {
            it.classification == DidClassification.TEMPERATURE_CANDIDATE
        }

        return DiscoveryProgress.Completed(
            totalScanned = scanned,
            totalFound = results.size,
            results = results,
            stoppedEarly = stopReason != null,
            stopReason = stopReason,
            tempCandidates = tempCandidates
        )
    }

    /**
     * Set up Ford PCM addressing context before scanning.
     */
    private suspend fun setupPcmContext(config: DiscoveryConfig): String? {
        val headerCmd = "ATSH${config.headerTx}"
        val headerResponse = sendCommand(headerCmd)
        if (headerResponse == null || !headerResponse.contains("OK", ignoreCase = true)) {
            return "Failed to set TX header: $headerResponse"
        }

        val filterCmd = "ATCRA${config.headerRxFilter}"
        val filterResponse = sendCommand(filterCmd)
        if (filterResponse == null || !filterResponse.contains("OK", ignoreCase = true)) {
            return "Failed to set RX filter: $filterResponse"
        }

        delay(100)
        return null
    }

    /**
     * Parse response and classify the DID.
     * Returns null if this is a duplicate (same hash as last seen for this DID).
     */
    private fun parseAndClassify(
        did: String,
        rawResponse: String,
        verboseMode: Boolean
    ): DiscoveryResult? {
        // Clean and parse
        val cleaned = rawResponse
            .replace("\r", "")
            .replace("\n", " ")
            .replace(">", "")
            .trim()

        val normalized = cleaned.replace(" ", "").uppercase()

        // Find payload after 62 + DID
        val expectedPrefix = "62${did.uppercase()}"
        val dataStartIndex = normalized.indexOf(expectedPrefix)

        val payloadBytes: ByteArray
        val dataPreview: String

        if (dataStartIndex >= 0) {
            val afterPrefix = normalized.substring(dataStartIndex + expectedPrefix.length)
            payloadBytes = hexStringToBytes(afterPrefix)
            dataPreview = afterPrefix.take(8)
        } else {
            // Couldn't find expected prefix - return raw as fallback
            payloadBytes = ByteArray(0)
            dataPreview = ""
        }

        // Must have at least 1 data byte to be useful
        if (payloadBytes.isEmpty()) {
            return null
        }

        // Calculate hash for dedup
        val hash = calculateHash(payloadBytes)

        // Dedup check
        val lastHash = lastSeenHashes[did]
        if (lastHash == hash && !verboseMode) {
            return null // Duplicate, skip
        }
        lastSeenHashes[did] = hash

        // Track sample history for classification
        val history = sampleHistory.getOrPut(did) { mutableListOf() }
        history.add(payloadBytes)
        if (history.size > 10) {
            history.removeAt(0) // Keep last 10 samples
        }

        // Classify
        val classification = classify(payloadBytes, history)

        // Decode temp if candidate - try multiple formulas and pick most plausible
        var decodedC: Double? = null
        var decodedF: Double? = null
        if (classification == DidClassification.TEMPERATURE_CANDIDATE) {
            val (bestC, bestF) = findBestTempDecode(payloadBytes)
            decodedC = bestC
            decodedF = bestF
        }

        return DiscoveryResult(
            did = did,
            payloadBytes = payloadBytes,
            payloadLen = payloadBytes.size,
            payloadHash = hash,
            rawResponse = cleaned,
            dataPreview = dataPreview,
            classification = classification,
            decodedTempC = decodedC,
            decodedTempF = decodedF
        )
    }

    /**
     * Classify DID based on payload characteristics.
     * Now classifies on FIRST response (no sample history required for temp candidates).
     */
    private fun classify(current: ByteArray, history: List<ByteArray>): DidClassification {
        // Check if temperature candidate FIRST (can classify on first sample)
        // This is the most important classification for discovery
        if (current.size == 2) {
            if (isTempCandidate(current)) {
                return DidClassification.TEMPERATURE_CANDIDATE
            }
        }

        // For other classifications, need sample history
        if (history.size < 3) {
            // Single byte that looks like temp (A-40 formula)
            if (current.size == 1) {
                val a = current[0].toInt() and 0xFF
                val tempC = a - 40.0
                if (tempC in -40.0..215.0) { // 1-byte max is 255, so 215°C max
                    return DidClassification.TEMPERATURE_CANDIDATE
                }
            }
            return DidClassification.UNKNOWN
        }

        // Check if static (all samples identical)
        val allSame = history.all { it.contentEquals(current) }
        if (allSame && history.size >= 5) {
            return DidClassification.STATIC
        }

        // Check if counter (steadily incrementing)
        if (current.size <= 4 && history.size >= 3) {
            val values = history.mapNotNull { bytesToLong(it) }
            if (values.size >= 3) {
                val isIncrementing = values.zipWithNext().all { (a, b) -> b >= a }
                val isDecrementing = values.zipWithNext().all { (a, b) -> b <= a }
                if (isIncrementing || isDecrementing) {
                    val deltas = values.zipWithNext().map { (a, b) -> abs(b - a) }
                    val avgDelta = deltas.average()
                    // Consistent delta suggests counter
                    if (avgDelta > 0 && deltas.all { abs(it - avgDelta) < avgDelta * 0.5 }) {
                        return DidClassification.COUNTER
                    }
                }
            }
        }

        // Check if bitfield (1-4 bytes with small values or mask patterns)
        if (current.size in 1..4) {
            val value = bytesToLong(current) ?: 0L
            // Small integers or power-of-2 patterns suggest bitfield
            if (value < 256 || (value and (value - 1)) == 0L) {
                return DidClassification.BITFIELD_CANDIDATE
            }
        }

        return DidClassification.UNKNOWN
    }

    /**
     * Test if 2-byte payload could be a temperature using multiple Ford formulas.
     * Returns true if ANY formula produces a value in plausible range (-40°C to 900°C).
     */
    private fun isTempCandidate(bytes: ByteArray): Boolean {
        if (bytes.size != 2) return false

        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        val ab = (a * 256) + b

        // Skip obvious invalid values
        if (ab == 0 || ab == 0xFFFF) return false

        val plausibleRange = -40.0..900.0 // °C

        // Formula 1: ((A*256)+B) * 0.18 - 40 (EGT/EGR formula, outputs °F, convert to °C)
        val formula1F = ab * 0.18 - 40.0
        val formula1C = (formula1F - 32) * 5 / 9
        if (formula1C in plausibleRange) return true

        // Formula 2: ((A*256)+B) / 10 (direct °C or °F)
        val formula2 = ab / 10.0
        if (formula2 in plausibleRange) return true

        // Formula 3: ((A*256)+B) / 16 (some Ford sensors)
        val formula3 = ab / 16.0
        if (formula3 in plausibleRange) return true

        // Formula 4: ((A*256)+B) / 32 (high-res sensors)
        val formula4 = ab / 32.0
        if (formula4 in plausibleRange) return true

        // Formula 5: ((A*256)+B) * 0.1 - 40 (standard OBD)
        val formula5 = ab * 0.1 - 40
        if (formula5 in plausibleRange) return true

        // Formula 6: ((A*256)+B) * 0.007 - 40 (EGRT11/F46B style, outputs °F, convert to °C)
        val formula6F = ab * 0.007 - 40.0
        if (formula6F in -40.0..1700.0) return true // °F range for this formula

        // Formula 7: A - 40 (single byte temp, ignore B)
        val formula7 = a - 40.0
        if (formula7 in plausibleRange) return true

        return false
    }

    /**
     * Try multiple formulas to decode temperature from payload bytes.
     * Returns the most plausible (°C, °F) pair, preferring values in typical operating ranges.
     */
    private fun findBestTempDecode(bytes: ByteArray): Pair<Double?, Double?> {
        if (bytes.isEmpty()) return Pair(null, null)

        val a = bytes[0].toInt() and 0xFF
        val b = if (bytes.size >= 2) bytes[1].toInt() and 0xFF else 0
        val ab = (a * 256) + b

        // For single-byte payloads, use A-40
        if (bytes.size == 1) {
            val tempC = a - 40.0
            val tempF = tempC * 9.0 / 5.0 + 32
            return Pair(tempC, tempF)
        }

        // For 2-byte payloads, try multiple formulas and pick best
        data class FormulaResult(val name: String, val tempC: Double, val tempF: Double)

        val results = mutableListOf<FormulaResult>()

        // Formula 1: ×0.18-40 (EGT/EGR - outputs °F directly)
        val f1F = ab * 0.18 - 40.0
        val f1C = (f1F - 32) * 5 / 9
        results.add(FormulaResult("×0.18-40", f1C, f1F))

        // Formula 2: /10 (direct temp)
        val f2C = ab / 10.0
        val f2F = f2C * 9.0 / 5.0 + 32
        results.add(FormulaResult("/10", f2C, f2F))

        // Formula 3: /16
        val f3C = ab / 16.0
        val f3F = f3C * 9.0 / 5.0 + 32
        results.add(FormulaResult("/16", f3C, f3F))

        // Formula 4: /32
        val f4C = ab / 32.0
        val f4F = f4C * 9.0 / 5.0 + 32
        results.add(FormulaResult("/32", f4C, f4F))

        // Formula 5: ×0.1-40 (standard OBD)
        val f5C = ab * 0.1 - 40
        val f5F = f5C * 9.0 / 5.0 + 32
        results.add(FormulaResult("×0.1-40", f5C, f5F))

        // Formula 6: ×0.007-40 (EGRT11 - outputs °F directly)
        val f6F = ab * 0.007 - 40.0
        val f6C = (f6F - 32) * 5 / 9
        results.add(FormulaResult("×0.007-40", f6C, f6F))

        // Pick the formula that gives a value in the most typical operating range
        // Priority: 50-200°C (common engine temps) > -40 to 50°C (cold) > 200-500°C (exhaust) > other
        val typicalRange = 50.0..200.0
        val coldRange = -40.0..50.0
        val exhaustRange = 200.0..500.0
        val plausibleRange = -40.0..900.0

        // Find best match
        val inTypical = results.filter { it.tempC in typicalRange }
        if (inTypical.isNotEmpty()) {
            val best = inTypical.first()
            return Pair(best.tempC, best.tempF)
        }

        val inCold = results.filter { it.tempC in coldRange }
        if (inCold.isNotEmpty()) {
            val best = inCold.first()
            return Pair(best.tempC, best.tempF)
        }

        val inExhaust = results.filter { it.tempC in exhaustRange }
        if (inExhaust.isNotEmpty()) {
            val best = inExhaust.first()
            return Pair(best.tempC, best.tempF)
        }

        val inPlausible = results.filter { it.tempC in plausibleRange }
        if (inPlausible.isNotEmpty()) {
            val best = inPlausible.first()
            return Pair(best.tempC, best.tempF)
        }

        // Fallback: return first formula result
        val first = results.first()
        return Pair(first.tempC, first.tempF)
    }

    private fun isNoDataResponse(response: String): Boolean {
        val upper = response.uppercase()
        return upper.contains("NO DATA") || upper.contains("NODATA")
    }

    private fun isErrorResponse(response: String): Boolean {
        val upper = response.uppercase()
        return upper.contains("ERROR") ||
                upper.contains("UNABLE") ||
                upper.contains("STOPPED") ||
                upper.contains("?") ||
                upper.contains("CAN ERROR")
    }

    private fun hexStringToBytes(hex: String): ByteArray {
        val clean = hex.replace(" ", "").uppercase()
        if (clean.length % 2 != 0) return ByteArray(0)

        return try {
            ByteArray(clean.length / 2) { i ->
                val idx = i * 2
                clean.substring(idx, idx + 2).toInt(16).toByte()
            }
        } catch (e: Exception) {
            ByteArray(0)
        }
    }

    private fun calculateHash(bytes: ByteArray): Long {
        val crc = CRC32()
        crc.update(bytes)
        return crc.value
    }

    private fun bytesToLong(bytes: ByteArray): Long? {
        if (bytes.isEmpty() || bytes.size > 8) return null
        var result = 0L
        for (b in bytes) {
            result = (result shl 8) or (b.toLong() and 0xFF)
        }
        return result
    }

    companion object {
        /**
         * Known Ford PCM DID ranges that are safe to scan.
         */
        object KnownRanges {
            /** Primary temperature/sensor range (common PIDs) */
            val TEMPERATURE_PRIMARY = 0xF440..0xF4BF

            /** EGR and EGT sensors - BEST for finding EGRCIT */
            val EGR_EGT = 0xF460..0xF490

            /** Extended F46x for EGR temps specifically */
            val EGR_TEMPS = 0xF465..0xF480

            /** F468-F4A0 range - comprehensive EGR/EGT/temp scan */
            val EGR_COMPREHENSIVE = 0xF468..0xF4A0

            /** F40x range - contains F40C EGR inlet candidate */
            val F40X_EGR_INLET = 0xF400..0xF41F

            /** DPF/emissions range */
            val DPF_EMISSIONS = 0x0400..0x04FF

            /** Transmission range */
            val TRANSMISSION = 0x1E00..0x1E3F

            /** Fuel system */
            val FUEL = 0x055D..0x0570

            /** Extended F4xx range (full scan) */
            val F4_EXTENDED = 0xF400..0xF4FF
        }

        /**
         * Create a config for scanning a known range.
         */
        fun configForRange(
            range: IntRange,
            intervalMs: Long = 500L,
            requireEngineRunning: Boolean = true
        ): DiscoveryConfig {
            return DiscoveryConfig(
                didRange = range,
                intervalMs = intervalMs,
                requireEngineRunning = requireEngineRunning
            )
        }

        /**
         * Create a config specifically for finding EGR temperature candidates.
         */
        fun configForEgrDiscovery(): DiscoveryConfig {
            return DiscoveryConfig(
                didRange = KnownRanges.EGR_TEMPS,
                intervalMs = 500L,
                maxNoDataCount = 5,
                requireEngineRunning = true // Temps only meaningful when running
            )
        }
    }
}
