package com.powerstrokelive.app.navigation

import com.powerstrokelive.app.shared.model.SensorId

/**
 * Navigation routes for the app
 */
sealed class Route(val path: String) {
    /**
     * Dashboard screen - main sensor grid view
     */
    data object Dashboard : Route("dashboard")

    /**
     * Onboarding screen - first-time user welcome flow
     */
    data object Onboarding : Route("onboarding")

    /**
     * Device picker screen - BLE device scanning and selection
     */
    data object DevicePicker : Route("device_picker")

    /**
     * Settings screen - app configuration
     */
    data object Settings : Route("settings")

    /**
     * Custom layout editor screen - create/edit custom dashboard layouts (PRO feature)
     * @param layoutId Optional ID of existing layout to edit
     */
    data object CustomLayoutEditor : Route("custom_layout_editor?layoutId={layoutId}") {
        const val ROUTE_PATTERN = "custom_layout_editor?layoutId={layoutId}"
        const val BASE_ROUTE = "custom_layout_editor"

        fun createRoute(layoutId: String? = null): String {
            return if (layoutId != null) {
                "custom_layout_editor?layoutId=$layoutId"
            } else {
                "custom_layout_editor"
            }
        }
    }

    /**
     * Sensor detail screen - detailed view of a specific sensor
     * @param sensorId The ID of the sensor to display
     */
    data class SensorDetail(val sensorId: SensorId) : Route("sensor_detail/{sensorId}") {
        companion object {
            const val ROUTE_PATTERN = "sensor_detail/{sensorId}"

            fun createRoute(sensorId: SensorId): String {
                return "sensor_detail/${sensorId.name}"
            }
        }
    }

    /**
     * Subscription screen - manage Pro subscription
     */
    data object Subscription : Route("subscription")

    /**
     * Alerts screen - configure temperature alerts (PRO feature)
     */
    data object Alerts : Route("alerts")

    /**
     * Trip history screen - view and manage trip logs (PRO feature)
     */
    data object TripHistory : Route("trip_history")

    /**
     * Trip detail screen - detailed view of a specific trip
     * @param tripId The ID of the trip to display
     */
    data object TripDetail : Route("trip_detail/{tripId}") {
        const val ROUTE_PATTERN = "trip_detail/{tripId}"

        fun createRoute(tripId: String): String {
            return "trip_detail/$tripId"
        }
    }

    /**
     * Vehicle profiles screen - manage multiple vehicles (PRO feature)
     */
    data object VehicleProfiles : Route("vehicle_profiles")

    /**
     * Vehicle editor screen - create/edit vehicle profile
     * @param vehicleId Optional ID of existing vehicle to edit
     */
    data object VehicleEditor : Route("vehicle_editor?vehicleId={vehicleId}") {
        const val ROUTE_PATTERN = "vehicle_editor?vehicleId={vehicleId}"
        const val BASE_ROUTE = "vehicle_editor"

        fun createRoute(vehicleId: String? = null): String {
            return if (vehicleId != null) {
                "vehicle_editor?vehicleId=$vehicleId"
            } else {
                "vehicle_editor"
            }
        }
    }

    /**
     * Diagnostics screen - read/clear DTCs and readiness monitors (PRO feature)
     */
    data object Diagnostics : Route("diagnostics")

    /**
     * PID Test screen - debug tool for testing OBD PIDs
     */
    data object PidTest : Route("pid_test")

    companion object {
        /**
         * Parse sensor ID from navigation arguments
         */
        fun parseSensorId(sensorIdString: String?): SensorId? {
            return sensorIdString?.let { str ->
                try {
                    SensorId.valueOf(str)
                } catch (e: IllegalArgumentException) {
                    null
                }
            }
        }
    }
}
