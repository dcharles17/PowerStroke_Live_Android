package com.powerstrokelive.app.shared.model

/**
 * Enumeration of all supported sensors for the Powerstroke Live app.
 * Each sensor corresponds to a specific OBD-II PID (Mode 01 or Mode 22).
 *
 * PIDs sourced from Ford 6.7L Powerstroke Torque Pro definition file
 */
enum class SensorId(
    val displayName: String,
    val mode: PidMode,
    val pidCode: String,
    val category: SensorCategory
) {
    // ========== TEMPERATURE SENSORS ==========
    OIL_TEMP(
        displayName = "Oil Temp",
        mode = PidMode.MODE_22,
        pidCode = "F45C",
        category = SensorCategory.TEMPERATURE
    ),
    COOLANT_TEMP(
        displayName = "Coolant Temp",
        mode = PidMode.MODE_01,
        pidCode = "05",
        category = SensorCategory.TEMPERATURE
    ),
    COOLANT_TEMP_2(
        displayName = "Coolant Temp 2",
        mode = PidMode.MODE_22,
        pidCode = "F467",
        category = SensorCategory.TEMPERATURE
    ),
    TRANS_TEMP(
        displayName = "Trans Temp",
        mode = PidMode.MODE_22,
        pidCode = "1E1C",
        category = SensorCategory.TEMPERATURE
    ),
    AMBIENT_AIR_TEMP(
        displayName = "Ambient Air",
        mode = PidMode.MODE_22,
        pidCode = "F446",
        category = SensorCategory.TEMPERATURE
    ),
    INTAKE_AIR_TEMP_1(
        displayName = "Intake Air 1",
        mode = PidMode.MODE_22,
        pidCode = "F468",
        category = SensorCategory.TEMPERATURE
    ),
    INTAKE_AIR_TEMP_2(
        displayName = "Intake Air 2",
        mode = PidMode.MODE_22,
        pidCode = "F477",
        category = SensorCategory.TEMPERATURE
    ),
    EGR_COOLER_INLET(
        displayName = "EGR Inlet (F480)",
        mode = PidMode.MODE_22,
        pidCode = "F480",  // EGRCIT - testing
        category = SensorCategory.TEMPERATURE
    ),
    EGR_COOLER_INLET_055E(
        displayName = "EGR Inlet (055E)",
        mode = PidMode.MODE_22,
        pidCode = "055E",  // EGRCIT thermistor formula - testing candidate
        category = SensorCategory.TEMPERATURE
    ),
    EGR_INLET_F459(
        displayName = "EGR Inlet (F459)",
        mode = PidMode.MODE_22,
        pidCode = "F459",  // EGR inlet candidate - ×0.05-40 formula, 688-921°F range
        category = SensorCategory.TEMPERATURE
    ),
    EGR_INLET_F461(
        displayName = "EGR Inlet (F461)",
        mode = PidMode.MODE_22,
        pidCode = "F461",  // EGR inlet candidate - 8% error rate, 163-672°F range
        category = SensorCategory.TEMPERATURE
    ),
    EGR_TEMP_F40C(
        displayName = "EGR Temp (F40C)",
        mode = PidMode.MODE_22,
        pidCode = "F40C",  // EGR candidate - 392°F at idle, matches EZLynk threshold behavior
        category = SensorCategory.TEMPERATURE
    ),
    EGR_COOLER_OUTLET(
        displayName = "EGR Cooler Outlet",
        mode = PidMode.MODE_22,
        pidCode = "F46B",  // EGRT11 - EGR Temp Bank 1 Sensor 1 (from ScanGauge/Torque forums)
        category = SensorCategory.TEMPERATURE
    ),

    // ========== EXHAUST GAS TEMPERATURE SENSORS ==========
    EGT_POST_TURBO(
        displayName = "EGT Post Turbo",
        mode = PidMode.MODE_22,
        pidCode = "F478",
        category = SensorCategory.EXHAUST
    ),
    EGT_POST_SCR_PRE_DPF(
        displayName = "EGT Post SCR",
        mode = PidMode.MODE_22,
        pidCode = "F478",
        category = SensorCategory.EXHAUST
    ),
    EGT_PRE_DPF(
        displayName = "EGT Pre DPF",
        mode = PidMode.MODE_22,
        pidCode = "F478",
        category = SensorCategory.EXHAUST
    ),
    EGT_POST_DPF(
        displayName = "EGT Post DPF",
        mode = PidMode.MODE_22,
        pidCode = "F478",
        category = SensorCategory.EXHAUST
    ),

    // ========== PRESSURE SENSORS ==========
    BOOST(
        displayName = "Boost",
        mode = PidMode.MODE_01,
        pidCode = "87",  // Ford 6.7L boost - formula: ((((B*256)+C)*0.00393)+2.25)-Baro
        category = SensorCategory.PRESSURE
    ),
    FUEL_RAIL_PRESSURE(
        displayName = "Fuel Rail Pressure",
        mode = PidMode.MODE_22,
        pidCode = "F46D",
        category = SensorCategory.PRESSURE
    ),
    FUEL_RAIL_PRESSURE_LOW(
        displayName = "Low Fuel Pressure",
        mode = PidMode.MODE_22,
        pidCode = "064E",
        category = SensorCategory.PRESSURE
    ),
    EXHAUST_BACK_PRESSURE(
        displayName = "Exhaust Back Pressure",
        mode = PidMode.MODE_22,
        pidCode = "F473",
        category = SensorCategory.PRESSURE
    ),
    DPF_PRESSURE(
        displayName = "DPF Pressure",
        mode = PidMode.MODE_22,
        pidCode = "F47A",
        category = SensorCategory.PRESSURE
    ),

    // ========== DPF/REGEN SENSORS ==========
    DPF_SOOT_LEVEL(
        displayName = "DPF Soot %",
        mode = PidMode.MODE_22,
        pidCode = "042C",
        category = SensorCategory.DPF_REGEN
    ),
    DPF_REGEN_STATUS(
        displayName = "Regen Status",
        mode = PidMode.MODE_22,
        pidCode = "F48B",
        category = SensorCategory.DPF_REGEN
    ),
    DPF_DISTANCE_SINCE_REGEN(
        displayName = "Miles Since Regen",
        mode = PidMode.MODE_22,
        pidCode = "0434",
        category = SensorCategory.DPF_REGEN
    ),
    DPF_REGEN_AVG_DISTANCE(
        displayName = "Avg Regen Distance",
        mode = PidMode.MODE_22,
        pidCode = "F48B",
        category = SensorCategory.DPF_REGEN
    ),

    // ========== FUEL SYSTEM ==========
    FUEL_RAIL_PRESSURE_CONTROL(
        displayName = "Fuel Rail Ctrl %",
        mode = PidMode.MODE_22,
        pidCode = "03C3",
        category = SensorCategory.FUEL
    ),
    DEF_LEVEL(
        displayName = "DEF Level",
        mode = PidMode.MODE_22,
        pidCode = "0487",
        category = SensorCategory.FUEL
    ),

    // ========== CYLINDER FUEL BALANCE ==========
    CYL1_FUEL_BALANCE(
        displayName = "Cyl 1 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "098A",
        category = SensorCategory.CYLINDERS
    ),
    CYL2_FUEL_BALANCE(
        displayName = "Cyl 2 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "098B",
        category = SensorCategory.CYLINDERS
    ),
    CYL3_FUEL_BALANCE(
        displayName = "Cyl 3 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "098C",
        category = SensorCategory.CYLINDERS
    ),
    CYL4_FUEL_BALANCE(
        displayName = "Cyl 4 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "098D",
        category = SensorCategory.CYLINDERS
    ),
    CYL5_FUEL_BALANCE(
        displayName = "Cyl 5 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "11D3",
        category = SensorCategory.CYLINDERS
    ),
    CYL6_FUEL_BALANCE(
        displayName = "Cyl 6 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "048F",
        category = SensorCategory.CYLINDERS
    ),
    CYL7_FUEL_BALANCE(
        displayName = "Cyl 7 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "04A6",
        category = SensorCategory.CYLINDERS
    ),
    CYL8_FUEL_BALANCE(
        displayName = "Cyl 8 Fuel Balance",
        mode = PidMode.MODE_22,
        pidCode = "04A5",
        category = SensorCategory.CYLINDERS
    ),

    // ========== CYLINDER FUEL QUANTITY ==========
    CYL1_FUEL_QUANTITY(
        displayName = "Cyl 1 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04AA",
        category = SensorCategory.CYLINDERS
    ),
    CYL2_FUEL_QUANTITY(
        displayName = "Cyl 2 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04AB",
        category = SensorCategory.CYLINDERS
    ),
    CYL3_FUEL_QUANTITY(
        displayName = "Cyl 3 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04AC",
        category = SensorCategory.CYLINDERS
    ),
    CYL4_FUEL_QUANTITY(
        displayName = "Cyl 4 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04AD",
        category = SensorCategory.CYLINDERS
    ),
    CYL5_FUEL_QUANTITY(
        displayName = "Cyl 5 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04AE",
        category = SensorCategory.CYLINDERS
    ),
    CYL6_FUEL_QUANTITY(
        displayName = "Cyl 6 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04AF",
        category = SensorCategory.CYLINDERS
    ),
    CYL7_FUEL_QUANTITY(
        displayName = "Cyl 7 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04B0",
        category = SensorCategory.CYLINDERS
    ),
    CYL8_FUEL_QUANTITY(
        displayName = "Cyl 8 Fuel Qty",
        mode = PidMode.MODE_22,
        pidCode = "04B1",
        category = SensorCategory.CYLINDERS
    ),

    // ========== ELECTRICAL ==========
    ALTERNATOR_1_MONITOR(
        displayName = "Alternator 1",
        mode = PidMode.MODE_22,
        pidCode = "0378",
        category = SensorCategory.ELECTRICAL
    ),
    ALTERNATOR_2_MONITOR(
        displayName = "Alternator 2",
        mode = PidMode.MODE_22,
        pidCode = "0455",
        category = SensorCategory.ELECTRICAL
    ),
    GLOW_PLUG_STATUS(
        displayName = "Glow Plug",
        mode = PidMode.MODE_22,
        pidCode = "0416",
        category = SensorCategory.ELECTRICAL
    ),

    // ========== ENGINE CONTROL ==========
    ACCELERATOR_PEDAL_POSITION(
        displayName = "Accel Pedal %",
        mode = PidMode.MODE_01,
        pidCode = "4A",
        category = SensorCategory.ENGINE
    ),
    TRANSMISSION_GEAR(
        displayName = "Gear",
        mode = PidMode.MODE_22,
        pidCode = "1E14",
        category = SensorCategory.ENGINE
    ),

    // ========== MAINTENANCE ==========
    OIL_LIFE_PERCENT(
        displayName = "Oil Life %",
        mode = PidMode.MODE_22,
        pidCode = "054B",
        category = SensorCategory.MAINTENANCE
    ),
    DISTANCE_SINCE_OIL_CHANGE(
        displayName = "Miles Since Oil Change",
        mode = PidMode.MODE_22,
        pidCode = "0542",
        category = SensorCategory.MAINTENANCE
    ),

    // ========== TIRE PRESSURE (TPMS) ==========
    TPMS_LF_PRESSURE(
        displayName = "LF Tire",
        mode = PidMode.MODE_22,
        pidCode = "2813",
        category = SensorCategory.TPMS
    ),
    TPMS_RF_PRESSURE(
        displayName = "RF Tire",
        mode = PidMode.MODE_22,
        pidCode = "2814",
        category = SensorCategory.TPMS
    ),
    TPMS_LR_PRESSURE(
        displayName = "LR Tire",
        mode = PidMode.MODE_22,
        pidCode = "2816",
        category = SensorCategory.TPMS
    ),
    TPMS_RR_PRESSURE(
        displayName = "RR Tire",
        mode = PidMode.MODE_22,
        pidCode = "2815",
        category = SensorCategory.TPMS
    ),

    // ========== ABS WHEEL SPEED ==========
    ABS_WHEEL_SPEED_LF(
        displayName = "LF Wheel Speed",
        mode = PidMode.MODE_22,
        pidCode = "2B07",
        category = SensorCategory.ABS
    ),
    ABS_WHEEL_SPEED_RF(
        displayName = "RF Wheel Speed",
        mode = PidMode.MODE_22,
        pidCode = "2B06",
        category = SensorCategory.ABS
    ),
    ABS_WHEEL_SPEED_LR(
        displayName = "LR Wheel Speed",
        mode = PidMode.MODE_22,
        pidCode = "2B09",
        category = SensorCategory.ABS
    ),
    ABS_WHEEL_SPEED_RR(
        displayName = "RR Wheel Speed",
        mode = PidMode.MODE_22,
        pidCode = "2B08",
        category = SensorCategory.ABS
    );

    companion object {
        /**
         * Get sensor by its name
         */
        fun fromName(name: String): SensorId? {
            return entries.find { it.name == name }
        }

        /**
         * Get all sensors in a specific category
         */
        fun byCategory(category: SensorCategory): List<SensorId> {
            return entries.filter { it.category == category }
        }

        /**
         * Get default dashboard sensors (backward compatibility)
         */
        fun defaultDashboard(): List<SensorId> {
            return listOf(
                OIL_TEMP,
                COOLANT_TEMP,
                INTAKE_AIR_TEMP_1,
                TRANS_TEMP,
                BOOST
            )
        }
    }
}

/**
 * OBD-II PID modes
 */
enum class PidMode(val code: String) {
    MODE_01("01"),  // Current data
    MODE_22("22");  // Custom/manufacturer-specific data
}

/**
 * Sensor categories for organization
 */
enum class SensorCategory(val displayName: String) {
    TEMPERATURE("Temperature"),
    PRESSURE("Pressure"),
    EXHAUST("Exhaust"),
    DPF_REGEN("DPF & Regen"),
    FUEL("Fuel System"),
    CYLINDERS("Cylinder Data"),
    ELECTRICAL("Electrical"),
    ENGINE("Engine Control"),
    MAINTENANCE("Maintenance"),
    TPMS("Tire Pressure"),
    ABS("ABS/Wheel Speed")
}
