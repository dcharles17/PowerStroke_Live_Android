package com.powerstrokelive.app.service

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.app.Service
import android.content.Context
import android.content.Intent
import android.os.Binder
import android.os.Build
import android.os.IBinder
import android.util.Log
import androidx.core.app.NotificationCompat
import com.powerstrokelive.app.MainActivity
import com.powerstrokelive.app.R
import com.powerstrokelive.app.alerts.AlertNotificationManager
import com.powerstrokelive.app.ble.BleManagerAndroid
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.UnitSystem
import com.powerstrokelive.app.shared.sensor.SensorStore
import com.powerstrokelive.app.shared.pid.PidDecoder
import com.powerstrokelive.app.shared.preferences.PreferencesRepository
import com.powerstrokelive.app.shared.trip.TripLoggingRepository
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import com.powerstrokelive.app.shared.layout.LayoutRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

/**
 * Foreground service that maintains BLE connection and polls OBD sensors
 *
 * This service runs in the foreground to keep the BLE connection alive
 * and continuously poll the OBD device for sensor readings.
 */
class ObdService : Service() {

    companion object {
        private const val TAG = "Dillon"
        private const val NOTIFICATION_ID = 1001
        private const val CHANNEL_ID = "obd_service_channel"
        private const val CHANNEL_NAME = "OBD Connection"

        fun startService(context: Context, deviceAddress: String? = null) {
            val intent = Intent(context, ObdService::class.java).apply {
                deviceAddress?.let { putExtra("device_address", it) }
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                context.startForegroundService(intent)
            } else {
                context.startService(intent)
            }
        }

        fun stopService(context: Context) {
            val intent = Intent(context, ObdService::class.java)
            context.stopService(intent)
        }
    }

    private val binder = LocalBinder()
    private lateinit var bleManager: BleManagerAndroid
    private lateinit var sensorStore: SensorStore
    private lateinit var preferencesRepository: PreferencesRepository
    private lateinit var alertNotificationManager: AlertNotificationManager
    private lateinit var tripLoggingRepository: TripLoggingRepository
    private lateinit var vehicleProfileRepository: VehicleProfileRepository
    private lateinit var layoutRepository: LayoutRepository

    private val serviceScope = CoroutineScope(Dispatchers.IO + Job())
    private var pollingJob: Job? = null
    private var snapshotJob: Job? = null  // For capturing trip snapshots every 3 seconds
    private var reconnectJob: Job? = null

    // Auto-reconnect settings
    private var lastConnectedDeviceAddress: String? = null
    private var reconnectAttempts = 0
    private val maxReconnectAttempts = 5
    private val baseReconnectDelayMs = 2000L  // Start with 2 seconds

    // === FAST SENSORS: Polled every cycle (dynamic values that change rapidly) ===
    private val fastSensors = listOf(
        SensorId.BOOST,                 // Changes instantly with throttle
        SensorId.EGT_POST_TURBO,        // EGT changes rapidly under load
        SensorId.EGR_COOLER_INLET,      // EGRCIT F480 - testing
        SensorId.EGR_COOLER_INLET_055E, // EGRCIT 055E thermistor - testing
    )

    // === NORMAL SENSORS: Polled every 3rd cycle (change slowly) ===
    private val normalSensors = listOf(
        SensorId.OIL_TEMP,              // Engine health - changes slowly
        SensorId.COOLANT_TEMP,          // Engine health - changes slowly
        SensorId.TRANS_TEMP,            // Transmission health - changes slowly
        SensorId.INTAKE_AIR_TEMP_1,     // Performance
        SensorId.FUEL_RAIL_PRESSURE,    // Fuel system health
        SensorId.DPF_REGEN_STATUS,      // Active regen detection
    )

    // === SLOW SENSORS: Polled every 10th cycle (rarely change) ===
    private val slowSensors = listOf(
        SensorId.DPF_SOOT_LEVEL,        // Regen needed indicator
        SensorId.DPF_DISTANCE_SINCE_REGEN,
        SensorId.DEF_LEVEL,             // DEF tank level
        SensorId.EXHAUST_BACK_PRESSURE, // Exhaust restriction
        SensorId.AMBIENT_AIR_TEMP       // Reference temp
    )

