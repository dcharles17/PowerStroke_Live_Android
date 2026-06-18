package com.powerstrokelive.app.automotive

import android.content.Intent
import androidx.car.app.CarAppService
import androidx.car.app.Session
import androidx.car.app.validation.HostValidator

/**
 * CarAppService for Android Auto integration
 *
 * This service provides the entry point for the Android Auto experience.
 * It displays live sensor data in a read-only, driver-safe format.
 */
class PowerstrokeCarAppService : CarAppService() {

    override fun createHostValidator(): HostValidator {
        // Allow all hosts (development mode)
        // For production, use HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
        // or create a specific allowlist
        return HostValidator.ALLOW_ALL_HOSTS_VALIDATOR
    }

    override fun onCreateSession(): Session {
        return PowerstrokeSession()
    }
}
