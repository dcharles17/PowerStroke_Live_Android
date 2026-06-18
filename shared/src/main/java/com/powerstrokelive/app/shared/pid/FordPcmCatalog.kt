package com.powerstrokelive.app.shared.pid

/**
 * Ford PCM DID catalog for 6.7L Powerstroke diesel engines.
 *
 * This is the data-driven PID definition registry.
 * Adding a new PID = adding an entry here, not writing new code.
 *
 * Model year coverage:
 * - 2017-2022: Primary test years, most PIDs confirmed
 * - 2023-2024: Needs verification, some PIDs may differ
 */
object FordPcmCatalog {

    /** All years in the primary support range */
    private val YEARS_2017_2022 = setOf(2017, 2018, 2019, 2020, 2021, 2022)
    private val YEARS_2017_2024 = setOf(2017, 2018, 2019, 2020, 2021, 2022, 2023, 2024)

    // =============================================
    // Temperature Sensors
    // =============================================

    val OIL_TEMP = DidPid.fordMode22(
        did = "F45C",
        decode = DecodeSpec.ByteOffset(byteIndex = 0, offset = -40.0),
        name = "Engine Oil Temperature",
        shortName = "Oil",
        unit = "°C",
        min = -40.0,
        max = 180.0,
        years = YEARS_2017_2022
    )

    val COOLANT_TEMP = DidPid.mode01(
        pid = "05",
        decode = DecodeSpec.ByteOffset(byteIndex = 0, offset = -40.0),
        name = "Engine Coolant Temperature",
        shortName = "Coolant",
        unit = "°C",
        min = -40.0,
        max = 215.0
    )

    val TRANS_TEMP = DidPid.fordMode22(
        did = "1E1C",
        decode = DecodeSpec.Custom("trans_temp"),
        name = "Transmission Fluid Temperature",
        shortName = "Trans",
        unit = "°C",
        min = -40.0,
        max = 200.0,
        years = YEARS_2017_2022
    )

    val INTAKE_AIR_TEMP_1 = DidPid.fordMode22(
        did = "F468",
        decode = DecodeSpec.ByteOffset(byteIndex = 0, offset = -40.0),
        name = "Intake Air Temperature 1",
        shortName = "IAT1",
        unit = "°C",
        min = -40.0,
        max = 100.0,
        years = YEARS_2017_2022
    )

    val AMBIENT_AIR_TEMP = DidPid.fordMode22(
        did = "F446",
        decode = DecodeSpec.ByteOffset(byteIndex = 0, offset = -40.0),
        name = "Ambient Air Temperature",
        shortName = "Ambient",
        unit = "°C",
        min = -40.0,
        max = 60.0,
        years = YEARS_2017_2022
    )

    // =============================================
    // EGR Temperature Sensors
    // =============================================

    val EGR_COOLER_INLET = DidPid.fordMode22(
        did = "F480",
        decode = DecodeSpec.ByteOffset(byteIndex = 0, offset = -40.0),
        name = "EGR Cooler Inlet Temperature",
        shortName = "EGRCIT",
        unit = "°C",
        min = 0.0,
        max = 400.0,
        years = YEARS_2017_2022
    )

    val EGR_COOLER_OUTLET = DidPid.fordMode22(
        did = "F46B",
        decode = DecodeSpec.TwoByteLinear(
            highByteIndex = 0,
            lowByteIndex = 1,
            factor = 0.007,
            offset = -40.0
        ),
        name = "EGR Cooler Outlet Temperature",
        shortName = "EGRT11",
        unit = "°F",
        min = 0.0,
        max = 600.0,
        years = YEARS_2017_2022
    )

    /**
     * F40C - EGR Temperature Candidate (INVESTIGATING)
     *
     * Discovered via PID scan, shows 392°F at idle which matches
     * EZLynk's "EGR inlet" threshold behavior (~370°F minimum).
     *
     * Formula: ((A*256)+B) * 0.18 - 40 = °F
     * At idle: raw 09 5E (2398) → 391.6°F
     *
     * Status: TESTING - monitor during driving to confirm behavior
     */
    val EGR_TEMP_F40C = DidPid.fordMode22(
        did = "F40C",
        decode = DecodeSpec.TwoByteLinear(
            highByteIndex = 0,
            lowByteIndex = 1,
            factor = 0.18,
            offset = -40.0
        ),
        name = "EGR Temperature (F40C)",
        shortName = "EGR?",
        unit = "°F",
        min = 0.0,
        max = 1500.0,
        years = YEARS_2017_2022
    )

