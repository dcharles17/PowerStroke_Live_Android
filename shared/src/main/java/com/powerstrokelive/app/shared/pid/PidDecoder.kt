package com.powerstrokelive.app.shared.pid

import com.powerstrokelive.app.shared.model.SensorId
import com.powerstrokelive.app.shared.model.Unit as MeasurementUnit
import kotlin.math.abs

/**
 * Decodes OBD-II PID responses into sensor values
 *
 * Formulas sourced from Ford 6.7L Powerstroke Torque Pro CSV
 */
object PidDecoder {
    /**
     * Decode a raw string response for a specific sensor
     * Returns Result with (value, unit) pair
     */
    fun decode(sensorId: SensorId, rawResponse: String): Result<Pair<Double, MeasurementUnit>> {
        val pidResponse = PidResponse.parse(rawResponse)
            ?: return Result.failure(Exception("Failed to parse PID response"))

        val value = decode(pidResponse, sensorId)
            ?: return Result.failure(Exception("Failed to decode sensor value"))

        val unit = getNativeUnit(sensorId)
        return Result.success(value to unit)
    }

    /**
     * Decode a PID response for a specific sensor
     * Returns the value in the sensor's native unit
     */
    fun decode(response: PidResponse, sensorId: SensorId): Double? {
        if (!response.isValid || response.data.isEmpty()) {
            return null
        }

        return when (sensorId) {
            // ========== TEMPERATURES ==========
            SensorId.OIL_TEMP -> decodeSimpleTemp(response)
            SensorId.COOLANT_TEMP -> decodeSimpleTemp(response)
            SensorId.COOLANT_TEMP_2 -> decodeByteC_Temp(response)
            SensorId.AMBIENT_AIR_TEMP -> decodeSimpleTemp(response)
            SensorId.INTAKE_AIR_TEMP_1 -> decodeByteB_Temp(response)
            SensorId.INTAKE_AIR_TEMP_2 -> decodeByteB_Temp(response)
            SensorId.EGR_COOLER_INLET -> decodeEgrCoolerInlet(response)
            SensorId.EGR_COOLER_INLET_055E -> decodeEgrCoolerInlet055E(response)
            SensorId.EGR_INLET_F459 -> decodeEgrInletF459(response)
            SensorId.EGR_INLET_F461 -> decodeEgrInletF461(response)
            SensorId.EGR_TEMP_F40C -> decodeEgrTempF40C(response)
            SensorId.EGR_COOLER_OUTLET -> decodeEgrCoolerOutlet(response)

            // ========== TRANSMISSION TEMP (special formula) ==========
            SensorId.TRANS_TEMP -> decodeTransTemp(response)

            // ========== EXHAUST GAS TEMPERATURES ==========
            SensorId.EGT_POST_TURBO -> decodeEGT_BC(response)  // Bytes B,C
            SensorId.EGT_POST_SCR_PRE_DPF -> decodeEGT_DE(response)  // Bytes D,E
            SensorId.EGT_PRE_DPF -> decodeEGT_FG(response)  // Bytes F,G
            SensorId.EGT_POST_DPF -> decodeEGT_HI(response)  // Bytes H,I

            // ========== PRESSURES ==========
            SensorId.BOOST -> decodeBoost(response)
            SensorId.FUEL_RAIL_PRESSURE -> decodeFuelRailPressure(response)
            SensorId.FUEL_RAIL_PRESSURE_LOW -> decodeLowFuelPressure(response)
            SensorId.EXHAUST_BACK_PRESSURE -> decodeExhaustBackPressure(response)
            SensorId.DPF_PRESSURE -> decodeDPFPressure(response)

            // ========== DPF/REGEN ==========
            SensorId.DPF_SOOT_LEVEL -> decodeDPFSootLevel(response)
            SensorId.DPF_REGEN_STATUS -> decodeRegenStatus(response)
            SensorId.DPF_DISTANCE_SINCE_REGEN -> decodeDistanceSinceRegen(response)
            SensorId.DPF_REGEN_AVG_DISTANCE -> decodeRegenAvgDistance(response)

            // ========== FUEL SYSTEM ==========
            SensorId.FUEL_RAIL_PRESSURE_CONTROL -> decodeFuelRailControl(response)
            SensorId.DEF_LEVEL -> decodeDEFLevel(response)

            // ========== CYLINDER FUEL BALANCE ==========
            SensorId.CYL1_FUEL_BALANCE,
            SensorId.CYL2_FUEL_BALANCE,
            SensorId.CYL3_FUEL_BALANCE,
            SensorId.CYL4_FUEL_BALANCE,
            SensorId.CYL5_FUEL_BALANCE,
            SensorId.CYL6_FUEL_BALANCE,
            SensorId.CYL7_FUEL_BALANCE,
            SensorId.CYL8_FUEL_BALANCE -> decodeCylinderFuelBalance(response)

            // ========== CYLINDER FUEL QUANTITY ==========
            SensorId.CYL1_FUEL_QUANTITY,
            SensorId.CYL2_FUEL_QUANTITY,
            SensorId.CYL3_FUEL_QUANTITY,
            SensorId.CYL4_FUEL_QUANTITY,
            SensorId.CYL5_FUEL_QUANTITY,
            SensorId.CYL6_FUEL_QUANTITY,
            SensorId.CYL7_FUEL_QUANTITY,
            SensorId.CYL8_FUEL_QUANTITY -> decodeCylinderFuelQuantity(response)

            // ========== ELECTRICAL ==========
            SensorId.ALTERNATOR_1_MONITOR,
            SensorId.ALTERNATOR_2_MONITOR -> decodeAlternatorMonitor(response)
            SensorId.GLOW_PLUG_STATUS -> decodeGlowPlugStatus(response)

            // ========== ENGINE CONTROL ==========
            SensorId.ACCELERATOR_PEDAL_POSITION -> decodeAcceleratorPedal(response)
            SensorId.TRANSMISSION_GEAR -> decodeGear(response)

            // ========== MAINTENANCE ==========
            SensorId.OIL_LIFE_PERCENT -> decodeOilLife(response)
            SensorId.DISTANCE_SINCE_OIL_CHANGE -> decodeDistanceSinceOilChange(response)

            // ========== TIRE PRESSURE ==========
            SensorId.TPMS_LF_PRESSURE,
            SensorId.TPMS_RF_PRESSURE,
            SensorId.TPMS_LR_PRESSURE,
            SensorId.TPMS_RR_PRESSURE -> decodeTPMS(response)

            // ========== ABS WHEEL SPEED ==========
            SensorId.ABS_WHEEL_SPEED_LF,
            SensorId.ABS_WHEEL_SPEED_RF,
            SensorId.ABS_WHEEL_SPEED_LR,
            SensorId.ABS_WHEEL_SPEED_RR -> decodeWheelSpeed(response)
        }
    }

