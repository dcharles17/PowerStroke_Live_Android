package com.powerstrokelive.app.shared.diagnostics

import com.powerstrokelive.app.shared.proto.DTCType
import com.powerstrokelive.app.shared.proto.DiagnosticTroubleCode

/**
 * DTC Decoder - Converts raw OBD-II responses to DTC codes
 *
 * OBD-II DTC Format:
 * - First character: P (Powertrain), C (Chassis), B (Body), U (Network)
 * - Second character: 0 (SAE generic), 1-3 (manufacturer specific)
 * - Third character: System (0-9)
 * - Fourth/Fifth characters: Specific fault (00-99)
 *
 * Example: P0420 = Powertrain, SAE generic, Catalyst system, fault 20
 */
object DtcDecoder {

    /**
     * Decode Mode 03/07/0A response into list of DTCs
     *
     * Response format: "43 02 01 43 00 00 00 00" means:
     * - 43: Mode response (Mode 03 response)
     * - 02: Number of DTCs
     * - 01 43: First DTC bytes
     * - 00 00: Second DTC bytes
     *
     * Each DTC is 2 bytes (4 hex digits)
     */
    fun decodeDtcResponse(response: String): List<DiagnosticTroubleCode> {
        val cleanResponse = response.replace(Regex("[\\s:]"), "")

        // Skip mode byte (first 2 chars) and count byte (next 2 chars)
        if (cleanResponse.length < 4) return emptyList()

        val dtcBytes = cleanResponse.substring(4)
        val dtcs = mutableListOf<DiagnosticTroubleCode>()

        // Process 4 hex characters (2 bytes) at a time
        for (i in dtcBytes.indices step 4) {
            if (i + 4 > dtcBytes.length) break

            val twoBytes = dtcBytes.substring(i, i + 4)
            if (twoBytes == "0000") continue // Skip padding

            val code = decodeHexToDtc(twoBytes)
            if (code != null) {
                dtcs.add(createDtc(code))
            }
        }

        return dtcs
    }

    /**
     * Convert 2-byte hex string to DTC code
     *
     * Bit encoding:
     * - Bits 14-15: First character (00=P, 01=C, 10=B, 11=U)
     * - Bits 12-13: Second character (00-11 = 0-3)
     * - Bits 8-11: Third character (0-F)
     * - Bits 0-7: Fourth/fifth characters (00-FF)
     */
    private fun decodeHexToDtc(hex: String): String? {
        try {
            val value = hex.toInt(16)

            // Extract first character (P, C, B, U)
            val firstChar = when ((value shr 14) and 0x03) {
                0 -> 'P'  // Powertrain
                1 -> 'C'  // Chassis
                2 -> 'B'  // Body
                3 -> 'U'  // Network
                else -> return null
            }

            // Extract second digit (0-3)
            val secondDigit = (value shr 12) and 0x03

            // Extract third digit (0-F)
            val thirdDigit = (value shr 8) and 0x0F

            // Extract last two digits (00-FF)
            val lastTwoDigits = value and 0xFF

            return String.format("%c%d%X%02X", firstChar, secondDigit, thirdDigit, lastTwoDigits)
        } catch (e: Exception) {
            return null
        }
    }

    /**
     * Create DiagnosticTroubleCode proto with description
     */
    private fun createDtc(code: String): DiagnosticTroubleCode {
        return DiagnosticTroubleCode.newBuilder()
            .setCode(code)
            .setDescription(getDtcDescription(code))
            .setType(getDtcType(code))
            .build()
    }

    /**
     * Get DTC type from code prefix
     */
    private fun getDtcType(code: String): DTCType {
        return when (code.firstOrNull()) {
            'P' -> DTCType.POWERTRAIN
            'C' -> DTCType.CHASSIS
            'B' -> DTCType.BODY
            'U' -> DTCType.NETWORK
            else -> DTCType.DTC_TYPE_UNSPECIFIED
        }
    }

    /**
     * Get human-readable description for DTC code
     *
     * This is a curated list of common codes. In production, you'd want a comprehensive database.
     */
    fun getDtcDescription(code: String): String {
        return commonDtcDescriptions[code] ?: getGenericDescription(code)
    }

    /**
     * Generate generic description based on code structure
     */
    private fun getGenericDescription(code: String): String {
        if (code.length != 5) return "Unknown diagnostic code"

        val prefix = code[0]
        val system = code.substring(2, 3)

        val systemName = when (prefix) {
            'P' -> when (system) {
                "0" -> "Fuel/Air metering"
                "1" -> "Fuel/Air metering"
                "2" -> "Injector circuit"
                "3" -> "Ignition/Misfire"
                "4" -> "Emission control"
                "5" -> "Vehicle speed/Idle"
                "6" -> "Computer/Output"
                "7" -> "Transmission"
                "8" -> "Transmission"
                else -> "Powertrain"
            }
            'C' -> "Chassis system"
            'B' -> "Body system"
            'U' -> "Network communication"
            else -> "Unknown system"
        }

        return "$systemName malfunction ($code)"
    }

