package com.powerstrokelive.app.shared.vehicle

import android.content.Context
import com.powerstrokelive.app.shared.proto.AlertThresholds
import com.powerstrokelive.app.shared.proto.AppPreferences
import com.powerstrokelive.app.shared.proto.VehicleProfile
import com.powerstrokelive.app.shared.preferences.appPreferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import java.util.UUID

/**
 * Repository for managing vehicle profiles (Pro Feature 8)
 *
 * Provides CRUD operations for multi-vehicle support with per-vehicle
 * configurations including custom layouts, alert thresholds, and supported sensors.
 */
class VehicleProfileRepository(private val context: Context) {

    /**
     * Flow of all saved vehicle profiles
     */
    val vehiclesFlow: Flow<List<VehicleProfile>> = context.appPreferencesDataStore.data.map { prefs ->
        prefs.vehiclesList.sortedByDescending { it.lastUsed }
    }

    /**
     * Flow of the currently active vehicle profile
     */
    val activeVehicleFlow: Flow<VehicleProfile?> = context.appPreferencesDataStore.data.map { prefs ->
        val activeId = prefs.activeVehicleId
        if (activeId.isEmpty()) {
            null
        } else {
            prefs.vehiclesList.find { it.id == activeId }
        }
    }

    /**
     * Flow of the active vehicle ID (null if none active)
     */
    val activeVehicleIdFlow: Flow<String?> = context.appPreferencesDataStore.data.map { prefs ->
        prefs.activeVehicleId.takeIf { it.isNotEmpty() }
    }

    /**
     * Create a new vehicle profile
     *
     * @param nickname User-friendly name (e.g., "My F-350")
     * @param make Vehicle manufacturer (e.g., "Ford")
     * @param model Vehicle model (e.g., "F-350 Super Duty")
     * @param year Model year (e.g., "2020")
     * @param vin Optional VIN number
     * @return The created VehicleProfile with generated UUID
     */
    suspend fun createProfile(
        nickname: String,
        make: String,
        model: String,
        year: String,
        vin: String = ""
    ): VehicleProfile {
        val now = System.currentTimeMillis()
        val newProfile = VehicleProfile.newBuilder()
            .setId(UUID.randomUUID().toString())
            .setNickname(nickname)
            .setMake(make)
            .setModel(model)
            .setYear(year)
            .setVin(vin)
            .setCreatedAt(now)
            .setLastUsed(now)
            .build()

        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .addVehicles(newProfile)
                .setLastUpdated(now)
                .build()
        }

