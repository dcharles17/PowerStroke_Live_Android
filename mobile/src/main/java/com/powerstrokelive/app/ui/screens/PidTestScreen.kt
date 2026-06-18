package com.powerstrokelive.app.ui.screens

import android.content.Context
import android.content.Intent
import android.util.Log
import android.widget.Toast
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.powerstrokelive.app.ble.BleManagerAndroid
import com.powerstrokelive.app.shared.ble.BleConnectionState
import com.powerstrokelive.app.shared.model.PidMode
import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.pid.PidResponse
import com.powerstrokelive.app.shared.pid.DidClassification
import com.powerstrokelive.app.shared.pid.DidDiscoveryEngine
import com.powerstrokelive.app.shared.pid.DiscoveryConfig
import com.powerstrokelive.app.shared.pid.DiscoveryProgress
import com.powerstrokelive.app.shared.pid.DiscoveryResult
import com.powerstrokelive.app.shared.pid.EngineState
import com.powerstrokelive.app.shared.pid.DiscoveryExport
import com.powerstrokelive.app.shared.pid.DiscoveryExporter
import com.powerstrokelive.app.shared.pid.ScanStrategy
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.FileProvider
import kotlinx.coroutines.Dispatchers
import java.io.File
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

private const val TAG = "PidTest"

