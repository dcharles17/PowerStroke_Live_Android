package com.powerstrokelive.app.ble

import android.annotation.SuppressLint
import android.bluetooth.BluetoothAdapter
import android.bluetooth.BluetoothDevice
import android.bluetooth.BluetoothGatt
import android.bluetooth.BluetoothGattCallback
import android.bluetooth.BluetoothGattCharacteristic
import android.bluetooth.BluetoothGattDescriptor
import android.bluetooth.BluetoothManager
import android.bluetooth.BluetoothProfile
import android.bluetooth.le.ScanCallback
import android.bluetooth.le.ScanFilter
import android.bluetooth.le.ScanResult
import android.bluetooth.le.ScanSettings
import android.content.Context
import android.os.Build
import android.util.Log
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.ble.BleConstants
import com.powerstrokelive.app.shared.ble.BleDevice
import com.powerstrokelive.app.shared.ble.BleManager
import com.powerstrokelive.app.shared.ble.ElmConnectionState
import com.powerstrokelive.app.shared.ble.ElmInitializer
import com.powerstrokelive.app.shared.ble.ElmInitReport
import com.powerstrokelive.app.shared.ble.ElmInitStepResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.suspendCancellableCoroutine
import kotlinx.coroutines.withTimeout
import kotlin.coroutines.resume

/**
 * Android implementation of BLE Manager for OBD device communication
 *
 * IMPORTANT: This class requires the following permissions:
 * - BLUETOOTH_SCAN (Android 12+)
 * - BLUETOOTH_CONNECT (Android 12+)
 * - ACCESS_FINE_LOCATION (for BLE scanning)
 */
