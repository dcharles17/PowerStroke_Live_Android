package com.powerstrokelive.app.shared.pid

import kotlin.math.abs

/**
 * Validation helpers for confirming EGRCIT (EGR Cooler Inlet Temperature) candidates.
 *
 * EGRCIT characteristics based on known behavior:
 * - Reads exhaust temps BEFORE the EGR cooler (hot side)
 * - Should track with EGT sensors but with offset/delay
 * - EZLynk shows it doesn't read below ~370°F (188°C) - may be threshold gated
 * - F480 confirmed as EGRCIT on 2017-2022: A-40°C formula, showed 383°F at idle
 *
 * Validation strategy:
 * 1. Hard-fail conditions (immediately reject)
 * 2. Correlate vs known temps (EGRT11/F46B, EGT/F478)
 * 3. Check plausible range (150-900°C / 300-1600°F for hot exhaust)
 * 4. Verify changes during conditions (cold start, throttle, regen)
 * 5. Check for stuck/placeholder values
 */
object EgrCitValidator {

    /**
     * Common temperature decode formulas to try on a candidate DID.
     */
    enum class TempFormula(val id: String, val decode: (ByteArray) -> Double?) {
        /** A - 40 (single byte, Celsius) */
        SINGLE_BYTE_MINUS_40("A-40", { bytes ->
            if (bytes.isEmpty()) null
            else (bytes[0].toInt() and 0xFF) - 40.0
        }),