/**
 * PID Testing Screen (Debug Tool)
 *
 * Use this screen to test Mode 22 PIDs with your truck to find the correct codes.
 * Works with 2017-2024 6.7L Powerstroke trucks.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun PidTestScreen(
    bleManager: BleManagerAndroid?,
    onNavigateBack: () -> Unit
) {
    val scope = rememberCoroutineScope()
    val connectionState by bleManager?.connectionState?.collectAsState()
        ?: remember { mutableStateOf(BleConnectionState.Disconnected) }

    var pidMode by remember { mutableStateOf(PidMode.MODE_22) }
    var pidCode by remember { mutableStateOf("") }
    var isLoading by remember { mutableStateOf(false) }
    var testHistory by remember { mutableStateOf<List<PidTestResult>>(emptyList()) }

    // Batch scan state
    var isBatchScanning by remember { mutableStateOf(false) }
    var batchProgress by remember { mutableStateOf(0f) }
    var batchStatus by remember { mutableStateOf("") }

    // Live polling state
    var isLivePolling by remember { mutableStateOf(false) }
    var livePollingResults by remember { mutableStateOf<Map<String, LivePidData>>(emptyMap()) }

    // DID Discovery state (uses DidDiscoveryEngine)
    var isDiscoveryRunning by remember { mutableStateOf(false) }
    var discoveryProgress by remember { mutableStateOf<DiscoveryProgress?>(null) }
    var discoveryResults by remember { mutableStateOf<List<DiscoveryResult>>(emptyList()) }

    val isConnected = connectionState is BleConnectionState.Connected

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text("PID Testing Tool") },
                navigationIcon = {
                    IconButton(onClick = onNavigateBack) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, "Back")
                    }
                },
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = if (isConnected) Color(0xFF1B5E20) else MaterialTheme.colorScheme.errorContainer
                )
            )
        }
    ) { padding ->
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            // Connection Status
            item {
                ConnectionStatusCard(connectionState)
            }

            // Quick Test: Known PIDs
            item {
                QuickTestCard(
                    isConnected = isConnected,
                    isLoading = isLoading || isBatchScanning,
                    onTestPid = { sensorId ->
                        scope.launch {
                            isLoading = true
                            val result = testSinglePid(bleManager, sensorId)
                            testHistory = listOf(result) + testHistory
                            isLoading = false
                        }
                    }
                )
            }

            // UDS DID Scanner (Ford Enhanced PIDs)
            item {
                DidScannerCard(
                    isConnected = isConnected,
                    isScanning = isBatchScanning,
                    bleManager = bleManager,
                    onScanStarted = { isBatchScanning = true },
                    onScanComplete = { results ->
                        isBatchScanning = false
                        testHistory = results + testHistory
                    },
                    onProgress = { progress, status ->
                        batchProgress = progress
                        batchStatus = status
                    }
                )
            }

            // Smart DID Discovery (uses DidDiscoveryEngine with classification)
            item {
                DidDiscoveryCard(
                    isConnected = isConnected,
                    isRunning = isDiscoveryRunning,
                    bleManager = bleManager,
                    progress = discoveryProgress,
                    results = discoveryResults,
                    onStartDiscovery = { config ->
                        scope.launch {
                            isDiscoveryRunning = true
                            discoveryResults = emptyList()
                            discoveryProgress = null

                            val engine = DidDiscoveryEngine(
                                sendCommand = { cmd ->
                                    withContext(Dispatchers.IO) {
                                        bleManager?.sendCommand(cmd)?.getOrNull()
                                    }
                                },
                                getEngineState = {
                                    // Query RPM (PID 01 0C) to check if engine is running
                                    withContext(Dispatchers.IO) {
                                        try {
                                            // Set header for Mode 01 queries (broadcast)
                                            bleManager?.sendCommand("ATSH 7DF")
                                            delay(50)

                                            val rpmResponse = bleManager?.sendCommand("01 0C")?.getOrNull()
                                            val rpm = parseRpmResponse(rpmResponse)
                                            Log.d(TAG, "Engine state check - RPM response: $rpmResponse, parsed RPM: $rpm")

                                            // Clear adapter state and wait before next commands
                                            delay(100)

                                            EngineState(
                                                voltage = null, // Not checking voltage
                                                rpm = rpm,
                                                ignitionOn = true // BLE connected = ignition on
                                            )
                                        } catch (e: Exception) {
                                            Log.e(TAG, "Failed to get engine state", e)
                                            EngineState(null, null, true)
                                        }
                                    }
                                }
                            )

                            engine.scan(config)
                                .catch { e ->
                                    Log.e(TAG, "Discovery error", e)
                                    discoveryProgress = DiscoveryProgress.Error(e.message ?: "Unknown error")
                                }
                                .collect { progress ->
                                    discoveryProgress = progress
                                    when (progress) {
                                        is DiscoveryProgress.Found -> {
                                            discoveryResults = discoveryResults + progress.result
                                        }
                                        is DiscoveryProgress.Completed -> {
                                            isDiscoveryRunning = false
                                        }
                                        is DiscoveryProgress.Error -> {
                                            isDiscoveryRunning = false
                                        }
                                        else -> {}
                                    }
                                }
                        }
                    },
                    onStopDiscovery = {
                        isDiscoveryRunning = false
                    },
                    onAddToDashboard = { result ->
                        // Convert discovery result to test result for history
                        val testResult = PidTestResult(
                            name = "Discovered: ${result.did}",
                            command = "22${result.did}",
                            rawResponse = result.rawResponse,
                            dataBytes = result.dataPreview,
                            success = true,
                            decodedValues = buildMap {
                                put("Classification", result.classification.name)
                                if (result.decodedTempF != null) {
                                    put("Temp (F)", "%.1f°F".format(result.decodedTempF))
                                }
                                if (result.decodedTempC != null) {
                                    put("Temp (C)", "%.1f°C".format(result.decodedTempC))
                                }
                            }
                        )
                        testHistory = listOf(testResult) + testHistory
                    }
                )
            }

            // EGR/EGT PID Discovery (Legacy - simpler scan)
            item {
                EgrEgtDiscoveryCard(
                    isConnected = isConnected,
                    isLoading = isLoading || isBatchScanning,
                    onTestPid = { pidCode, name ->
                        scope.launch {
                            isLoading = true
                            val result = testDiscoveryPid(bleManager, pidCode, name)
                            testHistory = listOf(result) + testHistory
                            isLoading = false
                        }
                    },
                    onScanRange = { startPid, endPid, prefix ->
                        scope.launch {
                            isBatchScanning = true
                            batchProgress = 0f
                            val results = mutableListOf<PidTestResult>()

                            val start = startPid.toInt(16)
                            val end = endPid.toInt(16)
                            val total = end - start + 1

                            for (i in start..end) {
                                val pidCode = "%04X".format(i)
                                batchStatus = "Testing $prefix $pidCode..."
                                batchProgress = (i - start + 1).toFloat() / total

                                val result = testDiscoveryPid(bleManager, pidCode, "$prefix $pidCode")
                                if (result.success) {
                                    results.add(result)
                                }
                                delay(150)
                            }

                            testHistory = results + testHistory
                            batchStatus = "Complete! Found ${results.size} responding PIDs"
                            isBatchScanning = false
                        }
                    }
                )
            }

            // High-Activity PID Formula Finder (for EGR inlet discovery)
            item {
                HighActivityFormulaCard(
                    isConnected = isConnected,
                    isLoading = isLoading || isBatchScanning,
                    bleManager = bleManager,
                    onResult = { result ->
                        testHistory = listOf(result) + testHistory
                    }
                )
            }

            // Live Polling - Find changing PIDs
            item {
                LivePollingCard(
                    isConnected = isConnected,
                    isPolling = isLivePolling,
                    liveResults = livePollingResults,
                    onStartPolling = { pidList, useFastMode ->
                        scope.launch {
                            isLivePolling = true
                            livePollingResults = pidList.associateWith { LivePidData(it) }

                            // Poll continuously until stopped
                            while (isLivePolling) {
                                pidList.forEach { pid ->
                                    if (!isLivePolling) return@forEach

                                    // Error-prone PIDs get more retries (4 attempts vs 2)
                                    // These PIDs have shown >20% error rates in testing
                                    val errorPronePids = setOf(
                                        "055E", "055D", "F459", "F462", "F467", "F45D", "F470",
                                        "F46D", "F46E", "F46F", "F481", "F482", "F483", "F484",
                                        "016E", "016D", "22DD", "22DE"
                                    )
                                    // Fast mode: fewer retries, shorter delays
                                    val maxAttempts = if (useFastMode) 1 else if (pid in errorPronePids) 4 else 2
                                    val retryDelay = if (useFastMode) 25L else if (pid in errorPronePids) 75L else 50L

                                    // Retry logic with configurable attempts
                                    var result: LivePollResult? = null
                                    var attempts = 0
                                    while (result == null && attempts < maxAttempts) {
                                        result = pollSinglePid(bleManager, pid)
                                        if (result == null && attempts < maxAttempts - 1) {
                                            delay(retryDelay) // Delay before retry
                                        }
                                        attempts++
                                    }

                                    if (result != null) {
                                        val current = livePollingResults[pid] ?: LivePidData(pid)
                                        val hasValueChanged = current.currentValue != null && current.currentValue != result.rawValue
                                        val now = System.currentTimeMillis()

                                        // Update min/max tracking
                                        val newMinValue = when {
                                            current.minValue == null -> result.rawValue
                                            result.rawValue < current.minValue -> result.rawValue
                                            else -> current.minValue
                                        }
                                        val newMaxValue = when {
                                            current.maxValue == null -> result.rawValue
                                            result.rawValue > current.maxValue -> result.rawValue
                                            else -> current.maxValue
                                        }
                                        val newMinTempF = when {
                                            current.minTempF == null -> result.tempF
                                            result.tempF < current.minTempF -> result.tempF
                                            else -> current.minTempF
                                        }
                                        val newMaxTempF = when {
                                            current.maxTempF == null -> result.tempF
                                            result.tempF > current.maxTempF -> result.tempF
                                            else -> current.maxTempF
                                        }

                                        val updated = current.copy(
                                            currentValue = result.rawValue,
                                            currentTemp = result.decodedTemp,
                                            pollCount = current.pollCount + 1,
                                            hasChanged = hasValueChanged,
                                            changeCount = if (hasValueChanged) current.changeCount + 1 else current.changeCount,
                                            lastError = null,
                                            minValue = newMinValue,
                                            maxValue = newMaxValue,
                                            minTempF = newMinTempF,
                                            maxTempF = newMaxTempF,
                                            successCount = current.successCount + 1,
                                            lastUpdateTime = now
                                        )
                                        livePollingResults = livePollingResults + (pid to updated)
                                    } else {
                                        val current = livePollingResults[pid] ?: LivePidData(pid)
                                        livePollingResults = livePollingResults + (pid to current.copy(
                                            lastError = "ERR",
                                            pollCount = current.pollCount + 1,
                                            errorCount = current.errorCount + 1,
                                            lastUpdateTime = System.currentTimeMillis()
                                        ))
                                    }
                                    delay(if (useFastMode) 50L else 100L) // Delay between each PID
                                }
                                delay(if (useFastMode) 75L else 200L) // Delay between full cycles
                            }
                        }
                    },
                    onStopPolling = {
                        isLivePolling = false
                    }
                )
            }

            // Manual PID Entry
            item {
                ManualPidCard(
                    pidMode = pidMode,
                    pidCode = pidCode,
                    isConnected = isConnected,
                    isLoading = isLoading || isBatchScanning,
                    onModeChange = { pidMode = it },
                    onCodeChange = { pidCode = it.uppercase().filter { c -> c.isDigit() || c in 'A'..'F' } },
                    onSend = {
                        scope.launch {
                            isLoading = true
                            val result = testManualPid(bleManager, pidMode, pidCode)
                            testHistory = listOf(result) + testHistory
                            isLoading = false
                        }
                    }
                )
            }

            // Batch Scan All Known PIDs
            item {
                BatchScanCard(
                    isConnected = isConnected,
                    isScanning = isBatchScanning,
                    progress = batchProgress,
                    status = batchStatus,
                    onStartScan = {
                        scope.launch {
                            isBatchScanning = true
                            batchProgress = 0f
                            val results = mutableListOf<PidTestResult>()

                            val sensorsToTest = SensorId.entries.toList()
                            sensorsToTest.forEachIndexed { index, sensorId ->
                                batchStatus = "Testing ${sensorId.displayName}..."
                                batchProgress = (index + 1).toFloat() / sensorsToTest.size

                                val result = testSinglePid(bleManager, sensorId)
                                results.add(result)

                                // Small delay between requests
                                delay(150)
                            }

                            testHistory = results.sortedByDescending { it.success } + testHistory
                            batchStatus = "Complete! ${results.count { it.success }}/${results.size} PIDs responded"
                            isBatchScanning = false
                        }
                    }
                )
            }

            // Results Header
            if (testHistory.isNotEmpty()) {
                item {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Text(
                            "Test Results (${testHistory.size})",
                            style = MaterialTheme.typography.titleMedium
                        )
                        TextButton(onClick = { testHistory = emptyList() }) {
                            Text("Clear")
                        }
                    }
                }
            }

            // Results List
            items(testHistory) { result ->
                PidResultCard(result)
            }

            // Reference Card
            item {
                ReferenceCard()
            }
        }
    }
}

@Composable
private fun ConnectionStatusCard(state: BleConnectionState) {
    val (color, text) = when (state) {
        is BleConnectionState.Connected -> Color(0xFF4CAF50) to "Connected to ${state.deviceName}"
        is BleConnectionState.Connecting -> Color(0xFFFF9800) to "Connecting..."
        is BleConnectionState.Scanning -> Color(0xFF2196F3) to "Scanning..."
        is BleConnectionState.Disconnected -> Color(0xFFF44336) to "Disconnected - Connect to OBD first"
        is BleConnectionState.Error -> Color(0xFFF44336) to "Error: ${state.message}"
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = color.copy(alpha = 0.15f))
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, color = color, fontWeight = FontWeight.Medium)
        }
    }
}

@Composable
private fun QuickTestCard(
    isConnected: Boolean,
    isLoading: Boolean,
    onTestPid: (SensorId) -> Unit
) {
    Card {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Quick Test - Common PIDs", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            // Quick test buttons for common sensors
            val quickPids = listOf(
                SensorId.OIL_TEMP,
                SensorId.COOLANT_TEMP,
                SensorId.TRANS_TEMP,
                SensorId.BOOST,
                SensorId.INTAKE_AIR_TEMP_1,
                SensorId.EGR_COOLER_INLET
            )

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                quickPids.forEach { sensorId ->
                    OutlinedButton(
                        onClick = { onTestPid(sensorId) },
                        enabled = isConnected && !isLoading
                    ) {
                        Text(sensorId.displayName, fontSize = 12.sp)
                    }
                }
            }
        }
    }
}

@Composable
private fun EgrEgtDiscoveryCard(
    isConnected: Boolean,
    isLoading: Boolean,
    onTestPid: (pidCode: String, name: String) -> Unit,
    onScanRange: (startPid: String, endPid: String, prefix: String) -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.tertiaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("EGR/EGT PID Discovery", style = MaterialTheme.typography.titleMedium)
            Text(
                "Find EGRCIT and other EGR sensors. Test PIDs near known EGR/EGT codes.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onTertiaryContainer.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Known EGR PIDs for reference
            Text("Known EGR PIDs:", style = MaterialTheme.typography.labelMedium)
            Text(
                "F40C = EGR Inlet (~394°F idle, >1500°F WOT)\nF46B = EGR Cooler Outlet (EGRT11)\nF478 = EGT sensors (exhaust path)",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Section: EGRCIT Candidate PIDs
            Text("EGRCIT Candidates:", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                // Primary candidate - F40C (best match: ~394°F idle, >1500°F WOT)
                Button(
                    onClick = { onTestPid("F40C", "EGR Inlet F40C") },
                    enabled = isConnected && !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    ),
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("F40C (×0.18-40)", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                // Secondary candidate - 055E with thermistor formula
                OutlinedButton(
                    onClick = { onTestPid("055E", "EGRCIT? 055E") },
                    enabled = isConnected && !isLoading,
                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp)
                ) {
                    Text("055E (thermistor)", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
                // F480 for comparison
                OutlinedButton(
                    onClick = { onTestPid("F480", "EGRCIT? F480") },
                    enabled = isConnected && !isLoading,
                    contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                ) {
                    Text("F480", fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Section: Near F46B (EGR Cooler Outlet)
            Text("Near F46B (EGR Cooler):", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("F46A", "F46B", "F46C", "F46D", "F46E", "F46F").forEach { pid ->
                    OutlinedButton(
                        onClick = { onTestPid(pid, "EGR? $pid") },
                        enabled = isConnected && !isLoading,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(pid, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Section: Near F481 (EGR Inlet?)
            Text("Near F481 (EGR Inlet?):", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("F47F", "F480", "F481", "F482", "F483", "F484", "F485").forEach { pid ->
                    OutlinedButton(
                        onClick = { onTestPid(pid, "EGR? $pid") },
                        enabled = isConnected && !isLoading,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(pid, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Section: Near F478 (EGT sensors)
            Text("Near F478 (EGT/Exhaust):", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                listOf("F475", "F476", "F477", "F478", "F479", "F47A", "F47B").forEach { pid ->
                    OutlinedButton(
                        onClick = { onTestPid(pid, "EGT? $pid") },
                        enabled = isConnected && !isLoading,
                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                    ) {
                        Text(pid, fontSize = 11.sp, fontFamily = FontFamily.Monospace)
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scan range buttons
            Text("Scan Ranges:", style = MaterialTheme.typography.labelMedium)
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Primary recommended range - F468-F4A0 (comprehensive EGR/temp)
                Button(
                    onClick = { onScanRange("F468", "F4A0", "EGR") },
                    enabled = isConnected && !isLoading,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = MaterialTheme.colorScheme.primary
                    )
                ) {
                    Text("F468-F4A0", fontSize = 11.sp)
                }
                // F40x range for EGR inlet (F40C)
                OutlinedButton(
                    onClick = { onScanRange("F400", "F41F", "F40x") },
                    enabled = isConnected && !isLoading
                ) {
                    Text("F400-F41F", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { onScanRange("F460", "F48F", "EGR/EGT") },
                    enabled = isConnected && !isLoading
                ) {
                    Text("F460-F48F", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { onScanRange("F46A", "F46F", "EGR") },
                    enabled = isConnected && !isLoading
                ) {
                    Text("F46A-F46F", fontSize = 11.sp)
                }
                OutlinedButton(
                    onClick = { onScanRange("F47F", "F485", "EGR") },
                    enabled = isConnected && !isLoading
                ) {
                    Text("F47F-F485", fontSize = 11.sp)
                }
            }
        }
    }
}

@Composable
private fun ManualPidCard(
    pidMode: PidMode,
    pidCode: String,
    isConnected: Boolean,
    isLoading: Boolean,
    onModeChange: (PidMode) -> Unit,
    onCodeChange: (String) -> Unit,
    onSend: () -> Unit
) {
    Card {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Manual PID Test", style = MaterialTheme.typography.titleMedium)
            Spacer(modifier = Modifier.height(8.dp))

            // Mode selection
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                FilterChip(
                    selected = pidMode == PidMode.MODE_01,
                    onClick = { onModeChange(PidMode.MODE_01) },
                    label = { Text("Mode 01") }
                )
                FilterChip(
                    selected = pidMode == PidMode.MODE_22,
                    onClick = { onModeChange(PidMode.MODE_22) },
                    label = { Text("Mode 22 (Ford)") }
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            Row(
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                OutlinedTextField(
                    value = pidCode,
                    onValueChange = onCodeChange,
                    label = { Text("PID (Hex)") },
                    placeholder = { Text("F45C") },
                    modifier = Modifier.weight(1f),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Text,
                        capitalization = KeyboardCapitalization.Characters
                    ),
                    singleLine = true
                )

                Button(
                    onClick = onSend,
                    enabled = isConnected && !isLoading && pidCode.isNotEmpty()
                ) {
                    if (isLoading) {
                        CircularProgressIndicator(
                            modifier = Modifier.size(20.dp),
                            strokeWidth = 2.dp
                        )
                    } else {
                        Icon(Icons.Default.PlayArrow, "Send")
                    }
                }
            }

            Text(
                "Command will be: ${pidMode.code} $pidCode",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BatchScanCard(
    isConnected: Boolean,
    isScanning: Boolean,
    progress: Float,
    status: String,
    onStartScan: () -> Unit
) {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.primaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Scan All Known PIDs", style = MaterialTheme.typography.titleMedium)
            Text(
                "Tests all ${SensorId.entries.size} defined PIDs to see which ones your truck supports",
                style = MaterialTheme.typography.bodySmall
            )

            Spacer(modifier = Modifier.height(12.dp))

            if (isScanning) {
                LinearProgressIndicator(
                    progress = { progress },
                    modifier = Modifier.fillMaxWidth()
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(status, style = MaterialTheme.typography.bodySmall)
            } else {
                Button(
                    onClick = onStartScan,
                    enabled = isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Start Full Scan")
                }
                if (status.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(status, style = MaterialTheme.typography.bodySmall)
                }
            }
        }
    }
}

@Composable
private fun PidResultCard(result: PidTestResult) {
    val backgroundColor = when {
        result.success -> Color(0xFF4CAF50).copy(alpha = 0.1f)
        result.error?.contains("NO DATA") == true -> Color(0xFFFF9800).copy(alpha = 0.1f)
        else -> Color(0xFFF44336).copy(alpha = 0.1f)
    }

    Card(
        colors = CardDefaults.cardColors(containerColor = backgroundColor)
    ) {
        Column(modifier = Modifier.padding(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    result.name,
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    if (result.success) "OK" else "FAIL",
                    color = if (result.success) Color(0xFF4CAF50) else Color(0xFFF44336),
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(4.dp))

            // Command sent
            Text(
                "CMD: ${result.command}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )

            // Raw response
            Text(
                "RAW: ${result.rawResponse}",
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )

            // Parsed data bytes
            if (result.dataBytes.isNotEmpty()) {
                Text(
                    "DATA: ${result.dataBytes}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF2196F3)
                )
            }

            // Decoded values
            if (result.decodedValues.isNotEmpty()) {
                Spacer(modifier = Modifier.height(4.dp))
                result.decodedValues.forEach { (formula, value) ->
                    Text(
                        "$formula = $value",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        color = Color(0xFF4CAF50)
                    )
                }
            }

            // Error
            result.error?.let { error ->
                Text(
                    "ERROR: $error",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFFF44336)
                )
            }
        }
    }
}

@Composable
private fun ReferenceCard() {
    Card(
        colors = CardDefaults.cardColors(
            containerColor = MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("Expected Values Reference", style = MaterialTheme.typography.titleSmall)
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                """
                |Oil Temp: 60-120°C (140-250°F)
                |Trans Temp: 60-100°C (140-212°F)
                |Coolant: 85-105°C (185-220°F)
                |Intake Air: 20-60°C (68-140°F)
                |Boost: 0-40 PSI (0-276 kPa)
                |
                |EGR TEMPS (cooler system):
                |EGRCIT (Inlet): 200-500°C (hot exhaust IN)
                |EGRCOT (Outlet): 100-200°C (cooled OUT)
                |F46B = Outlet (EGRT11) - confirmed
                |
                |EGT TEMPS (exhaust path):
                |Post Turbo: 200-600°C normal
                |During Regen: 500-700°C
                """.trimMargin(),
                style = MaterialTheme.typography.bodySmall,
                fontFamily = FontFamily.Monospace
            )
        }
    }
}

/**
 * Test a single known SensorId
 */
