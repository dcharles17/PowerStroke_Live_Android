package com.powerstrokelive.app

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.ServiceConnection
import android.os.Bundle
import android.os.IBinder
import android.util.Log
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Build
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.outlined.Build
import androidx.compose.material.icons.outlined.Notifications
import androidx.compose.material.icons.outlined.Settings
import androidx.compose.material3.*
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.powerstrokelive.app.navigation.Route
import com.powerstrokelive.app.service.ObdService
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.sensor.SensorStore
import com.powerstrokelive.app.billing.BillingRepository
import com.powerstrokelive.app.ui.screens.*
import com.powerstrokelive.app.ui.theme.PowerstrokeLiveTheme
import com.powerstrokelive.app.util.PermissionHelper
import com.powerstrokelive.app.shared.preferences.PreferencesRepository
import com.powerstrokelive.app.shared.layout.LayoutRepository
import com.powerstrokelive.app.shared.trip.TripLoggingRepository
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import com.powerstrokelive.app.shared.diagnostics.DiagnosticsRepository
import com.powerstrokelive.app.automotive.AndroidAutoConnectionMonitor
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {

    companion object {
        private const val TAG = "Dillon"
    }

    // Android Auto connection monitor
    private lateinit var androidAutoMonitor: AndroidAutoConnectionMonitor

    // Service binding
    private var obdService: ObdService? = null
    private var serviceBound by mutableStateOf(false)

    // Preferences repository
    private lateinit var preferencesRepository: PreferencesRepository

    // Layout repository
    private lateinit var layoutRepository: LayoutRepository

    // Billing repository
    private lateinit var billingRepository: BillingRepository

    // Trip logging repository
    private lateinit var tripLoggingRepository: TripLoggingRepository

    // Vehicle profile repository
    private lateinit var vehicleProfileRepository: VehicleProfileRepository

    // Diagnostics repository
    private lateinit var diagnosticsRepository: DiagnosticsRepository

    // Permission launcher
    private val permissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestMultiplePermissions()
    ) { permissions ->
        val allGranted = permissions.values.all { it }
        if (allGranted) {
            Log.d(TAG, "All permissions granted")
            initializeService()
        } else {
            Log.w(TAG, "Some permissions were denied")
            Toast.makeText(
                this,
                "Bluetooth permissions are required for OBD connection",
                Toast.LENGTH_LONG
            ).show()
        }
    }

    // Service connection
    private val serviceConnection = object : ServiceConnection {
        override fun onServiceConnected(name: ComponentName?, service: IBinder?) {
            val binder = service as ObdService.LocalBinder
            obdService = binder.getService()
            serviceBound = true
            Log.d(TAG, "=== SERVICE CONNECTED ===")
            Log.d(TAG, "ObdService is bound: $serviceBound")
            Log.d(TAG, "BleManager available: ${obdService?.getBleManager() != null}")
        }

        override fun onServiceDisconnected(name: ComponentName?) {
            obdService = null
            serviceBound = false
            Log.d(TAG, "=== SERVICE DISCONNECTED ===")
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        // Initialize repositories
        preferencesRepository = PreferencesRepository(applicationContext)
        tripLoggingRepository = TripLoggingRepository(applicationContext)
        vehicleProfileRepository = VehicleProfileRepository(applicationContext)
        diagnosticsRepository = DiagnosticsRepository(applicationContext)
        layoutRepository = LayoutRepository(applicationContext, vehicleProfileRepository)
        billingRepository = BillingRepository(
            context = applicationContext,
            preferencesRepository = preferencesRepository,
            coroutineScope = CoroutineScope(Dispatchers.Main)
        )

        // Initialize Android Auto connection monitor
        androidAutoMonitor = AndroidAutoConnectionMonitor(applicationContext)
        lifecycle.addObserver(androidAutoMonitor)

        setContent {
            PowerstrokeLiveTheme {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    // Get sensor store and BLE manager from service
                    val sensorStore = if (serviceBound) obdService?.getSensorStore() ?: SensorStore() else SensorStore()
                    val bleManager = if (serviceBound) obdService?.getBleManager() else null

                    // Use the new MainApp composable with bottom navigation
                    MainApp(
                        sensorStore = sensorStore,
                        bleManager = bleManager,
                        preferencesRepository = preferencesRepository,
                        layoutRepository = layoutRepository,
                        billingRepository = billingRepository,
                        tripLoggingRepository = tripLoggingRepository,
                        vehicleProfileRepository = vehicleProfileRepository,
                        diagnosticsRepository = diagnosticsRepository
                    )
                }
            }
        }


        // Check permissions and initialize
        checkPermissionsAndInitialize()
    }

    override fun onStart() {
        super.onStart()
        // Bind to service if it's running
        if (serviceBound) {
            bindToService()
        }
    }

    override fun onStop() {
        super.onStop()
        // Unbind from service but keep it running
        if (serviceBound) {
            unbindService(serviceConnection)
            serviceBound = false
        }
    }

    override fun onDestroy() {
        super.onDestroy()
        // Stop service when activity is destroyed
        // TODO: Only stop if user explicitly disconnects, not on rotation/background
        // ObdService.stopService(this)
    }

    /**
     * Check if permissions are granted, request if needed
     */
    private fun checkPermissionsAndInitialize() {
        if (PermissionHelper.hasAllPermissions(this)) {
            Log.d(TAG, "All permissions already granted")
            initializeService()
        } else {
            Log.d(TAG, "Requesting permissions")
            PermissionHelper.requestPermissions(permissionLauncher, this)
        }
    }

    /**
     * Initialize and bind to ObdService
     */
    private fun initializeService() {
        // Start the service
        ObdService.startService(this)

        // Bind to the service
        bindToService()
    }

    /**
     * Bind to the ObdService
     */
    private fun bindToService() {
        val intent = Intent(this, ObdService::class.java)
        bindService(intent, serviceConnection, Context.BIND_AUTO_CREATE)
    }
}
