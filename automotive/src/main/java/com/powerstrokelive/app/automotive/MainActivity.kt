package com.powerstrokelive.app.automotive

import android.app.Activity
import android.os.Bundle

/**
 * Placeholder Activity for automotive module
 *
 * Android Auto apps run through CarAppService, not Activities.
 * This Activity only exists to satisfy Android Studio's run configuration.
 *
 * To test Android Auto functionality:
 * 1. Install this app on your phone
 * 2. Use Desktop Head Unit (DHU) for testing
 * 3. Or connect to a real Android Auto head unit
 */
class MainActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        // Show message and close
        android.widget.Toast.makeText(
            this,
            "This is an Android Auto app. Connect to Android Auto to use it.",
            android.widget.Toast.LENGTH_LONG
        ).show()

        finish()
    }
}