private suspend fun testSinglePid(
    bleManager: BleManagerAndroid?,
    sensorId: SensorId
): PidTestResult = withContext(Dispatchers.IO) {
    val command = "${sensorId.mode.code} ${sensorId.pidCode}"

    Log.d(TAG, "========================================")
    Log.d(TAG, "Testing: ${sensorId.displayName}")
    Log.d(TAG, "PID: ${sensorId.mode.code} ${sensorId.pidCode}")
    Log.d(TAG, "Command: $command")

    if (bleManager == null) {
        Log.e(TAG, "BleManager is null!")
        return@withContext PidTestResult(
            name = sensorId.displayName,
            command = command,
            rawResponse = "",
            dataBytes = "",
            success = false,
            error = "BLE not initialized"
        )
    }

    try {
        val result = bleManager.sendCommand(command)

        if (result.isSuccess) {
            val rawResponse = result.getOrNull() ?: ""
            Log.d(TAG, "Raw response: $rawResponse")

            val parsed = PidResponse.parse(rawResponse)
            val dataBytes = parsed?.data?.joinToString(" ") { "%02X".format(it) } ?: ""

            Log.d(TAG, "Parsed mode: ${parsed?.mode}")
            Log.d(TAG, "Parsed PID: ${parsed?.pid}")
            Log.d(TAG, "Data bytes: $dataBytes")
            Log.d(TAG, "Is valid: ${parsed?.isValid}")

            val success = parsed?.isValid == true && parsed.data.isNotEmpty()

            // Try common decoding formulas
            val decodedValues = mutableMapOf<String, String>()
            if (parsed?.data?.isNotEmpty() == true) {
                val a = parsed.data[0].toInt() and 0xFF

                // A - 40 (common temp formula)
                decodedValues["A-40"] = "${a - 40}C / ${((a - 40) * 9/5) + 32}F"

                // Direct A value
                decodedValues["A"] = "$a"

                // If we have 2+ bytes
                if (parsed.data.size >= 2) {
                    val b = parsed.data[1].toInt() and 0xFF

                    // B - 40
                    decodedValues["B-40"] = "${b - 40}C"

                    // (A*256 + B) / 100
                    val ab = (a * 256) + b
                    decodedValues["(A*256+B)/100"] = "${ab / 100.0}"

                    // Signed A for trans temp: ((SIGNED(A)*256)+B)*(5/80)
                    val signedA = parsed.data[0].toInt() // Already signed in Kotlin
                    val transTemp = ((signedA * 256) + b) * (5.0 / 80.0)
                    decodedValues["Trans formula"] = "${"%.1f".format(transTemp)}C"
                }
            }

            Log.d(TAG, "Decoded values: $decodedValues")
            Log.d(TAG, "========================================")

            PidTestResult(
                name = sensorId.displayName,
                command = command,
                rawResponse = rawResponse,
                dataBytes = dataBytes,
                success = success,
                decodedValues = decodedValues,
                error = if (!success) "No valid data" else null
            )
        } else {
            val error = result.exceptionOrNull()?.message ?: "Unknown error"
            Log.e(TAG, "Command failed: $error")
            PidTestResult(
                name = sensorId.displayName,
                command = command,
                rawResponse = "",
                dataBytes = "",
                success = false,
                error = error
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Exception testing PID", e)
        PidTestResult(
            name = sensorId.displayName,
            command = command,
            rawResponse = "",
            dataBytes = "",
            success = false,
            error = e.message ?: "Exception"
        )
    }
}

/**
 * Test a discovery PID (not in SensorId enum)
 */
private suspend fun testDiscoveryPid(
    bleManager: BleManagerAndroid?,
    pidCode: String,
    name: String
): PidTestResult = withContext(Dispatchers.IO) {
    val command = "22 $pidCode"

    Log.d(TAG, "========================================")
    Log.d(TAG, "Discovery PID Test: $name")
    Log.d(TAG, "Command: $command")

    if (bleManager == null) {
        return@withContext PidTestResult(
            name = name,
            command = command,
            rawResponse = "",
            dataBytes = "",
            success = false,
            error = "BLE not initialized"
        )
    }

    try {
        val result = bleManager.sendCommand(command)

        if (result.isSuccess) {
            val rawResponse = result.getOrNull() ?: ""
            Log.d(TAG, "Raw response: $rawResponse")

            val parsed = PidResponse.parse(rawResponse)
            val dataBytes = parsed?.data?.joinToString(" ") { "%02X".format(it) } ?: ""

            Log.d(TAG, "Parsed: mode=${parsed?.mode}, pid=${parsed?.pid}, data=$dataBytes")

            val success = parsed?.isValid == true && parsed.data.isNotEmpty()

            // Try multiple decode formulas for temperature discovery
            val decodedValues = mutableMapOf<String, String>()
            if (parsed?.data?.isNotEmpty() == true) {
                val a = parsed.data[0].toInt() and 0xFF

                // Common temp formulas
                decodedValues["A-40"] = "${a - 40}°C / ${((a - 40) * 9/5) + 32}°F"
                decodedValues["A"] = "$a"

                if (parsed.data.size >= 2) {
                    val b = parsed.data[1].toInt() and 0xFF

                    // B - 40 (IAT style)
                    decodedValues["B-40"] = "${b - 40}°C"

                    // (((A*256)+B)*0.007)-40 (EGRT11/F46B formula - outputs °F)
                    val egrtFormula = (((a * 256) + b) * 0.007) - 40.0
                    decodedValues["EGRT formula"] = "${"%.1f".format(egrtFormula)}°F / ${"%.1f".format((egrtFormula - 32) * 5/9)}°C"

                    // (((A*256)+B)*0.18)-40 (EGT formula - outputs °F)
                    val egtFormula = (((a * 256) + b) * 0.18) - 40.0
                    decodedValues["EGT formula"] = "${"%.1f".format(egtFormula)}°F / ${"%.1f".format((egtFormula - 32) * 5/9)}°C"

                    // (A*256)+B raw
                    decodedValues["(A*256)+B"] = "${(a * 256) + b}"

                    // Thermistor formula for 055E EGRCIT:
                    // raw = (256*A)+B, V = raw * 0.00097285
                    // R = 1164.26 * V / (4.98 - V)
                    // temp = 0.0004 * R² + 1.107 * R - 237.33
                    val raw = (a * 256) + b
                    val voltage = raw * 0.00097285
                    if (voltage < 4.98) {  // Avoid division by zero
                        val resistance = 1164.26 * voltage / (4.98 - voltage)
                        val thermistorTemp = 0.0004 * resistance * resistance + 1.107 * resistance - 237.33
                        if (thermistorTemp in 0.0..2000.0) {
                            val thermistorF = thermistorTemp * 9/5 + 32
                            decodedValues["Thermistor (055E)"] = "${"%.1f".format(thermistorTemp)}°C / ${"%.1f".format(thermistorF)}°F"
                        }
                    }
                }

                if (parsed.data.size >= 3) {
                    val b = parsed.data[1].toInt() and 0xFF
                    val c = parsed.data[2].toInt() and 0xFF

                    // C - 40 (ECT2 style)
                    decodedValues["C-40"] = "${c - 40}°C"

                    // EGT BC formula (Post Turbo EGT11)
                    val egtBc = (((b * 256) + c) * 0.18) - 40.0
                    decodedValues["EGT B,C"] = "${"%.1f".format(egtBc)}°F"
                }
            }

            Log.d(TAG, "Decoded values: $decodedValues")
            Log.d(TAG, "========================================")

            PidTestResult(
                name = name,
                command = command,
                rawResponse = rawResponse,
                dataBytes = dataBytes,
                success = success,
                decodedValues = decodedValues,
                error = if (!success) rawResponse.ifEmpty { "No response" } else null
            )
        } else {
            val error = result.exceptionOrNull()?.message ?: "Unknown error"
            Log.e(TAG, "Command failed: $error")
            PidTestResult(
                name = name,
                command = command,
                rawResponse = "",
                dataBytes = "",
                success = false,
                error = error
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Exception", e)
        PidTestResult(
            name = name,
            command = command,
            rawResponse = "",
            dataBytes = "",
            success = false,
            error = e.message
        )
    }
}

/**
 * Test a manual PID entry
 */
private suspend fun testManualPid(
    bleManager: BleManagerAndroid?,
    mode: PidMode,
    pidCode: String
): PidTestResult = withContext(Dispatchers.IO) {
    val command = "${mode.code} $pidCode"

    Log.d(TAG, "========================================")
    Log.d(TAG, "Manual PID Test")
    Log.d(TAG, "Command: $command")

    if (bleManager == null) {
        return@withContext PidTestResult(
            name = "Manual: $pidCode",
            command = command,
            rawResponse = "",
            dataBytes = "",
            success = false,
            error = "BLE not initialized"
        )
    }

    try {
        val result = bleManager.sendCommand(command)

        if (result.isSuccess) {
            val rawResponse = result.getOrNull() ?: ""
            Log.d(TAG, "Raw response: $rawResponse")

            val parsed = PidResponse.parse(rawResponse)
            val dataBytes = parsed?.data?.joinToString(" ") { "%02X".format(it) } ?: ""

            Log.d(TAG, "Parsed: mode=${parsed?.mode}, pid=${parsed?.pid}, data=$dataBytes")

            val success = parsed?.isValid == true && parsed.data.isNotEmpty()

            // Decode attempts
            val decodedValues = mutableMapOf<String, String>()
            if (parsed?.data?.isNotEmpty() == true) {
                val a = parsed.data[0].toInt() and 0xFF
                decodedValues["A-40"] = "${a - 40}C / ${((a - 40) * 9/5) + 32}F"
                decodedValues["A"] = "$a"

                if (parsed.data.size >= 2) {
                    val b = parsed.data[1].toInt() and 0xFF
                    decodedValues["B-40"] = "${b - 40}C"
                    decodedValues["(A*256+B)"] = "${(a * 256) + b}"
                }
            }

            Log.d(TAG, "========================================")

            PidTestResult(
                name = "Manual: $pidCode",
                command = command,
                rawResponse = rawResponse,
                dataBytes = dataBytes,
                success = success,
                decodedValues = decodedValues,
                error = if (!success) rawResponse.ifEmpty { "No response" } else null
            )
        } else {
            val error = result.exceptionOrNull()?.message ?: "Unknown error"
            Log.e(TAG, "Command failed: $error")
            PidTestResult(
                name = "Manual: $pidCode",
                command = command,
                rawResponse = "",
                dataBytes = "",
                success = false,
                error = error
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Exception", e)
        PidTestResult(
            name = "Manual: $pidCode",
            command = command,
            rawResponse = "",
            dataBytes = "",
            success = false,
            error = e.message
        )
    }
}

/**
 * Result of a PID test
 */
private data class PidTestResult(
    val name: String,
    val command: String,
    val rawResponse: String,
    val dataBytes: String,
    val success: Boolean,
    val decodedValues: Map<String, String> = emptyMap(),
    val error: String? = null
)

/**
 * Data for live polling tracking
 */
private data class LivePidData(
    val pid: String,
    val currentValue: Int? = null,
    val currentTemp: String? = null,
    val pollCount: Int = 0,
    val changeCount: Int = 0,
    val hasChanged: Boolean = false,
    val lastError: String? = null,
    // Min/Max tracking
    val minValue: Int? = null,
    val maxValue: Int? = null,
    val minTempF: Double? = null,
    val maxTempF: Double? = null,
    // Error tracking for reliability
    val errorCount: Int = 0,
    val successCount: Int = 0,
    // Timing tracking for updates/second
    val firstPollTime: Long = System.currentTimeMillis(),
    val lastUpdateTime: Long = System.currentTimeMillis()
) {
    // Calculate updates per second (changes per second)
    val updatesPerSecond: Double
        get() {
            val elapsedSeconds = (lastUpdateTime - firstPollTime) / 1000.0
            return if (elapsedSeconds > 0.5) changeCount / elapsedSeconds else 0.0
        }

    // Calculate success rate percentage
    val successRate: Int
        get() = if (pollCount > 0) (successCount * 100 / pollCount) else 0

    // Calculate polls per second (responsiveness)
    val pollsPerSecond: Double
        get() {
            val elapsedSeconds = (lastUpdateTime - firstPollTime) / 1000.0
            return if (elapsedSeconds > 0.5) successCount / elapsedSeconds else 0.0
        }
}

/**
 * Result from polling a single PID
 */
private data class LivePollResult(
    val rawValue: Int,
    val decodedTemp: String,
    val tempF: Double  // For min/max tracking
)

/**
 * Live Polling Card - continuously poll PIDs to find changing values
 */
@Composable
private fun LivePollingCard(
    isConnected: Boolean,
    isPolling: Boolean,
    liveResults: Map<String, LivePidData>,
    onStartPolling: (List<String>, Boolean) -> Unit,
    onStopPolling: () -> Unit
) {
    // PID groups for EGR inlet discovery
    var selectedGroup by remember { mutableStateOf(0) }
    var fastMode by remember { mutableStateOf(false) } // Faster polling for reliability testing

    val pidGroups = remember {
        listOf(
            // Group 0: FAST & RELIABLE - PIDs known to update quickly with low errors
            "Fast & Reliable" to listOf(
                "F45C", "F468", "F446", "F467", "F461", "F470",
                "F46B", "F477", "F480", "1E1C"
            ),
            // Group 1: LOW ERROR - Focus on F461 (8% ERR) and nearby reliable PIDs
            "Low Error (F461)" to listOf(
                "F461", "F460", "F462", "F463", "F464", "F465",
                "F46B", "0560", "F470"
            ),
            // Group 2: TOP CANDIDATES - Most promising from testing
            "TOP Candidates" to listOf(
                "F40C", "F467", "F459", "F470", "F46B", "F461", "F462",
                "055E", "055D", "0560", "F45D"
            ),
            // Group 3: Confirmed working temps - baseline comparison
            "Known Working" to listOf(
                "F45C", "F467", "F468", "F446", "F477", "F46B", "F480"
            ),
            // Group 4: FULL F45x SCAN - Oil temp area, comprehensive
            "Full F45x" to listOf(
                "F450", "F451", "F452", "F453", "F454", "F455", "F456", "F457",
                "F458", "F459", "F45A", "F45B", "F45C", "F45D", "F45E", "F45F"
            ),
            // Group 5: FULL F46x SCAN - EGR/temp area
            "Full F46x" to listOf(
                "F460", "F461", "F462", "F463", "F464", "F465", "F466", "F467",
                "F468", "F469", "F46A", "F46B", "F46C", "F46D", "F46E", "F46F"
            ),
            // Group 6: FULL F47x SCAN - EGT area
            "Full F47x" to listOf(
                "F470", "F471", "F472", "F473", "F474", "F475", "F476", "F477",
                "F478", "F479", "F47A", "F47B", "F47C", "F47D", "F47E", "F47F"
            ),
            // Group 7: FULL F48x SCAN - Extended EGR
            "Full F48x" to listOf(
                "F480", "F481", "F482", "F483", "F484", "F485", "F486", "F487",
                "F488", "F489", "F48A", "F48B", "F48C", "F48D", "F48E", "F48F"
            ),
            // Group 8: FULL F49x SCAN - Unexplored
            "Full F49x" to listOf(
                "F490", "F491", "F492", "F493", "F494", "F495", "F496", "F497",
                "F498", "F499", "F49A", "F49B", "F49C", "F49D", "F49E", "F49F"
            ),
            // Group 9: FULL F44x SCAN - Some Fords use for temps
            "Full F44x" to listOf(
                "F440", "F441", "F442", "F443", "F444", "F445", "F446", "F447",
                "F448", "F449", "F44A", "F44B", "F44C", "F44D", "F44E", "F44F"
            ),
            // Group 10: FULL F43x SCAN - Unexplored lower range
            "Full F43x" to listOf(
                "F430", "F431", "F432", "F433", "F434", "F435", "F436", "F437",
                "F438", "F439", "F43A", "F43B", "F43C", "F43D", "F43E", "F43F"
            ),
            // Group 11: FULL F40x SCAN - Contains F40C (EGR inlet candidate)
            "Full F40x (EGR)" to listOf(
                "F400", "F401", "F402", "F403", "F404", "F405", "F406", "F407",
                "F408", "F409", "F40A", "F40B", "F40C", "F40D", "F40E", "F40F"
            ),
            // Group 12: 05xx Range A - Alternate sensor PIDs
            "05xx Range A" to listOf(
                "0540", "0541", "0542", "0543", "0544", "0545", "0546", "0547",
                "0548", "0549", "054A", "054B", "054C", "054D", "054E", "054F"
            ),
            // Group 12: 05xx Range B - More alternates (055x showed promise)
            "05xx Range B" to listOf(
                "0550", "0551", "0552", "0553", "0554", "0555", "0556", "0557",
                "0558", "0559", "055A", "055B", "055C", "055D", "055E", "055F"
            ),
            // Group 13: 05xx Range C - 056x continuation
            "05xx Range C" to listOf(
                "0560", "0561", "0562", "0563", "0564", "0565", "0566", "0567",
                "0568", "0569", "056A", "056B", "056C", "056D", "056E", "056F"
            ),
            // Group 14: 01xx Range - Forum PIDs (016B = EGR temp)
            "01xx Range" to listOf(
                "0160", "0161", "0162", "0163", "0164", "0165", "0166", "0167",
                "0168", "0169", "016A", "016B", "016C", "016D", "016E", "016F"
            ),
            // Group 15: 04xx Range A - Pressure/misc
            "04xx Range A" to listOf(
                "0420", "0421", "0422", "0423", "0424", "0425", "0426", "0427",
                "0428", "0429", "042A", "042B", "042C", "042D", "042E", "042F"
            ),
            // Group 16: 04xx Range B
            "04xx Range B" to listOf(
                "0430", "0431", "0432", "0433", "0434", "0435", "0436", "0437",
                "0438", "0439", "043A", "043B", "043C", "043D", "043E", "043F"
            ),
            // Group 17: 04xx Range C - 048x
            "04xx Range C" to listOf(
                "0480", "0481", "0482", "0483", "0484", "0485", "0486", "0487",
                "0488", "0489", "048A", "048B", "048C", "048D", "048E", "048F"
            ),
            // Group 18: 06xx Range - More alternates
            "06xx Range" to listOf(
                "0640", "0641", "0642", "0643", "0644", "0645", "0646", "0647",
                "0648", "0649", "064A", "064B", "064C", "064D", "064E", "064F"
            ),
            // Group 19: 03xx Range - Early PIDs
            "03xx Range" to listOf(
                "03C0", "03C1", "03C2", "03C3", "03C4", "03C5", "03C6", "03C7",
                "03C8", "03C9", "03CA", "03CB", "03CC", "03CD", "03CE", "03CF"
            ),
            // Group 20: 1Exx Range - Trans temps area
            "1Exx Range" to listOf(
                "1E10", "1E11", "1E12", "1E13", "1E14", "1E15", "1E16", "1E17",
                "1E18", "1E19", "1E1A", "1E1B", "1E1C", "1E1D", "1E1E", "1E1F"
            ),
            // Group 21: 1Exx Range B - More trans area
            "1Exx Range B" to listOf(
                "1E20", "1E21", "1E22", "1E23", "1E24", "1E25", "1E26", "1E27",
                "1E28", "1E29", "1E2A", "1E2B", "1E2C", "1E2D", "1E2E", "1E2F"
            ),
            // Group 22: F4Ax Range - Between F49x and F4Bx
            "Full F4Ax" to listOf(
                "F4A0", "F4A1", "F4A2", "F4A3", "F4A4", "F4A5", "F4A6", "F4A7",
                "F4A8", "F4A9", "F4AA", "F4AB", "F4AC", "F4AD", "F4AE", "F4AF"
            ),
            // Group 23: F4Bx Range
            "Full F4Bx" to listOf(
                "F4B0", "F4B1", "F4B2", "F4B3", "F4B4", "F4B5", "F4B6", "F4B7",
                "F4B8", "F4B9", "F4BA", "F4BB", "F4BC", "F4BD", "F4BE", "F4BF"
            ),
            // Group 24: 22xx Range - Alternate service PIDs
            "22xx Range" to listOf(
                "22D0", "22D1", "22D2", "22D3", "22D4", "22D5", "22D6", "22D7",
                "22D8", "22D9", "22DA", "22DB", "22DC", "22DD", "22DE", "22DF"
            ),
            // Group 25: DPF/Regen PIDs - F4Cx range
            "Full F4Cx (DPF)" to listOf(
                "F4C0", "F4C1", "F4C2", "F4C3", "F4C4", "F4C5", "F4C6", "F4C7",
                "F4C8", "F4C9", "F4CA", "F4CB", "F4CC", "F4CD", "F4CE", "F4CF"
            ),
            // Group 26: F4Dx Range
            "Full F4Dx" to listOf(
                "F4D0", "F4D1", "F4D2", "F4D3", "F4D4", "F4D5", "F4D6", "F4D7",
                "F4D8", "F4D9", "F4DA", "F4DB", "F4DC", "F4DD", "F4DE", "F4DF"
            ),
            // Group 27: F4Ex Range
            "Full F4Ex" to listOf(
                "F4E0", "F4E1", "F4E2", "F4E3", "F4E4", "F4E5", "F4E6", "F4E7",
                "F4E8", "F4E9", "F4EA", "F4EB", "F4EC", "F4ED", "F4EE", "F4EF"
            ),
            // Group 28: F4Fx Range - End of F4xx
            "Full F4Fx" to listOf(
                "F4F0", "F4F1", "F4F2", "F4F3", "F4F4", "F4F5", "F4F6", "F4F7",
                "F4F8", "F4F9", "F4FA", "F4FB", "F4FC", "F4FD", "F4FE", "F4FF"
            ),
            // Group 29: F40x-F42x - Lower F4xx range
            "F40x-F41x" to listOf(
                "F400", "F401", "F402", "F403", "F404", "F405", "F406", "F407",
                "F410", "F411", "F412", "F413", "F414", "F415", "F416", "F417"
            ),
            // Group 30: F42x Range
            "Full F42x" to listOf(
                "F420", "F421", "F422", "F423", "F424", "F425", "F426", "F427",
                "F428", "F429", "F42A", "F42B", "F42C", "F42D", "F42E", "F42F"
            )
        )
    }

    val candidatePids = pidGroups[selectedGroup].second

    Card(
        colors = CardDefaults.cardColors(
            containerColor = if (isPolling) Color(0xFF1B5E20).copy(alpha = 0.2f)
            else MaterialTheme.colorScheme.secondaryContainer
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Live PID Polling", style = MaterialTheme.typography.titleMedium)
                if (isPolling) {
                    Text(
                        "LIVE",
                        color = Color(0xFF4CAF50),
                        fontWeight = FontWeight.Bold,
                        fontSize = 12.sp
                    )
                }
            }

            Text(
                "Poll multiple PIDs continuously to find which ones change while driving",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSecondaryContainer.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // PID Group selector (only when not polling)
            if (!isPolling) {
                Text("Select PID Group:", style = MaterialTheme.typography.labelMedium)
                Spacer(modifier = Modifier.height(4.dp))

                Row(
                    modifier = Modifier
                        .horizontalScroll(rememberScrollState())
                        .fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    pidGroups.forEachIndexed { index, (name, _) ->
                        FilterChip(
                            selected = selectedGroup == index,
                            onClick = { selectedGroup = index },
                            label = { Text(name, fontSize = 11.sp) }
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Text(
                    "PIDs: ${candidatePids.take(8).joinToString(", ")}${if (candidatePids.size > 8) "... (${candidatePids.size} total)" else ""}",
                    style = MaterialTheme.typography.bodySmall,
                    fontFamily = FontFamily.Monospace
                )

                Spacer(modifier = Modifier.height(8.dp))

                // Fast mode toggle
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Checkbox(
                            checked = fastMode,
                            onCheckedChange = { fastMode = it }
                        )
                        Column {
                            Text(
                                "Fast Mode",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.Medium
                            )
                            Text(
                                "Faster polling, less retries - find responsive PIDs",
                                style = MaterialTheme.typography.bodySmall,
                                fontSize = 10.sp,
                                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = { onStartPolling(candidatePids, fastMode) },
                    enabled = isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        if (fastMode) "Start FAST Polling (${pidGroups[selectedGroup].first})"
                        else "Start Live Polling (${pidGroups[selectedGroup].first})"
                    )
                }
            } else {
                // Show live results sorted by: Fast+Reliable first, then by updates/sec
                val sortedResults = liveResults.values
                    .sortedWith(
                        compareByDescending<LivePidData> { it.updatesPerSecond > 0.5 && it.successRate > 80 }
                            .thenByDescending { it.updatesPerSecond }
                            .thenByDescending { it.changeCount }
                            .thenByDescending { it.successRate }
                    )
                    .take(12) // Show more results

                // Summary stats
                val totalPolls = liveResults.values.sumOf { it.pollCount }
                val totalSuccess = liveResults.values.sumOf { it.successCount }
                val totalChanges = liveResults.values.sumOf { it.changeCount }
                val bestPids = sortedResults.filter { it.updatesPerSecond > 0.5 && it.successRate > 80 }
                val elapsedSec = liveResults.values.maxOfOrNull {
                    (it.lastUpdateTime - it.firstPollTime) / 1000.0
                } ?: 0.0

                // Stats bar
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 8.dp),
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        "${"%.0f".format(elapsedSec)}s",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray
                    )
                    Text(
                        "$totalSuccess/$totalPolls OK",
                        style = MaterialTheme.typography.bodySmall,
                        color = if (totalPolls > 0 && totalSuccess * 100 / totalPolls > 80)
                            Color(0xFF4CAF50) else Color(0xFFFF9800)
                    )
                    Text(
                        "Δ$totalChanges changes",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF2196F3)
                    )
                    Text(
                        "★${bestPids.size} fast",
                        style = MaterialTheme.typography.bodySmall,
                        fontWeight = FontWeight.Bold,
                        color = Color(0xFF4CAF50)
                    )
                }

                // Legend
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(bottom = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text("★ Fast+Reliable", fontSize = 9.sp, color = Color(0xFF4CAF50))
                    Text("● Fast", fontSize = 9.sp, color = Color(0xFF2196F3))
                    Text("◆ Changing", fontSize = 9.sp, color = Color(0xFFFF9800))
                }

                sortedResults.forEach { data ->
                    LivePidRow(data)
                }

                Spacer(modifier = Modifier.height(8.dp))

                Button(
                    onClick = onStopPolling,
                    colors = ButtonDefaults.buttonColors(
                        containerColor = Color(0xFFF44336)
                    ),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stop Polling")
                }
            }
        }
    }
}

/**
 * High-Activity PID Formula Finder
 * Tests multiple high-activity PIDs with various formulas to find EGR inlet temp (400-1500°F)
 */
@Composable
private fun HighActivityFormulaCard(
    isConnected: Boolean,
    isLoading: Boolean,
    bleManager: BleManagerAndroid?,
    onResult: (PidTestResult) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isTesting by remember { mutableStateOf(false) }
    var results by remember { mutableStateOf<List<PidFormulaResult>>(emptyList()) }

    // High-activity PIDs from your drive tests
    val highActivityPids = remember {
        listOf(
            "F471", "F470", "F466", "F467", "F464", "F46D", "F46B",
            "055E", "055D", "0560", "016E",
            "F459", "F461", "F462", "F45D"
        )
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF9C27B0).copy(alpha = 0.15f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Text("EGR Inlet Formula Finder", style = MaterialTheme.typography.titleMedium)
            Text(
                "Tests high-activity PIDs with multiple formulas to find 400-1500°F range",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
            )

            Spacer(modifier = Modifier.height(12.dp))

            // Results table
            if (results.isNotEmpty()) {
                results.filter { it.bestTempF in 300.0..1600.0 }.take(10).forEach { result ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            result.pid,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (result.bestTempF in 400.0..1500.0) Color(0xFF4CAF50) else Color.Unspecified
                        )
                        Text(
                            "${result.bestTempF.toInt()}°F",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = if (result.bestTempF in 400.0..1500.0) Color(0xFF4CAF50) else Color(0xFFFF9800)
                        )
                        Text(
                            result.formula,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace
                        )
                        Text(
                            "raw:${result.rawValue}",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.5f)
                        )
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    "Green = realistic EGR inlet (400-1500°F)",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4CAF50)
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    scope.launch {
                        isTesting = true
                        results = testMultiplePidsAllFormulas(bleManager, highActivityPids)
                        isTesting = false
                    }
                },
                enabled = isConnected && !isLoading && !isTesting,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testing ${highActivityPids.size} PIDs...")
                } else {
                    Text("Find EGR Inlet (Test All Formulas)")
                }
            }
        }
    }
}