    // Polling timing
    private val FAST_DELAY_MS = 100L    // 100ms between fast sensor requests
    private val NORMAL_CYCLE_INTERVAL = 3  // Poll normal sensors every 3rd cycle
    private val SLOW_CYCLE_INTERVAL = 10   // Poll slow sensors every 10th cycle
    private var pollCycleCount = 0

    /**
     * Local binder for binding to this service
     */
    inner class LocalBinder : Binder() {
        fun getService(): ObdService = this@ObdService
    }

    override fun onCreate() {
        super.onCreate()
        Log.d(TAG, "Service created")

        // Initialize repositories
        preferencesRepository = PreferencesRepository(applicationContext)
        tripLoggingRepository = TripLoggingRepository(applicationContext)
        vehicleProfileRepository = VehicleProfileRepository(applicationContext)
        layoutRepository = LayoutRepository(applicationContext, vehicleProfileRepository)

        // Initialize BLE manager and sensor store
        bleManager = BleManagerAndroid(applicationContext)
        sensorStore = SensorStore(UnitSystem.IMPERIAL) // TODO: Get from user preferences

        // Initialize alert notification manager
        alertNotificationManager = AlertNotificationManager(applicationContext, preferencesRepository)

        // Create notification channel
        createNotificationChannel()

        // Start as foreground service
        startForeground(NOTIFICATION_ID, createNotification("Starting..."))
    }

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        Log.d(TAG, "Service started")

        val deviceAddress = intent?.getStringExtra("device_address")
        if (deviceAddress != null) {
            connectToDevice(deviceAddress)
        }

        // Observe connection state and update notification
        serviceScope.launch {
            bleManager.connectionState.collect { state ->
                updateNotification(state)

                when (state) {
                    is BleConnectionState.Connected -> {
                        // Store device address for auto-reconnect
                        lastConnectedDeviceAddress = state.deviceAddress
                        reconnectAttempts = 0  // Reset retry counter on successful connect
                        cancelReconnect()

                        // Initialize ELM adapter before polling
                        serviceScope.launch {
                            Log.d(TAG, "Initializing ELM adapter...")
                            val initResult = bleManager.initializeElm()

                            if (initResult.isSuccess) {
                                val report = initResult.getOrNull()
                                Log.d(TAG, "ELM init successful: ${report?.adapterName ?: "unknown"}, protocol: ${report?.protocol ?: "unknown"}")
                                val pcmResult = bleManager.setFordPcmContext()

                                if (pcmResult.isSuccess) {
                                    Log.d(TAG, "Ford PCM context set, starting polling...")
                                    // Handle vehicle profile auto-detection (Pro feature)
                                    handleVehicleProfileDetection()
                                    startPolling()
                                    // Auto-start trip if Pro user and auto-start enabled
                                    handleTripAutoStart(state.deviceName)
                                } else {
                                    Log.e(TAG, "Failed to set Ford PCM context: ${pcmResult.exceptionOrNull()?.message}")
                                    // Still try polling - some PIDs may work without PCM context
                                    handleVehicleProfileDetection()
                                    startPolling()
                                    handleTripAutoStart(state.deviceName)
                                }
                            } else {
                                Log.e(TAG, "ELM initialization failed: ${initResult.exceptionOrNull()?.message}")
                                // TODO: Notify user of init failure
                                // For now, try polling anyway - legacy behavior
                                handleVehicleProfileDetection()
                                startPolling()
                                handleTripAutoStart(state.deviceName)
                            }
                        }
                    }
                    is BleConnectionState.Disconnected,
                    is BleConnectionState.Error -> {
                        stopPolling()
                        // End active trip on disconnect
                        handleTripEnd()

                        // Attempt auto-reconnect if we have a known device
                        if (lastConnectedDeviceAddress != null) {
                            scheduleReconnect()
                        }
                    }
                    else -> {
                        // Connecting or scanning, do nothing
                    }
                }
            }
        }

