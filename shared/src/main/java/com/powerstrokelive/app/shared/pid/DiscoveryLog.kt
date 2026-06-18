package com.powerstrokelive.app.shared.pid

import org.json.JSONArray
import org.json.JSONObject

/**
 * Structured log entry for DID discovery results.
 *
 * Designed for copy/paste debugging - one JSON line tells the whole story.
 * Paste into Slack/GitHub and it's unambiguous.
 */
data class DiscoveryLogEntry(
    /** Vehicle context */
    val vehicle: VehicleContext,

    /** Adapter info from ATI */
    val adapter: AdapterInfo,

    /** ELM settings snapshot */
    val elm: ElmContext,

    /** CAN addressing context */
    val context: CanContext,

    /** The request sent */
    val request: String,

    /** Raw response buffer from BLE notify (before any parsing) */
    val raw: String,

    /** Parsed ISO-TP frames if multi-frame */
    val frames: List<String>? = null,

    /** Response parsing result */
    val parsed: ParsedResponse?,

    /** Payload bytes as hex (after service+DID stripped) */
    val payloadHex: String,

    /** Payload length */
    val len: Int,

    /** CRC32 hash for dedup */
    val hash: Long,

    /** Classification result */
    val classification: String,

    /** Decoded temperature if applicable */
    val decoded: DecodedTemp? = null,

    /** Unix timestamp ms */
    val timestampMs: Long,

    /** Whether this was a successful find or error */
    val status: String // "FOUND", "NO_DATA", "ERROR", "NEGATIVE_RESPONSE"
) {
    /**
     * Serialize to single-line JSON for logging.
     */
    fun toJson(): String = toJsonObject().toString()

    /**
     * Serialize to pretty JSON for debugging.
     */
    fun toPrettyJson(): String = toJsonObject().toString(2)

    private fun toJsonObject(): JSONObject = JSONObject().apply {
        put("vehicle", vehicle.toJsonObject())
        put("adapter", adapter.toJsonObject())
        put("elm", elm.toJsonObject())
        put("context", context.toJsonObject())
        put("request", request)
        put("raw", raw)
        frames?.let { put("frames", JSONArray(it)) }
        parsed?.let { put("parsed", it.toJsonObject()) }
        put("payloadHex", payloadHex)
        put("len", len)
        put("hash", hash)
        put("classification", classification)
        decoded?.let { put("decoded", it.toJsonObject()) }
        put("timestampMs", timestampMs)
        put("status", status)
    }

    companion object {
        /**
         * Parse a log entry from JSON.
         */
        fun fromJson(json: String): DiscoveryLogEntry? {
            return try {
                val obj = JSONObject(json)
                DiscoveryLogEntry(
                    vehicle = VehicleContext.fromJson(obj.getJSONObject("vehicle")),
                    adapter = AdapterInfo.fromJson(obj.getJSONObject("adapter")),
                    elm = ElmContext.fromJson(obj.getJSONObject("elm")),
                    context = CanContext.fromJson(obj.getJSONObject("context")),
                    request = obj.getString("request"),
                    raw = obj.getString("raw"),
                    frames = obj.optJSONArray("frames")?.let { arr ->
                        (0 until arr.length()).map { arr.getString(it) }
                    },
                    parsed = obj.optJSONObject("parsed")?.let { ParsedResponse.fromJson(it) },
                    payloadHex = obj.getString("payloadHex"),
                    len = obj.getInt("len"),
                    hash = obj.getLong("hash"),
                    classification = obj.getString("classification"),
                    decoded = obj.optJSONObject("decoded")?.let { DecodedTemp.fromJson(it) },
                    timestampMs = obj.getLong("timestampMs"),
                    status = obj.getString("status")
                )
            } catch (e: Exception) {
                null
            }
        }
    }
}

data class VehicleContext(
    /** Model year */
    val year: Int?,
    /** Engine type (e.g., "6.7L") */
    val engine: String?,
    /** VIN hash (first 8 chars of SHA256 for privacy) */
    val vinHash: String?
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        year?.let { put("year", it) }
        engine?.let { put("engine", it) }
        vinHash?.let { put("vinHash", it) }
    }

    companion object {
        fun fromJson(obj: JSONObject) = VehicleContext(
            year = obj.optInt("year").takeIf { it != 0 },
            engine = obj.optString("engine").takeIf { it.isNotEmpty() },
            vinHash = obj.optString("vinHash").takeIf { it.isNotEmpty() }
        )
    }
}