/**
 * Result from testing a PID with multiple formulas
 */
private data class PidFormulaResult(
    val pid: String,
    val rawValue: Int,
    val bestTempF: Double,
    val formula: String
)

/**
 * Test multiple PIDs with all formula variations
 */
private suspend fun testMultiplePidsAllFormulas(
    bleManager: BleManagerAndroid?,
    pids: List<String>
): List<PidFormulaResult> = withContext(Dispatchers.IO) {
    if (bleManager == null) return@withContext emptyList()

    val results = mutableListOf<PidFormulaResult>()

    pids.forEach { pid ->
        try {
            val result = bleManager.sendCommand("22 $pid")
            if (result.isSuccess) {
                val rawResponse = result.getOrNull() ?: ""
                val parsed = PidResponse.parse(rawResponse)

                if (parsed?.isValid == true && parsed.data.isNotEmpty()) {
                    val a = parsed.data[0].toInt() and 0xFF
                    val b = if (parsed.data.size >= 2) parsed.data[1].toInt() and 0xFF else 0
                    val ab = (a * 256) + b

                    // Try many formulas and find the one giving 400-1500°F
                    val formulas = listOf(
                        (ab * 0.18) - 40.0 to "×0.18-40",
                        (ab * 0.25) - 40.0 to "×0.25-40",
                        (ab * 0.3) - 40.0 to "×0.3-40",
                        (ab * 0.4) - 40.0 to "×0.4-40",
                        (ab * 0.5) - 40.0 to "×0.5-40",
                        (ab * 0.1) - 40.0 to "×0.1-40",
                        (ab * 0.05) - 40.0 to "×0.05-40",
                        ab / 10.0 * 9/5 + 32 to "/10→°F",
                        ab / 5.0 * 9/5 + 32 to "/5→°F",
                        ab / 100.0 * 9/5 + 32 to "/100→°F",
                        (a - 40.0) * 9/5 + 32 to "A-40→°F",
                        (b - 40.0) * 9/5 + 32 to "B-40→°F",
                        ab * 1.0 to "raw=°F",  // Raw value IS fahrenheit
                        ab * 0.007 - 40.0 to "EGRT"  // F46B formula
                    )

                    // Find best formula for EGR inlet range (400-1500°F)
                    val (bestTemp, bestFormula) = formulas
                        .filter { (temp, _) -> temp in 300.0..1600.0 }
                        .minByOrNull { (temp, _) ->
                            // Prefer values closer to typical EGR inlet (500-800°F)
                            kotlin.math.abs(temp - 650)
                        } ?: (formulas.first())

                    results.add(PidFormulaResult(pid, ab, bestTemp, bestFormula))
                    Log.d(TAG, "PID $pid: raw=$ab, best=${bestTemp.toInt()}°F ($bestFormula)")
                }
            }
            delay(100)
        } catch (e: Exception) {
            Log.e(TAG, "Error testing $pid", e)
        }
    }

    results.sortedByDescending { it.bestTempF in 400.0..1500.0 }
}

