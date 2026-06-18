package com.powerstrokelive.app.shared.layout

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.google.protobuf.InvalidProtocolBufferException
import com.powerstrokelive.app.shared.model.DashboardLayout
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.proto.DashboardLayoutPreferences
import com.powerstrokelive.app.shared.proto.DashboardLayoutProto
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import java.io.InputStream
import java.io.OutputStream

/**
 * Serializer for DashboardLayoutPreferences proto
 */
object DashboardLayoutPreferencesSerializer : Serializer<DashboardLayoutPreferences> {
    override val defaultValue: DashboardLayoutPreferences = DashboardLayoutPreferences.getDefaultInstance()

    override suspend fun readFrom(input: InputStream): DashboardLayoutPreferences {
        try {
            return DashboardLayoutPreferences.parseFrom(input)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read proto.", exception)
        }
    }

    override suspend fun writeTo(t: DashboardLayoutPreferences, output: OutputStream) {
        t.writeTo(output)
    }
}

/**
 * DataStore extension for layout preferences
 */
private val Context.layoutDataStore: DataStore<DashboardLayoutPreferences> by dataStore(
    fileName = "dashboard_layout_preferences.pb",
    serializer = DashboardLayoutPreferencesSerializer
)

/**
 * Repository for managing dashboard layouts
 *
 * Supports per-vehicle custom layouts (Pro feature)
 */
class LayoutRepository(
    private val context: Context,
    private val vehicleProfileRepository: VehicleProfileRepository? = null
) {

    private val dataStore = context.layoutDataStore

    /**
     * Flow of active layout
     *
     * Priority order:
     * 1. Active vehicle's custom layout (if Pro user and vehicle has one)
     * 2. Global active layout
     * 3. Default layout
     */
    val activeLayoutFlow: Flow<DashboardLayout> = if (vehicleProfileRepository != null) {
        combine(
            dataStore.data,
            vehicleProfileRepository.activeVehicleFlow
        ) { prefs, activeVehicle ->
            // Check if active vehicle has a custom layout (Pro feature)
            val vehicleLayoutId = activeVehicle?.customLayoutId?.takeIf { it.isNotEmpty() }
            val layoutId = vehicleLayoutId ?: prefs.activeLayoutId.ifEmpty { "default" }

            // Try to find in presets first
            DashboardLayout.getPresetById(layoutId)
                // Then try custom layouts
                ?: prefs.customLayoutsList
                    .find { it.id == layoutId }
                    ?.toDashboardLayout()
                // Fallback to default
                ?: DashboardLayout.DEFAULT
        }
    } else {
        // Fallback when VehicleProfileRepository not provided
        dataStore.data.map { prefs ->
            val activeId = prefs.activeLayoutId.ifEmpty { "default" }

            DashboardLayout.getPresetById(activeId)
                ?: prefs.customLayoutsList
                    .find { it.id == activeId }
                    ?.toDashboardLayout()
                ?: DashboardLayout.DEFAULT
        }
    }

    /**
     * Flow of all custom layouts
     */
    val customLayoutsFlow: Flow<List<DashboardLayout>> = dataStore.data.map { prefs ->
        prefs.customLayoutsList.map { it.toDashboardLayout() }
    }

    /**
     * Flow of all layouts (presets + custom)
     */
    val allLayoutsFlow: Flow<List<DashboardLayout>> = customLayoutsFlow.map { custom ->
        DashboardLayout.PRESETS + custom
    }

    /**
     * Set the active layout
     */
    suspend fun setActiveLayout(layoutId: String) {
        dataStore.updateData { prefs ->
            prefs.toBuilder()
                .setActiveLayoutId(layoutId)
                .build()
        }
    }

    /**
     * Save a custom layout
     */
    suspend fun saveCustomLayout(layout: DashboardLayout) {
        dataStore.updateData { prefs ->
            val builder = prefs.toBuilder()

            // Remove existing layout with same ID
            val filtered = prefs.customLayoutsList.filter { it.id != layout.id }
            builder.clearCustomLayouts()
            builder.addAllCustomLayouts(filtered)

            // Add new/updated layout
            builder.addCustomLayouts(layout.toProto())

            builder.build()
        }
    }

    /**
     * Delete a custom layout
     */
    suspend fun deleteCustomLayout(layoutId: String) {
        dataStore.updateData { prefs ->
            val filtered = prefs.customLayoutsList.filter { it.id != layoutId }
            prefs.toBuilder()
                .clearCustomLayouts()
                .addAllCustomLayouts(filtered)
                .build()
        }
    }

    /**
     * Get current active layout (suspend function)
     */
    suspend fun getActiveLayout(): DashboardLayout {
        val prefs = dataStore.data.map { it }.first()
        val activeId = prefs.activeLayoutId.ifEmpty { "default" }

        return DashboardLayout.getPresetById(activeId)
            ?: prefs.customLayoutsList
                .find { it.id == activeId }
                ?.toDashboardLayout()
            ?: DashboardLayout.DEFAULT
    }

    /**
     * Convert DashboardLayout to Proto
     */
    private fun DashboardLayout.toProto(): DashboardLayoutProto {
        return DashboardLayoutProto.newBuilder()
            .setId(id)
            .setName(name)
            .addAllSensorIds(sensors.map { it.name })
            .setColumnCount(columnCount)
            .setIsCustom(isCustom)
            .setLastModified(lastModified)
            .build()
    }

    /**
     * Convert Proto to DashboardLayout
     */
    private fun DashboardLayoutProto.toDashboardLayout(): DashboardLayout {
        return DashboardLayout(
            id = id,
            name = name,
            sensors = sensorIdsList.mapNotNull { sensorName ->
                try {
                    SensorId.valueOf(sensorName)
                } catch (e: IllegalArgumentException) {
                    null // Skip invalid sensor IDs
                }
            },
            columnCount = columnCount.coerceIn(1, 3),
            isCustom = isCustom,
            lastModified = lastModified
        )
    }
}

/**
 * Extension to get first value from Flow
 */
private suspend fun <T> Flow<T>.first(): T {
    var result: T? = null
    collect {
        if (result == null) {
            result = it
        }
    }
    return result ?: throw NoSuchElementException("Flow is empty")
}
