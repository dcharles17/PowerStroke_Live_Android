package com.powerstrokelive.app.automotive

import androidx.car.app.CarContext
import androidx.car.app.Screen
import androidx.car.app.model.*

/**
 * Initial navigation screen that immediately redirects to the dashboard
 *
 * This screen satisfies Android Auto's requirement for navigation apps
 * to show a NavigationTemplate, then immediately switches to the
 * telemetry dashboard.
 */
class NavigationLauncherScreen(carContext: CarContext) : Screen(carContext) {

    init {
        // Automatically navigate to dashboard after a brief moment
        screenManager.push(DashboardScreen(carContext))
    }

    override fun onGetTemplate(): Template {
        // Simple message template as placeholder
        return MessageTemplate.Builder("Loading Dashboard...")
            .setHeaderAction(Action.APP_ICON)
            .build()
    }
}
