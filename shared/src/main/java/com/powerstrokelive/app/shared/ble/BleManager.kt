package com.powerstrokelive.app.shared.ble

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow

/**
 * Interface for managing BLE connections to OBD devices
 */
interface BleManager {
    /**
     * Current BLE connection state
     */
    val connectionState: StateFlow<BleConnectionState>

    /**
     * Current ELM adapter initialization state.
     * Tracks whether the adapter has been properly initialized for OBD communication.
     */
    val elmState: StateFlow<ElmConnectionState>

    /**
     * Scan for available BLE devices
     * @param timeoutMs Maximum scan duration in milliseconds
     * @return Flow of discovered devices
     */
    fun startScan(timeoutMs: Long = BleConstants.SCAN_TIMEOUT_MS): Flow<BleDevice>

    /**
     * Stop active scan
     */
    fun stopScan()

    /**
     * Connect to a specific BLE device
     * @param deviceAddress MAC address of the device
     */
    suspend fun connect(deviceAddress: String): Result<Unit>

    /**
     * Disconnect from current device
     */
    suspend fun disconnect()

    /**
     * Send a command to the connected OBD device
     * @param command Command string to send (e.g., "01 05")
     * @return Response from the device
     */
    suspend fun sendCommand(command: String): Result<String>

    /**
     * Check if currently connected to a device
     */
    fun isConnected(): Boolean

    /**
     * Get the address of the currently connected device
     */
    fun getConnectedDeviceAddress(): String?

    /**
     * Initialize the ELM adapter with the standard AT command sequence.
     * This must be called after BLE connection is established, before any OBD polling.
     *
     * Runs: ATZ, ATE0, ATL0, ATS0, ATH1, ATCAF0, ATAL, ATSP0, ATAT1, ATST0A
     * Then collects diagnostics: ATI, ATDP, ATDPN, ATRV
     *
     * @return ElmInitReport with detailed results for each step, adapter info, and diagnostics
     */
    suspend fun initializeElm(): Result<ElmInitReport>

    /**
     * Set Ford PCM module context for Mode 22 enhanced PIDs.
     * Call this after initializeElm() to enable Ford-specific diagnostic reads.
     *
     * Runs: ATSH7E0 (set TX header), ATCRA7E8 (set RX filter)
     *
     * @return Success if context was set, Failure otherwise
     */
    suspend fun setFordPcmContext(): Result<Unit>
}

/**
 * Factory for creating BleManager instances
 * Implementation will be platform-specific (Android)
 */
interface BleManagerFactory {
    fun create(): BleManager
}