    /**
     * Common DTC descriptions (focusing on diesel/Powerstroke codes)
     */
    private val commonDtcDescriptions = mapOf(
        // Powertroke/Diesel common codes
        "P0087" to "Fuel Rail/System Pressure - Too Low",
        "P0088" to "Fuel Rail/System Pressure - Too High",
        "P0093" to "Fuel System Leak Detected - Large Leak",
        "P0094" to "Fuel System Leak Detected - Small Leak",
        "P0192" to "Fuel Rail Pressure Sensor Circuit Low",
        "P0193" to "Fuel Rail Pressure Sensor Circuit High",
        "P0201" to "Injector Circuit Malfunction - Cylinder 1",
        "P0202" to "Injector Circuit Malfunction - Cylinder 2",
        "P0203" to "Injector Circuit Malfunction - Cylinder 3",
        "P0204" to "Injector Circuit Malfunction - Cylinder 4",
        "P0205" to "Injector Circuit Malfunction - Cylinder 5",
        "P0206" to "Injector Circuit Malfunction - Cylinder 6",
        "P0207" to "Injector Circuit Malfunction - Cylinder 7",
        "P0208" to "Injector Circuit Malfunction - Cylinder 8",
        "P0234" to "Turbo/Supercharger Overboost Condition",
        "P0236" to "Turbocharger Boost Sensor Circuit Range/Performance",
        "P0237" to "Turbocharger Boost Sensor Circuit Low",
        "P0238" to "Turbocharger Boost Sensor Circuit High",
        "P0299" to "Turbocharger/Supercharger Underboost",
        "P0380" to "Glow Plug/Heater Circuit A Malfunction",
        "P0381" to "Glow Plug/Heater Indicator Circuit Malfunction",
        "P0382" to "Glow Plug/Heater Circuit B Malfunction",
        "P0401" to "Exhaust Gas Recirculation (EGR) Flow Insufficient",
        "P0402" to "Exhaust Gas Recirculation (EGR) Flow Excessive",
        "P0403" to "Exhaust Gas Recirculation (EGR) Circuit Malfunction",
        "P0404" to "Exhaust Gas Recirculation (EGR) Circuit Range/Performance",
        "P0405" to "Exhaust Gas Recirculation (EGR) Sensor A Circuit Low",
        "P0406" to "Exhaust Gas Recirculation (EGR) Sensor A Circuit High",
        "P0420" to "Catalyst System Efficiency Below Threshold (Bank 1)",
        "P0430" to "Catalyst System Efficiency Below Threshold (Bank 2)",
        "P0500" to "Vehicle Speed Sensor Malfunction",
        "P0603" to "Internal Control Module Keep Alive Memory (KAM) Error",
        "P0606" to "PCM Processor Fault",
        "P0611" to "Fuel Injector Control Module Performance",
        "P0670" to "Glow Plug Module Control Circuit Malfunction",
        "P06A3" to "Exhaust Gas Temperature (EGT) Sensor Circuit Low",
        "P06A4" to "Exhaust Gas Temperature (EGT) Sensor Circuit High",
        "P2002" to "Diesel Particulate Filter (DPF) Efficiency Below Threshold",
        "P2003" to "Diesel Particulate Filter (DPF) Overtemperature",
        "P2004" to "Intake Manifold Runner Control Stuck Open",
        "P2005" to "Intake Manifold Runner Control Stuck Closed",
        "P2006" to "Intake Manifold Runner Control Stuck Closed (Bank 2)",
        "P2007" to "Intake Manifold Runner Control Stuck Open (Bank 2)",
        "P2008" to "Intake Manifold Runner Control Circuit Open (Bank 1)",
        "P2009" to "Intake Manifold Runner Control Circuit Low (Bank 1)",
        "P2010" to "Intake Manifold Runner Control Circuit High (Bank 1)",
        "P2078" to "Intake Valve Control Circuit High (Bank 1)",
        "P2100" to "Throttle Actuator Control Motor Circuit/Open",
        "P2101" to "Throttle Actuator Control Motor Circuit Range/Performance",
        "P2110" to "Throttle Actuator Control System - Forced Limited RPM",
        "P2119" to "Throttle Actuator Control Throttle Body Range/Performance",
        "P2122" to "Throttle/Pedal Position Sensor/Switch D Circuit Low",
        "P2123" to "Throttle/Pedal Position Sensor/Switch D Circuit High",
        "P2127" to "Throttle/Pedal Position Sensor/Switch E Circuit Low",
        "P2128" to "Throttle/Pedal Position Sensor/Switch E Circuit High",
        "P2135" to "Throttle/Pedal Position Sensor/Switch A/B Voltage Correlation",
        "P2138" to "Throttle/Pedal Position Sensor/Switch D/E Voltage Correlation",
        "P2146" to "Fuel Injector Group A Supply Voltage Circuit/Open",
        "P2147" to "Fuel Injector Group A Supply Voltage Circuit Low",
        "P2149" to "Fuel Injector Group B Supply Voltage Circuit/Open",
        "P2150" to "Fuel Injector Group B Supply Voltage Circuit Low",
        "P2261" to "Turbo/Supercharger Bypass Valve - Mechanical",
        "P2262" to "Turbo Boost Pressure Not Detected - Mechanical",
        "P2263" to "Turbocharger/Supercharger Boost System Performance",

        // Generic gasoline codes (for reference)
        "P0300" to "Random/Multiple Cylinder Misfire Detected",
        "P0301" to "Cylinder 1 Misfire Detected",
        "P0302" to "Cylinder 2 Misfire Detected",
        "P0303" to "Cylinder 3 Misfire Detected",
        "P0304" to "Cylinder 4 Misfire Detected",
        "P0305" to "Cylinder 5 Misfire Detected",
        "P0306" to "Cylinder 6 Misfire Detected",
        "P0307" to "Cylinder 7 Misfire Detected",
        "P0308" to "Cylinder 8 Misfire Detected",
        "P0171" to "System Too Lean (Bank 1)",
        "P0172" to "System Too Rich (Bank 1)",
        "P0174" to "System Too Lean (Bank 2)",
        "P0175" to "System Too Rich (Bank 2)"
    )
}
