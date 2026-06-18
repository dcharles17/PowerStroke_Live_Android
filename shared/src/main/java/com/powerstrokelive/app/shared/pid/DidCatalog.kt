package com.powerstrokelive.app.shared.pid

/**
 * OBD service/mode enumeration.
 */
enum class ObdService(val code: String) {
    /** Standard OBD-II current data (Mode 01) */
    MODE_01("01"),

    /** Manufacturer-specific / UDS Read Data By Identifier (Mode 22) */
    MODE_22("22");

    companion object {
        fun fromCode(code: String): ObdService? = entries.find { it.code == code }
    }
}

/**
 * Represents a DID/PID definition in the catalog.
 *
 * This is the core data model for making PIDs data-driven rather than hardcoded.
 * Adding a new PID = adding data to the catalog, not writing new code.
 */
data class DidPid(
    /** Full command ID (e.g., "22F478" for Mode 22 DID F478) */
    val id: String,

    /** OBD service/mode */
    val service: ObdService,

    /** DID/PID code (e.g., "F478" for Mode 22, "05" for Mode 01) */
    val did: String,

    /** CAN TX header (e.g., "7E0" for Ford PCM) */
    val headerTx: String = "7E0",

    /** CAN RX filter (e.g., "7E8" for Ford PCM response) */
    val headerRxFilter: String = "7E8",

    /** How to decode the response data */
    val decode: DecodeSpec,

    /** Metadata about this PID */
    val meta: PidMeta
) {
    /**
     * Build the OBD command string for this PID.
     */
    fun toCommandString(): String = "${service.code}$did"

    /**
     * Expected response mode byte (e.g., 62 for Mode 22, 41 for Mode 01)
     */
    val responseMode: String
        get() = when (service) {
            ObdService.MODE_01 -> "41"
            ObdService.MODE_22 -> "62"
        }

    companion object {
        /**
         * Create a Mode 01 PID definition.
         */
        fun mode01(
            pid: String,
            decode: DecodeSpec,
            name: String,
            shortName: String,
            unit: String,
            min: Double? = null,
            max: Double? = null
        ) = DidPid(
            id = "01$pid",
            service = ObdService.MODE_01,
            did = pid,
            headerTx = "7DF",  // Broadcast address for Mode 01
            headerRxFilter = "",
            decode = decode,
            meta = PidMeta(name, shortName, unit, min, max)
        )

        /**
         * Create a Mode 22 Ford PCM PID definition.
         */
        fun fordMode22(
            did: String,
            decode: DecodeSpec,
            name: String,
            shortName: String,
            unit: String,
            min: Double? = null,
            max: Double? = null,
            years: Set<Int> = emptySet()
        ) = DidPid(
            id = "22$did",
            service = ObdService.MODE_22,
            did = did,
            headerTx = "7E0",
            headerRxFilter = "7E8",
            decode = decode,
            meta = PidMeta(name, shortName, unit, min, max, years, "6.7L")
        )
    }
}

/**
 * Metadata about a PID.
 */
data class PidMeta(
    /** Full name (e.g., "Exhaust Gas Temperature Post Turbo") */
    val name: String,

    /** Short display name (e.g., "EGT1") */
    val shortName: String,

    /** Unit of measurement (e.g., "°F", "psi", "%") */
    val unit: String,

    /** Minimum expected value (for validation/display) */
    val min: Double? = null,

    /** Maximum expected value (for validation/display) */
    val max: Double? = null,

    /** Model years this PID is known to work with */
    val years: Set<Int> = emptySet(),

    /** Engine type (e.g., "6.7L") */
    val engine: String = "6.7L"
)

/**
 * Specification for how to decode response data bytes.
 */
sealed class DecodeSpec {
    /**
     * Linear scaling: value = (bytes * factor) + offset
     *
     * @param byteRange Which data bytes to use (0-indexed after service+DID bytes)
     * @param factor Multiplication factor
     * @param offset Value to add after multiplication
     */
    data class Linear(
        val byteRange: IntRange,
        val factor: Double,
        val offset: Double
    ) : DecodeSpec()

    /**
     * Signed linear scaling (for values that can be negative)
     */
    data class Signed(
        val byteRange: IntRange,
        val factor: Double,
        val offset: Double
    ) : DecodeSpec()

    /**
     * Single byte with simple offset: value = byte + offset
     */
    data class ByteOffset(
        val byteIndex: Int,
        val offset: Double
    ) : DecodeSpec()

    /**
     * Two bytes combined: value = ((A * 256) + B) * factor + offset
     */
    data class TwoByteLinear(
        val highByteIndex: Int,
        val lowByteIndex: Int,
        val factor: Double,
        val offset: Double
    ) : DecodeSpec()