data class AdapterInfo(
    /** Adapter name from ATI (e.g., "ELM327 v1.5") */
    val name: String?,
    /** Firmware version if detectable */
    val firmware: String? = null,
    /** BLE device name */
    val bleDeviceName: String? = null
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        name?.let { put("name", it) }
        firmware?.let { put("firmware", it) }
        bleDeviceName?.let { put("bleDeviceName", it) }
    }

    companion object {
        fun fromJson(obj: JSONObject) = AdapterInfo(
            name = obj.optString("name").takeIf { it.isNotEmpty() },
            firmware = obj.optString("firmware").takeIf { it.isNotEmpty() },
            bleDeviceName = obj.optString("bleDeviceName").takeIf { it.isNotEmpty() }
        )
    }
}

data class ElmContext(
    /** Spaces setting (ATS0=off, ATS1=on) */
    val spacesOff: Boolean,
    /** Headers setting (ATH0=off, ATH1=on) */
    val headersOn: Boolean,
    /** Protocol from ATDP */
    val protocol: String?,
    /** Protocol number from ATDPN */
    val protocolNumber: String?,
    /** Voltage from ATRV */
    val voltage: String?,
    /** CAN auto format setting */
    val canAutoFormatOff: Boolean,
    /** Allow long messages */
    val allowLong: Boolean
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("spacesOff", spacesOff)
        put("headersOn", headersOn)
        protocol?.let { put("protocol", it) }
        protocolNumber?.let { put("protocolNumber", it) }
        voltage?.let { put("voltage", it) }
        put("canAutoFormatOff", canAutoFormatOff)
        put("allowLong", allowLong)
    }

    companion object {
        fun fromJson(obj: JSONObject) = ElmContext(
            spacesOff = obj.optBoolean("spacesOff", true),
            headersOn = obj.optBoolean("headersOn", true),
            protocol = obj.optString("protocol").takeIf { it.isNotEmpty() },
            protocolNumber = obj.optString("protocolNumber").takeIf { it.isNotEmpty() },
            voltage = obj.optString("voltage").takeIf { it.isNotEmpty() },
            canAutoFormatOff = obj.optBoolean("canAutoFormatOff", true),
            allowLong = obj.optBoolean("allowLong", true)
        )
    }
}

data class CanContext(
    /** TX header (e.g., "7E0") */
    val txHeader: String,
    /** RX filter (e.g., "7E8") */
    val rxFilter: String,
    /** Whether ATSH was set successfully */
    val txHeaderSet: Boolean,
    /** Whether ATCRA was set successfully */
    val rxFilterSet: Boolean
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("txHeader", txHeader)
        put("rxFilter", rxFilter)
        put("txHeaderSet", txHeaderSet)
        put("rxFilterSet", rxFilterSet)
    }

    companion object {
        fun fromJson(obj: JSONObject) = CanContext(
            txHeader = obj.optString("txHeader", "7E0"),
            rxFilter = obj.optString("rxFilter", "7E8"),
            txHeaderSet = obj.optBoolean("txHeaderSet", false),
            rxFilterSet = obj.optBoolean("rxFilterSet", false)
        )
    }
}

data class ParsedResponse(
    /** Service byte (0x62 for positive Mode 22 response) */
    val service: Int?,
    /** Whether service byte matches expected (0x62) */
    val serviceValid: Boolean,
    /** DID from response (e.g., 0xF480 = 62592) */
    val did: Int?,
    /** DID as hex string */
    val didHex: String?,
    /** Whether DID matches request */
    val didMatches: Boolean,
    /** Data bytes after service+DID */
    val dataLen: Int,
    /** Whether this looks like ISO-TP multi-frame */
    val isIsoTp: Boolean,
    /** ISO-TP frame type if detected */
    val isoTpFrameType: String? = null, // "SINGLE", "FIRST", "CONSECUTIVE"
    /** Any parsing errors */
    val parseError: String? = null
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        service?.let { put("service", String.format("0x%02X", it)) }
        put("serviceValid", serviceValid)
        did?.let { put("did", it) }
        didHex?.let { put("didHex", it) }
        put("didMatches", didMatches)
        put("dataLen", dataLen)
        put("isIsoTp", isIsoTp)
        isoTpFrameType?.let { put("isoTpFrameType", it) }
        parseError?.let { put("parseError", it) }
    }

    companion object {
        fun fromJson(obj: JSONObject): ParsedResponse {
            val serviceStr = obj.optString("service")
            val service = if (serviceStr.startsWith("0x")) {
                serviceStr.drop(2).toIntOrNull(16)
            } else {
                obj.optInt("service").takeIf { it != 0 }
            }

            return ParsedResponse(
                service = service,
                serviceValid = obj.optBoolean("serviceValid", false),
                did = obj.optInt("did").takeIf { it != 0 },
                didHex = obj.optString("didHex").takeIf { it.isNotEmpty() },
                didMatches = obj.optBoolean("didMatches", false),
                dataLen = obj.optInt("dataLen", 0),
                isIsoTp = obj.optBoolean("isIsoTp", false),
                isoTpFrameType = obj.optString("isoTpFrameType").takeIf { it.isNotEmpty() },
                parseError = obj.optString("parseError").takeIf { it.isNotEmpty() }
            )
        }
    }
}

