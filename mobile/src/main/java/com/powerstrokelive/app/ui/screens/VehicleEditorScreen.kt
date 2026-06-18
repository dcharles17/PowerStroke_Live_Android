package com.powerstrokelive.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import com.powerstrokelive.app.shared.vehicle.VehicleProfileRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

/**
 * Vehicle Editor Screen
 *
 * Allows adding a new vehicle or editing an existing one.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun VehicleEditorScreen(
    vehicleId: String?,  // null for new vehicle, ID for editing
    vehicleProfileRepository: VehicleProfileRepository,
    onBackClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    // Form state
    var nickname by remember { mutableStateOf("") }
    var make by remember { mutableStateOf("") }
    var model by remember { mutableStateOf("") }
    var year by remember { mutableStateOf("") }
    var vin by remember { mutableStateOf("") }

    var isLoading by remember { mutableStateOf(false) }
    var showValidationError by remember { mutableStateOf(false) }

    // Load existing vehicle data if editing
    LaunchedEffect(vehicleId) {
        if (vehicleId != null) {
            isLoading = true
            val vehicle = vehicleProfileRepository.getVehicleById(vehicleId)
            if (vehicle != null) {
                nickname = vehicle.nickname
                make = vehicle.make
                model = vehicle.model
                year = vehicle.year
                vin = vehicle.vin
            }
            isLoading = false
        }
    }

    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(if (vehicleId == null) "Add Vehicle" else "Edit Vehicle") },
                navigationIcon = {
                    IconButton(onClick = onBackClick) {
                        Icon(Icons.Filled.ArrowBack, "Back")
                    }
                },
                actions = {
                    // Save button
                    IconButton(
                        onClick = {
                            // Validate form
                            if (nickname.isBlank() || make.isBlank() || model.isBlank() || year.isBlank()) {
                                showValidationError = true
                                return@IconButton
                            }

                            // Validate year
                            val yearInt = year.toIntOrNull()
                            if (yearInt == null || yearInt < 1900 || yearInt > 2100) {
                                showValidationError = true
                                return@IconButton
                            }

                            isLoading = true
                            CoroutineScope(Dispatchers.IO).launch {
                                try {
                                    if (vehicleId == null) {
                                        // Create new vehicle
                                        vehicleProfileRepository.createProfile(
                                            nickname = nickname.trim(),
                                            make = make.trim(),
                                            model = model.trim(),
                                            year = year.trim(),
                                            vin = vin.trim()
                                        )
                                    } else {
                                        // Update existing vehicle
                                        vehicleProfileRepository.updateProfile(
                                            id = vehicleId,
                                            nickname = nickname.trim(),
                                            make = make.trim(),
                                            model = model.trim(),
                                            year = year.trim(),
                                            vin = vin.trim()
                                        )
                                    }
                                    onBackClick()
                                } catch (e: Exception) {
                                    // TODO: Show error toast
                                    isLoading = false
                                }
                            }
                        },
                        enabled = !isLoading
                    ) {
                        Icon(Icons.Filled.Check, "Save")
                    }
                }
            )
        },
        modifier = modifier
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Spacer(modifier = Modifier.height(8.dp))

            // Validation error
            if (showValidationError) {
                Card(
                    colors = CardDefaults.cardColors(
                        containerColor = MaterialTheme.colorScheme.errorContainer
                    )
                ) {
                    Text(
                        text = "Please fill in all required fields with valid values",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onErrorContainer,
                        modifier = Modifier.padding(16.dp)
                    )
                }
            }

            // Nickname field (required)
            OutlinedTextField(
                value = nickname,
                onValueChange = {
                    nickname = it
                    showValidationError = false
                },
                label = { Text("Nickname *") },
                placeholder = { Text("My F-350") },
                supportingText = { Text("A friendly name for this vehicle") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                isError = showValidationError && nickname.isBlank()
            )

            // Make field (required)
            OutlinedTextField(
                value = make,
                onValueChange = {
                    make = it
                    showValidationError = false
                },
                label = { Text("Make *") },
                placeholder = { Text("Ford") },
                supportingText = { Text("Vehicle manufacturer") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                isError = showValidationError && make.isBlank()
            )

            // Model field (required)
            OutlinedTextField(
                value = model,
                onValueChange = {
                    model = it
                    showValidationError = false
                },
                label = { Text("Model *") },
                placeholder = { Text("F-350 Super Duty") },
                supportingText = { Text("Vehicle model name") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Words,
                    imeAction = ImeAction.Next
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                isError = showValidationError && model.isBlank()
            )

            // Year field (required)
            OutlinedTextField(
                value = year,
                onValueChange = {
                    // Only allow digits
                    if (it.all { char -> char.isDigit() } && it.length <= 4) {
                        year = it
                        showValidationError = false
                    }
                },
                label = { Text("Year *") },
                placeholder = { Text("2020") },
                supportingText = { Text("Model year (e.g., 2020)") },
                keyboardOptions = KeyboardOptions(
                    keyboardType = KeyboardType.Number,
                    imeAction = ImeAction.Next
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading,
                isError = showValidationError && (year.isBlank() || year.toIntOrNull() == null)
            )

            // VIN field (optional)
            OutlinedTextField(
                value = vin,
                onValueChange = {
                    // VINs are uppercase alphanumeric, max 17 chars
                    if (it.length <= 17) {
                        vin = it.uppercase()
                    }
                },
                label = { Text("VIN (Optional)") },
                placeholder = { Text("1ABCD23E4FG567890") },
                supportingText = { Text("Vehicle Identification Number (17 characters)") },
                keyboardOptions = KeyboardOptions(
                    capitalization = KeyboardCapitalization.Characters,
                    imeAction = ImeAction.Done
                ),
                singleLine = true,
                modifier = Modifier.fillMaxWidth(),
                enabled = !isLoading
            )

            // Info card
            Card(
                colors = CardDefaults.cardColors(
                    containerColor = MaterialTheme.colorScheme.secondaryContainer
                )
            ) {
                Column(
                    modifier = Modifier.padding(16.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Text(
                        text = "Auto-Detection",
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                    Text(
                        text = "After saving, supported sensors will be automatically detected the next time you connect to your OBD device. You can also configure custom alert thresholds and dashboard layouts for this vehicle in the Settings.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSecondaryContainer
                    )
                }
            }

            Spacer(modifier = Modifier.height(16.dp))
        }

        // Loading indicator
        if (isLoading) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(paddingValues),
                contentAlignment = androidx.compose.ui.Alignment.Center
            ) {
                CircularProgressIndicator()
            }
        }
    }
}