    // ========================================
    // TEMPERATURE DECODERS
    // ========================================

    /**
     * Decode simple temperature: A - 40 (in Celsius)
     */
    private fun decodeSimpleTemp(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        val result = (a - 40).toDouble()
        android.util.Log.d("PidDecoder", "decodeSimpleTemp: byte A=0x${"%02X".format(response.data[0])} ($a), result=$result°C")
        return result
    }

    /**
     * Decode temperature from byte B: B - 40
     */
    private fun decodeByteB_Temp(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val b = response.data[1].toInt() and 0xFF
        val result = (b - 40).toDouble()
        android.util.Log.d("PidDecoder", "decodeByteB_Temp: byte B=0x${"%02X".format(response.data[1])} ($b), result=$result°C")
        return result
    }

    /**
     * Decode temperature from byte C: C - 40
     */
    private fun decodeByteC_Temp(response: PidResponse): Double? {
        if (response.data.size < 3) return null
        val c = response.data[2].toInt() and 0xFF
        return (c - 40).toDouble()
    }

    /**
     * EGR Cooler Inlet Temperature (EGRCIT): A - 40
     * PID F480 - testing
     * Hot exhaust gas BEFORE entering the EGR cooler
     */
    private fun decodeEgrCoolerInlet(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        val result = (a - 40).toDouble()
        android.util.Log.d("PidDecoder", "decodeEgrCoolerInlet F480: byte A=0x${"%02X".format(response.data[0])} ($a), result=$result°C")
        return result
    }