data class DecodedTemp(
    /** Formula used */
    val formula: String,
    /** Celsius value */
    val tempC: Double,
    /** Fahrenheit value */
    val tempF: Double,
    /** Plausibility assessment */
    val plausibility: String
) {
    fun toJsonObject(): JSONObject = JSONObject().apply {
        put("formula", formula)
        put("tempC", tempC)
        put("tempF", tempF)
        put("plausibility", plausibility)
    }

    companion object {
        fun fromJson(obj: JSONObject) = DecodedTemp(
            formula = obj.optString("formula", "unknown"),
            tempC = obj.optDouble("tempC", 0.0),
            tempF = obj.optDouble("tempF", 0.0),
            plausibility = obj.optString("plausibility", "UNKNOWN")
        )
    }
}

/**
 * Builder for creating DiscoveryLogEntry from discovery context.
 */
class DiscoveryLogBuilder {
    var year: Int? = null
    var engine: String? = null
    var vinHash: String? = null

    var adapterName: String? = null
    var adapterFirmware: String? = null
    var bleDeviceName: String? = null

    var spacesOff: Boolean = true
    var headersOn: Boolean = true
    var protocol: String? = null
    var protocolNumber: String? = null
    var voltage: String? = null
    var canAutoFormatOff: Boolean = true
    var allowLong: Boolean = true

    var txHeader: String = "7E0"
    var rxFilter: String = "7E8"
    var txHeaderSet: Boolean = false
    var rxFilterSet: Boolean = false

    /**
     * Build a log entry for a Found result.
     */
    fun buildFound(
        request: String,
        raw: String,
        result: DiscoveryResult,
        parsed: ParsedResponse
    ): DiscoveryLogEntry {
        val decoded = if (result.decodedTempC != null) {
            DecodedTemp(
                formula = "auto",
                tempC = result.decodedTempC,
                tempF = result.decodedTempF ?: (result.decodedTempC * 9 / 5 + 32),
                plausibility = result.classification.name
            )
        } else null

        return DiscoveryLogEntry(
            vehicle = VehicleContext(year, engine, vinHash),
            adapter = AdapterInfo(adapterName, adapterFirmware, bleDeviceName),
            elm = ElmContext(spacesOff, headersOn, protocol, protocolNumber, voltage, canAutoFormatOff, allowLong),
            context = CanContext(txHeader, rxFilter, txHeaderSet, rxFilterSet),
            request = request,
            raw = raw,
            frames = null,
            parsed = parsed,
            payloadHex = result.dataPreview,
            len = result.payloadLen,
            hash = result.payloadHash,
            classification = result.classification.name,
            decoded = decoded,
            timestampMs = result.timestamp,
            status = "FOUND"
        )
    }

    /**
     * Build a log entry for NO_DATA.
     */
    fun buildNoData(request: String, raw: String): DiscoveryLogEntry {
        return DiscoveryLogEntry(
            vehicle = VehicleContext(year, engine, vinHash),
            adapter = AdapterInfo(adapterName, adapterFirmware, bleDeviceName),
            elm = ElmContext(spacesOff, headersOn, protocol, protocolNumber, voltage, canAutoFormatOff, allowLong),
            context = CanContext(txHeader, rxFilter, txHeaderSet, rxFilterSet),
            request = request,
            raw = raw,
            parsed = null,
            payloadHex = "",
            len = 0,
            hash = 0,
            classification = "NONE",
            timestampMs = System.currentTimeMillis(),
            status = "NO_DATA"
        )
    }

    /**
     * Build a log entry for an error.
     */
    fun buildError(request: String, raw: String, error: String): DiscoveryLogEntry {
        return DiscoveryLogEntry(
            vehicle = VehicleContext(year, engine, vinHash),
            adapter = AdapterInfo(adapterName, adapterFirmware, bleDeviceName),
            elm = ElmContext(spacesOff, headersOn, protocol, protocolNumber, voltage, canAutoFormatOff, allowLong),
            context = CanContext(txHeader, rxFilter, txHeaderSet, rxFilterSet),
            request = request,
            raw = raw,
            parsed = ParsedResponse(
                service = null,
                serviceValid = false,
                did = null,
                didHex = null,
                didMatches = false,
                dataLen = 0,
                isIsoTp = false,
                parseError = error
            ),
            payloadHex = "",
            len = 0,
            hash = 0,
            classification = "ERROR",
            timestampMs = System.currentTimeMillis(),
            status = "ERROR"
        )
    }
}

/**
 * Response parser that explicitly exposes service byte and DID.
 */
object ResponseParser {

    /** UDS Positive Response for ReadDataByIdentifier (0x22) */
    const val SERVICE_POSITIVE_RESPONSE: Byte = 0x62