    /**
     * Custom formula identified by ID.
     * Implementation handles special cases like bit manipulation.
     */
    data class Custom(
        val formulaId: String
    ) : DecodeSpec()

    /**
     * Raw bytes - no decoding, returns byte array as-is
     */
    data object Raw : DecodeSpec()
}

/**
 * Result of decoding a PID response.
 */
data class DecodedValue(
    val value: Double,
    val unit: String,
    val raw: ByteArray
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (other !is DecodedValue) return false
        return value == other.value && unit == other.unit && raw.contentEquals(other.raw)
    }

    override fun hashCode(): Int {
        var result = value.hashCode()
        result = 31 * result + unit.hashCode()
        result = 31 * result + raw.contentHashCode()
        return result
    }

    /**
     * Format value for display.
     */
    fun formatForDisplay(decimals: Int = 1): String {
        return "%.${decimals}f $unit".format(value)
    }
}

/**
 * Utility to decode response data using a DecodeSpec.
 */
object DidDecoder {

    /**
     * Decode response data using the given spec.
     */
    fun decode(spec: DecodeSpec, data: ByteArray, unit: String): DecodedValue? {
        if (data.isEmpty()) return null

        val value = when (spec) {
            is DecodeSpec.Linear -> decodeLinear(spec, data)
            is DecodeSpec.Signed -> decodeSigned(spec, data)
            is DecodeSpec.ByteOffset -> decodeByteOffset(spec, data)
            is DecodeSpec.TwoByteLinear -> decodeTwoByteLinear(spec, data)
            is DecodeSpec.Custom -> decodeCustom(spec, data)
            is DecodeSpec.Raw -> return DecodedValue(0.0, unit, data)
        } ?: return null

        return DecodedValue(value, unit, data)
    }

    private fun decodeLinear(spec: DecodeSpec.Linear, data: ByteArray): Double? {
        val bytes = extractBytes(data, spec.byteRange) ?: return null
        val combined = combineBytes(bytes)
        return combined * spec.factor + spec.offset
    }

    private fun decodeSigned(spec: DecodeSpec.Signed, data: ByteArray): Double? {
        val bytes = extractBytes(data, spec.byteRange) ?: return null
        val combined = combineBytesSigned(bytes)
        return combined * spec.factor + spec.offset
    }

    private fun decodeByteOffset(spec: DecodeSpec.ByteOffset, data: ByteArray): Double? {
        if (spec.byteIndex >= data.size) return null
        val byte = data[spec.byteIndex].toInt() and 0xFF
        return byte + spec.offset
    }

    private fun decodeTwoByteLinear(spec: DecodeSpec.TwoByteLinear, data: ByteArray): Double? {
        if (spec.highByteIndex >= data.size || spec.lowByteIndex >= data.size) return null
        val high = data[spec.highByteIndex].toInt() and 0xFF
        val low = data[spec.lowByteIndex].toInt() and 0xFF
        val combined = (high * 256) + low
        return combined * spec.factor + spec.offset
    }

    private fun decodeCustom(spec: DecodeSpec.Custom, data: ByteArray): Double? {
        // Custom formulas can be added here as needed
        return when (spec.formulaId) {
            "trans_temp" -> {
                // Transmission temp formula: ((A * 256) + B) * (5.0 / 80.0)
                if (data.size < 2) return null
                val a = data[0].toInt()  // Signed
                val b = data[1].toInt() and 0xFF
                ((a * 256) + b) * (5.0 / 80.0)
            }
            "egt_celsius" -> {
                // EGT formula: (((A * 256) + B) * 0.1) - 40
                if (data.size < 2) return null
                val a = data[0].toInt() and 0xFF
                val b = data[1].toInt() and 0xFF
                (((a * 256) + b) * 0.1) - 40
            }
            else -> null
        }
    }

    private fun extractBytes(data: ByteArray, range: IntRange): ByteArray? {
        if (range.first >= data.size) return null
        val endIndex = minOf(range.last + 1, data.size)
        return data.copyOfRange(range.first, endIndex)
    }

    private fun combineBytes(bytes: ByteArray): Double {
        var result = 0L
        for (byte in bytes) {
            result = (result shl 8) or (byte.toLong() and 0xFF)
        }
        return result.toDouble()
    }

    private fun combineBytesSigned(bytes: ByteArray): Double {
        if (bytes.isEmpty()) return 0.0
        var result = bytes[0].toInt()  // First byte is signed
        for (i in 1 until bytes.size) {
            result = (result shl 8) or (bytes[i].toInt() and 0xFF)
        }
        return result.toDouble()
    }
}
