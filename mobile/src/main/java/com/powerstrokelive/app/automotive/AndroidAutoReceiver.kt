package com.powerstrokelive.app.automotive

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.util.Log
import androidx.car.app.connection.CarConnection

/**
 * Broadcast receiver to detect Android Auto connection
 *
 * When Android Auto connects, this receiver will start the CarAppService
 * to display the dashboard on the head unit.
 */
class AndroidAutoReceiver : BroadcastReceiver() {

    companion object {
        private const val TAG = "AndroidAutoReceiver"
        const val ACTION_AA_CONNECTED = "com.powerstrokelive.app.AA_CONNECTED"
    }

    override fun onReceive(context: Context, intent: Intent) {
        Log.d(TAG, "Received broadcast: ${intent.action}")

        when (intent.action) {
            ACTION_AA_CONNECTED -> {
                // Android Auto connected - service will handle launching the UI
                Log.i(TAG, "Android Auto connection detected")
            }
        }
    }
}
