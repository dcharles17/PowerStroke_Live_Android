package com.powerstrokelive.app.shared.ble

/**
 * Represents the current state of the BLE connection to the OBD device
 */
sealed class BleConnectionState {
    /**
     * Not connected, no attempt in progress
     */
    data object Disconnected : BleConnectionState()

    /**
     * Attempting to connect to device
     */
    data object Connecting : BleConnectionState()

    /**
     * Successfully connected and ready to communicate
     */
    data class Connected(val deviceName: String, val deviceAddress: String) : BleConnectionState()

    /**
     * Connection failed or lost
     */
    data class Error(val message: String, val throwable: Throwable? = null) : BleConnectionState()

    /**
     * Scanning for available OBD devices
     */
    data object Scanning : BleConnectionState()
}

/**
 * Result of a BLE device scan
 */
data class BleDevice(
    val name: String?,
    val address: String,
    val rssi: Int,
    val isKnownObd: Boolean = false
) {
    /**
     * Display name for the device (address if name is null)
     */
    val displayName: String
        get() = name ?: address

    companion object {
        /**
         * Known OBD adapter prefixes for filtering
         */
        private val KNOWN_OBD_PREFIXES = listOf(
            "OBDLink",
            "Veepeak",
            "OBDII",
            "ELM327",
            "OBD2"
        )

        /**
         * Check if a device name suggests it's an OBD adapter
         */
        fun isLikelyObd(name: String?): Boolean {
            if (name == null) return false
            return KNOWN_OBD_PREFIXES.any { prefix ->
                name.contains(prefix, ignoreCase = true)
            }
        }
    }
}
