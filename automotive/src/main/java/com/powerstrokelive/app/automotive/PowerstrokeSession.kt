package com.powerstrokelive.app.automotive

import android.content.Intent
import androidx.car.app.Screen
import androidx.car.app.Session

/**
 * Session for the Powerstroke Live Android Auto app
 *
 * Manages the lifecycle of the Android Auto experience
 */
class PowerstrokeSession : Session() {

    override fun onCreateScreen(intent: Intent): Screen {
        // Return the main dashboard screen
        return DashboardScreen(carContext)
    }
}
