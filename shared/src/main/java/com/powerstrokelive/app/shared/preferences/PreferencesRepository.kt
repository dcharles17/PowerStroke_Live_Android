package com.powerstrokelive.app.shared.preferences

import android.content.Context
import androidx.datastore.core.CorruptionException
import androidx.datastore.core.DataStore
import androidx.datastore.core.Serializer
import androidx.datastore.dataStore
import com.google.protobuf.InvalidProtocolBufferException
import com.powerstrokelive.app.shared.proto.AlertNotificationSettings
import com.powerstrokelive.app.shared.proto.AlertThresholds
import com.powerstrokelive.app.shared.proto.AppPreferences
import com.powerstrokelive.app.shared.proto.UnitSystem as ProtoUnitSystem
import com.powerstrokelive.app.shared.model.UnitSystem
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import java.io.IOException
import java.io.InputStream
import java.io.OutputStream

/**
 * Serializer for AppPreferences protobuf
 */
object AppPreferencesSerializer : Serializer<AppPreferences> {
    override val defaultValue: AppPreferences = AppPreferences.getDefaultInstance()

    override suspend fun readFrom(input: InputStream): AppPreferences {
        try {
            return AppPreferences.parseFrom(input)
        } catch (exception: InvalidProtocolBufferException) {
            throw CorruptionException("Cannot read proto.", exception)
        }
    }

    override suspend fun writeTo(t: AppPreferences, output: OutputStream) {
        t.writeTo(output)
    }
}

/**
 * DataStore instance for app preferences
 * Internal visibility allows VehicleProfileRepository to access vehicle data
 */
internal val Context.appPreferencesDataStore: DataStore<AppPreferences> by dataStore(
    fileName = "app_preferences.pb",
    serializer = AppPreferencesSerializer
)

/**
 * Repository for managing app preferences using Proto DataStore
 *
 * Provides a simple API for reading and writing user preferences across the app.
 * All operations are suspend functions and return Flows for reactive updates.
 */
class PreferencesRepository(private val context: Context) {

    /**
     * Flow of current app preferences
     */
    val preferencesFlow: Flow<AppPreferences> = context.appPreferencesDataStore.data
        .catch { exception ->
            if (exception is IOException) {
                emit(AppPreferences.getDefaultInstance())
            } else {
                throw exception
            }
        }

    /**
     * Get unit system preference as a Flow
     */
    val unitSystemFlow: Flow<UnitSystem> = preferencesFlow.map { prefs ->
        when (prefs.unitSystem) {
            ProtoUnitSystem.IMPERIAL -> UnitSystem.IMPERIAL
            ProtoUnitSystem.METRIC -> UnitSystem.METRIC
            else -> UnitSystem.IMPERIAL // Default to Imperial
        }
    }

    /**
     * Get last connected device address
     */
    val lastDeviceAddressFlow: Flow<String?> = preferencesFlow.map { prefs ->
        prefs.lastDeviceAddress.takeIf { it.isNotBlank() }
    }

    /**
     * Get haptic feedback enabled state
     */
    val hapticFeedbackEnabledFlow: Flow<Boolean> = preferencesFlow.map { prefs ->
        prefs.hapticFeedbackEnabled
    }

    /**
     * Get Pro user status as a Flow (CRITICAL for UI feature gates)
     */
    val isProUserFlow: Flow<Boolean> = preferencesFlow.map { prefs ->
        prefs.isProUser
    }

    /**
     * Get alert notification settings
     */
    val alertSettingsFlow: Flow<AlertNotificationSettings> = preferencesFlow.map { prefs ->
        prefs.alertSettings ?: AlertNotificationSettings.newBuilder()
            .setNotificationsEnabled(true)
            .setCooldownMinutes(5)
            .build()
    }