    // =============================================
    // Exhaust Gas Temperature Sensors
    // =============================================

    val EGT_POST_TURBO = DidPid.fordMode22(
        did = "F478",
        decode = DecodeSpec.Custom("egt_celsius"),
        name = "Exhaust Gas Temperature Post Turbo",
        shortName = "EGT1",
        unit = "°C",
        min = 0.0,
        max = 800.0,
        years = YEARS_2017_2022
    )

    // =============================================
    // Pressure Sensors
    // =============================================

    val BOOST = DidPid.mode01(
        pid = "87",
        decode = DecodeSpec.Linear(
            byteRange = 1..2,
            factor = 0.00393,
            offset = 2.25
        ),
        name = "Turbo Boost Pressure",
        shortName = "Boost",
        unit = "psi",
        min = -14.7,
        max = 50.0
    )

    val FUEL_RAIL_PRESSURE = DidPid.fordMode22(
        did = "F46D",
        decode = DecodeSpec.TwoByteLinear(
            highByteIndex = 0,
            lowByteIndex = 1,
            factor = 0.1,
            offset = 0.0
        ),
        name = "Fuel Rail Pressure",
        shortName = "FRP",
        unit = "MPa",
        min = 0.0,
        max = 300.0,
        years = YEARS_2017_2022
    )

    // =============================================
    // DPF / Regen Sensors
    // =============================================

    val DPF_SOOT_LEVEL = DidPid.fordMode22(
        did = "042C",
        decode = DecodeSpec.TwoByteLinear(
            highByteIndex = 0,
            lowByteIndex = 1,
            factor = 0.01,
            offset = 0.0
        ),
        name = "DPF Soot Level",
        shortName = "Soot",
        unit = "%",
        min = 0.0,
        max = 150.0,
        years = YEARS_2017_2022
    )

    val DPF_REGEN_STATUS = DidPid.fordMode22(
        did = "F48B",
        decode = DecodeSpec.Raw,
        name = "DPF Regen Status",
        shortName = "Regen",
        unit = "",
        years = YEARS_2017_2022
    )

    // =============================================
    // All DIDs Registry
    // =============================================

    /**
     * All DIDs for 2017-2022 6.7L Powerstroke.
     */
    val ALL_DIDS_2017_2022: List<DidPid> = listOf(
        OIL_TEMP,
        COOLANT_TEMP,
        TRANS_TEMP,
        INTAKE_AIR_TEMP_1,
        AMBIENT_AIR_TEMP,
        EGR_COOLER_INLET,
        EGR_COOLER_OUTLET,
        EGR_TEMP_F40C,  // TESTING - EGR candidate discovered via scan
        EGT_POST_TURBO,
        BOOST,
        FUEL_RAIL_PRESSURE,
        DPF_SOOT_LEVEL,
        DPF_REGEN_STATUS
    )

    /**
     * Get all DIDs applicable to a specific model year.
     */
    fun getByYear(year: Int): List<DidPid> {
        return ALL_DIDS_2017_2022.filter { did ->
            did.meta.years.isEmpty() || did.meta.years.contains(year)
        }
    }

    /**
     * Get a specific DID by its ID.
     */
    fun getById(id: String): DidPid? {
        return ALL_DIDS_2017_2022.find { it.id.equals(id, ignoreCase = true) }
    }

    /**
     * Get a specific DID by its DID code (without mode prefix).
     */
    fun getByDid(did: String): DidPid? {
        return ALL_DIDS_2017_2022.find { it.did.equals(did, ignoreCase = true) }
    }

    /**
     * Get DIDs filtered by category (based on name).
     */
    fun getTemperatureDids(): List<DidPid> {
        return ALL_DIDS_2017_2022.filter {
            it.meta.unit == "°C" || it.meta.unit == "°F"
        }
    }

    fun getPressureDids(): List<DidPid> {
        return ALL_DIDS_2017_2022.filter {
            it.meta.unit == "psi" || it.meta.unit == "MPa"
        }
    }

    // =============================================
    // DID Ranges for Discovery
    // =============================================

    /**
     * Known Ford PCM DID ranges for safe discovery scanning.
     */
    object DiscoveryRanges {
        /** Primary temperature/sensor range */
        val F400_F4FF = 0xF400..0xF4FF

        /** Extended sensor range */
        val F480_F4BF = 0xF480..0xF4BF

        /** DPF/emissions range */
        val DPF_0400_04FF = 0x0400..0x04FF

        /** Transmission range */
        val TRANS_1E00_1EFF = 0x1E00..0x1EFF
    }
}