    /**
     * EGR Cooler Inlet Temperature (EGRCIT) via Thermistor formula
     * PID 055E - Thermistor voltage divider calculation
     * Formula: raw = (256*A)+B, V = raw * 0.00097285
     *          R = 1164.26 * V / (4.98 - V)
     *          temp = 0.0004 * R² + 1.107 * R - 237.33
     * Output: Temperature in Celsius
     */
    private fun decodeEgrCoolerInlet055E(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF

        val raw = (a * 256) + b
        val voltage = raw * 0.00097285

        // Avoid division by zero
        if (voltage >= 4.98) {
            android.util.Log.w("PidDecoder", "decodeEgrCoolerInlet055E: voltage too high ($voltage), raw=$raw")
            return null
        }

        val resistance = 1164.26 * voltage / (4.98 - voltage)
        val tempC = 0.0004 * resistance * resistance + 1.107 * resistance - 237.33

        android.util.Log.d("PidDecoder", "decodeEgrCoolerInlet055E: A=$a, B=$b, raw=$raw, V=${"%.4f".format(voltage)}, R=${"%.1f".format(resistance)}, temp=${"%.1f".format(tempC)}°C / ${"%.1f".format(tempC * 9/5 + 32)}°F")

        // Sanity check - EGRCIT should be 0-2000°C range
        if (tempC < 0 || tempC > 2000) {
            android.util.Log.w("PidDecoder", "decodeEgrCoolerInlet055E: temp out of range ($tempC)")
            return null
        }

        return tempC
    }

    /**
     * EGR Inlet Temperature (F459 candidate)
     * PID F459 - EGR inlet candidate discovered during PID testing
     * Formula: (((A*256)+B)*0.05)-40 outputs Fahrenheit
     * Observed range: 688-921°F during drive testing
     * Converts to Celsius for internal storage
     */
    private fun decodeEgrInletF459(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        val ab = (a * 256) + b
        val tempF = (ab * 0.05) - 40.0
        // Convert F to C
        val tempC = (tempF - 32.0) * (5.0 / 9.0)
        android.util.Log.d("PidDecoder", "decodeEgrInletF459: A=$a, B=$b, raw=$ab, tempF=${"%.1f".format(tempF)}, tempC=${"%.1f".format(tempC)}")
        return tempC
    }

    /**
     * EGR Inlet Temperature (F461 candidate)
     * PID F461 - Best reliability (8% error rate), 163-672°F range observed
     * Formula: (((A*256)+B)*0.1)-40 outputs Fahrenheit
     * Converts to Celsius for internal storage
     */
    private fun decodeEgrInletF461(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        val ab = (a * 256) + b
        val tempF = (ab * 0.1) - 40.0
        // Convert F to C
        val tempC = (tempF - 32.0) * (5.0 / 9.0)
        android.util.Log.d("PidDecoder", "decodeEgrInletF461: A=$a, B=$b, raw=$ab, tempF=${"%.1f".format(tempF)}, tempC=${"%.1f".format(tempC)}")
        return tempC
    }

    /**
     * EGR Temperature (F40C) - Discovered via PID scan
     * PID F40C - Shows 392°F at idle, matches EZLynk EGR threshold behavior (~370°F min)
     * Formula: (((A*256)+B)*0.18)-40 outputs Fahrenheit
     * At idle: raw 09 5E (2398) → 391.6°F
     * Converts to Celsius for internal storage
     */
    private fun decodeEgrTempF40C(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        val ab = (a * 256) + b
        val tempF = (ab * 0.18) - 40.0
        // Convert F to C
        val tempC = (tempF - 32.0) * (5.0 / 9.0)
        android.util.Log.d("PidDecoder", "decodeEgrTempF40C: A=$a, B=$b, raw=$ab, tempF=${"%.1f".format(tempF)}, tempC=${"%.1f".format(tempC)}")
        return tempC
    }

    /**
     * EGR Cooler Outlet (EGRT11 / Bank 1 Sensor 1): (((A*256)+B)*0.007)-40 in Fahrenheit
     * PID F46B - From ScanGauge/Torque forums
     * Converts to Celsius for internal storage
     */
    private fun decodeEgrCoolerOutlet(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        val tempF = (((a * 256) + b) * 0.007) - 40.0
        // Convert F to C
        val tempC = (tempF - 32.0) * (5.0 / 9.0)
        android.util.Log.d("PidDecoder", "decodeEgrCoolerOutlet: A=0x${"%02X".format(response.data[0])} ($a), B=0x${"%02X".format(response.data[1])} ($b), tempF=${"%.1f".format(tempF)}, tempC=${"%.1f".format(tempC)}")
        return tempC
    }

    /**
     * Transmission temp: ((SIGNED(A)*256)+B)*(5/80)
     */
    private fun decodeTransTemp(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toByte().toInt()  // Signed
        val b = response.data[1].toInt() and 0xFF  // Unsigned
        val result = ((a * 256) + b) * (5.0 / 80.0)
        android.util.Log.d("PidDecoder", "decodeTransTemp: byte A=0x${"%02X".format(response.data[0])} (signed=$a), byte B=0x${"%02X".format(response.data[1])} ($b), result=$result°C")
        return result
    }

