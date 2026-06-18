package com.powerstrokelive.app.alerts

import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.os.Build
import android.util.Log
import androidx.core.app.NotificationCompat
import com.powerstrokelive.app.MainActivity
import com.powerstrokelive.app.R
import com.powerstrokelive.app.shared.model.AlertLevel
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.SensorReading
import com.powerstrokelive.app.shared.model.SensorStatus
import com.powerstrokelive.app.shared.preferences.PreferencesRepository
import kotlinx.coroutines.flow.first
import java.util.concurrent.ConcurrentHashMap

/**
 * Manages temperature alert notifications with debouncing and user preferences
 *
 * Features:
 * - Creates notification channel for temperature alerts
 * - Dispatches notifications when thresholds are exceeded
 * - Debouncing logic to prevent notification spam (configurable cooldown)
 * - Deep links to sensor detail screen on tap
 * - Respects user mute settings per sensor
 * - Groups notifications by severity
 */
class AlertNotificationManager(
    private val context: Context,
    private val preferencesRepository: PreferencesRepository
) {
    companion object {
        private const val TAG = "AlertNotificationManager"
        private const val CHANNEL_ID = "temperature_alerts"
        private const val CHANNEL_NAME = "Temperature Alerts"
        private const val NOTIFICATION_GROUP_CRITICAL = "critical_alerts"
        private const val NOTIFICATION_GROUP_WARNING = "warning_alerts"

        // Base notification IDs (sensor ordinal will be added)
        private const val NOTIFICATION_ID_BASE = 1000
    }

    // Track last notification time per sensor for debouncing
    private val lastNotificationTime = ConcurrentHashMap<SensorId, Long>()

    init {
        createNotificationChannel()
    }

    /**
     * Create notification channel for temperature alerts
     */
    private fun createNotificationChannel() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
            val channel = NotificationChannel(
                CHANNEL_ID,
                CHANNEL_NAME,
                NotificationManager.IMPORTANCE_HIGH
            ).apply {
                description = "Alerts when engine temperature thresholds are exceeded"
                enableLights(true)
                enableVibration(true)
                setShowBadge(true)
            }

            val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
            notificationManager.createNotificationChannel(channel)
            Log.d(TAG, "Notification channel created: $CHANNEL_ID")
        }
    }

    /**
     * Check sensor readings and dispatch notifications if thresholds exceeded
     *
     * @param activeAlerts List of sensors with their current alert state
     */
    suspend fun checkAndNotify(activeAlerts: List<SensorReading>) {
        val alertSettings = preferencesRepository.alertSettingsFlow.first()

        // Check if notifications are globally enabled
        if (!alertSettings.notificationsEnabled) {
            Log.d(TAG, "Notifications disabled globally, skipping")
            return
        }

        val cooldownMillis = alertSettings.cooldownMinutes * 60 * 1000L
        val mutedSensors = alertSettings.mutedSensorsList.toSet()
        val currentTime = System.currentTimeMillis()

        activeAlerts.forEach { reading ->
            val sensorId = reading.sensorId

            // Skip if sensor is muted
            if (sensorId.name in mutedSensors) {
                Log.d(TAG, "Sensor ${sensorId.name} is muted, skipping notification")
                return@forEach
            }

            // Check debouncing cooldown
            val lastNotified = lastNotificationTime[sensorId] ?: 0L
            if (currentTime - lastNotified < cooldownMillis) {
                Log.d(TAG, "Sensor ${sensorId.name} in cooldown period, skipping notification")
                return@forEach
            }

            // Dispatch notification based on sensor status
            when (reading.status) {
                SensorStatus.CRITICAL -> {
                    dispatchNotification(sensorId, reading, AlertLevel.CRITICAL)
                    lastNotificationTime[sensorId] = currentTime
                    Log.d(TAG, "CRITICAL alert notification sent for ${sensorId.name}")
                }
                SensorStatus.WARNING -> {
                    dispatchNotification(sensorId, reading, AlertLevel.WARNING)
                    lastNotificationTime[sensorId] = currentTime
                    Log.d(TAG, "WARNING alert notification sent for ${sensorId.name}")
                }
                SensorStatus.NORMAL, SensorStatus.REGEN, SensorStatus.ERROR -> {
                    // No notification for normal/regen/error states
                }
            }
        }
    }

    /**
     * Dispatch a notification for a specific sensor alert
     */
    private fun dispatchNotification(
        sensorId: SensorId,
        reading: SensorReading,
        alertLevel: AlertLevel
    ) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Create intent to open sensor detail screen
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            putExtra("sensor_id", sensorId.name)
            putExtra("from_notification", true)
        }

        val pendingIntent = PendingIntent.getActivity(
            context,
            sensorId.ordinal,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )

        // Format the sensor value
        val formattedValue = "${reading.value.toInt()}${reading.unit.symbol}"

        // Determine notification title, content, and priority
        val (title, content, priority, group) = when (alertLevel) {
            AlertLevel.CRITICAL -> {
                Tuple4(
                    "🔴 CRITICAL: ${sensorId.displayName}",
                    "$formattedValue - Immediate attention required",
                    NotificationCompat.PRIORITY_MAX,
                    NOTIFICATION_GROUP_CRITICAL
                )
            }
            AlertLevel.WARNING -> {
                Tuple4(
                    "⚠️ WARNING: ${sensorId.displayName}",
                    "$formattedValue - Monitor closely",
                    NotificationCompat.PRIORITY_HIGH,
                    NOTIFICATION_GROUP_WARNING
                )
            }
        }

        // Build notification
        val notification = NotificationCompat.Builder(context, CHANNEL_ID)
            .setSmallIcon(android.R.drawable.ic_dialog_alert) // Using system icon instead of custom
            .setContentTitle(title)
            .setContentText(content)
            .setPriority(priority)
            .setCategory(NotificationCompat.CATEGORY_ALARM)
            .setAutoCancel(true)
            .setGroup(group)
            .setContentIntent(pendingIntent)
            .build()

        // Send notification (unique ID per sensor)
        val notificationId = NOTIFICATION_ID_BASE + sensorId.ordinal
        notificationManager.notify(notificationId, notification)
    }

    /**
     * Clear all temperature alert notifications
     */
    fun clearAllNotifications() {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager

        // Clear notifications for all sensor IDs
        SensorId.entries.forEach { sensorId ->
            val notificationId = NOTIFICATION_ID_BASE + sensorId.ordinal
            notificationManager.cancel(notificationId)
        }

        Log.d(TAG, "All alert notifications cleared")
    }

    /**
     * Clear notification for a specific sensor
     */
    fun clearNotification(sensorId: SensorId) {
        val notificationManager = context.getSystemService(Context.NOTIFICATION_SERVICE) as NotificationManager
        val notificationId = NOTIFICATION_ID_BASE + sensorId.ordinal
        notificationManager.cancel(notificationId)

        Log.d(TAG, "Notification cleared for ${sensorId.name}")
    }

    /**
     * Reset debouncing timer for a specific sensor
     * (Useful for testing or manual override)
     */
    fun resetCooldown(sensorId: SensorId) {
        lastNotificationTime.remove(sensorId)
        Log.d(TAG, "Cooldown reset for ${sensorId.name}")
    }

    /**
     * Reset all debouncing timers
     */
    fun resetAllCooldowns() {
        lastNotificationTime.clear()
        Log.d(TAG, "All cooldowns reset")
    }
}

/**
 * Helper data class for notification configuration
 */
private data class Tuple4<A, B, C, D>(
    val first: A,
    val second: B,
    val third: C,
    val fourth: D
)