/**
 * F46D Multi-Formula Test Card (legacy - keeping for reference)
 * Tests F46D with multiple formulas to find the correct EGR inlet temp decode
 */
@Composable
private fun F46dMultiFormulaCard(
    isConnected: Boolean,
    isLoading: Boolean,
    bleManager: BleManagerAndroid?,
    onResult: (PidTestResult) -> Unit
) {
    val scope = rememberCoroutineScope()
    var isTesting by remember { mutableStateOf(false) }
    var rawHex by remember { mutableStateOf("--") }
    var rawAB by remember { mutableStateOf(0) }
    var formulaResults by remember { mutableStateOf<Map<String, String>>(emptyMap()) }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFFFF5722).copy(alpha = 0.15f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text("F46D Formula Finder", style = MaterialTheme.typography.titleMedium)
                    Text(
                        "EZLynk/ForScan EGR Inlet candidate",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                Text(
                    "Δ10 changes",
                    color = Color(0xFF4CAF50),
                    fontSize = 12.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Raw value display
            if (rawHex != "--") {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.surfaceVariant
                    )
                ) {
                    Column(modifier = Modifier.padding(12.dp)) {
                        Text(
                            "Raw: $rawHex  (decimal: $rawAB)",
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
                Spacer(modifier = Modifier.height(8.dp))
            }

            // Formula results table
            if (formulaResults.isNotEmpty()) {
                formulaResults.forEach { (formula, value) ->
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 2.dp),
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            formula,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            modifier = Modifier.weight(1f)
                        )
                        Text(
                            value,
                            style = MaterialTheme.typography.bodySmall,
                            fontFamily = FontFamily.Monospace,
                            fontWeight = FontWeight.Bold,
                            color = when {
                                // Highlight realistic EGR inlet temps (300-600°F)
                                value.contains("°F") &&
                                    value.substringBefore("°F").substringAfterLast("/").trim()
                                        .toIntOrNull()?.let { it in 200..700 } == true -> Color(0xFF4CAF50)
                                else -> Color.Unspecified
                            }
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Button(
                onClick = {
                    scope.launch {
                        isTesting = true
                        val result = testF46dAllFormulas(bleManager)
                        rawHex = result.first
                        rawAB = result.second
                        formulaResults = result.third
                        isTesting = false

                        // Add to test history
                        onResult(PidTestResult(
                            name = "F46D Multi-Formula",
                            command = "22 F46D",
                            rawResponse = rawHex,
                            dataBytes = rawHex,
                            success = rawHex != "--" && rawHex != "ERROR",
                            decodedValues = formulaResults
                        ))
                    }
                },
                enabled = isConnected && !isLoading && !isTesting,
                modifier = Modifier.fillMaxWidth()
            ) {
                if (isTesting) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(20.dp),
                        strokeWidth = 2.dp,
                        color = MaterialTheme.colorScheme.onPrimary
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    Text("Testing...")
                } else {
                    Text("Test F46D All Formulas")
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            Text(
                "Highlight: Green = realistic EGR inlet temp (200-700°F)",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
            )
        }
    }
}

/**
 * Test F46D with all possible formula interpretations
 */
private suspend fun testF46dAllFormulas(
    bleManager: BleManagerAndroid?
): Triple<String, Int, Map<String, String>> = withContext(Dispatchers.IO) {
    if (bleManager == null) return@withContext Triple("ERROR", 0, emptyMap())

    try {
        val result = bleManager.sendCommand("22 F46D")

        if (result.isSuccess) {
            val rawResponse = result.getOrNull() ?: ""
            val parsed = PidResponse.parse(rawResponse)

            if (parsed?.isValid == true && parsed.data.isNotEmpty()) {
                val a = parsed.data[0].toInt() and 0xFF
                val b = if (parsed.data.size >= 2) parsed.data[1].toInt() and 0xFF else 0
                val ab = (a * 256) + b
                val rawHex = parsed.data.joinToString(" ") { "%02X".format(it) }

                val formulas = mutableMapOf<String, String>()

                // 1. A-40 (standard single byte temp)
                formulas["A-40 (1-byte)"] = "${a - 40}°C / ${(a - 40) * 9/5 + 32}°F"

                // 2. B-40 (second byte)
                formulas["B-40 (1-byte)"] = "${b - 40}°C / ${(b - 40) * 9/5 + 32}°F"

                // 3. EGRT formula: (((A*256)+B)*0.007)-40 outputs °F
                val egrtF = (ab * 0.007) - 40.0
                val egrtC = (egrtF - 32) * 5 / 9
                formulas["EGRT (F46B-style)"] = "${egrtC.toInt()}°C / ${egrtF.toInt()}°F"

                // 4. EGT formula: (((A*256)+B)*0.18)-40 outputs °F
                val egtF = (ab * 0.18) - 40.0
                val egtC = (egtF - 32) * 5 / 9
                formulas["EGT (F478-style)"] = "${egtC.toInt()}°C / ${egtF.toInt()}°F"

                // 5. Simple (A*256+B)/10 - some sensors use this
                val div10 = ab / 10.0
                formulas["(A*256+B)/10"] = "${"%.1f".format(div10)}°C / ${"%.1f".format(div10 * 9/5 + 32)}°F"

                // 6. (A*256+B)/100 - for very large raw values
                val div100 = ab / 100.0
                formulas["(A*256+B)/100"] = "${"%.1f".format(div100)}°C / ${"%.1f".format(div100 * 9/5 + 32)}°F"

                // 7. (A*256+B)*0.1 - 40 (another common variant)
                val variant1 = (ab * 0.1) - 40.0
                formulas["(A*256+B)*0.1-40"] = "${"%.1f".format(variant1)}°C / ${"%.1f".format(variant1 * 9/5 + 32)}°F"

                // 8. (A*256+B)*0.01 (percentage or small scale)
                val variant2 = ab * 0.01
                formulas["(A*256+B)*0.01"] = "${"%.2f".format(variant2)}"

                // 9. Raw decimal
                formulas["Raw (A*256+B)"] = "$ab"

                // 10. Thermistor formula (for 055E-style sensors)
                val voltage = ab * 0.00097285
                if (voltage < 4.98 && voltage > 0) {
                    val resistance = 1164.26 * voltage / (4.98 - voltage)
                    val thermTemp = 0.0004 * resistance * resistance + 1.107 * resistance - 237.33
                    if (thermTemp in -50.0..1000.0) {
                        formulas["Thermistor"] = "${"%.1f".format(thermTemp)}°C / ${"%.1f".format(thermTemp * 9/5 + 32)}°F"
                    }
                }

                Log.d(TAG, "F46D raw: $rawHex, AB=$ab, formulas=$formulas")
                return@withContext Triple(rawHex, ab, formulas)
            }
        }
        Triple("NO DATA", 0, emptyMap())
    } catch (e: Exception) {
        Log.e(TAG, "Error testing F46D", e)
        Triple("ERROR: ${e.message}", 0, emptyMap())
    }
}

@Composable
private fun LivePidRow(data: LivePidData) {
    // Highlight PIDs that are both fast AND reliable
    val isFastAndReliable = data.updatesPerSecond > 0.5 && data.successRate > 80
    val isFast = data.updatesPerSecond > 0.3
    val isReliable = data.successRate > 90

    val backgroundColor = when {
        isFastAndReliable -> Color(0xFF4CAF50).copy(alpha = 0.4f) // BEST: Fast + Reliable
        data.changeCount > 5 && isReliable -> Color(0xFF4CAF50).copy(alpha = 0.3f) // Good: Changes + Reliable
        data.changeCount > 5 -> Color(0xFFFF9800).copy(alpha = 0.3f) // Changing but errors
        data.hasChanged -> Color(0xFFFF9800).copy(alpha = 0.15f) // Changed at least once
        data.lastError != null -> Color(0xFFF44336).copy(alpha = 0.1f) // Error
        else -> Color.Transparent
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp)
            .then(
                if (backgroundColor != Color.Transparent)
                    Modifier.padding(4.dp)
                else Modifier
            )
    ) {
        // Main row: PID, current temp, metrics
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                // Status indicator
                val indicator = when {
                    isFastAndReliable -> "★" // Star for best PIDs
                    isFast && data.changeCount > 3 -> "●" // Fast updating
                    data.changeCount > 5 -> "◆" // Lots of changes
                    data.hasChanged -> "○" // Changed at least once
                    else -> "·"
                }
                Text(
                    indicator,
                    fontSize = 14.sp,
                    color = when {
                        isFastAndReliable -> Color(0xFF4CAF50)
                        isFast -> Color(0xFF2196F3)
                        data.changeCount > 5 -> Color(0xFFFF9800)
                        else -> Color.Gray
                    }
                )
                Spacer(modifier = Modifier.width(6.dp))

                Text(
                    data.pid,
                    fontFamily = FontFamily.Monospace,
                    fontWeight = if (isFastAndReliable || data.changeCount > 5) FontWeight.Bold else FontWeight.Normal,
                    color = if (isFastAndReliable) Color(0xFF4CAF50) else Color.Unspecified
                )
            }

            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                // Current temp
                if (data.currentTemp != null) {
                    Text(
                        data.currentTemp,
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 11.sp
                    )
                }
                // Updates per second
                if (data.updatesPerSecond > 0.1) {
                    Text(
                        "${"%.1f".format(data.updatesPerSecond)}/s",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        fontWeight = FontWeight.Bold,
                        color = when {
                            data.updatesPerSecond > 1.0 -> Color(0xFF4CAF50)
                            data.updatesPerSecond > 0.5 -> Color(0xFF8BC34A)
                            else -> Color(0xFF2196F3)
                        }
                    )
                }
                // Change count
                Text(
                    "Δ${data.changeCount}",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    color = if (data.changeCount > 0) Color(0xFF4CAF50) else Color.Gray
                )
                // Success rate
                Text(
                    "${data.successRate}%",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 10.sp,
                    color = when {
                        data.successRate >= 95 -> Color(0xFF4CAF50)
                        data.successRate >= 80 -> Color(0xFFFF9800)
                        else -> Color(0xFFF44336)
                    }
                )
            }
        }

        // Second row: Min/Max temperatures and raw values
        if (data.minTempF != null && data.maxTempF != null && data.changeCount > 0) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 2.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Text(
                    "Min:${data.minTempF.toInt()}°F",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFF2196F3)
                )
                Text(
                    "Max:${data.maxTempF.toInt()}°F",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color(0xFFFF5722)
                )
                Text(
                    "Δ${(data.maxTempF - data.minTempF).toInt()}°F",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 9.sp,
                    fontFamily = FontFamily.Monospace,
                    color = Color.Gray
                )
                // Show raw value range for formula debugging
                if (data.minValue != null && data.maxValue != null) {
                    Text(
                        "raw:${data.minValue}-${data.maxValue}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 9.sp,
                        fontFamily = FontFamily.Monospace,
                        color = Color.Gray.copy(alpha = 0.7f)
                    )
                }
            }
        }

        // Third row: Polls per second (responsiveness indicator)
        if (data.pollsPerSecond > 0.5 && data.pollCount > 5) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(start = 24.dp, top = 1.dp)
            ) {
                Text(
                    "${"%.1f".format(data.pollsPerSecond)} polls/s • ${data.successCount}/${data.pollCount} OK",
                    style = MaterialTheme.typography.bodySmall,
                    fontSize = 9.sp,
                    color = Color.Gray.copy(alpha = 0.6f)
                )
            }
        }
    }
}