    /**
     * EGT from bytes B,C: (((B*256)+C)*0.18)-40.0
     * Returns temperature in Fahrenheit (will be converted later)
     */
    private fun decodeEGT_BC(response: PidResponse): Double? {
        if (response.data.size < 3) return null
        val b = response.data[1].toInt() and 0xFF
        val c = response.data[2].toInt() and 0xFF
        val tempF = (((b * 256) + c) * 0.18) - 40.0
        // Convert F to C
        return (tempF - 32.0) * (5.0 / 9.0)
    }

    private fun decodeEGT_DE(response: PidResponse): Double? {
        if (response.data.size < 5) return null
        val d = response.data[3].toInt() and 0xFF
        val e = response.data[4].toInt() and 0xFF
        val tempF = (((d * 256) + e) * 0.18) - 40.0
        return (tempF - 32.0) * (5.0 / 9.0)
    }

    private fun decodeEGT_FG(response: PidResponse): Double? {
        if (response.data.size < 7) return null
        val f = response.data[5].toInt() and 0xFF
        val g = response.data[6].toInt() and 0xFF
        val tempF = (((f * 256) + g) * 0.18) - 40.0
        return (tempF - 32.0) * (5.0 / 9.0)
    }

    private fun decodeEGT_HI(response: PidResponse): Double? {
        if (response.data.size < 9) return null
        val h = response.data[7].toInt() and 0xFF
        val i = response.data[8].toInt() and 0xFF
        val tempF = (((h * 256) + i) * 0.18) - 40.0
        return (tempF - 32.0) * (5.0 / 9.0)
    }

    // ========================================
    // PRESSURE DECODERS
    // ========================================

    /**
     * Boost: Ford 6.7L PID 0x87 (Intake Manifold Absolute Pressure)
     * Formula from Torque: ((((B*256)+C)*0.00393)+2.25)-Baro()
     * Response has 3 bytes: A, B, C - we use B and C
     * Returns boost in PSI (gauge pressure, assumes ~14.7 psi barometric)
     */
    private fun decodeBoost(response: PidResponse): Double? {
        if (response.data.size < 3) {
            android.util.Log.w("PidDecoder", "decodeBoost: Need 3 bytes, got ${response.data.size}")
            return null
        }
        val b = response.data[1].toInt() and 0xFF
        val c = response.data[2].toInt() and 0xFF

        // Calculate absolute pressure in PSI
        val absolutePsi = (((b * 256) + c) * 0.00393) + 2.25

        // Subtract nominal barometric pressure to get gauge boost
        // At sea level, baro is ~14.7 PSI. At altitude it's less.
        val barometricPsi = 14.7
        val boostPsi = absolutePsi - barometricPsi

        android.util.Log.d("PidDecoder", "decodeBoost: B=0x${"%02X".format(response.data[1])} ($b), C=0x${"%02X".format(response.data[2])} ($c), absolute=${"%.1f".format(absolutePsi)} PSI, boost=${"%.1f".format(boostPsi)} PSI")

        // Convert PSI to kPa for internal storage (1 PSI = 6.89476 kPa)
        return boostPsi * 6.89476
    }

    /**
     * Fuel Rail Pressure: ((D*256*256)+(E*256)+F)/2560
     */
    private fun decodeFuelRailPressure(response: PidResponse): Double? {
        if (response.data.size < 6) return null
        val d = response.data[3].toInt() and 0xFF
        val e = response.data[4].toInt() and 0xFF
        val f = response.data[5].toInt() and 0xFF
        return ((d * 65536) + (e * 256) + f) / 2560.0
    }

    /**
     * Low Fuel Pressure: ((A*256)+B)/2
     */
    private fun decodeLowFuelPressure(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        return ((a * 256) + b) / 2.0
    }

    /**
     * Exhaust Back Pressure: ((B*256)+C)/100
     */
    private fun decodeExhaustBackPressure(response: PidResponse): Double? {
        if (response.data.size < 3) return null
        val b = response.data[1].toInt() and 0xFF
        val c = response.data[2].toInt() and 0xFF
        return ((b * 256) + c) / 100.0
    }