    /**
     * Update unit system preference
     */
    suspend fun setUnitSystem(unitSystem: UnitSystem) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setUnitSystem(
                    when (unitSystem) {
                        UnitSystem.IMPERIAL -> ProtoUnitSystem.IMPERIAL
                        UnitSystem.METRIC -> ProtoUnitSystem.METRIC
                    }
                )
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Update last connected device
     */
    suspend fun setLastDevice(deviceAddress: String, deviceName: String) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setLastDeviceAddress(deviceAddress)
                .setLastDeviceName(deviceName)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Clear last connected device
     */
    suspend fun clearLastDevice() {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .clearLastDeviceAddress()
                .clearLastDeviceName()
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Set haptic feedback enabled state
     */
    suspend fun setHapticFeedbackEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setHapticFeedbackEnabled(enabled)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Update selected sensors (future feature)
     */
    suspend fun setSelectedSensors(sensorIds: List<String>) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .clearSelectedSensors()
                .addAllSelectedSensors(sensorIds)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Set Pro user status
     */
    suspend fun setProUser(isPro: Boolean) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setIsProUser(isPro)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Toggle Pro user status (for DEBUG builds only)
     */
    suspend fun toggleProUser() {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setIsProUser(!currentPrefs.isProUser)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Set alert notifications enabled/disabled
     */
    suspend fun setAlertNotificationsEnabled(enabled: Boolean) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val alertSettings = currentPrefs.alertSettings ?: AlertNotificationSettings.getDefaultInstance()
            currentPrefs.toBuilder()
                .setAlertSettings(
                    alertSettings.toBuilder()
                        .setNotificationsEnabled(enabled)
                        .build()
                )
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Set alert cooldown period in minutes
     */
    suspend fun setAlertCooldown(minutes: Int) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val alertSettings = currentPrefs.alertSettings ?: AlertNotificationSettings.getDefaultInstance()
            currentPrefs.toBuilder()
                .setAlertSettings(
                    alertSettings.toBuilder()
                        .setCooldownMinutes(minutes)
                        .build()
                )
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Toggle sensor alert muted state
     */
    suspend fun toggleSensorAlertMuted(sensorId: String, muted: Boolean) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val alertSettings = currentPrefs.alertSettings ?: AlertNotificationSettings.getDefaultInstance()
            val mutedSensors = alertSettings.mutedSensorsList.toMutableList()

            if (muted) {
                if (!mutedSensors.contains(sensorId)) {
                    mutedSensors.add(sensorId)
                }
            } else {
                mutedSensors.remove(sensorId)
            }

            currentPrefs.toBuilder()
                .setAlertSettings(
                    alertSettings.toBuilder()
                        .clearMutedSensors()
                        .addAllMutedSensors(mutedSensors)
                        .build()
                )
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Set custom threshold for a sensor
     */
    suspend fun setCustomThreshold(sensorId: String, warning: Double, critical: Double) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            val threshold = AlertThresholds.newBuilder()
                .setWarningThreshold(warning)
                .setCriticalThreshold(critical)
                .setAlertsEnabled(true)
                .build()

            currentPrefs.toBuilder()
                .putCustomThresholds(sensorId, threshold)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Flow of auto-start trips setting (Pro feature)
     */
    val autoStartTripsFlow: Flow<Boolean> = preferencesFlow.map { prefs ->
        prefs.autoStartTrips
    }

    /**
     * Set auto-start trips enabled/disabled
     */
    suspend fun setAutoStartTrips(enabled: Boolean) {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setAutoStartTrips(enabled)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Flow indicating whether onboarding has been completed
     */
    val onboardingCompletedFlow: Flow<Boolean> = preferencesFlow.map { prefs ->
        prefs.onboardingCompleted
    }

    /**
     * Mark onboarding as completed
     */
    suspend fun setOnboardingCompleted() {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setOnboardingCompleted(true)
                .setOnboardingCompletedAt(System.currentTimeMillis())
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Reset onboarding (for testing/debug)
     */
    suspend fun resetOnboarding() {
        context.appPreferencesDataStore.updateData { currentPrefs ->
            currentPrefs.toBuilder()
                .setOnboardingCompleted(false)
                .clearOnboardingCompletedAt()
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }
    }

    /**
     * Clear all preferences (reset to defaults)
     */
    suspend fun clearAllPreferences() {
        context.appPreferencesDataStore.updateData {
            AppPreferences.getDefaultInstance()
        }
    }

    /**
     * Migrate preferences if needed (for future schema changes)
     */
    private suspend fun migrateIfNeeded(currentPrefs: AppPreferences): AppPreferences {
        val currentVersion = currentPrefs.preferencesVersion
        val latestVersion = 1 // Increment when schema changes

        if (currentVersion < latestVersion) {
            // Perform migrations here
            return currentPrefs.toBuilder()
                .setPreferencesVersion(latestVersion)
                .setLastUpdated(System.currentTimeMillis())
                .build()
        }

        return currentPrefs
    }
}
