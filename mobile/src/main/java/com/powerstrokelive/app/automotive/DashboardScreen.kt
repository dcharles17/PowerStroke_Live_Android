package com.powerstrokelive.app.automotive

import android.util.Log
import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*
import androidx.car.app.model.GridTemplate
import androidx.core.graphics.drawable.IconCompat
import com.powerstrokelive.app.R
import com.powerstrokelive.app.shared.layout.LayoutRepository
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.SensorStatus
import com.powerstrokelive.app.shared.sensor.SensorStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean
import java.util.concurrent.atomic.AtomicLong

/**
 * Dashboard screen for Android Auto
 *
 * Displays live sensor data in a 5-tile grid format
 * Complies with Android Auto IoT guidelines:
 * - Read-only interface
 * - No user input while driving
 * - Large, readable text
 * - Color-coded status indicators
 */
class DashboardScreen(carContext: CarContext) : Screen(carContext) {

    companion object {
        private const val TAG = "DashboardScreen"

        // Throttling intervals to prevent Android Auto rate limiting
        // AA limits template refreshes to ~1/second; we stay well under that
        private const val SENSOR_UPDATE_INTERVAL_MS = 750L    // Sensor data refresh rate
        private const val LAYOUT_CHANGE_INTERVAL_MS = 2000L   // Config changes (user-initiated)
        private const val MIN_INVALIDATE_INTERVAL_MS = 500L   // Absolute minimum between invalidates
    }

    // Coroutine scope for collecting sensor data
    private val scope = CoroutineScope(Dispatchers.Main + Job())
    private var collectionJob: Job? = null

    // Sensor data - updated from SensorStore
    private var sensorReadings: Map<SensorId, SensorReading> = emptyMap()
    private var isRegenActive: Boolean = false
    private var sensorStore: SensorStore? = null
    private var layoutRepository: LayoutRepository? = null

    // Sensors to display - updated from LayoutRepository
    private var currentSensors: List<SensorId> = listOf(
        SensorId.OIL_TEMP,
        SensorId.COOLANT_TEMP,
        SensorId.INTAKE_AIR_TEMP_1,
        SensorId.TRANS_TEMP,
        SensorId.BOOST
    )

    // Throttling state to prevent Android Auto "cannot perform action while driving" error
    private val lastInvalidateTime = AtomicLong(0L)
    private val lastLayoutChangeTime = AtomicLong(0L)
    private val lastSensorUpdateTime = AtomicLong(0L)
    private val pendingInvalidate = AtomicBoolean(false)
    private var throttleJob: Job? = null

    /**
     * Set the sensor store and start observing data
     */
    fun setSensorStore(store: SensorStore) {
        Log.d(TAG, "SensorStore set, starting observation")
        sensorStore = store
        startObservingData()
    }

    /**
     * Set the layout repository to observe sensor selection changes
     */
    fun setLayoutRepository(repo: LayoutRepository) {
        Log.d(TAG, "LayoutRepository set, starting layout observation")
        layoutRepository = repo
        startObservingLayout()
    }

    /**
     * Start collecting sensor data from the store
     */
    private fun startObservingData() {
        // Cancel any existing collection
        collectionJob?.cancel()

        val store = sensorStore ?: return

        collectionJob = scope.launch {
            // Collect sensor readings
            launch {
                store.readings.collect { readings ->
                    Log.d(TAG, "Received ${readings.size} sensor readings")
                    sensorReadings = readings
                    // Throttled invalidate to prevent AA rate limiting
                    invalidateForSensorUpdate()
                }
            }

            // Collect regen status
            launch {
                store.isRegenActive.collect { active ->
                    isRegenActive = active
                    invalidateForSensorUpdate()
                }
            }
        }
    }

    /**
     * Start observing layout changes from the repository
     */
    private fun startObservingLayout() {
        val repo = layoutRepository ?: return

        scope.launch {
            repo.activeLayoutFlow.collect { layout ->
                Log.d(TAG, "Layout updated: ${layout.name} with ${layout.sensors.size} sensors")
                currentSensors = layout.sensors
                // Throttled invalidate - prevents "cannot perform action while driving" error
                // when user rapidly changes gauge selection
                invalidateForLayoutChange()
            }
        }
    }

    /**
     * Clean up resources when screen is destroyed
     */
    fun cleanup() {
        Log.d(TAG, "Cleaning up")
        collectionJob?.cancel()
        throttleJob?.cancel()
        scope.cancel()
    }

    /**
     * Throttled invalidate for sensor data updates.
     * Ensures we don't exceed Android Auto's template refresh limits.
     */
    private fun invalidateForSensorUpdate() {
        val now = System.currentTimeMillis()
        val lastSensor = lastSensorUpdateTime.get()

        if (now - lastSensor < SENSOR_UPDATE_INTERVAL_MS) {
            // Too soon since last sensor update, schedule a delayed invalidate
            scheduleDelayedInvalidate(SENSOR_UPDATE_INTERVAL_MS - (now - lastSensor))
            return
        }

        lastSensorUpdateTime.set(now)
        throttledInvalidate()
    }

