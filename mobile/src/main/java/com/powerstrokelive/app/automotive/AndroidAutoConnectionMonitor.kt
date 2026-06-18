package com.powerstrokelive.app.automotive

import android.content.Context
import android.util.Log
import androidx.car.app.connection.CarConnection
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner

/**
 * Monitors Android Auto connection status
 *
 * This class uses the CarConnection API to detect when the device
 * connects to Android Auto. When connected, the CarAppService
 * will automatically be bound by Android Auto and display the dashboard.
 */
class AndroidAutoConnectionMonitor(
    private val context: Context
) : DefaultLifecycleObserver {

    companion object {
        private const val TAG = "AAConnectionMonitor"
    }

    private val carConnection = CarConnection(context)

    override fun onStart(owner: LifecycleOwner) {
        super.onStart(owner)

        // Observe Android Auto connection state
        carConnection.type.observe(owner) { connectionType ->
            Log.d(TAG, "Android Auto connection type: $connectionType")

            when (connectionType) {
                CarConnection.CONNECTION_TYPE_PROJECTION -> {
                    Log.i(TAG, "Android Auto projection mode detected - app is visible on head unit")
                }
                CarConnection.CONNECTION_TYPE_NATIVE -> {
                    Log.i(TAG, "Android Auto native mode detected - running on automotive OS")
                }
                CarConnection.CONNECTION_TYPE_NOT_CONNECTED -> {
                    Log.d(TAG, "Android Auto not connected")
                }
                else -> {
                    Log.d(TAG, "Unknown connection type: $connectionType")
                }
            }
        }
    }
}