    /** UDS Negative Response */
    const val SERVICE_NEGATIVE_RESPONSE: Byte = 0x7F

    /**
     * Parse a raw response into structured format.
     *
     * For UDS ReadDataByIdentifier response:
     * - Byte 0: 0x62 (positive response to 0x22)
     * - Byte 1-2: DID high/low (e.g., F4 80)
     * - Byte 3+: data
     */
    fun parse(rawResponse: String, expectedDid: String, headersOn: Boolean): ParsedResponse {
        val cleaned = rawResponse
            .replace("\r", "")
            .replace("\n", " ")
            .replace(">", "")
            .trim()

        // Check for obvious errors
        val upper = cleaned.uppercase()
        if (upper.contains("NO DATA") || upper.contains("NODATA")) {
            return ParsedResponse(
                service = null,
                serviceValid = false,
                did = null,
                didHex = null,
                didMatches = false,
                dataLen = 0,
                isIsoTp = false,
                parseError = "NO_DATA"
            )
        }
        if (upper.contains("ERROR") || upper.contains("?") || upper.contains("STOPPED")) {
            return ParsedResponse(
                service = null,
                serviceValid = false,
                did = null,
                didHex = null,
                didMatches = false,
                dataLen = 0,
                isIsoTp = false,
                parseError = "ADAPTER_ERROR"
            )
        }

        // Strip CAN header if present (7E8, 7E0, etc.)
        var workingString = cleaned.replace(" ", "").uppercase()

        // Detect and strip 3-char CAN headers
        if (workingString.length >= 3) {
            val possibleHeader = workingString.take(3)
            if (possibleHeader.matches(Regex("7E[0-9A-F]"))) {
                workingString = workingString.drop(3)
            }
        }

        // Detect ISO-TP framing
        var isIsoTp = false
        var isoTpFrameType: String? = null

        if (workingString.length >= 2) {
            val firstByte = workingString.take(2).toIntOrNull(16) ?: 0
            val frameType = (firstByte shr 4) and 0x0F

            when (frameType) {
                0x0 -> {
                    // Single Frame - length in lower nibble
                    workingString = workingString.drop(2)
                    isIsoTp = true
                    isoTpFrameType = "SINGLE"
                }
                0x1 -> {
                    // First Frame
                    isIsoTp = true
                    isoTpFrameType = "FIRST"
                    workingString = workingString.drop(4)
                }
                0x2 -> {
                    // Consecutive Frame
                    isIsoTp = true
                    isoTpFrameType = "CONSECUTIVE"
                    workingString = workingString.drop(2)
                }
            }
        }

        // Need at least 62 + XXXX (6 hex chars = 3 bytes)
        if (workingString.length < 6) {
            return ParsedResponse(
                service = null,
                serviceValid = false,
                did = null,
                didHex = null,
                didMatches = false,
                dataLen = 0,
                isIsoTp = isIsoTp,
                isoTpFrameType = isoTpFrameType,
                parseError = "RESPONSE_TOO_SHORT"
            )
        }

        // Extract service byte
        val serviceByte = workingString.take(2).toIntOrNull(16)

        // Check for negative response (0x7F)
        if (serviceByte == SERVICE_NEGATIVE_RESPONSE.toInt() and 0xFF) {
            return ParsedResponse(
                service = serviceByte,
                serviceValid = false,
                did = null,
                didHex = null,
                didMatches = false,
                dataLen = 0,
                isIsoTp = isIsoTp,
                isoTpFrameType = isoTpFrameType,
                parseError = "NEGATIVE_RESPONSE"
            )
        }

        val serviceValid = serviceByte == (SERVICE_POSITIVE_RESPONSE.toInt() and 0xFF)

        // Extract DID (next 4 hex chars = 2 bytes)
        val didHex = workingString.substring(2, 6)
        val did = didHex.toIntOrNull(16)

        // Check if DID matches expected
        val expectedDidInt = expectedDid.uppercase().toIntOrNull(16)
        val didMatches = did != null && expectedDidInt != null && did == expectedDidInt

        // Extract data bytes
        val dataHex = if (workingString.length > 6) workingString.substring(6) else ""
        val dataLen = dataHex.length / 2

        return ParsedResponse(
            service = serviceByte,
            serviceValid = serviceValid,
            did = did,
            didHex = didHex,
            didMatches = didMatches,
            dataLen = dataLen,
            isIsoTp = isIsoTp,
            isoTpFrameType = isoTpFrameType
        )
    }

    /**
     * Check if response is a valid positive response for the expected DID.
     */
    fun isValidResponse(parsed: ParsedResponse): Boolean {
        return parsed.serviceValid &&
                parsed.didMatches &&
                parsed.dataLen > 0 &&
                parsed.parseError == null
    }
}
