package com.powerstrokelive.app.shared.ble

import java.util.UUID

/**
 * BLE constants for OBD device communication
 */
object BleConstants {
    /**
     * Standard OBD-II BLE service UUID (varies by manufacturer)
     */
    val OBD_SERVICE_UUID: UUID = UUID.fromString("0000fff0-0000-1000-8000-00805f9b34fb")

    /**
     * OBD-II write characteristic (send commands)
     */
    val OBD_WRITE_CHARACTERISTIC_UUID: UUID = UUID.fromString("0000fff2-0000-1000-8000-00805f9b34fb")

    /**
     * OBD-II notify characteristic (receive responses)
     */
    val OBD_NOTIFY_CHARACTERISTIC_UUID: UUID = UUID.fromString("0000fff1-0000-1000-8000-00805f9b34fb")

    /**
     * Client Characteristic Configuration Descriptor (for enabling notifications)
     */
    val CLIENT_CHARACTERISTIC_CONFIG: UUID = UUID.fromString("00002902-0000-1000-8000-00805f9b34fb")

    /**
     * Maximum time to wait for a response (milliseconds)
     */
    const val RESPONSE_TIMEOUT_MS = 2000L

    /**
     * Time between PID requests (milliseconds) - limits to ~8 requests/second
     */
    const val REQUEST_INTERVAL_MS = 125L

    /**
     * Connection timeout (milliseconds)
     */
    const val CONNECTION_TIMEOUT_MS = 10000L

    /**
     * Scan timeout (milliseconds)
     */
    const val SCAN_TIMEOUT_MS = 10000L

    /**
     * Maximum retries for failed operations
     */
    const val MAX_RETRIES = 3

    /**
     * Delay before retry (milliseconds)
     */
    const val RETRY_DELAY_MS = 1000L

    // =====================
    // ELM Initialization
    // =====================

    /**
     * Timeout for ATZ reset command (milliseconds).
     * ATZ takes longer as it resets the entire adapter.
     */
    const val ELM_RESET_TIMEOUT_MS = 6000L

    /**
     * Default timeout for ELM AT commands (milliseconds)
     */
    const val ELM_INIT_TIMEOUT_MS = 4000L

    /**
     * Delay between ELM init commands (milliseconds)
     */
    const val ELM_COMMAND_DELAY_MS = 100L

    /**
     * Silence window for response completion detection (milliseconds).
     * If no bytes received for this duration, consider response complete.
     * This is a fallback when the '>' prompt is not received.
     */
    const val SILENCE_WINDOW_MS = 150L
}