/**
 * Poll a single PID and return raw value + decoded temp
 * Shows multiple formula interpretations for discovery
 */
private suspend fun pollSinglePid(
    bleManager: BleManagerAndroid?,
    pid: String
): LivePollResult? = withContext(Dispatchers.IO) {
    if (bleManager == null) return@withContext null

    try {
        val command = "22 $pid"
        val result = bleManager.sendCommand(command)

        if (result.isSuccess) {
            val rawResponse = result.getOrNull() ?: ""
            val parsed = PidResponse.parse(rawResponse)

            if (parsed?.isValid == true && parsed.data.isNotEmpty()) {
                val a = parsed.data[0].toInt() and 0xFF
                val b = if (parsed.data.size >= 2) parsed.data[1].toInt() and 0xFF else 0
                val ab = (a * 256) + b

                // Calculate raw value (for change detection)
                val rawValue = ab

                // Try multiple formulas and show the one that gives realistic EGR inlet temps (400-1500°F)
                // Formula 1: (ab * 0.18) - 40 (standard EGT)
                val egt018 = (ab * 0.18) - 40.0
                // Formula 2: (ab * 0.5) - 40 (higher multiplier)
                val egt050 = (ab * 0.5) - 40.0
                // Formula 3: (ab * 0.25) - 40
                val egt025 = (ab * 0.25) - 40.0
                // Formula 4: ab / 10 (simple divide)
                val div10 = ab / 10.0
                // Formula 5: A-40 (single byte)
                val a40 = (a - 40).toDouble()
                // Formula 6: (ab * 0.1) - 40
                val egt010 = (ab * 0.1) - 40.0

                // Pick the formula that gives a value in realistic EGR inlet range (400-1500°F)
                val candidates = listOf(
                    egt018 to "×0.18",
                    egt050 to "×0.5",
                    egt025 to "×0.25",
                    egt010 to "×0.1",
                    div10 * 9/5 + 32 to "/10",  // Convert div10 from C to F for comparison
                    a40 * 9/5 + 32 to "A-40"   // Convert to F for comparison
                )

                // Find first formula giving realistic temp, otherwise show raw + A-40
                val (bestTempF, formula) = candidates.firstOrNull { (tempF, _) ->
                    tempF in 300.0..1500.0
                } ?: (a40 * 9/5 + 32 to "A-40")

                val tempC = (bestTempF - 32) * 5 / 9
                val decodedTemp = "${tempC.toInt()}°C/${bestTempF.toInt()}°F $formula"

                return@withContext LivePollResult(rawValue, decodedTemp, bestTempF)
            }
        }
        null
    } catch (e: Exception) {
        Log.e(TAG, "Error polling $pid", e)
        null
    }
}

// ============================================================================
// UDS DID SCANNER - Ford Enhanced PID Discovery
// ============================================================================

/**
 * DID Scanner result
 */
private data class DidScanResult(
    val did: String,
    val rawBytes: ByteArray,
    val responseHex: String,
    val decodedValues: Map<String, String> = emptyMap()
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false
        other as DidScanResult
        return did == other.did
    }
    override fun hashCode(): Int = did.hashCode()
}

/**
 * DID Scanner Card - Proper UDS 0x22 scanning with header configuration
 *
 * Based on FORScan methodology:
 * - Sets CAN header to 7E0 (PCM)
 * - Uses UDS service 0x22 for enhanced DIDs
 * - Rate limited to 250-400ms between requests
 * - Stops after 20 consecutive timeouts
 * - Optional tester present keepalive
 */