class BleManagerAndroid(
    private val context: Context
) : BleManager {

    companion object {
        private const val TAG = "Dillon"
    }

    private val bluetoothManager = context.getSystemService(Context.BLUETOOTH_SERVICE) as BluetoothManager
    private val bluetoothAdapter: BluetoothAdapter? = bluetoothManager.adapter

    // Connection state
    private val _connectionState = MutableStateFlow<BleConnectionState>(BleConnectionState.Disconnected)
    override val connectionState: StateFlow<BleConnectionState> = _connectionState.asStateFlow()

    // ELM adapter initialization state
    private val _elmState = MutableStateFlow<ElmConnectionState>(ElmConnectionState.Disconnected)
    override val elmState: StateFlow<ElmConnectionState> = _elmState.asStateFlow()

    // GATT connection
    private var bluetoothGatt: BluetoothGatt? = null
    private var connectedDeviceAddress: String? = null

    // Scan results flow
    private val scanResultsFlow = MutableSharedFlow<BleDevice>(
        extraBufferCapacity = 10,
        onBufferOverflow = BufferOverflow.DROP_OLDEST
    )

    // Response buffer for incoming data
    private val responseBuffer = StringBuilder()
    private var pendingResponse: ((Result<String>) -> Unit)? = null
    private var lastByteReceivedTime: Long = 0L
    private var silenceWindowJob: Job? = null

    // Coroutine scope for background operations
    private val scope = CoroutineScope(Dispatchers.IO + Job())

    /**
     * Scan for BLE devices
     */
    @SuppressLint("MissingPermission")
    override fun startScan(timeoutMs: Long): Flow<BleDevice> {
        Log.d(TAG, "startScan() called with timeout: ${timeoutMs}ms")

        // Check if Bluetooth adapter exists
        if (bluetoothAdapter == null) {
            Log.e(TAG, "Bluetooth adapter is NULL")
            _connectionState.value = BleConnectionState.Error("Bluetooth adapter not found")
            return scanResultsFlow
        }

        // Check if Bluetooth is enabled
        if (!bluetoothAdapter.isEnabled) {
            Log.e(TAG, "Bluetooth is DISABLED - user needs to turn it on")
            _connectionState.value = BleConnectionState.Error("Bluetooth is disabled - please enable it in Settings")
            return scanResultsFlow
        }

        Log.d(TAG, "Bluetooth adapter is available and enabled")

        _connectionState.value = BleConnectionState.Scanning
        Log.d(TAG, "Connection state set to Scanning")

        val scanner = bluetoothAdapter.bluetoothLeScanner
        if (scanner == null) {
            Log.e(TAG, "BLE scanner is NULL - this device may not support BLE")
            _connectionState.value = BleConnectionState.Error("BLE scanner not available - device may not support BLE")
            return scanResultsFlow
        }

        Log.d(TAG, "BLE scanner obtained successfully")

        val scanSettings = ScanSettings.Builder()
            .setScanMode(ScanSettings.SCAN_MODE_LOW_LATENCY)
            .build()

        // Filter for known OBD service UUIDs (optional - may filter out some devices)
        val scanFilters = listOf<ScanFilter>()

        Log.d(TAG, "Starting BLE scan with ${scanFilters.size} filters and LOW_LATENCY mode")

        try {
            scanner.startScan(scanFilters, scanSettings, scanCallback)
            Log.d(TAG, "BLE scan started successfully")
        } catch (e: SecurityException) {
            Log.e(TAG, "SecurityException when starting scan - missing permissions?", e)
            _connectionState.value = BleConnectionState.Error("Permission denied - grant Bluetooth and Location permissions")
            return scanResultsFlow
        } catch (e: Exception) {
            Log.e(TAG, "Exception when starting scan", e)
            _connectionState.value = BleConnectionState.Error("Failed to start scan: ${e.message}")
            return scanResultsFlow
        }

        // Auto-stop scan after timeout
        scope.launch {
            Log.d(TAG, "Scan timeout scheduled for ${timeoutMs}ms")
            delay(timeoutMs)
            Log.d(TAG, "Scan timeout reached, stopping scan")
            stopScan()
        }

        return scanResultsFlow
    }

    /**
     * Stop active BLE scan
     */
    @SuppressLint("MissingPermission")
    override fun stopScan() {
        try {
            bluetoothAdapter?.bluetoothLeScanner?.stopScan(scanCallback)
            if (_connectionState.value is BleConnectionState.Scanning) {
                _connectionState.value = BleConnectionState.Disconnected
            }
            Log.d(TAG, "BLE scan stopped")
        } catch (e: Exception) {
            Log.e(TAG, "Error stopping scan", e)
        }
    }

    /**
     * Scan callback for discovered devices
     */
    private val scanCallback = object : ScanCallback() {
        @SuppressLint("MissingPermission")
        override fun onScanResult(callbackType: Int, result: ScanResult) {
            Log.d(TAG, "=== onScanResult CALLED ===")

            val device = result.device
            val deviceName = device.name
            val deviceAddress = device.address
            val rssi = result.rssi

            Log.d(TAG, "Device found - Name: '$deviceName', Address: $deviceAddress, RSSI: $rssi dBm")

            // Check if this looks like an OBD device
            val isKnownObd = BleDevice.isLikelyObd(deviceName)
            Log.d(TAG, "Is known OBD device: $isKnownObd")

            val bleDevice = BleDevice(
                name = deviceName,
                address = deviceAddress,
                rssi = rssi,
                isKnownObd = isKnownObd
            )

            scope.launch {
                Log.d(TAG, "Emitting device to scanResultsFlow: $deviceAddress")
                scanResultsFlow.emit(bleDevice)
                Log.d(TAG, "Device emitted successfully")
            }

            Log.d(TAG, "Found device: $deviceName ($deviceAddress) RSSI: $rssi")
        }

        override fun onScanFailed(errorCode: Int) {
            val errorMessage = when (errorCode) {
                SCAN_FAILED_ALREADY_STARTED -> "Scan already started"
                SCAN_FAILED_APPLICATION_REGISTRATION_FAILED -> "App registration failed - check permissions"
                SCAN_FAILED_FEATURE_UNSUPPORTED -> "BLE scan not supported on this device"
                SCAN_FAILED_INTERNAL_ERROR -> "Internal Android error"
                else -> "Unknown error ($errorCode)"
            }
            Log.e(TAG, "=== BLE SCAN FAILED === Error code: $errorCode")
            Log.e(TAG, "Error: $errorMessage")
            _connectionState.value = BleConnectionState.Error("Scan failed: $errorMessage")
        }
    }

    /**
     * Connect to a BLE device
     */
    @SuppressLint("MissingPermission")
    override suspend fun connect(deviceAddress: String): Result<Unit> {
        if (bluetoothAdapter == null || !bluetoothAdapter.isEnabled) {
            return Result.failure(Exception("Bluetooth not available"))
        }

        // Disconnect from current device if any
        if (bluetoothGatt != null) {
            disconnect()
        }

        _connectionState.value = BleConnectionState.Connecting

        return try {
            val device = bluetoothAdapter.getRemoteDevice(deviceAddress)

            withTimeout(BleConstants.CONNECTION_TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    bluetoothGatt = device.connectGatt(
                        context,
                        false, // autoConnect = false for faster connection
                        object : BluetoothGattCallback() {
                            override fun onConnectionStateChange(
                                gatt: BluetoothGatt,
                                status: Int,
                                newState: Int
                            ) {
                                when (newState) {
                                    BluetoothProfile.STATE_CONNECTED -> {
                                        Log.d(TAG, "Connected to GATT server")
                                        connectedDeviceAddress = deviceAddress

                                        // Discover services
                                        scope.launch {
                                            delay(600) // Wait for MTU negotiation
                                            gatt.discoverServices()
                                        }
                                    }
                                    BluetoothProfile.STATE_DISCONNECTED -> {
                                        Log.d(TAG, "Disconnected from GATT server")
                                        _connectionState.value = BleConnectionState.Disconnected
                                        connectedDeviceAddress = null

                                        if (!continuation.isCompleted) {
                                            continuation.resume(Result.failure(Exception("Connection failed")))
                                        }
                                    }
                                }
                            }

                            override fun onServicesDiscovered(gatt: BluetoothGatt, status: Int) {
                                if (status == BluetoothGatt.GATT_SUCCESS) {
                                    Log.d(TAG, "Services discovered")

                                    // Enable notifications on the notify characteristic
                                    val service = gatt.getService(BleConstants.OBD_SERVICE_UUID)
                                    if (service != null) {
                                        val notifyChar = service.getCharacteristic(
                                            BleConstants.OBD_NOTIFY_CHARACTERISTIC_UUID
                                        )
                                        if (notifyChar != null) {
                                            gatt.setCharacteristicNotification(notifyChar, true)

                                            // Enable notifications on the remote device
                                            val descriptor = notifyChar.getDescriptor(
                                                BleConstants.CLIENT_CHARACTERISTIC_CONFIG
                                            )
                                            if (descriptor != null) {
                                                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                                    gatt.writeDescriptor(
                                                        descriptor,
                                                        BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                                    )
                                                } else {
                                                    @Suppress("DEPRECATION")
                                                    descriptor.value = BluetoothGattDescriptor.ENABLE_NOTIFICATION_VALUE
                                                    @Suppress("DEPRECATION")
                                                    gatt.writeDescriptor(descriptor)
                                                }
                                            }
                                        }

                                        val deviceName = gatt.device.name ?: "Unknown"
                                        _connectionState.value = BleConnectionState.Connected(
                                            deviceName = deviceName,
                                            deviceAddress = deviceAddress
                                        )
                                        _elmState.value = ElmConnectionState.BleConnected

                                        if (!continuation.isCompleted) {
                                            continuation.resume(Result.success(Unit))
                                        }
                                    } else {
                                        Log.e(TAG, "OBD service not found")
                                        _connectionState.value = BleConnectionState.Error("OBD service not found")

                                        if (!continuation.isCompleted) {
                                            continuation.resume(Result.failure(Exception("OBD service not found")))
                                        }
                                    }
                                } else {
                                    Log.e(TAG, "Service discovery failed: $status")
                                    _connectionState.value = BleConnectionState.Error("Service discovery failed")

                                    if (!continuation.isCompleted) {
                                        continuation.resume(Result.failure(Exception("Service discovery failed")))
                                    }
                                }
                            }

                            @Deprecated("Deprecated in Java")
                            override fun onCharacteristicChanged(
                                gatt: BluetoothGatt,
                                characteristic: BluetoothGattCharacteristic
                            ) {
                                // Handle incoming data (responses from OBD device)
                                if (Build.VERSION.SDK_INT < Build.VERSION_CODES.TIRAMISU) {
                                    @Suppress("DEPRECATION")
                                    val data = characteristic.value
                                    handleIncomingData(data)
                                }
                            }

                            override fun onCharacteristicChanged(
                                gatt: BluetoothGatt,
                                characteristic: BluetoothGattCharacteristic,
                                value: ByteArray
                            ) {
                                // Handle incoming data (Android 13+)
                                handleIncomingData(value)
                            }
                        }
                    )
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Connection error", e)
            _connectionState.value = BleConnectionState.Error(e.message ?: "Connection failed", e)
            Result.failure(e)
        }
    }

    /**
     * Disconnect from current device
     */
    @SuppressLint("MissingPermission")
    override suspend fun disconnect() {
        try {
            bluetoothGatt?.disconnect()
            bluetoothGatt?.close()
            bluetoothGatt = null
            connectedDeviceAddress = null
            _connectionState.value = BleConnectionState.Disconnected
            _elmState.value = ElmConnectionState.Disconnected
            Log.d(TAG, "Disconnected")
        } catch (e: Exception) {
            Log.e(TAG, "Error disconnecting", e)
        }
    }

    /**
     * Send a command to the OBD device
     */
    @SuppressLint("MissingPermission")
    override suspend fun sendCommand(command: String): Result<String> {
        val gatt = bluetoothGatt
        if (gatt == null) {
            return Result.failure(Exception("Not connected"))
        }

        val service = gatt.getService(BleConstants.OBD_SERVICE_UUID)
        if (service == null) {
            return Result.failure(Exception("OBD service not available"))
        }

        val writeChar = service.getCharacteristic(BleConstants.OBD_WRITE_CHARACTERISTIC_UUID)
        if (writeChar == null) {
            return Result.failure(Exception("Write characteristic not available"))
        }

        return try {
            withTimeout(BleConstants.RESPONSE_TIMEOUT_MS) {
                suspendCancellableCoroutine { continuation ->
                    // Clear response buffer
                    responseBuffer.clear()

                    // Set up response handler
                    pendingResponse = { result ->
                        if (!continuation.isCompleted) {
                            continuation.resume(result)
                        }
                    }

                    // Format command (add carriage return if not present)
                    val formattedCommand = if (command.endsWith("\r")) command else "$command\r"
                    val commandBytes = formattedCommand.toByteArray(Charsets.US_ASCII)

                    // Write command
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        val result = gatt.writeCharacteristic(
                            writeChar,
                            commandBytes,
                            BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                        )
                        if (result != BluetoothGatt.GATT_SUCCESS) {
                            pendingResponse?.invoke(Result.failure(Exception("Write failed")))
                            pendingResponse = null
                        }
                    } else {
                        @Suppress("DEPRECATION")
                        writeChar.value = commandBytes
                        @Suppress("DEPRECATION")
                        val success = gatt.writeCharacteristic(writeChar)
                        if (!success) {
                            pendingResponse?.invoke(Result.failure(Exception("Write failed")))
                            pendingResponse = null
                        }
                    }

                    Log.d(TAG, "Sent command: $command")
                }
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error/timeout sending command: $command", e)
            // Perform timeout recovery
            recoverFromTimeout()
            Result.failure(e)
        }
    }

    /**
     * Handle incoming data from OBD device.
     *
     * Response completion is detected via:
     * 1. '>' prompt (standard ELM behavior)
     * 2. Silence window (no bytes for SILENCE_WINDOW_MS)
     * 3. Error response patterns
     */
    private fun handleIncomingData(data: ByteArray) {
        val response = String(data, Charsets.US_ASCII)
        Log.d(TAG, "Received: $response")

        // Update last byte received time for silence window detection
        lastByteReceivedTime = System.currentTimeMillis()

        // Append response (BLE may split responses mid-transmission)
        if (responseBuffer.isNotEmpty() && !responseBuffer.endsWith(" ") && !response.startsWith(" ") && !response.startsWith("\n") && !response.startsWith("\r")) {
            responseBuffer.append(" ")
        }
        responseBuffer.append(response)

        // Check if response is complete (ends with '>' prompt)
        if (responseBuffer.contains(">")) {
            completeResponse("prompt")
            return
        }

        // Check for error responses that indicate completion
        val errorPatterns = listOf("NO DATA", "UNABLE TO CONNECT", "CAN ERROR", "STOPPED", "?")
        for (pattern in errorPatterns) {
            if (responseBuffer.contains(pattern, ignoreCase = true)) {
                completeResponse("error:$pattern")
                return
            }
        }

        // Start/restart silence window timer
        silenceWindowJob?.cancel()
        silenceWindowJob = scope.launch {
            delay(BleConstants.SILENCE_WINDOW_MS)

            // Check if still no new data after silence window
            val timeSinceLastByte = System.currentTimeMillis() - lastByteReceivedTime
            if (timeSinceLastByte >= BleConstants.SILENCE_WINDOW_MS && responseBuffer.isNotEmpty()) {
                Log.d(TAG, "Silence window triggered after ${timeSinceLastByte}ms")
                completeResponse("silence")
            }
        }
    }

    /**
     * Complete the current response and notify the pending handler.
     */
    private fun completeResponse(trigger: String) {
        silenceWindowJob?.cancel()
        silenceWindowJob = null

        val completeResponse = responseBuffer.toString()
            .replace(">", "")
            .trim()

        responseBuffer.clear()

        Log.d(TAG, "Response complete (trigger: $trigger): $completeResponse")

        // Invoke pending response handler
        pendingResponse?.invoke(Result.success(completeResponse))
        pendingResponse = null
    }

    /**
     * Recover from a command timeout.
     *
     * This clears internal state and sends a soft resync to ensure
     * the adapter is ready for the next command.
     */
    @SuppressLint("MissingPermission")
    private suspend fun recoverFromTimeout() {
        Log.d(TAG, "Recovering from timeout...")

        // Cancel any pending operations
        silenceWindowJob?.cancel()
        silenceWindowJob = null
        pendingResponse = null
        responseBuffer.clear()

        // Small delay before resync
        delay(50)

        // Send soft resync (carriage return) to clear adapter state
        val gatt = bluetoothGatt ?: return
        val service = gatt.getService(BleConstants.OBD_SERVICE_UUID) ?: return
        val writeChar = service.getCharacteristic(BleConstants.OBD_WRITE_CHARACTERISTIC_UUID) ?: return

        try {
            val resyncBytes = "\r".toByteArray(Charsets.US_ASCII)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                gatt.writeCharacteristic(
                    writeChar,
                    resyncBytes,
                    BluetoothGattCharacteristic.WRITE_TYPE_DEFAULT
                )
            } else {
                @Suppress("DEPRECATION")
                writeChar.value = resyncBytes
                @Suppress("DEPRECATION")
                gatt.writeCharacteristic(writeChar)
            }

            // Wait for any garbage response to clear
            delay(BleConstants.SILENCE_WINDOW_MS)

            // Clear any accumulated garbage
            responseBuffer.clear()
            Log.d(TAG, "Timeout recovery complete")

        } catch (e: Exception) {
            Log.e(TAG, "Error during timeout recovery", e)
        }
    }

    override fun isConnected(): Boolean {
        return _connectionState.value is BleConnectionState.Connected
    }

    override fun getConnectedDeviceAddress(): String? {
        return connectedDeviceAddress
    }

    /**
     * Initialize the ELM adapter with the standard AT command sequence.
     * Returns detailed report for debugging and support.
     */
    override suspend fun initializeElm(): Result<ElmInitReport> {
        if (!isConnected()) {
            return Result.failure(Exception("Not connected to device"))
        }

        val initStartTime = System.currentTimeMillis()
        val stepResults = mutableListOf<ElmInitStepResult>()
        var failedStep: String? = null
        var failureReason: String? = null

        _elmState.value = ElmConnectionState.InitializingElm
        Log.d(TAG, "Starting ELM initialization sequence...")

        // Run main init sequence
        for (step in ElmInitializer.INIT_SEQUENCE) {
            Log.d(TAG, "Init step: ${step.command} - ${step.description}")
            val stepStartTime = System.currentTimeMillis()

            try {
                val result = withTimeout(step.timeoutMs) {
                    sendCommand(step.command)
                }

                val stepDuration = System.currentTimeMillis() - stepStartTime

                if (result.isFailure) {
                    val error = result.exceptionOrNull()?.message ?: "Unknown error"
                    Log.e(TAG, "Init step ${step.command} failed: $error")

                    stepResults.add(ElmInitStepResult.failure(
                        cmd = step.command,
                        ms = stepDuration,
                        raw = "",
                        note = error
                    ))

                    if (step.required) {
                        failedStep = step.command
                        failureReason = error
                        _elmState.value = ElmConnectionState.InitFailed(
                            step = step.command,
                            error = error
                        )
                        return buildFailedReport(stepResults, initStartTime, failedStep, failureReason)
                    }
                    continue
                }

                val response = result.getOrDefault("")
                Log.d(TAG, "Init step ${step.command} response: $response")

                val isValid = ElmInitializer.validateResponse(step, response)
                if (!isValid) {
                    Log.w(TAG, "Init step ${step.command} unexpected response: $response")

                    if (step.required) {
                        stepResults.add(ElmInitStepResult.failure(
                            cmd = step.command,
                            ms = stepDuration,
                            raw = response,
                            note = "unexpected response"
                        ))
                        failedStep = step.command
                        failureReason = "Unexpected response: $response"
                        _elmState.value = ElmConnectionState.InitFailed(
                            step = step.command,
                            error = failureReason!!
                        )
                        return buildFailedReport(stepResults, initStartTime, failedStep, failureReason)
                    }
                }

                stepResults.add(ElmInitStepResult.success(
                    cmd = step.command,
                    ms = stepDuration,
                    raw = response
                ))

                delay(step.delayAfterMs)

            } catch (e: Exception) {
                val stepDuration = System.currentTimeMillis() - stepStartTime
                Log.e(TAG, "Init step ${step.command} exception", e)

                stepResults.add(ElmInitStepResult.timeout(
                    cmd = step.command,
                    ms = stepDuration
                ))

                if (step.required) {
                    failedStep = step.command
                    failureReason = e.message ?: "Timeout"
                    _elmState.value = ElmConnectionState.InitFailed(
                        step = step.command,
                        error = failureReason!!
                    )
                    return buildFailedReport(stepResults, initStartTime, failedStep, failureReason)
                }
            }
        }

        // Verify protocol detection and apply fallback if needed
        val protocolResult = verifyAndFixProtocol()
        if (protocolResult.isFailure) {
            Log.w(TAG, "Protocol verification failed, but continuing: ${protocolResult.exceptionOrNull()?.message}")
        }

        // Run diagnostic commands to gather adapter info
        val diagnostics = runDiagnosticCommands(stepResults)

        val totalDuration = System.currentTimeMillis() - initStartTime

        val report = ElmInitReport(
            adapterName = diagnostics["ATI"],
            protocol = diagnostics["ATDP"],
            protocolNumber = diagnostics["ATDPN"],
            voltage = diagnostics["ATRV"],
            steps = stepResults,
            totalDurationMs = totalDuration,
            success = true
        )

        Log.d(TAG, "ELM initialization complete")
        Log.d(TAG, report.toLogString())
        _elmState.value = ElmConnectionState.Ready
        return Result.success(report)
    }

    /**
     * Run diagnostic commands after successful init.
     */
    private suspend fun runDiagnosticCommands(
        stepResults: MutableList<ElmInitStepResult>
    ): Map<String, String> {
        val diagnostics = mutableMapOf<String, String>()

        for (step in ElmInitializer.DIAGNOSTIC_COMMANDS) {
            val stepStartTime = System.currentTimeMillis()
            try {
                val result = withTimeout(step.timeoutMs) {
                    sendCommand(step.command)
                }
                val stepDuration = System.currentTimeMillis() - stepStartTime
                val response = result.getOrDefault("")

                stepResults.add(ElmInitStepResult.success(
                    cmd = step.command,
                    ms = stepDuration,
                    raw = response
                ))

                diagnostics[step.command] = response.trim()
                delay(step.delayAfterMs)

            } catch (e: Exception) {
                val stepDuration = System.currentTimeMillis() - stepStartTime
                stepResults.add(ElmInitStepResult.failure(
                    cmd = step.command,
                    ms = stepDuration,
                    raw = "",
                    note = e.message ?: "error"
                ))
            }
        }

        return diagnostics
    }

    /**
     * Build a failed init report.
     */
    private fun buildFailedReport(
        steps: List<ElmInitStepResult>,
        startTime: Long,
        failedStep: String?,
        failureReason: String?
    ): Result<ElmInitReport> {
        val report = ElmInitReport(
            adapterName = null,
            protocol = null,
            protocolNumber = null,
            voltage = null,
            steps = steps,
            totalDurationMs = System.currentTimeMillis() - startTime,
            success = false,
            failedStep = failedStep,
            failureReason = failureReason
        )
        Log.e(TAG, report.toLogString())
        return Result.failure(Exception("Init failed at $failedStep: $failureReason"))
    }

    /**
     * Verify protocol detection succeeded and fall back to ATSP6 if needed.
     */
    private suspend fun verifyAndFixProtocol(): Result<Unit> {
        try {
            // Check current protocol
            val checkStep = ElmInitializer.PROTOCOL_CHECK
            val checkResult = withTimeout(checkStep.timeoutMs) {
                sendCommand(checkStep.command)
            }

            val protocol = checkResult.getOrDefault("")
            Log.d(TAG, "Current protocol: $protocol")

            // Check if protocol detection failed
            if (protocol.contains("NO DATA", ignoreCase = true) ||
                protocol.contains("UNABLE", ignoreCase = true) ||
                protocol.contains("?") ||
                protocol.isBlank()
            ) {
                Log.w(TAG, "Auto protocol failed, forcing CAN 11-bit 500k...")

                // Fall back to ATSP6 (ISO 15765-4 CAN 11-bit 500kbps)
                val fallbackStep = ElmInitializer.PROTOCOL_FALLBACK
                val fallbackResult = withTimeout(fallbackStep.timeoutMs) {
                    sendCommand(fallbackStep.command)
                }

                if (fallbackResult.isFailure) {
                    return Result.failure(Exception("Protocol fallback failed"))
                }

                Log.d(TAG, "Protocol fallback applied: ${fallbackResult.getOrDefault("")}")
                delay(BleConstants.ELM_COMMAND_DELAY_MS)
            }

            return Result.success(Unit)
        } catch (e: Exception) {
            Log.e(TAG, "Protocol verification error", e)
            return Result.failure(e)
        }
    }

    /**
     * Set Ford PCM module context for Mode 22 enhanced PIDs.
     */
    override suspend fun setFordPcmContext(): Result<Unit> {
        if (!isConnected()) {
            return Result.failure(Exception("Not connected to device"))
        }

        _elmState.value = ElmConnectionState.SettingModuleContext
        Log.d(TAG, "Setting Ford PCM context...")

        for (step in ElmInitializer.FORD_PCM_CONTEXT) {
            Log.d(TAG, "PCM context: ${step.command} - ${step.description}")

            try {
                val result = withTimeout(step.timeoutMs) {
                    sendCommand(step.command)
                }

                if (result.isFailure) {
                    val error = result.exceptionOrNull()?.message ?: "Unknown error"
                    Log.e(TAG, "PCM context ${step.command} failed: $error")
                    _elmState.value = ElmConnectionState.InitFailed(
                        step = step.command,
                        error = error
                    )
                    return Result.failure(Exception("PCM context failed at ${step.command}: $error"))
                }

                val response = result.getOrDefault("")
                Log.d(TAG, "PCM context ${step.command} response: $response")

                delay(step.delayAfterMs)

            } catch (e: Exception) {
                Log.e(TAG, "PCM context ${step.command} exception", e)
                _elmState.value = ElmConnectionState.InitFailed(
                    step = step.command,
                    error = e.message ?: "Timeout"
                )
                return Result.failure(e)
            }
        }

        Log.d(TAG, "Ford PCM context set successfully")
        _elmState.value = ElmConnectionState.Ready
        return Result.success(Unit)
    }

    /**
     * Clean up resources
     */
    @SuppressLint("MissingPermission")
    fun cleanup() {
        scope.launch {
            stopScan()
            disconnect()
        }
    }
}