        return newProfile
    }

    /**
     * Update an existing vehicle profile
     *
     * @param id Vehicle profile ID
     * @param nickname Optional new nickname
     * @param make Optional new make
     * @param model Optional new model
     * @param year Optional new year
     * @param vin Optional new VIN
     */
    suspend fun updateProfile(
        id: String,
        nickname: String? = null,
        make: String? = null,
        model: String? = null,
        year: String? = null,
        vin: String? = null
    ) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val vehicleIndex = currentPrefs.vehiclesList.indexOfFirst { it.id == id }
            if (vehicleIndex == -1) return@updateData currentPrefs

            val existingVehicle = currentPrefs.vehiclesList[vehicleIndex]
            val updatedVehicle = existingVehicle.toBuilder().apply {
                nickname?.let { setNickname(it) }
                make?.let { setMake(it) }
                model?.let { setModel(it) }
                year?.let { setYear(it) }
                vin?.let { setVin(it) }
            }.build()

            currentPrefs.toBuilder()
                .setVehicles(vehicleIndex, updatedVehicle)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Delete a vehicle profile
     *
     * If the deleted profile was active, clears the active vehicle ID.
     *
     * @param id Vehicle profile ID to delete
     */
    suspend fun deleteProfile(id: String) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val builder = currentPrefs.toBuilder()

            // Remove the vehicle
            val updatedVehicles = currentPrefs.vehiclesList.filter { it.id != id }
            builder.clearVehicles()
            updatedVehicles.forEach { builder.addVehicles(it) }

            // Clear active vehicle if it was deleted
            if (currentPrefs.activeVehicleId == id) {
                builder.clearActiveVehicleId()
            }

            builder.setLastUpdated(System.currentTimeMillis()).build()
        }
    }

    /**
     * Set the active vehicle profile
     *
     * Updates the last_used timestamp for the selected vehicle.
     *
     * @param id Vehicle profile ID to activate
     */
    suspend fun setActiveVehicle(id: String) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val vehicleIndex = currentPrefs.vehiclesList.indexOfFirst { it.id == id }
            if (vehicleIndex == -1) return@updateData currentPrefs

            val now = System.currentTimeMillis()
            val updatedVehicle = currentPrefs.vehiclesList[vehicleIndex].toBuilder()
                .setLastUsed(now)
                .build()

            currentPrefs.toBuilder()
                .setActiveVehicleId(id)
                .setVehicles(vehicleIndex, updatedVehicle)
                .setLastUpdated(now)
                .build()
        }
    }

    /**
     * Clear the active vehicle (no vehicle selected)
     */
    suspend fun clearActiveVehicle() {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .clearActiveVehicleId()
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Update supported sensor IDs for a vehicle
     *
     * Called after OBD PID detection completes.
     *
     * @param id Vehicle profile ID
     * @param sensorIds List of detected sensor ID strings (e.g., "OIL_TEMP")
     */
    suspend fun updateSupportedSensors(id: String, sensorIds: List<String>) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val vehicleIndex = currentPrefs.vehiclesList.indexOfFirst { it.id == id }
            if (vehicleIndex == -1) return@updateData currentPrefs

            val updatedVehicle = currentPrefs.vehiclesList[vehicleIndex].toBuilder()
                .clearSupportedSensorIds()
                .addAllSupportedSensorIds(sensorIds)
                .build()

            currentPrefs.toBuilder()
                .setVehicles(vehicleIndex, updatedVehicle)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Update custom dashboard layout ID for a vehicle
     *
     * @param id Vehicle profile ID
     * @param layoutId Custom layout ID from LayoutRepository
     */
    suspend fun updateCustomLayout(id: String, layoutId: String) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val vehicleIndex = currentPrefs.vehiclesList.indexOfFirst { it.id == id }
            if (vehicleIndex == -1) return@updateData currentPrefs

            val updatedVehicle = currentPrefs.vehiclesList[vehicleIndex].toBuilder()
                .setCustomLayoutId(layoutId)
                .build()

            currentPrefs.toBuilder()
                .setVehicles(vehicleIndex, updatedVehicle)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Update custom alert thresholds for a specific sensor on a vehicle
     *
     * @param id Vehicle profile ID
     * @param sensorId Sensor identifier (e.g., "OIL_TEMP")
     * @param warningThreshold Warning level threshold
     * @param criticalThreshold Critical level threshold
     * @param alertsEnabled Whether alerts are enabled for this sensor
     */
    suspend fun updateSensorThreshold(
        id: String,
        sensorId: String,
        warningThreshold: Double,
        criticalThreshold: Double,
        alertsEnabled: Boolean
    ) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val vehicleIndex = currentPrefs.vehiclesList.indexOfFirst { it.id == id }
            if (vehicleIndex == -1) return@updateData currentPrefs

            val threshold = AlertThresholds.newBuilder()
                .setWarningThreshold(warningThreshold)
                .setCriticalThreshold(criticalThreshold)
                .setAlertsEnabled(alertsEnabled)
                .build()

            val updatedVehicle = currentPrefs.vehiclesList[vehicleIndex].toBuilder()
                .putCustomThresholds(sensorId, threshold)
                .build()

            currentPrefs.toBuilder()
                .setVehicles(vehicleIndex, updatedVehicle)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Remove custom alert thresholds for a sensor (revert to defaults)
     *
     * @param id Vehicle profile ID
     * @param sensorId Sensor identifier
     */
    suspend fun removeSensorThreshold(id: String, sensorId: String) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val vehicleIndex = currentPrefs.vehiclesList.indexOfFirst { it.id == id }
            if (vehicleIndex == -1) return@updateData currentPrefs

            val updatedVehicle = currentPrefs.vehiclesList[vehicleIndex].toBuilder()
                .removeCustomThresholds(sensorId)
                .build()

            currentPrefs.toBuilder()
                .setVehicles(vehicleIndex, updatedVehicle)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Get a specific vehicle profile by ID
     *
     * @param id Vehicle profile ID
     * @return VehicleProfile or null if not found
     */
    suspend fun getVehicleById(id: String): VehicleProfile? {
        return context.appPreferencesDataStore.data.first().vehiclesList.find { it.id == id }
    }

    /**
     * Get custom layout ID for the active vehicle
     *
     * @return Layout ID or null if no active vehicle or no custom layout set
     */
    suspend fun getActiveVehicleLayoutId(): String? {
        val activeVehicle = activeVehicleFlow.first()
        return activeVehicle?.customLayoutId?.takeIf { it.isNotEmpty() }
    }

    /**
     * Get custom alert thresholds for the active vehicle
     *
     * @return Map of sensor ID to AlertThresholds, empty if no active vehicle
     */
    suspend fun getActiveVehicleThresholds(): Map<String, AlertThresholds> {
        val activeVehicle = activeVehicleFlow.first()
        return activeVehicle?.customThresholdsMap ?: emptyMap()
    }
}