    /**
     * DPF Pressure: ((D*256)+E)/100
     */
    private fun decodeDPFPressure(response: PidResponse): Double? {
        if (response.data.size < 5) return null
        val d = response.data[3].toInt() and 0xFF
        val e = response.data[4].toInt() and 0xFF
        return ((d * 256) + e) / 100.0
    }

    // ========================================
    // DPF/REGEN DECODERS
    // ========================================

    /**
     * DPF Soot Level: ((((A*256)+B)*(100/65535))-1)/1.75*100
     */
    private fun decodeDPFSootLevel(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        return ((((a * 256) + b) * (100.0 / 65535.0)) - 1.0) / 1.75 * 100.0
    }

    /**
     * Regen Status: Bit 0 of byte B
     */
    private fun decodeRegenStatus(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val b = response.data[1].toInt() and 0xFF
        return if ((b and 0x01) != 0) 1.0 else 0.0
    }

    /**
     * Distance Since Regen: ((A*256*256)+(B*256)+C)*0.24 (miles)
     */
    private fun decodeDistanceSinceRegen(response: PidResponse): Double? {
        if (response.data.size < 3) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        val c = response.data[2].toInt() and 0xFF
        return ((a * 65536) + (b * 256) + c) * 0.24
    }

    /**
     * Regen Avg Distance: (F*256)+G (km)
     */
    private fun decodeRegenAvgDistance(response: PidResponse): Double? {
        if (response.data.size < 7) return null
        val f = response.data[5].toInt() and 0xFF
        val g = response.data[6].toInt() and 0xFF
        return ((f * 256) + g).toDouble()
    }

    // ========================================
    // FUEL SYSTEM DECODERS
    // ========================================

    /**
     * Fuel Rail Pressure Control: A/2 (percent)
     */
    private fun decodeFuelRailControl(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return a / 2.0
    }

    /**
     * DEF Level: A/4 (liters)
     */
    private fun decodeDEFLevel(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return a / 4.0
    }

    // ========================================
    // CYLINDER DATA DECODERS
    // ========================================

    /**
     * Cylinder Fuel Balance: (((SIGNED(B)*256*256)+(C*256)+D)/128)/1000 (mg)
     */
    private fun decodeCylinderFuelBalance(response: PidResponse): Double? {
        if (response.data.size < 4) return null
        val b = response.data[1].toByte().toInt()  // Signed
        val c = response.data[2].toInt() and 0xFF
        val d = response.data[3].toInt() and 0xFF
        return (((b * 65536) + (c * 256) + d) / 128.0) / 1000.0
    }

    /**
     * Cylinder Fuel Quantity: Same formula as balance
     */
    private fun decodeCylinderFuelQuantity(response: PidResponse): Double? {
        return decodeCylinderFuelBalance(response)
    }

    // ========================================
    // ELECTRICAL DECODERS
    // ========================================

    /**
     * Alternator Monitor: ((A*256)+B)*(100/32767) (percent)
     */
    private fun decodeAlternatorMonitor(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        return ((a * 256) + b) * (100.0 / 32767.0)
    }

    /**
     * Glow Plug Status: A-4 (on/off)
     */
    private fun decodeGlowPlugStatus(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return (a - 4).toDouble()
    }

    // ========================================
    // ENGINE CONTROL DECODERS
    // ========================================

    /**
     * Accelerator Pedal: (A-20)*1.22 (percent)
     */
    private fun decodeAcceleratorPedal(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return (a - 20) * 1.22
    }

    /**
     * Transmission Gear: A (direct value)
     */
    private fun decodeGear(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return a.toDouble()
    }

    // ========================================
    // MAINTENANCE DECODERS
    // ========================================

    /**
     * Oil Life: A (percent)
     */
    private fun decodeOilLife(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return a.toDouble()
    }

    /**
     * Distance Since Oil Change: (A*256)+B (km)
     */
    private fun decodeDistanceSinceOilChange(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        return ((a * 256) + b).toDouble()
    }

    // ========================================
    // TPMS DECODERS
    // ========================================

    /**
     * TPMS Pressure: ((A*256)+B)/3+22/3 (kPa)
     */
    private fun decodeTPMS(response: PidResponse): Double? {
        if (response.data.size < 2) return null
        val a = response.data[0].toInt() and 0xFF
        val b = response.data[1].toInt() and 0xFF
        return ((a * 256) + b) / 3.0 + 22.0 / 3.0
    }

    // ========================================
    // ABS WHEEL SPEED DECODER
    // ========================================