    /**
     * Throttled invalidate for layout/configuration changes.
     * Uses a longer interval since these are user-initiated and less time-critical.
     */
    private fun invalidateForLayoutChange() {
        val now = System.currentTimeMillis()
        val lastLayout = lastLayoutChangeTime.get()

        if (now - lastLayout < LAYOUT_CHANGE_INTERVAL_MS) {
            Log.d(TAG, "Layout change throttled, scheduling delayed invalidate")
            // Too soon since last layout change, schedule a delayed invalidate
            scheduleDelayedInvalidate(LAYOUT_CHANGE_INTERVAL_MS - (now - lastLayout))
            return
        }

        lastLayoutChangeTime.set(now)
        throttledInvalidate()
    }

    /**
     * Core throttled invalidate that enforces minimum interval between all invalidates.
     */
    private fun throttledInvalidate() {
        val now = System.currentTimeMillis()
        val lastInvalidate = lastInvalidateTime.get()

        if (now - lastInvalidate < MIN_INVALIDATE_INTERVAL_MS) {
            // Absolute rate limit - schedule for later
            scheduleDelayedInvalidate(MIN_INVALIDATE_INTERVAL_MS - (now - lastInvalidate))
            return
        }

        lastInvalidateTime.set(now)
        pendingInvalidate.set(false)
        invalidate()
    }

    /**
     * Schedule a delayed invalidate if one isn't already pending.
     */
    private fun scheduleDelayedInvalidate(delayMs: Long) {
        if (pendingInvalidate.compareAndSet(false, true)) {
            throttleJob?.cancel()
            throttleJob = scope.launch {
                delay(delayMs)
                if (pendingInvalidate.get()) {
                    throttledInvalidate()
                }
            }
        }
    }

    override fun onGetTemplate(): Template {
        return buildDashboardTemplate()
    }

    private fun buildDashboardTemplate(): GridTemplate {
        val gridItems = mutableListOf<GridItem>()

        // Create grid item for each sensor from the active layout
        for (sensorId in currentSensors) {
            val reading = sensorReadings[sensorId]
            gridItems.add(createSensorGridItem(sensorId, reading))
        }

        // Build the grid template
        val itemListBuilder = ItemList.Builder()
        for (item in gridItems) {
            itemListBuilder.addItem(item)
        }

        return GridTemplate.Builder()
            .setTitle("WideOpen Live")
            .setHeaderAction(Action.APP_ICON)
            .setSingleList(itemListBuilder.build())
            .build()
    }

    private fun createSensorGridItem(
        sensorId: SensorId,
        reading: SensorReading?
    ): GridItem {
        val value: String
        val unit: String
        val textColor: CarColor

        if (reading != null) {
            value = String.format("%.1f", reading.value)
            unit = reading.unit.symbol

            // Color-code based on status
            textColor = when (reading.status) {
                SensorStatus.CRITICAL -> CarColor.createCustom(
                    0xFFF44336.toInt(), // Red
                    0xFFF44336.toInt()
                )
                SensorStatus.WARNING, SensorStatus.REGEN -> CarColor.createCustom(
                    0xFFFFB74D.toInt(), // Amber
                    0xFFFFB74D.toInt()
                )
                else -> CarColor.createCustom(
                    0xFFFFFFFF.toInt(), // White
                    0xFFFFFFFF.toInt()
                )
            }
        } else {
            value = "--"
            unit = ""
            textColor = CarColor.createCustom(
                0xFF757575.toInt(), // Gray
                0xFF757575.toInt()
            )
        }

        // Build the text to display
        val displayText = CarText.Builder("$value $unit")
            .addVariant(value) // Large variant
            .build()

        // Get sensor-specific icon
        val icon = getSensorIcon(sensorId)

        // Create grid item
        return GridItem.Builder()
            .setTitle(sensorId.displayName)
            .setText(displayText)
            .setImage(icon)
            .setOnClickListener {
                // Navigate to sensor detail screen with current reading
                val currentReading = sensorReadings[sensorId]
                screenManager.push(SensorDetailScreen(carContext, sensorId, currentReading))
            }
            .build()
    }

    /**
     * Get the appropriate icon for each sensor type
     */
    private fun getSensorIcon(sensorId: SensorId): CarIcon {
        val iconRes = when (sensorId) {
            SensorId.OIL_TEMP -> R.drawable.ic_oil_temp
            SensorId.COOLANT_TEMP -> R.drawable.ic_coolant_temp
            SensorId.INTAKE_AIR_TEMP_1, SensorId.INTAKE_AIR_TEMP_2 -> R.drawable.ic_intake_air_temp
            SensorId.TRANS_TEMP -> R.drawable.ic_trans_temp
            SensorId.BOOST -> R.drawable.ic_boost
            // Default to app icon for other sensors
            else -> return CarIcon.APP_ICON
        }

        return CarIcon.Builder(
            IconCompat.createWithResource(carContext, iconRes)
        ).build()
    }
}
