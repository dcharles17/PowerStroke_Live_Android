package com.powerstrokelive.app.automotive

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.IBinder
import android.util.Log
import androidx.car.app.Screen
import androidx.car.app.Session
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import com.powerstrokelive.app.service.ObdService
import com.powerstrokelive.app.shared.layout.LayoutRepository
import com.powerstrokelive.app.shared.sensor.SensorStore

/**
 * Session for the Powerstroke Live Android Auto app
 *
 * Manages the lifecycle of the Android Auto experience and
 * maintains connection to the ObdService for live sensor data.
 */
class PowerstrokeSession : Session() {

    companion object {
        private const val TAG = "PowerstrokeSession"
    }

    private var obdService: ObdService? = null
    private var sensorStore: SensorStore? = null
    private var layoutRepository: LayoutRepository? = null
    private var dashboardScreen: DashboardScreen? = null
    private var isBound = false

    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            Log.d(TAG, "ObdService connected")
            val binder = service as? ObdService.LocalBinder
            obdService = binder?.getService()
            sensorStore = obdService?.getSensorStore()
            layoutRepository = obdService?.getLayoutRepository()

            // Update the dashboard screen with the sensor store and layout repository
            sensorStore?.let { store ->
                dashboardScreen?.setSensorStore(store)
            }
            layoutRepository?.let { repo ->
                dashboardScreen?.setLayoutRepository(repo)
            }
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            Log.d(TAG, "ObdService disconnected")
            obdService = null
            sensorStore = null
        }
    }

    override fun onCreateScreen(intent: Intent): Screen {
        // Bind to ObdService to get sensor data
        bindToObdService()

        // Create dashboard screen
        dashboardScreen = DashboardScreen(carContext)

        // If we already have a sensor store and layout repo, set them immediately
        sensorStore?.let { store ->
            dashboardScreen?.setSensorStore(store)
        }
        layoutRepository?.let { repo ->
            dashboardScreen?.setLayoutRepository(repo)
        }

        return dashboardScreen!!
    }

    private fun bindToObdService() {
        if (isBound) return

        try {
            val intent = Intent(carContext, ObdService::class.java)
            val bound = carContext.bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
            isBound = bound
            Log.d(TAG, "Bind to ObdService: $bound")
        } catch (e: Exception) {
            Log.e(TAG, "Failed to bind to ObdService", e)
        }
    }

    override fun onCarConfigurationChanged(newConfiguration: android.content.res.Configuration) {
        super.onCarConfigurationChanged(newConfiguration)
    }

    private val lifecycleObserver = object : DefaultLifecycleObserver {
        override fun onDestroy(owner: LifecycleOwner) {
            Log.d(TAG, "Session destroyed, cleaning up")

            // Unbind from service
            if (isBound) {
                try {
                    carContext.unbindService(serviceConnection)
                    isBound = false
                } catch (e: Exception) {
                    Log.e(TAG, "Error unbinding from ObdService", e)
                }
            }

            // Clean up screen
            dashboardScreen?.cleanup()
            dashboardScreen = null
        }
    }

    init {
        lifecycle.addObserver(lifecycleObserver)
    }
}