    /**
     * Wheel Speed: A (km/h)
     */
    private fun decodeWheelSpeed(response: PidResponse): Double? {
        if (response.data.isEmpty()) return null
        val a = response.data[0].toInt() and 0xFF
        return a.toDouble()
    }

    /**
     * Get the native unit for a sensor (before user preference conversion)
     */
    fun getNativeUnit(sensorId: SensorId): MeasurementUnit {
        return when (sensorId) {
            // Temperatures
            SensorId.OIL_TEMP,
            SensorId.COOLANT_TEMP,
            SensorId.COOLANT_TEMP_2,
            SensorId.TRANS_TEMP,
            SensorId.AMBIENT_AIR_TEMP,
            SensorId.INTAKE_AIR_TEMP_1,
            SensorId.INTAKE_AIR_TEMP_2,
            SensorId.EGR_COOLER_INLET,
            SensorId.EGR_COOLER_INLET_055E,
            SensorId.EGR_INLET_F459,
            SensorId.EGR_INLET_F461,
            SensorId.EGR_TEMP_F40C,
            SensorId.EGR_COOLER_OUTLET,
            SensorId.EGT_POST_TURBO,
            SensorId.EGT_POST_SCR_PRE_DPF,
            SensorId.EGT_PRE_DPF,
            SensorId.EGT_POST_DPF -> MeasurementUnit.CELSIUS

            // Pressures (kPa)
            SensorId.BOOST,
            SensorId.EXHAUST_BACK_PRESSURE,
            SensorId.DPF_PRESSURE,
            SensorId.TPMS_LF_PRESSURE,
            SensorId.TPMS_RF_PRESSURE,
            SensorId.TPMS_LR_PRESSURE,
            SensorId.TPMS_RR_PRESSURE -> MeasurementUnit.KPA

            // Fuel pressures (bar)
            SensorId.FUEL_RAIL_PRESSURE,
            SensorId.FUEL_RAIL_PRESSURE_LOW -> MeasurementUnit.BAR

            // Percentages
            SensorId.DPF_SOOT_LEVEL,
            SensorId.FUEL_RAIL_PRESSURE_CONTROL,
            SensorId.OIL_LIFE_PERCENT,
            SensorId.ACCELERATOR_PEDAL_POSITION,
            SensorId.ALTERNATOR_1_MONITOR,
            SensorId.ALTERNATOR_2_MONITOR -> MeasurementUnit.PERCENT

            // Distances (miles or km)
            SensorId.DPF_DISTANCE_SINCE_REGEN -> MeasurementUnit.MILES
            SensorId.DPF_REGEN_AVG_DISTANCE,
            SensorId.DISTANCE_SINCE_OIL_CHANGE -> MeasurementUnit.KILOMETERS

            // Speeds (km/h)
            SensorId.ABS_WHEEL_SPEED_LF,
            SensorId.ABS_WHEEL_SPEED_RF,
            SensorId.ABS_WHEEL_SPEED_LR,
            SensorId.ABS_WHEEL_SPEED_RR -> MeasurementUnit.KMH

            // Fuel (mg or liters)
            SensorId.CYL1_FUEL_BALANCE,
            SensorId.CYL2_FUEL_BALANCE,
            SensorId.CYL3_FUEL_BALANCE,
            SensorId.CYL4_FUEL_BALANCE,
            SensorId.CYL5_FUEL_BALANCE,
            SensorId.CYL6_FUEL_BALANCE,
            SensorId.CYL7_FUEL_BALANCE,
            SensorId.CYL8_FUEL_BALANCE,
            SensorId.CYL1_FUEL_QUANTITY,
            SensorId.CYL2_FUEL_QUANTITY,
            SensorId.CYL3_FUEL_QUANTITY,
            SensorId.CYL4_FUEL_QUANTITY,
            SensorId.CYL5_FUEL_QUANTITY,
            SensorId.CYL6_FUEL_QUANTITY,
            SensorId.CYL7_FUEL_QUANTITY,
            SensorId.CYL8_FUEL_QUANTITY -> MeasurementUnit.MILLIGRAMS

            SensorId.DEF_LEVEL -> MeasurementUnit.LITERS

            // Gear (no unit)
            SensorId.TRANSMISSION_GEAR -> MeasurementUnit.NONE

            // On/Off status
            SensorId.DPF_REGEN_STATUS,
            SensorId.GLOW_PLUG_STATUS -> MeasurementUnit.BINARY
        }
    }
}
