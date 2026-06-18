package com.powerstrokelive.app.shared.ble

/**
 * Represents the ELM adapter initialization state.
 *
 * This is separate from BleConnectionState which tracks the BLE GATT connection.
 * ElmConnectionState tracks whether the ELM327 adapter has been properly initialized
 * and is ready for OBD communication.
 *
 * State flow:
 * Disconnected -> BleConnected -> InitializingElm -> (Ready | InitFailed)
 *                                                  -> SettingModuleContext -> Ready
 */
sealed class ElmConnectionState {
    /**
     * No BLE connection established
     */
    data object Disconnected : ElmConnectionState()

    /**
     * BLE GATT connected, but ELM adapter not yet initialized.
     * This is the state immediately after BluetoothGatt connection succeeds.
     */
    data object BleConnected : ElmConnectionState()

    /**
     * Currently running the ELM initialization sequence (ATZ, ATE0, etc.)
     */
    data object InitializingElm : ElmConnectionState()

    /**
     * ELM initialization failed at a specific step
     */
    data class InitFailed(
        val step: String,
        val error: String,
        val canRetry: Boolean = true
    ) : ElmConnectionState()

    /**
     * Setting Ford PCM module context (ATSH7E0, ATCRA7E8)
     */
    data object SettingModuleContext : ElmConnectionState()

    /**
     * ELM adapter fully initialized and ready for OBD polling
     */
    data object Ready : ElmConnectionState()

    /**
     * Check if the adapter is ready for OBD commands
     */
    val isReady: Boolean
        get() = this is Ready

    /**
     * Check if initialization is in progress
     */
    val isInitializing: Boolean
        get() = this is InitializingElm || this is SettingModuleContext
}