@Composable
private fun DidScannerCard(
    isConnected: Boolean,
    isScanning: Boolean,
    bleManager: BleManagerAndroid?,
    onScanStarted: () -> Unit,
    onScanComplete: (List<PidTestResult>) -> Unit,
    onProgress: (Float, String) -> Unit
) {
    val scope = rememberCoroutineScope()

    // Scan configuration state
    var selectedRange by remember { mutableStateOf(0) }
    var useHeaderConfig by remember { mutableStateOf(true) }
    var useTesterPresent by remember { mutableStateOf(false) }
    var scanDelay by remember { mutableStateOf(300) } // ms between requests
    var consecutiveTimeouts by remember { mutableStateOf(0) }
    var foundDids by remember { mutableStateOf<List<DidScanResult>>(emptyList()) }
    var isLocalScanning by remember { mutableStateOf(false) }
    var currentDid by remember { mutableStateOf("") }

    // Recommended Ford PCM scan ranges (in priority order)
    val scanRanges = remember {
        listOf(
            "F400-F4FF" to ("F4xx (EGT/EGR/Exhaust)" to Pair(0xF400, 0xF4FF)),
            "F200-F2FF" to ("F2xx (Engine Sensors)" to Pair(0xF200, 0xF2FF)),
            "F100-F1FF" to ("F1xx (Misc Sensors)" to Pair(0xF100, 0xF1FF)),
            "2100-21FF" to ("21xx (Alternate Block)" to Pair(0x2100, 0x21FF)),
            "F440-F49F" to ("F44x-F49x (Temps Focus)" to Pair(0xF440, 0xF49F)),
            "0500-05FF" to ("05xx (Alternate Temps)" to Pair(0x0500, 0x05FF)),
            "0100-01FF" to ("01xx (Forum PIDs)" to Pair(0x0100, 0x01FF)),
            "1E00-1EFF" to ("1Exx (Trans/Drivetrain)" to Pair(0x1E00, 0x1EFF)),
            "F000-F0FF" to ("F0xx (Early Block)" to Pair(0xF000, 0xF0FF)),
            "F300-F3FF" to ("F3xx (Mid Block)" to Pair(0xF300, 0xF3FF)),
            "Custom" to ("Custom Range" to Pair(0x0000, 0x0000))
        )
    }

    // Custom range inputs
    var customStart by remember { mutableStateOf("F400") }
    var customEnd by remember { mutableStateOf("F4FF") }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF1565C0).copy(alpha = 0.15f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "UDS DID Scanner",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Ford Enhanced (Service 0x22 on PCM 7E0)",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                if (isLocalScanning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Scan Range Selection
            Text("Scan Range:", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                scanRanges.forEachIndexed { index, (label, _) ->
                    FilterChip(
                        selected = selectedRange == index,
                        onClick = { selectedRange = index },
                        label = { Text(label, fontSize = 10.sp) }
                    )
                }
            }

            // Custom range inputs (if Custom selected)
            if (selectedRange == scanRanges.size - 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customStart,
                        onValueChange = { customStart = it.uppercase().filter { c -> c.isDigit() || c in 'A'..'F' }.take(4) },
                        label = { Text("Start") },
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        singleLine = true
                    )
                    Text("-")
                    OutlinedTextField(
                        value = customEnd,
                        onValueChange = { customEnd = it.uppercase().filter { c -> c.isDigit() || c in 'A'..'F' }.take(4) },
                        label = { Text("End") },
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        singleLine = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Configuration options
            Text("Scan Settings:", style = MaterialTheme.typography.labelMedium)

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = useHeaderConfig,
                    onCheckedChange = { useHeaderConfig = it }
                )
                Column {
                    Text("Set PCM Header (ATSH 7E0)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Required for Ford enhanced PIDs",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Checkbox(
                    checked = useTesterPresent,
                    onCheckedChange = { useTesterPresent = it }
                )
                Column {
                    Text("Tester Present (3E 00)", style = MaterialTheme.typography.bodyMedium)
                    Text(
                        "Keeps session alive during long scans",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                    )
                }
            }

            // Delay slider
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("Delay: ${scanDelay}ms", modifier = Modifier.width(100.dp))
                Slider(
                    value = scanDelay.toFloat(),
                    onValueChange = { scanDelay = it.toInt() },
                    valueRange = 150f..600f,
                    steps = 8,
                    modifier = Modifier.weight(1f)
                )
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Progress / Status
            if (isLocalScanning) {
                Text(
                    "Scanning $currentDid... (${foundDids.size} found)",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color(0xFF4CAF50)
                )

                // Show found DIDs inline
                if (foundDids.isNotEmpty()) {
                    Spacer(modifier = Modifier.height(4.dp))
                    Text(
                        "Found: ${foundDids.takeLast(5).joinToString(", ") { it.did }}",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.sp
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Start/Stop buttons
            if (!isLocalScanning) {
                Button(
                    onClick = {
                        scope.launch {
                            isLocalScanning = true
                            onScanStarted()
                            consecutiveTimeouts = 0
                            foundDids = emptyList()

                            // Determine range
                            val (startDid, endDid) = if (selectedRange == scanRanges.size - 1) {
                                Pair(
                                    customStart.toIntOrNull(16) ?: 0xF400,
                                    customEnd.toIntOrNull(16) ?: 0xF4FF
                                )
                            } else {
                                scanRanges[selectedRange].second.second
                            }

                            val results = scanDidRange(
                                bleManager = bleManager,
                                startDid = startDid,
                                endDid = endDid,
                                delayMs = scanDelay.toLong(),
                                setHeader = useHeaderConfig,
                                testerPresent = useTesterPresent,
                                onProgress = { progress, status ->
                                    onProgress(progress, status)
                                    currentDid = status.substringAfter("Testing ").substringBefore("...")
                                },
                                onDidFound = { result ->
                                    foundDids = foundDids + result
                                },
                                onConsecutiveTimeouts = { count ->
                                    consecutiveTimeouts = count
                                    count >= 20 // Return true to stop
                                }
                            )

                            // Convert to PidTestResults for history
                            val pidResults = results.map { result ->
                                PidTestResult(
                                    name = "DID ${result.did}",
                                    command = "22 ${result.did}",
                                    rawResponse = result.responseHex,
                                    dataBytes = result.responseHex,
                                    success = true,
                                    decodedValues = result.decodedValues
                                )
                            }

                            onScanComplete(pidResults)
                            isLocalScanning = false
                        }
                    },
                    enabled = isConnected && !isScanning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.Refresh, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val rangeName = if (selectedRange == scanRanges.size - 1) {
                        "$customStart-$customEnd"
                    } else {
                        scanRanges[selectedRange].first
                    }
                    Text("Scan $rangeName")
                }

                // Quick test button for verifying UDS works
                Spacer(modifier = Modifier.height(8.dp))
                OutlinedButton(
                    onClick = {
                        scope.launch {
                            isLocalScanning = true
                            val testResult = testUdsConnection(bleManager, useHeaderConfig)
                            isLocalScanning = false

                            if (testResult != null) {
                                foundDids = listOf(testResult)
                            }
                        }
                    },
                    enabled = isConnected && !isScanning,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Test UDS (22 F478 on 7E0)")
                }
            } else {
                Button(
                    onClick = {
                        isLocalScanning = false
                    },
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stop Scan")
                }
            }

            // Info text
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                "Stops after 20 consecutive timeouts. Run PARKED only.",
                style = MaterialTheme.typography.bodySmall,
                fontSize = 10.sp,
                color = Color(0xFFFF9800)
            )
        }
    }
}

/**
 * Smart DID Discovery Card using DidDiscoveryEngine.
 *
 * Features:
 * - Uses ScanStrategy for predefined safe ranges
 * - Auto-classifies responses (TEMPERATURE_CANDIDATE, STATIC, COUNTER, etc.)
 * - Dedup by payload hash (won't spam duplicates)
 * - Temperature candidates highlighted for easy identification
 */
@Composable
private fun DidDiscoveryCard(
    isConnected: Boolean,
    isRunning: Boolean,
    bleManager: BleManagerAndroid?,
    progress: DiscoveryProgress?,
    results: List<DiscoveryResult>,
    onStartDiscovery: (DiscoveryConfig) -> Unit,
    onStopDiscovery: () -> Unit,
    onAddToDashboard: (DiscoveryResult) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    // Range selection state
    var selectedRange by remember { mutableStateOf(0) }
    var customStart by remember { mutableStateOf("F460") }
    var customEnd by remember { mutableStateOf("F490") }
    var intervalMs by remember { mutableStateOf(500) }
    var requireEngine by remember { mutableStateOf(true) }

    // Auto-save state
    var autoSave by remember { mutableStateOf(true) }
    var lastSavedFile by remember { mutableStateOf<String?>(null) }
    var scanStartTime by remember { mutableStateOf(0L) }
    var lastConfig by remember { mutableStateOf<DiscoveryConfig?>(null) }

    // Auto-save when scan completes
    LaunchedEffect(progress) {
        if (progress is DiscoveryProgress.Completed && autoSave && results.isNotEmpty()) {
            val duration = System.currentTimeMillis() - scanStartTime
            val savedPath = saveDiscoveryResults(
                context = context,
                results = results,
                config = lastConfig,
                totalScanned = progress.totalScanned,
                scanDurationMs = duration
            )
            if (savedPath != null) {
                lastSavedFile = savedPath
                Log.i(TAG, "Auto-saved discovery results to: $savedPath")
            }
        }
    }

    // Predefined ranges from ScanStrategy
    val scanRanges = remember {
        listOf(
            "EGR Family" to (ScanStrategy.NeighborhoodScan.getEgrFamily().range),
            "EGT Family" to (ScanStrategy.NeighborhoodScan.getEgtFamily().range),
            "F46x (EGR Temps)" to (0xF460..0xF47F),
            "F48x (EGT/DPF)" to (0xF480..0xF49F),
            "F44x-F4Bx" to (0xF440..0xF4BF),
            "Custom" to (0x0000..0x0000)
        )
    }

    Card(
        colors = CardDefaults.cardColors(
            containerColor = Color(0xFF2E7D32).copy(alpha = 0.15f)
        )
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column {
                    Text(
                        "Smart DID Discovery",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold
                    )
                    Text(
                        "Auto-classify temp candidates • Dedup by payload",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                    )
                }
                if (isRunning) {
                    CircularProgressIndicator(
                        modifier = Modifier.size(24.dp),
                        strokeWidth = 2.dp
                    )
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            // Range Selection
            Text("Scan Range:", style = MaterialTheme.typography.labelMedium)
            Spacer(modifier = Modifier.height(4.dp))

            Row(
                modifier = Modifier
                    .horizontalScroll(rememberScrollState())
                    .fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                scanRanges.forEachIndexed { index, (label, _) ->
                    FilterChip(
                        selected = selectedRange == index,
                        onClick = { selectedRange = index },
                        label = { Text(label, fontSize = 10.sp) }
                    )
                }
            }

            // Custom range inputs
            if (selectedRange == scanRanges.size - 1) {
                Spacer(modifier = Modifier.height(8.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    OutlinedTextField(
                        value = customStart,
                        onValueChange = { customStart = it.uppercase().filter { c -> c.isDigit() || c in 'A'..'F' }.take(4) },
                        label = { Text("Start") },
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        singleLine = true
                    )
                    Text("-")
                    OutlinedTextField(
                        value = customEnd,
                        onValueChange = { customEnd = it.uppercase().filter { c -> c.isDigit() || c in 'A'..'F' }.take(4) },
                        label = { Text("End") },
                        modifier = Modifier.weight(1f),
                        textStyle = LocalTextStyle.current.copy(fontFamily = FontFamily.Monospace),
                        singleLine = true
                    )
                }
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Settings row
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = requireEngine,
                        onCheckedChange = { requireEngine = it }
                    )
                    Text("Engine", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Checkbox(
                        checked = autoSave,
                        onCheckedChange = { autoSave = it }
                    )
                    Text("Auto-save", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                }

                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text("${intervalMs}ms", style = MaterialTheme.typography.bodySmall, fontSize = 11.sp)
                    Slider(
                        value = intervalMs.toFloat(),
                        onValueChange = { intervalMs = it.toInt() },
                        valueRange = 400f..800f,
                        steps = 3,
                        modifier = Modifier.width(80.dp)
                    )
                }
            }

            // Progress display
            when (val p = progress) {
                is DiscoveryProgress.Testing -> {
                    LinearProgressIndicator(
                        progress = { p.index.toFloat() / p.total },
                        modifier = Modifier.fillMaxWidth()
                    )
                    Text(
                        "Testing ${p.did} (${p.index}/${p.total})",
                        style = MaterialTheme.typography.bodySmall,
                        fontFamily = FontFamily.Monospace
                    )
                }
                is DiscoveryProgress.Completed -> {
                    Text(
                        "Complete: ${p.totalFound} found, ${p.tempCandidates.size} temp candidates",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFF4CAF50)
                    )
                }
                is DiscoveryProgress.Error -> {
                    Text(
                        "Error: ${p.message}",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFF44336)
                    )
                }
                is DiscoveryProgress.Cooldown -> {
                    Text(
                        "Cooldown... (too many NO DATA)",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color(0xFFFF9800)
                    )
                }
                else -> {}
            }

            Spacer(modifier = Modifier.height(8.dp))

            // Start/Stop buttons
            if (!isRunning) {
                Button(
                    onClick = {
                        val range = if (selectedRange == scanRanges.size - 1) {
                            val start = customStart.toIntOrNull(16) ?: 0xF460
                            val end = customEnd.toIntOrNull(16) ?: 0xF490
                            start..end
                        } else {
                            scanRanges[selectedRange].second
                        }

                        // Clamp to max 256 DIDs
                        val clampedRange = if (range.count() > 256) {
                            range.first..(range.first + 255)
                        } else range

                        val config = DiscoveryConfig(
                            didRange = clampedRange,
                            intervalMs = intervalMs.toLong(),
                            maxNoDataCount = 10,
                            requireEngineRunning = requireEngine
                        )
                        // Track for auto-save
                        scanStartTime = System.currentTimeMillis()
                        lastConfig = config
                        lastSavedFile = null

                        onStartDiscovery(config)
                    },
                    enabled = isConnected,
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.PlayArrow, null)
                    Spacer(modifier = Modifier.width(8.dp))
                    val rangeName = if (selectedRange == scanRanges.size - 1) {
                        "$customStart-$customEnd"
                    } else {
                        scanRanges[selectedRange].first
                    }
                    Text("Discover $rangeName")
                }
            } else {
                Button(
                    onClick = onStopDiscovery,
                    colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFF44336)),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Text("Stop Discovery")
                }
            }

            // Results (if any)
            if (results.isNotEmpty()) {
                Spacer(modifier = Modifier.height(12.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        "Found: ${results.size} DIDs",
                        style = MaterialTheme.typography.labelMedium
                    )

                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        // Manual Save button
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val duration = System.currentTimeMillis() - scanStartTime
                                    val savedPath = saveDiscoveryResults(
                                        context = context,
                                        results = results,
                                        config = lastConfig,
                                        totalScanned = (progress as? DiscoveryProgress.Completed)?.totalScanned ?: results.size,
                                        scanDurationMs = duration
                                    )
                                    if (savedPath != null) {
                                        lastSavedFile = savedPath
                                        Toast.makeText(context, "Saved to $savedPath", Toast.LENGTH_SHORT).show()
                                    }
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Save", fontSize = 11.sp)
                        }

                        // Share button
                        OutlinedButton(
                            onClick = {
                                scope.launch {
                                    val duration = System.currentTimeMillis() - scanStartTime
                                    shareDiscoveryResults(
                                        context = context,
                                        results = results,
                                        config = lastConfig,
                                        totalScanned = (progress as? DiscoveryProgress.Completed)?.totalScanned ?: results.size,
                                        scanDurationMs = duration
                                    )
                                }
                            },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 4.dp)
                        ) {
                            Text("Share", fontSize = 11.sp)
                        }
                    }
                }

                // Show last saved file
                if (lastSavedFile != null) {
                    Text(
                        "Saved: ${lastSavedFile!!.substringAfterLast("/")}",
                        style = MaterialTheme.typography.bodySmall,
                        fontSize = 10.sp,
                        color = Color(0xFF4CAF50)
                    )
                }

                Spacer(modifier = Modifier.height(4.dp))

                results.forEach { result ->
                    DiscoveryResultItem(
                        result = result,
                        onAdd = { onAddToDashboard(result) }
                    )
                }
            }
        }
    }
}

@Composable
private fun DiscoveryResultItem(
    result: DiscoveryResult,
    onAdd: () -> Unit
) {
    val isTemp = result.classification == DidClassification.TEMPERATURE_CANDIDATE
    val bgColor = if (isTemp) Color(0xFF4CAF50).copy(alpha = 0.2f) else Color.Transparent

    Card(
        colors = CardDefaults.cardColors(containerColor = bgColor),
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(8.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Text(
                        result.did,
                        fontWeight = FontWeight.Bold,
                        fontFamily = FontFamily.Monospace
                    )
                    Text(
                        result.classification.name,
                        fontSize = 10.sp,
                        color = when (result.classification) {
                            DidClassification.TEMPERATURE_CANDIDATE -> Color(0xFF4CAF50)
                            DidClassification.STATIC -> Color(0xFF9E9E9E)
                            DidClassification.COUNTER -> Color(0xFF2196F3)
                            else -> MaterialTheme.colorScheme.onSurface.copy(alpha = 0.6f)
                        }
                    )
                }

                Text(
                    "Data: ${result.dataPreview}",
                    fontSize = 11.sp,
                    fontFamily = FontFamily.Monospace,
                    color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.7f)
                )

                if (result.decodedTempF != null) {
                    Text(
                        "%.1f°F / %.1f°C".format(result.decodedTempF, result.decodedTempC),
                        fontSize = 11.sp,
                        fontWeight = FontWeight.Medium,
                        color = if (isTemp) Color(0xFF4CAF50) else MaterialTheme.colorScheme.onSurface
                    )
                }
            }

            if (isTemp) {
                TextButton(onClick = onAdd) {
                    Text("Add", fontSize = 11.sp)
                }
            }
        }
    }
}