        return START_STICKY // Restart if killed by system
    }

    override fun onBind(intent: Intent?): IBinder {
        return binder
    }

    override fun onDestroy() {
        super.onDestroy()
        Log.d(TAG, "Service destroyed")

        cancelReconnect()
        stopPolling()
        bleManager.cleanup()
        serviceScope.launch {
            bleManager.disconnect()
        }
    }

    /**
     * Connect to a specific BLE device
     */
    private fun connectToDevice(deviceAddress: String) {
        lastConnectedDeviceAddress = deviceAddress
        serviceScope.launch {
            val result = bleManager.connect(deviceAddress)
            if (result.isFailure) {
                Log.e(TAG, "Failed to connect to device", result.exceptionOrNull())
            }
        }
    }

    /**
     * Schedule an auto-reconnect attempt with exponential backoff
     */
    private fun scheduleReconnect() {
        val deviceAddress = lastConnectedDeviceAddress ?: return

        if (reconnectAttempts >= maxReconnectAttempts) {
            Log.d(TAG, "Max reconnect attempts reached ($maxReconnectAttempts)")
            return
        }

        // Cancel any existing reconnect job
        cancelReconnect()

        // Calculate delay with exponential backoff (2s, 4s, 8s, 16s, 32s)
        val delayMs = baseReconnectDelayMs * (1L shl reconnectAttempts)
        reconnectAttempts++

        Log.d(TAG, "Scheduling reconnect attempt $reconnectAttempts in ${delayMs}ms")

        reconnectJob = serviceScope.launch {
            delay(delayMs)

            // Check if we're still disconnected before attempting
            if (bleManager.connectionState.value is BleConnectionState.Disconnected ||
                bleManager.connectionState.value is BleConnectionState.Error) {

                Log.d(TAG, "Attempting auto-reconnect to $deviceAddress")
                val result = bleManager.connect(deviceAddress)

                if (result.isFailure) {
                    Log.e(TAG, "Auto-reconnect failed", result.exceptionOrNull())
                    // Will trigger another scheduleReconnect via the state observer
                }
            }
        }
    }

    /**
     * Cancel pending reconnect attempt
     */
    private fun cancelReconnect() {
        reconnectJob?.cancel()
        reconnectJob = null
    }

    /**
     * Start polling sensors from the OBD device
     * Uses priority-based polling:
     * - FAST sensors (EGT, Boost): Every cycle (~200ms updates)
     * - NORMAL sensors (temps): Every 3rd cycle (~600ms updates)
     * - SLOW sensors (DEF, soot): Every 10th cycle (~2s updates)
     */
    private fun startPolling() {
        if (pollingJob?.isActive == true) {
            Log.d(TAG, "Polling already active")
            return
        }

        Log.d(TAG, "Starting priority-based sensor polling")
        pollCycleCount = 0

        pollingJob = serviceScope.launch {
            while (isActive && bleManager.isConnected()) {
                pollCycleCount++

                // === FAST SENSORS: Every cycle ===
                for (sensorId in fastSensors) {
                    if (!isActive) break
                    pollSensor(sensorId)
                    delay(FAST_DELAY_MS)
                }

                // === NORMAL SENSORS: Every Nth cycle ===
                if (pollCycleCount % NORMAL_CYCLE_INTERVAL == 0) {
                    for (sensorId in normalSensors) {
                        if (!isActive) break
                        pollSensor(sensorId)
                        delay(FAST_DELAY_MS)
                    }
                }

                // === SLOW SENSORS: Every Nth cycle ===
                if (pollCycleCount % SLOW_CYCLE_INTERVAL == 0) {
                    for (sensorId in slowSensors) {
                        if (!isActive) break
                        pollSensor(sensorId)
                        delay(FAST_DELAY_MS)
                    }
                }

                // Check for alerts after each polling cycle (Pro feature only)
                try {
                    val isProUser = preferencesRepository.isProUserFlow.first()
                    if (isProUser) {
                        val activeAlerts = sensorStore.getActiveAlerts()
                        if (activeAlerts.isNotEmpty()) {
                            alertNotificationManager.checkAndNotify(activeAlerts)

                            // Log alert events to active trip
                            logAlertsToTrip(activeAlerts)
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error checking alerts", e)
                }
            }
        }

        // Start snapshot capture job (every 10 seconds)
        startSnapshotCapture()
    }

    /**
     * Poll a single sensor and update the store
     */
    private suspend fun pollSensor(sensorId: SensorId) {
        try {
            val command = "${sensorId.mode.code} ${sensorId.pidCode}"
            val result = bleManager.sendCommand(command)

            if (result.isSuccess) {
                val response = result.getOrNull()
                if (response != null) {
                    val decodeResult = PidDecoder.decode(sensorId, response)
                    if (decodeResult.isSuccess) {
                        val (value, unit) = decodeResult.getOrThrow()
                        sensorStore.updateReading(sensorId, value, unit)
                        Log.d(TAG, "$sensorId: $value $unit")
                    } else {
                        Log.e(TAG, "Failed to decode $sensorId", decodeResult.exceptionOrNull())
                    }
                }
            } else {
                Log.e(TAG, "Failed to read $sensorId", result.exceptionOrNull())
            }
        } catch (e: Exception) {
            Log.e(TAG, "Error reading $sensorId", e)
        }
    }

    /**
     * Stop polling sensors
     */
    private fun stopPolling() {
        Log.d(TAG, "Stopping sensor polling")
        pollingJob?.cancel()
        pollingJob = null
        snapshotJob?.cancel()
        snapshotJob = null
    }

    /**
     * Start snapshot capture job (runs every 3 seconds for high resolution data)
     */
    private fun startSnapshotCapture() {
        if (snapshotJob?.isActive == true) {
            return
        }

        snapshotJob = serviceScope.launch {
            while (isActive && bleManager.isConnected()) {
                try {
                    // Check if there's an active trip
                    if (tripLoggingRepository.isTripActive.first()) {
                        val readings = sensorStore.readings.first()

                        // Only capture if we have actual sensor data (not empty map)
                        if (readings.isNotEmpty() && readings.values.any { it.value != null }) {
                            tripLoggingRepository.captureSnapshot(readings)
                            Log.d(TAG, "Trip snapshot captured (${readings.size} sensors)")
                        } else {
                            Log.w(TAG, "Skipping snapshot - no sensor data available yet")
                        }
                    }
                } catch (e: Exception) {
                    Log.e(TAG, "Error capturing trip snapshot", e)
                }

                // 3 second interval for high resolution data (catches boost spikes, EGT changes)
                delay(3000)
            }
        }
    }

    /**
     * Handle vehicle profile auto-detection on connection (Pro feature)
     *
     * If an active vehicle profile exists:
     * 1. Immediately restore last-known supported sensors for fast switching
     * 2. Re-scan in background to update the profile with current vehicle sensors
     */
    private fun handleVehicleProfileDetection() {
        serviceScope.launch {
            try {
                val isProUser = preferencesRepository.isProUserFlow.first()
                if (!isProUser) return@launch

                val activeVehicle = vehicleProfileRepository.activeVehicleFlow.first()
                if (activeVehicle != null) {
                    // Immediately restore last-known sensors for fast switching
                    val cachedSensors = activeVehicle.supportedSensorIdsList
                    if (cachedSensors.isNotEmpty()) {
                        // TODO: Update SensorStore with cached supported sensors
                        Log.d(TAG, "Restored ${cachedSensors.size} cached sensors for ${activeVehicle.nickname}")
                    }

                    // Re-scan in background to update profile
                    // NOTE: This is a placeholder - actual PID detection would go here
                    // For now, we'll assume all sensors are supported
                    launch {
                        delay(2000) // Wait for connection to stabilize
                        val allSensors = fastSensors + normalSensors + slowSensors
                        val detectedSensorIds = allSensors.map { it.name }
                        vehicleProfileRepository.updateSupportedSensors(
                            activeVehicle.id,
                            detectedSensorIds
                        )
                        Log.d(TAG, "Updated supported sensors for ${activeVehicle.nickname}")
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error handling vehicle profile detection", e)
            }
        }
    }

    /**
     * Auto-start trip on connection (if enabled)
     * Logs whatever sensors are currently displayed on the dashboard
     */
    private fun handleTripAutoStart(deviceName: String) {
        serviceScope.launch {
            try {
                val isProUser = preferencesRepository.isProUserFlow.first()
                val autoStartEnabled = preferencesRepository.autoStartTripsFlow.first()

                if (isProUser && autoStartEnabled) {
                    // Get active vehicle ID to link to trip
                    val activeVehicleId = vehicleProfileRepository.activeVehicleIdFlow.first()

                    // Get current dashboard layout to know which sensors to log
                    val activeLayout = layoutRepository.getActiveLayout()
                    val sensorsToLog = activeLayout.sensors

                    val tripId = tripLoggingRepository.startTrip(
                        deviceName = deviceName,
                        vehicleId = activeVehicleId,
                        sensorsToLog = sensorsToLog
                    )
                    Log.d(TAG, "Trip auto-started: $tripId (vehicle: ${activeVehicleId ?: "none"}, sensors: ${sensorsToLog.size})")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error auto-starting trip", e)
            }
        }
    }

    /**
     * End active trip on disconnect
     */
    private fun handleTripEnd() {
        serviceScope.launch {
            try {
                if (tripLoggingRepository.isTripActive.first()) {
                    tripLoggingRepository.endTrip()
                    Log.d(TAG, "Trip ended on disconnect")
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error ending trip", e)
            }
        }
    }

    /**
     * Log alert events to the active trip
     */
    private fun logAlertsToTrip(activeAlerts: List<com.powerstrokelive.app.shared.model.SensorReading>) {
        serviceScope.launch {
            try {
                if (!tripLoggingRepository.isTripActive.first()) {
                    return@launch
                }

                val defaultThresholds = com.powerstrokelive.app.shared.model.AlertThreshold.getDefaults()

                activeAlerts.forEach { reading ->
                    // Convert SensorStatus to AlertLevel
                    val alertLevel = when (reading.status) {
                        com.powerstrokelive.app.shared.model.SensorStatus.CRITICAL ->
                            com.powerstrokelive.app.shared.model.AlertLevel.CRITICAL
                        com.powerstrokelive.app.shared.model.SensorStatus.WARNING ->
                            com.powerstrokelive.app.shared.model.AlertLevel.WARNING
                        else -> return@forEach
                    }

                    // Get default thresholds for this sensor
                    val sensorThresholds = defaultThresholds[reading.sensorId] ?: return@forEach
                    val threshold = when (alertLevel) {
                        com.powerstrokelive.app.shared.model.AlertLevel.CRITICAL -> sensorThresholds.criticalThreshold
                        com.powerstrokelive.app.shared.model.AlertLevel.WARNING -> sensorThresholds.warningThreshold
                    }

                    tripLoggingRepository.logAlert(
                        sensorId = reading.sensorId.name,
                        severity = alertLevel,
                        value = reading.value,
                        threshold = threshold
                    )
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error logging alerts to trip", e)
            }
        }
    }

    /**
     * Get the BLE manager instance
     */
    fun getBleManager(): BleManagerAndroid = bleManager

    /**
     * Get the sensor store instance
     */
    fun getSensorStore(): SensorStore = sensorStore

    /**
     * Get the layout repository instance
     */
    fun getLayoutRepository(): LayoutRepository = layoutRepository

    /**
     * Create notification channel (required for Android O+)
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_LOW
            ).apply {
                description = "Shows OBD device connection status"
                setShowBadge(false)
            }

            val notificationManager = getSystemService(NotificationManager::class.java)
            notificationManager.createNotificationChannel(channel)
        }
    }

    /**
     * Create notification for foreground service
     */
    private fun createNotification(contentText: String): Notification {
        val intent = Intent(this, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
        }
        val pendingIntent = PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        return NotificationCompat.Builder(this, CHANNEL_ID)
            .setContentTitle("WideOpen Live")
            .setContentText(contentText)
            .setSmallIcon(R.drawable.ic_launcher_foreground) // TODO: Create proper icon
            .setContentIntent(pendingIntent)
            .setOngoing(true)
            .build()
    }

    /**
     * Update notification based on connection state
     */
    private fun updateNotification(state: BleConnectionState) {
        val contentText = when (state) {
            is BleConnectionState.Connected -> "Connected to ${state.deviceName}"
            is BleConnectionState.Connecting -> "Connecting..."
            is BleConnectionState.Scanning -> "Scanning for devices..."
            is BleConnectionState.Disconnected -> "Disconnected"
            is BleConnectionState.Error -> "Error: ${state.message}"
        }

        val notification = createNotification(contentText)
        val notificationManager = getSystemService(NotificationManager::class.java)
        notificationManager.notify(NOTIFICATION_ID, notification)
    }
}