        /** ((A*256)+B) * 0.1 - 40 (two byte, Celsius) */
        TWO_BYTE_0_1_MINUS_40("(A*256+B)*0.1-40", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) * 0.1 - 40
            }
        }),

        /** ((A*256)+B) * 0.007 - 40 (EGRT11 formula, result in °F) */
        TWO_BYTE_EGRT("(A*256+B)*0.007-40", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) * 0.007 - 40
            }
        }),

        /** ((A*256)+B) * 0.05 - 40 (Celsius) */
        TWO_BYTE_0_05_MINUS_40("(A*256+B)*0.05-40", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) * 0.05 - 40
            }
        }),

        /** Raw / 10 as Fahrenheit */
        RAW_DIV_10_F("raw/10→°F", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) / 10.0
            }
        }),

        /** Raw / 100 as Fahrenheit */
        RAW_DIV_100_F("raw/100→°F", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) / 100.0
            }
        }),

        /** ((A*256)+B) * 0.25 - 40 */
        TWO_BYTE_0_25_MINUS_40("(A*256+B)*0.25-40", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) * 0.25 - 40
            }
        }),

        /** ((A*256)+B) * 0.4 - 40 */
        TWO_BYTE_0_4_MINUS_40("(A*256+B)*0.4-40", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) * 0.4 - 40
            }
        }),

        /** ((A*256)+B) * 0.5 - 40 */
        TWO_BYTE_0_5_MINUS_40("(A*256+B)*0.5-40", { bytes ->
            if (bytes.size < 2) null
            else {
                val a = bytes[0].toInt() and 0xFF
                val b = bytes[1].toInt() and 0xFF
                ((a * 256) + b) * 0.5 - 40
            }
        });

        fun toFahrenheit(celsius: Double): Double = celsius * 9.0 / 5.0 + 32
    }

    // =========================================================================
    // Hard-Fail Conditions
    // =========================================================================

    /**
     * Hard-fail checks that immediately disqualify a candidate.
     */
    sealed class HardFail {
        /** Service byte is not 0x62 (not a positive Mode 22 response) */
        data class InvalidService(val actual: Int?) : HardFail()

        /** DID in response doesn't match request */
        data class DidMismatch(val expected: String, val actual: String?) : HardFail()

        /** Response data length is invalid for temperature PIDs */
        data class InvalidDataLength(val length: Int, val expected: IntRange) : HardFail()

        /** Value stuck at exactly one number while other temps moved */
        data class StuckValue(val value: Double, val durationSamples: Int) : HardFail()

        /** Value is 0xFFFF or 0x0000 (sensor error / not connected) */
        data class SensorErrorValue(val rawHex: String) : HardFail()

        /** Response was negative (0x7F) */
        data class NegativeResponse(val nrc: Int?) : HardFail()
    }

    /**
     * Check for hard-fail conditions on parsed response.
     */
    fun checkHardFail(parsed: ParsedResponse, expectedDid: String): HardFail? {
        // Check service byte
        if (parsed.service != 0x62) {
            if (parsed.service == 0x7F) {
                return HardFail.NegativeResponse(null)
            }
            return HardFail.InvalidService(parsed.service)
        }

        // Check DID match
        if (!parsed.didMatches) {
            return HardFail.DidMismatch(expectedDid, parsed.didHex)
        }

        // Check data length (temp PIDs are 1-4 bytes typically)
        if (parsed.dataLen !in 1..4) {
            return HardFail.InvalidDataLength(parsed.dataLen, 1..4)
        }

        return null
    }

    /**
     * Check for hard-fail on payload content.
     */
    fun checkPayloadHardFail(payloadBytes: ByteArray): HardFail? {
        if (payloadBytes.isEmpty()) return null

        // Check for 0xFFFF (sensor error)
        if (payloadBytes.size >= 2) {
            val value = ((payloadBytes[0].toInt() and 0xFF) shl 8) or (payloadBytes[1].toInt() and 0xFF)
            if (value == 0xFFFF) {
                return HardFail.SensorErrorValue("FFFF")
            }
            if (value == 0x0000) {
                return HardFail.SensorErrorValue("0000")
            }
        }

        // Single byte 0xFF
        if (payloadBytes.size == 1 && payloadBytes[0] == 0xFF.toByte()) {
            return HardFail.SensorErrorValue("FF")
        }

        return null
    }

    /**
     * Check if values are stuck while reference temp moved.
     */
    fun checkStuckValue(
        candidateHistory: List<Double>,
        referenceHistory: List<Double>,
        stuckThreshold: Int = 5
    ): HardFail? {
        if (candidateHistory.size < stuckThreshold) return null

        // Check if candidate is stuck
        val candidateUnique = candidateHistory.takeLast(stuckThreshold).toSet()
        if (candidateUnique.size > 1) return null // Not stuck

        // Check if reference moved
        val refRange = referenceHistory.takeLast(stuckThreshold)
        if (refRange.isEmpty()) return null

        val refMin = refRange.minOrNull() ?: return null
        val refMax = refRange.maxOrNull() ?: return null

        // If reference moved by more than 5°C but candidate didn't move at all
        if (refMax - refMin > 5.0) {
            return HardFail.StuckValue(candidateUnique.first(), stuckThreshold)
        }

        return null
    }

    // =========================================================================
    // Strong Evidence Signals
    // =========================================================================

    /**
     * Evidence signals that strengthen confidence.
     */
    sealed class StrongEvidence {
        /** Tracks EGT with realistic lag (0.5-5 seconds) */
        data class TracksEgtWithLag(val correlationScore: Double, val avgLagMs: Long) : StrongEvidence()

        /** Responds to load (EGT rises → EGRCIT rises) */
        data class RespondsToLoad(val loadCorrelation: Double) : StrongEvidence()

        /** Cold start shows expected climb pattern */
        data class ColdStartClimb(val startTemp: Double, val endTemp: Double, val durationMs: Long) : StrongEvidence()

        /** Higher than EGRT11 (inlet hotter than outlet) */
        data class HigherThanEgrt(val avgDifferenceC: Double) : StrongEvidence()

        /** Behaves differently during regen (vs intake temps) */
        data class RegenBehavior(val regenTempC: Double, val normalTempC: Double) : StrongEvidence()
    }

    data class TimestampedValue(val value: Double, val timestamp: Long)

    /**
     * Check if candidate tracks EGT with realistic lag.
     */
    fun checkEgtCorrelation(
        candidateHistory: List<TimestampedValue>,
        egtHistory: List<TimestampedValue>,
        lagRangeMs: LongRange = 500L..5000L
    ): StrongEvidence.TracksEgtWithLag? {
        if (candidateHistory.size < 10 || egtHistory.size < 10) return null

        var bestCorrelation = 0.0
        var bestLag = 0L

        for (lag in lagRangeMs step 250) {
            val correlation = calculateLaggedCorrelation(candidateHistory, egtHistory, lag)
            if (correlation > bestCorrelation) {
                bestCorrelation = correlation
                bestLag = lag
            }
        }

        if (bestCorrelation >= 0.7) {
            return StrongEvidence.TracksEgtWithLag(bestCorrelation, bestLag)
        }

        return null
    }

    /**
     * Check if consistently higher than EGRT11 (cooler outlet).
     */
    fun checkHigherThanEgrt(
        candidateTempC: List<Double>,
        egrtTempC: List<Double>,
        minSamples: Int = 5
    ): StrongEvidence.HigherThanEgrt? {
        if (candidateTempC.size < minSamples || egrtTempC.size < minSamples) return null

        val pairCount = minOf(candidateTempC.size, egrtTempC.size)
        var higherCount = 0
        var totalDiff = 0.0

        for (i in 0 until pairCount) {
            val diff = candidateTempC[i] - egrtTempC[i]
            if (diff > 0) {
                higherCount++
                totalDiff += diff
            }
        }

        val ratio = higherCount.toDouble() / pairCount
        if (ratio >= 0.8 && higherCount > 0) {
            val avgDiff = totalDiff / higherCount
            return StrongEvidence.HigherThanEgrt(avgDiff)
        }

        return null
    }

    /**
     * Check for cold start climb pattern.
     */
    fun checkColdStartClimb(
        tempHistory: List<TimestampedValue>,
        minClimbC: Double = 50.0,
        maxDurationMs: Long = 300_000
    ): StrongEvidence.ColdStartClimb? {
        if (tempHistory.size < 10) return null

        val startTemp = tempHistory.first().value
        val endTemp = tempHistory.last().value
        val duration = tempHistory.last().timestamp - tempHistory.first().timestamp

        if (endTemp - startTemp >= minClimbC && duration <= maxDurationMs) {
            return StrongEvidence.ColdStartClimb(startTemp, endTemp, duration)
        }

        return null
    }

    // =========================================================================
    // Full Validation
    // =========================================================================

    /**
     * Result of validating a candidate DID against EGRCIT characteristics.
     */
    data class ValidationResult(
        val did: String,
        val isPlausibleEgrcit: Boolean,
        val confidence: ValidationConfidence,
        val bestFormula: TempFormula?,
        val decodedValue: Double?,
        val unit: String,
        val hardFails: List<HardFail>,
        val evidence: List<StrongEvidence>,
        val notes: List<String>,
        val warnings: List<String>
    )

    enum class ValidationConfidence {
        /** Strong match - correlates with known temps, changes appropriately, no hard fails */
        HIGH,
        /** Plausible - in right range, changes, but not fully correlated */
        MEDIUM,
        /** Unlikely - failed some checks but not hard-failed */
        LOW,
        /** Failed hard-fail conditions - definitely not EGRCIT */
        REJECTED,
        /** Cannot determine - insufficient data */
        UNKNOWN
    }

    /**
     * Sample data for validation.
     */
    data class ValidationSample(
        val candidateBytes: ByteArray,
        val parsedResponse: ParsedResponse?,
        val knownEgrt11TempC: Double?,
        val knownEgt1TempC: Double?,
        val coolantTempC: Double?,
        val rpm: Int?,
        val timestamp: Long = System.currentTimeMillis()
    ) {
        override fun equals(other: Any?): Boolean {
            if (this === other) return true
            if (other !is ValidationSample) return false
            return candidateBytes.contentEquals(other.candidateBytes) && timestamp == other.timestamp
        }

        override fun hashCode(): Int {
            return 31 * candidateBytes.contentHashCode() + timestamp.hashCode()
        }
    }

    /**
     * Try all formulas on a payload and return results with plausibility scores.
     */
    fun tryAllFormulas(payloadBytes: ByteArray): List<FormulaResult> {
        return TempFormula.entries.mapNotNull { formula ->
            val decoded = formula.decode(payloadBytes) ?: return@mapNotNull null

            val isResultInF = formula.id.contains("→°F")
            val tempC = if (isResultInF) (decoded - 32) * 5 / 9 else decoded
            val tempF = if (isResultInF) decoded else formula.toFahrenheit(decoded)

            val plausibility = assessPlausibility(tempC)

            FormulaResult(formula, decoded, tempC, tempF, plausibility)
        }.sortedByDescending { it.plausibility.ordinal }
    }

    data class FormulaResult(
        val formula: TempFormula,
        val decodedValue: Double,
        val tempC: Double,
        val tempF: Double,
        val plausibility: TempPlausibility
    )

    enum class TempPlausibility {
        EXCELLENT, GOOD, MARGINAL, IMPLAUSIBLE
    }

    private fun assessPlausibility(tempC: Double): TempPlausibility {
        return when {
            tempC in 180.0..500.0 -> TempPlausibility.EXCELLENT
            tempC in 100.0..700.0 -> TempPlausibility.GOOD
            tempC in 50.0..800.0 -> TempPlausibility.MARGINAL
            else -> TempPlausibility.IMPLAUSIBLE
        }
    }

    /**
     * Full validation with hard-fail checks and evidence gathering.
     */
    fun validate(did: String, samples: List<ValidationSample>): ValidationResult {
        val notes = mutableListOf<String>()
        val warnings = mutableListOf<String>()
        val hardFails = mutableListOf<HardFail>()
        val evidence = mutableListOf<StrongEvidence>()

        if (samples.size < 5) {
            return ValidationResult(
                did = did,
                isPlausibleEgrcit = false,
                confidence = ValidationConfidence.UNKNOWN,
                bestFormula = null,
                decodedValue = null,
                unit = "",
                hardFails = emptyList(),
                evidence = emptyList(),
                notes = listOf("Insufficient samples (need 5+, have ${samples.size})"),
                warnings = emptyList()
            )
        }

        // Check hard-fails on each sample
        for ((i, sample) in samples.withIndex()) {
            sample.parsedResponse?.let { parsed ->
                checkHardFail(parsed, did)?.let { fail ->
                    hardFails.add(fail)
                    warnings.add("Sample $i: ${fail.javaClass.simpleName}")
                }
            }

            checkPayloadHardFail(sample.candidateBytes)?.let { fail ->
                hardFails.add(fail)
                warnings.add("Sample $i: ${fail.javaClass.simpleName}")
            }
        }

        // If we have hard fails, reject immediately
        if (hardFails.isNotEmpty()) {
            return ValidationResult(
                did = did,
                isPlausibleEgrcit = false,
                confidence = ValidationConfidence.REJECTED,
                bestFormula = null,
                decodedValue = null,
                unit = "",
                hardFails = hardFails,
                evidence = emptyList(),
                notes = notes,
                warnings = warnings
            )
        }

        // Find best formula
        val formulaScores = mutableMapOf<TempFormula, MutableList<Double>>()
        val formulaValues = mutableMapOf<TempFormula, MutableList<Double>>()
        val timestampedValues = mutableMapOf<TempFormula, MutableList<TimestampedValue>>()

        for (sample in samples) {
            val results = tryAllFormulas(sample.candidateBytes)
            for (result in results) {
                formulaScores.getOrPut(result.formula) { mutableListOf() }
                    .add(result.plausibility.ordinal.toDouble())
                formulaValues.getOrPut(result.formula) { mutableListOf() }
                    .add(result.tempC)
                timestampedValues.getOrPut(result.formula) { mutableListOf() }
                    .add(TimestampedValue(result.tempC, sample.timestamp))
            }
        }

        val bestFormula = formulaScores.maxByOrNull { (_, scores) -> scores.average() }?.key

        if (bestFormula == null) {
            return ValidationResult(
                did = did,
                isPlausibleEgrcit = false,
                confidence = ValidationConfidence.LOW,
                bestFormula = null,
                decodedValue = null,
                unit = "",
                hardFails = hardFails,
                evidence = emptyList(),
                notes = listOf("No formula produced plausible temps"),
                warnings = listOf("All decoded values out of range")
            )
        }

        val values = formulaValues[bestFormula] ?: emptyList()
        val avgTemp = values.average()

        notes.add("Best formula: ${bestFormula.id}")
        notes.add("Temp range: ${values.minOrNull()?.toInt()}-${values.maxOrNull()?.toInt()}°C")

        // Check for stuck values vs reference
        val egrtValues = samples.mapNotNull { it.knownEgrt11TempC }
        checkStuckValue(values, egrtValues)?.let { fail ->
            hardFails.add(fail)
            warnings.add("Value stuck while EGRT moved")
        }

        if (hardFails.any { it is HardFail.StuckValue }) {
            return ValidationResult(
                did = did,
                isPlausibleEgrcit = false,
                confidence = ValidationConfidence.REJECTED,
                bestFormula = bestFormula,
                decodedValue = avgTemp,
                unit = "°C",
                hardFails = hardFails,
                evidence = emptyList(),
                notes = notes,
                warnings = warnings
            )
        }

        // Gather positive evidence
        checkHigherThanEgrt(values, egrtValues)?.let {
            evidence.add(it)
            notes.add("Higher than EGRT11 by avg ${it.avgDifferenceC.toInt()}°C")
        }

        val tsValues = timestampedValues[bestFormula] ?: emptyList()
        checkColdStartClimb(tsValues)?.let {
            evidence.add(it)
            notes.add("Cold start climb: ${it.startTemp.toInt()}->${it.endTemp.toInt()}°C")
        }

        // Calculate confidence
        val avgPlausibility = formulaScores[bestFormula]?.average() ?: 0.0
        val uniqueValues = values.map { it.toInt() }.toSet()

        val confidence = when {
            avgPlausibility >= TempPlausibility.EXCELLENT.ordinal &&
                    evidence.isNotEmpty() &&
                    uniqueValues.size > 3 -> ValidationConfidence.HIGH

            avgPlausibility >= TempPlausibility.GOOD.ordinal &&
                    uniqueValues.size > 2 -> ValidationConfidence.MEDIUM

            avgPlausibility >= TempPlausibility.MARGINAL.ordinal -> ValidationConfidence.LOW

            else -> ValidationConfidence.UNKNOWN
        }

        return ValidationResult(
            did = did,
            isPlausibleEgrcit = confidence in listOf(ValidationConfidence.HIGH, ValidationConfidence.MEDIUM),
            confidence = confidence,
            bestFormula = bestFormula,
            decodedValue = avgTemp,
            unit = "°C",
            hardFails = hardFails,
            evidence = evidence,
            notes = notes,
            warnings = warnings
        )
    }

    /**
     * Quick check for single sample with hard-fail support.
     */
    fun quickCheck(payloadBytes: ByteArray, parsed: ParsedResponse?, expectedDid: String): QuickCheckResult {
        parsed?.let {
            checkHardFail(it, expectedDid)?.let { fail ->
                return QuickCheckResult.HardFailed(fail)
            }
        }

        checkPayloadHardFail(payloadBytes)?.let { fail ->
            return QuickCheckResult.HardFailed(fail)
        }

        val results = tryAllFormulas(payloadBytes)
        val excellent = results.filter { it.plausibility == TempPlausibility.EXCELLENT }
        val good = results.filter { it.plausibility == TempPlausibility.GOOD }

        return when {
            excellent.isNotEmpty() -> QuickCheckResult.Promising(excellent.first())
            good.isNotEmpty() -> QuickCheckResult.Maybe(good.first())
            else -> QuickCheckResult.Unlikely
        }
    }

    sealed class QuickCheckResult {
        data class Promising(val result: FormulaResult) : QuickCheckResult()
        data class Maybe(val result: FormulaResult) : QuickCheckResult()
        data class HardFailed(val reason: HardFail) : QuickCheckResult()
        data object Unlikely : QuickCheckResult()
    }

    private fun calculateLaggedCorrelation(
        candidate: List<TimestampedValue>,
        reference: List<TimestampedValue>,
        lagMs: Long
    ): Double {
        val pairs = mutableListOf<Pair<Double, Double>>()

        for (c in candidate) {
            val targetTime = c.timestamp - lagMs
            val closest = reference.minByOrNull { abs(it.timestamp - targetTime) } ?: continue
            if (abs(closest.timestamp - targetTime) < 1000) {
                pairs.add(c.value to closest.value)
            }
        }

        if (pairs.size < 5) return 0.0

        val n = pairs.size
        val sumX = pairs.sumOf { it.first }
        val sumY = pairs.sumOf { it.second }
        val sumXY = pairs.sumOf { it.first * it.second }
        val sumX2 = pairs.sumOf { it.first * it.first }
        val sumY2 = pairs.sumOf { it.second * it.second }

        val num = n * sumXY - sumX * sumY
        val den = kotlin.math.sqrt((n * sumX2 - sumX * sumX) * (n * sumY2 - sumY * sumY))

        return if (den == 0.0) 0.0 else num / den
    }

    object KnownFacts {
        const val CONFIRMED_DID = "F480"
        const val CONFIRMED_FORMULA = "A-40"
        const val EZLYNK_MIN_THRESHOLD_F = 370.0
        val NORMAL_RANGE_C = 150.0..500.0
        val NORMAL_RANGE_F = 300.0..930.0
        val REGEN_RANGE_C = 400.0..700.0
        val REGEN_RANGE_F = 750.0..1290.0
    }
}
