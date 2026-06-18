package com.powerstrokelive.app.shared.ble

/**
 * ELM327 adapter initialization sequence definitions.
 *
 * This object defines the AT commands needed to properly initialize an ELM327-compatible
 * OBD adapter for reliable communication with Ford PCM modules.
 */
object ElmInitializer {

    /**
     * Represents a single initialization step
     */
    data class InitStep(
        val command: String,
        val description: String,
        val expectedResponse: Regex = Regex("OK|>"),
        val timeoutMs: Long = BleConstants.ELM_INIT_TIMEOUT_MS,
        val required: Boolean = true,
        val delayAfterMs: Long = BleConstants.ELM_COMMAND_DELAY_MS
    )

    /**
     * Core ELM initialization sequence.
     * Run this immediately after BLE GATT connection is established.
     *
     * Order matters - ATZ must be first, protocol commands after configuration.
     */
    val INIT_SEQUENCE: List<InitStep> = listOf(
        InitStep(
            command = "ATZ",
            description = "Reset adapter",
            expectedResponse = Regex("ELM.*|OK|>"),
            timeoutMs = BleConstants.ELM_RESET_TIMEOUT_MS,
            delayAfterMs = 500L // Extra delay after reset
        ),
        InitStep(
            command = "ATE0",
            description = "Echo off"
        ),
        InitStep(
            command = "ATL0",
            description = "Linefeeds off"
        ),
        InitStep(
            command = "ATS0",
            description = "Spaces off in responses"
        ),
        InitStep(
            command = "ATH1",
            description = "Headers on (for debugging/ISO-TP)"
        ),
        InitStep(
            command = "ATCAF0",
            description = "CAN Auto Formatting off"
        ),
        InitStep(
            command = "ATAL",
            description = "Allow Long messages (ISO-TP multi-frame)"
        ),
        InitStep(
            command = "ATSP0",
            description = "Auto-detect protocol"
        ),
        InitStep(
            command = "ATAT1",
            description = "Adaptive timing on"
        ),
        InitStep(
            command = "ATST0A",
            description = "Set timeout to 40ms (0x0A * 4ms)"
        )
    )

    /**
     * Ford PCM module context commands.
     * Run these after INIT_SEQUENCE to target Ford PCM for Mode 22 PIDs.
     *
     * TX: 7E0 = Ford PCM request address
     * RX: 7E8 = Ford PCM response address
     */
    val FORD_PCM_CONTEXT: List<InitStep> = listOf(
        InitStep(
            command = "ATSH7E0",
            description = "Set TX header to Ford PCM"
        ),
        InitStep(
            command = "ATCRA7E8",
            description = "Set RX filter for Ford PCM responses"
        )
    )

    /**
     * Optional: Multi-frame ISO-TP support commands.
     * Use if you're seeing truncated responses from long PIDs.
     */
    val MULTI_FRAME_SUPPORT: List<InitStep> = listOf(
        InitStep(
            command = "ATCFC1",
            description = "Enable CAN flow control",
            required = false
        ),
        InitStep(
            command = "ATCAF0",
            description = "Disable CAN auto-format",
            required = false
        )
    )

    /**
     * Protocol fallback command.
     * Use if ATSP0 (auto-detect) fails to find the CAN bus.
     */
    val PROTOCOL_FALLBACK = InitStep(
        command = "ATSP6",
        description = "Force CAN 11-bit 500kbps (ISO 15765-4)"
    )

    /**
     * Protocol verification command.
     * Use to check if protocol was detected successfully.
     */
    val PROTOCOL_CHECK = InitStep(
        command = "ATDP",
        description = "Display current protocol"
    )

    /**
     * Diagnostic commands to run AFTER successful init.
     * These provide adapter info for support/debugging.
     *
     * Results are captured in ElmInitReport:
     * - ATI: Adapter identification (e.g., "ELM327 v1.5")
     * - ATDP: Current protocol (e.g., "ISO 15765-4 (CAN 11/500)")
     * - ATDPN: Protocol number (e.g., "6")
     * - ATRV: Battery voltage (e.g., "12.6V")
     */
    val DIAGNOSTIC_COMMANDS: List<InitStep> = listOf(
        InitStep(
            command = "ATI",
            description = "Adapter identification",
            expectedResponse = Regex("ELM.*|OBD.*|>|OK"),
            required = false
        ),
        InitStep(
            command = "ATDP",
            description = "Display protocol",
            expectedResponse = Regex(".*|>|OK"),
            required = false
        ),
        InitStep(
            command = "ATDPN",
            description = "Display protocol number",
            expectedResponse = Regex("[0-9A-F]|>|OK"),
            required = false
        ),
        InitStep(
            command = "ATRV",
            description = "Read voltage",
            expectedResponse = Regex("[0-9].*V|>|OK"),
            required = false
        )
    )

    /**
     * Validates an init step response
     */
    fun validateResponse(step: InitStep, response: String): Boolean {
        val cleaned = response.trim()
            .replace("\r", "")
            .replace("\n", "")

        // Check for error indicators
        if (cleaned.contains("ERROR", ignoreCase = true) ||
            cleaned.contains("UNABLE", ignoreCase = true) ||
            cleaned.contains("NO DATA", ignoreCase = true) ||
            cleaned.contains("?")
        ) {
            return false
        }

        // Check expected response pattern
        return step.expectedResponse.containsMatchIn(cleaned)
    }
}