/**
 * Test UDS connection by reading a known working DID (F478 - EGT)
 */
private suspend fun testUdsConnection(
    bleManager: BleManagerAndroid?,
    setHeader: Boolean
): DidScanResult? = withContext(Dispatchers.IO) {
    if (bleManager == null) return@withContext null

    try {
        // Configure header if requested
        if (setHeader) {
            Log.d(TAG, "Setting PCM header: ATSH 7E0")
            bleManager.sendCommand("ATSH 7E0")
            delay(100)

            // Also set receive filter
            Log.d(TAG, "Setting receive filter: ATCRA 7E8")
            bleManager.sendCommand("ATCRA 7E8")
            delay(100)
        }

        // Test with known working DID
        Log.d(TAG, "Testing UDS with 22 F478...")
        val result = bleManager.sendCommand("22 F4 78")

        if (result.isSuccess) {
            val response = result.getOrNull() ?: ""
            Log.d(TAG, "UDS test response: $response")

            val parsed = PidResponse.parse(response)
            if (parsed?.isValid == true && parsed.data.isNotEmpty()) {
                val dataHex = parsed.data.joinToString(" ") { "%02X".format(it) }
                Log.d(TAG, "UDS test SUCCESS - F478 returned: $dataHex")

                return@withContext DidScanResult(
                    did = "F478",
                    rawBytes = parsed.data,
                    responseHex = dataHex,
                    decodedValues = decodeDidBytes(parsed.data)
                )
            } else {
                Log.w(TAG, "UDS test - F478 returned invalid/empty response: $response")
            }
        } else {
            Log.e(TAG, "UDS test FAILED: ${result.exceptionOrNull()?.message}")
        }

        null
    } catch (e: Exception) {
        Log.e(TAG, "UDS test exception", e)
        null
    }
}

/**
 * Scan a range of DIDs using UDS service 0x22
 */
private suspend fun scanDidRange(
    bleManager: BleManagerAndroid?,
    startDid: Int,
    endDid: Int,
    delayMs: Long,
    setHeader: Boolean,
    testerPresent: Boolean,
    onProgress: (Float, String) -> Unit,
    onDidFound: (DidScanResult) -> Unit,
    onConsecutiveTimeouts: (Int) -> Boolean // Returns true to stop
): List<DidScanResult> = withContext(Dispatchers.IO) {
    if (bleManager == null) return@withContext emptyList()

    val results = mutableListOf<DidScanResult>()
    var consecutiveTimeouts = 0
    var lastTesterPresentTime = System.currentTimeMillis()

    try {
        // Configure headers if requested
        if (setHeader) {
            Log.d(TAG, "Configuring PCM headers...")
            onProgress(0f, "Setting PCM header (7E0)...")

            // Set transmit header to PCM
            bleManager.sendCommand("ATSH 7E0")
            delay(100)

            // Set receive filter to PCM response
            bleManager.sendCommand("ATCRA 7E8")
            delay(100)

            // Disable header display for cleaner responses
            bleManager.sendCommand("ATH0")
            delay(50)

            Log.d(TAG, "PCM headers configured")
        }

        val total = endDid - startDid + 1
        var scanned = 0

        for (did in startDid..endDid) {
            val didHex = "%04X".format(did)
            scanned++

            // Update progress
            val progress = scanned.toFloat() / total
            onProgress(progress, "Testing $didHex...")

            // Send tester present every 2 seconds if enabled
            if (testerPresent) {
                val now = System.currentTimeMillis()
                if (now - lastTesterPresentTime > 2000) {
                    bleManager.sendCommand("3E 00")
                    delay(50)
                    lastTesterPresentTime = now
                }
            }

            // Format DID as "XX XX" (space separated)
            val didHi = didHex.substring(0, 2)
            val didLo = didHex.substring(2, 4)
            val command = "22 $didHi $didLo"

            try {
                val result = bleManager.sendCommand(command)

                if (result.isSuccess) {
                    val response = result.getOrNull() ?: ""

                    // Check for positive response (starts with 62)
                    val parsed = PidResponse.parse(response)

                    if (parsed?.isValid == true && parsed.data.isNotEmpty()) {
                        // Found a supported DID!
                        consecutiveTimeouts = 0
                        val dataHex = parsed.data.joinToString(" ") { "%02X".format(it) }

                        Log.d(TAG, "FOUND DID $didHex: $dataHex")

                        val didResult = DidScanResult(
                            did = didHex,
                            rawBytes = parsed.data,
                            responseHex = dataHex,
                            decodedValues = decodeDidBytes(parsed.data)
                        )

                        results.add(didResult)
                        onDidFound(didResult)
                    } else if (response.contains("NO DATA") || response.contains("ERROR")) {
                        // No response - may be unsupported or timeout
                        consecutiveTimeouts++
                        if (onConsecutiveTimeouts(consecutiveTimeouts)) {
                            Log.w(TAG, "Stopping scan: $consecutiveTimeouts consecutive timeouts")
                            break
                        }
                    } else {
                        // Got a response but not valid data
                        consecutiveTimeouts = 0
                    }
                } else {
                    consecutiveTimeouts++
                    if (onConsecutiveTimeouts(consecutiveTimeouts)) {
                        Log.w(TAG, "Stopping scan: $consecutiveTimeouts consecutive timeouts")
                        break
                    }
                }
            } catch (e: Exception) {
                Log.e(TAG, "Error scanning DID $didHex", e)
                consecutiveTimeouts++
                if (onConsecutiveTimeouts(consecutiveTimeouts)) {
                    break
                }
            }

            // Rate limit
            delay(delayMs)
        }

        onProgress(1f, "Complete! Found ${results.size} DIDs")
        Log.d(TAG, "DID scan complete: ${results.size} DIDs found")

    } catch (e: Exception) {
        Log.e(TAG, "DID scan failed", e)
        onProgress(0f, "Scan failed: ${e.message}")
    }

    results
}

/**
 * Decode raw DID bytes into multiple possible interpretations
 */
private fun decodeDidBytes(data: ByteArray): Map<String, String> {
    val decoded = mutableMapOf<String, String>()

    if (data.isEmpty()) return decoded

    val a = data[0].toInt() and 0xFF
    decoded["A"] = "$a"
    decoded["A-40°C"] = "${a - 40}°C / ${(a - 40) * 9/5 + 32}°F"

    if (data.size >= 2) {
        val b = data[1].toInt() and 0xFF
        val ab = (a * 256) + b

        decoded["B"] = "$b"
        decoded["B-40°C"] = "${b - 40}°C / ${(b - 40) * 9/5 + 32}°F"
        decoded["(A*256+B)"] = "$ab"

        // Common temperature formulas
        val egt = (ab * 0.18) - 40.0
        decoded["EGT (×0.18-40)"] = "${"%.1f".format(egt)}°F"

        val egrt = (ab * 0.007) - 40.0
        decoded["EGRT (×0.007-40)"] = "${"%.1f".format(egrt)}°F"

        val div10 = ab / 10.0
        decoded["/10"] = "${"%.1f".format(div10)}°C / ${"%.1f".format(div10 * 9/5 + 32)}°F"

        // Check if value is in realistic temp ranges
        if (egt in 100.0..1500.0) {
            decoded["★ Likely Temp"] = "${"%.0f".format(egt)}°F (EGT formula)"
        } else if (egrt in 100.0..800.0) {
            decoded["★ Likely Temp"] = "${"%.0f".format(egrt)}°F (EGRT formula)"
        }
    }

    if (data.size >= 3) {
        val c = data[2].toInt() and 0xFF
        decoded["C"] = "$c"
        decoded["C-40°C"] = "${c - 40}°C"
    }

    // Show raw hex
    decoded["Raw Hex"] = data.joinToString(" ") { "%02X".format(it) }

    return decoded
}

// =============================================
// Discovery Results Export Functions
// =============================================

/**
 * Save discovery results to a JSON file in the app's external files directory.
 * Files are saved to: /Android/data/com.powerstrokelive.app/files/discovery/
 *
 * @return The path to the saved file, or null if save failed
 */
private fun saveDiscoveryResults(
    context: Context,
    results: List<DiscoveryResult>,
    config: DiscoveryConfig?,
    totalScanned: Int,
    scanDurationMs: Long,
    vehicleYear: Int? = null,
    vehicleNotes: String? = null
): String? {
    return try {
        // Create export data
        val export = DiscoveryExporter.fromDiscoveryResults(
            results = results,
            config = config,
            totalScanned = totalScanned,
            scanDurationMs = scanDurationMs,
            vehicleYear = vehicleYear,
            vehicleNotes = vehicleNotes
        )

        // Get export directory
        val exportDir = File(context.getExternalFilesDir(null), "discovery")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }

        // Generate filename and write
        val filename = DiscoveryExporter.generateFilename("discovery")
        val file = File(exportDir, filename)
        file.writeText(DiscoveryExporter.toJson(export))

        Log.i(TAG, "Saved ${results.size} discovery results to: ${file.absolutePath}")
        file.absolutePath
    } catch (e: Exception) {
        Log.e(TAG, "Failed to save discovery results", e)
        null
    }
}

/**
 * Share discovery results via Android share sheet.
 */
private fun shareDiscoveryResults(
    context: Context,
    results: List<DiscoveryResult>,
    config: DiscoveryConfig?,
    totalScanned: Int,
    scanDurationMs: Long,
    vehicleYear: Int? = null,
    vehicleNotes: String? = null
) {
    try {
        // Create export data
        val export = DiscoveryExporter.fromDiscoveryResults(
            results = results,
            config = config,
            totalScanned = totalScanned,
            scanDurationMs = scanDurationMs,
            vehicleYear = vehicleYear,
            vehicleNotes = vehicleNotes
        )

        val jsonContent = DiscoveryExporter.toJson(export)

        // Create a temp file for sharing
        val exportDir = File(context.cacheDir, "discovery_share")
        if (!exportDir.exists()) {
            exportDir.mkdirs()
        }

        val filename = DiscoveryExporter.generateFilename("discovery")
        val file = File(exportDir, filename)
        file.writeText(jsonContent)

        // Get content URI via FileProvider
        val uri = FileProvider.getUriForFile(
            context,
            "${context.packageName}.fileprovider",
            file
        )

        // Create share intent
        val shareIntent = Intent(Intent.ACTION_SEND).apply {
            type = "application/json"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "PowerStroke Live - Discovery Results")
            putExtra(Intent.EXTRA_TEXT, buildShareSummary(export))
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }

        context.startActivity(Intent.createChooser(shareIntent, "Share Discovery Results"))
    } catch (e: Exception) {
        Log.e(TAG, "Failed to share discovery results", e)
        Toast.makeText(context, "Failed to share: ${e.message}", Toast.LENGTH_SHORT).show()
    }
}

/**
 * Build a text summary for sharing.
 */
private fun buildShareSummary(export: DiscoveryExport): String {
    val tempCandidates = export.results.filter { it.classification == "TEMPERATURE_CANDIDATE" }

    return buildString {
        appendLine("PowerStroke Live - DID Discovery Results")
        appendLine("========================================")
        appendLine("Scanned: ${export.totalScanned} DIDs")
        appendLine("Found: ${export.totalFound} responding")
        appendLine("Temp Candidates: ${tempCandidates.size}")
        appendLine()
        if (tempCandidates.isNotEmpty()) {
            appendLine("Temperature Candidates:")
            tempCandidates.forEach { result ->
                val tempStr = result.decodedTempF?.let { "%.1f°F".format(it) } ?: "?"
                appendLine("  - ${result.did}: $tempStr (${result.dataBytes})")
            }
        }
        appendLine()
        appendLine("Full JSON data attached.")
    }
}

/**
 * Parse RPM from OBD response (PID 010C).
 * Response format: "41 0C A B" where RPM = ((A*256)+B)/4
 * Returns null if response is invalid or NO DATA.
 */
private fun parseRpmResponse(response: String?): Int? {
    if (response == null) return null

    val cleaned = response
        .replace("\r", "")
        .replace("\n", " ")
        .replace(">", "")
        .trim()
        .uppercase()

    // Check for NO DATA or error responses
    if (cleaned.contains("NO DATA") || cleaned.contains("ERROR") || cleaned.contains("UNABLE")) {
        return null
    }

    // Remove spaces and look for 410C pattern
    val normalized = cleaned.replace(" ", "")
    val idx = normalized.indexOf("410C")
    if (idx < 0 || idx + 8 > normalized.length) {
        return null
    }

    return try {
        val a = normalized.substring(idx + 4, idx + 6).toInt(16)
        val b = normalized.substring(idx + 6, idx + 8).toInt(16)
        ((a * 256) + b) / 4
    } catch (e: Exception) {
        Log.e(TAG, "Failed to parse RPM: $cleaned", e)
        null
    }
}
