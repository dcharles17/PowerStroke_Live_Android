package com.powerstrokelive.app.shared.pid

/**
 * Staged scan strategy for safe DID discovery.
 *
 * Don't brute-scan 0000-FFFF. Instead:
 * - Stage A: Neighborhood scan around known-good DIDs
 * - Stage B: Sparse widen in chunks around confirmed DIDs
 * - Stage C: Session-based safe ranges per model year
 *
 * Everything beyond known safe ranges goes behind "Developer/Discovery Mode".
 */
object ScanStrategy {

    /**
     * Known Ford 6.7L Powerstroke DIDs that are confirmed working.
     * These are the "anchors" for neighborhood scanning.
     */
    object KnownDids {
        // Temperature sensors
        val OIL_TEMP = 0xF45C      // Confirmed
        val COOLANT_TEMP = 0x05   // Mode 01, not Mode 22
        val TRANS_TEMP = 0x1E1C   // Confirmed
        val INTAKE_AIR_1 = 0xF468 // Confirmed
        val AMBIENT = 0xF446      // Confirmed

        // EGR/EGT sensors
        val EGR_COOLER_INLET = 0xF480   // Confirmed EGRCIT
        val EGR_COOLER_OUTLET = 0xF46B  // Confirmed EGRT11
        val EGT_POST_TURBO = 0xF478     // Confirmed
        val EGR_INLET_F40C = 0xF40C     // EGR inlet candidate (~394°F idle, >1500°F WOT)

        // Pressure
        val FUEL_RAIL = 0xF46D

        // DPF
        val DPF_SOOT = 0x042C
        val DPF_REGEN = 0xF48B

        /** All confirmed Mode 22 DIDs */
        val ALL_MODE_22 = listOf(
            OIL_TEMP, TRANS_TEMP, INTAKE_AIR_1, AMBIENT,
            EGR_COOLER_INLET, EGR_COOLER_OUTLET, EGT_POST_TURBO,
            EGR_INLET_F40C, FUEL_RAIL, DPF_SOOT, DPF_REGEN
        )
    }

    /**
     * Stage A: Neighborhood scan
     *
     * Focus on "families" around known-good DIDs.
     * Best win rate is near known-good zones.
     */
    object NeighborhoodScan {

        /**
         * Get scan ranges around confirmed DIDs.
         *
         * @param radius How far from each known DID to scan (default ±16)
         * @return List of scan ranges
         */
        fun getRanges(radius: Int = 0x10): List<ScanRange> {
            return KnownDids.ALL_MODE_22.map { did ->
                val start = (did - radius).coerceAtLeast(0)
                val end = (did + radius).coerceAtMost(0xFFFF)
                ScanRange(
                    name = "Near ${String.format("%04X", did)}",
                    range = start..end,
                    priority = ScanPriority.HIGH,
                    stage = ScanStage.NEIGHBORHOOD
                )
            }
        }

        /**
         * Get the F46x family range (EGR temps are here).
         */
        fun getEgrFamily(): ScanRange = ScanRange(
            name = "F46x EGR Family",
            range = 0xF460..0xF47F,
            priority = ScanPriority.HIGH,
            stage = ScanStage.NEIGHBORHOOD
        )

        /**
         * Get the F48x family range (EGT/DPF sensors).
         */
        fun getEgtFamily(): ScanRange = ScanRange(
            name = "F48x EGT/DPF Family",
            range = 0xF480..0xF49F,
            priority = ScanPriority.HIGH,
            stage = ScanStage.NEIGHBORHOOD
        )

        /**
         * Get comprehensive EGR scan range (F468-F4A0).
         * Covers intake air temp through end of common temp sensors.
         */
        fun getEgrComprehensive(): ScanRange = ScanRange(
            name = "F468-F4A0 Comprehensive",
            range = 0xF468..0xF4A0,
            priority = ScanPriority.HIGH,
            stage = ScanStage.NEIGHBORHOOD
        )

        /**
         * Get F40x family range (contains F40C EGR inlet candidate).
         */
        fun getF40xFamily(): ScanRange = ScanRange(
            name = "F40x (EGR Inlet)",
            range = 0xF400..0xF41F,
            priority = ScanPriority.HIGH,
            stage = ScanStage.NEIGHBORHOOD
        )
    }

    /**
     * Stage B: Sparse widen
     *
     * Expand outward from confirmed DIDs in larger chunks.
     */
    object SparseWiden {

        /**
         * Get expanding ranges from a confirmed DID.
         *
         * @param anchorDid The confirmed DID to expand from
         * @param steps List of step sizes (e.g., [0x40, 0x80, 0x100])
         */
        fun getRanges(anchorDid: Int, steps: List<Int> = listOf(0x40, 0x80, 0x100)): List<ScanRange> {
            val ranges = mutableListOf<ScanRange>()

            for ((i, step) in steps.withIndex()) {
                // Lower range
                val lowerStart = (anchorDid - step).coerceAtLeast(0)
                val lowerEnd = (anchorDid - (steps.getOrNull(i - 1) ?: 0x10)).coerceAtLeast(lowerStart)
                if (lowerEnd > lowerStart) {
                    ranges.add(ScanRange(
                        name = "${String.format("%04X", anchorDid)} -$step",
                        range = lowerStart until lowerEnd,
                        priority = ScanPriority.MEDIUM,
                        stage = ScanStage.SPARSE_WIDEN
                    ))
                }

                // Upper range
                val upperStart = anchorDid + (steps.getOrNull(i - 1) ?: 0x10)
                val upperEnd = (anchorDid + step).coerceAtMost(0xFFFF)
                if (upperEnd > upperStart) {
                    ranges.add(ScanRange(
                        name = "${String.format("%04X", anchorDid)} +$step",
                        range = upperStart until upperEnd,
                        priority = ScanPriority.MEDIUM,
                        stage = ScanStage.SPARSE_WIDEN
                    ))
                }
            }

            return ranges
        }

        /**
         * Get widen ranges for EGR temperature discovery.
         */
        fun getEgrWidenRanges(): List<ScanRange> {
            val egr = KnownDids.EGR_COOLER_INLET
            return getRanges(egr) + getRanges(KnownDids.EGR_COOLER_OUTLET)
        }
    }

    /**
     * Stage C: Safe ranges per model year
     *
     * Default ranges that are safe for users to scan.
     * Everything else requires "Developer Mode".
     */
    object SafeRanges {

        /**
         * Safe ranges for 2017-2019 model years.
         */
        val YEARS_2017_2019 = listOf(
            ScanRange("F40x EGR Inlet", 0xF400..0xF41F, ScanPriority.HIGH, ScanStage.SAFE_DEFAULT),
            ScanRange("F44x Temps", 0xF440..0xF45F, ScanPriority.MEDIUM, ScanStage.SAFE_DEFAULT),
            ScanRange("F46x EGR", 0xF460..0xF47F, ScanPriority.HIGH, ScanStage.SAFE_DEFAULT),
            ScanRange("F468-F4A0", 0xF468..0xF4A0, ScanPriority.HIGH, ScanStage.SAFE_DEFAULT),
            ScanRange("F48x EGT", 0xF480..0xF49F, ScanPriority.MEDIUM, ScanStage.SAFE_DEFAULT),
            ScanRange("1E1x Trans", 0x1E10..0x1E2F, ScanPriority.LOW, ScanStage.SAFE_DEFAULT),
            ScanRange("042x DPF", 0x0420..0x043F, ScanPriority.LOW, ScanStage.SAFE_DEFAULT)
        )

        /**
         * Safe ranges for 2020-2022 model years.
         */
        val YEARS_2020_2022 = YEARS_2017_2019 + listOf(
            // 2020+ may have additional sensors
            ScanRange("055x Fuel", 0x055D..0x0570, ScanPriority.LOW, ScanStage.SAFE_DEFAULT)
        )

        /**
         * Safe ranges for 2023-2024 model years (needs verification).
         */
        val YEARS_2023_2024 = YEARS_2020_2022 // Same for now, needs testing

        /**
         * Get safe ranges for a specific model year.
         */
        fun forYear(year: Int): List<ScanRange> = when (year) {
            in 2017..2019 -> YEARS_2017_2019
            in 2020..2022 -> YEARS_2020_2022
            in 2023..2024 -> YEARS_2023_2024
            else -> YEARS_2017_2019 // Default to oldest supported
        }
    }

    /**
     * Developer-only ranges (require explicit opt-in).
     */
    object DeveloperRanges {

        /** Full F4xx range - for thorough exploration */
        val F4_FULL = ScanRange("F4xx Full", 0xF400..0xF4FF, ScanPriority.LOW, ScanStage.DEVELOPER_ONLY)

        /** Full 04xx range */
        val _04_FULL = ScanRange("04xx Full", 0x0400..0x04FF, ScanPriority.LOW, ScanStage.DEVELOPER_ONLY)

        /** Full 1Exx range */
        val _1E_FULL = ScanRange("1Exx Full", 0x1E00..0x1EFF, ScanPriority.LOW, ScanStage.DEVELOPER_ONLY)

        /** Full 05xx range */
        val _05_FULL = ScanRange("05xx Full", 0x0500..0x05FF, ScanPriority.LOW, ScanStage.DEVELOPER_ONLY)

        val ALL = listOf(F4_FULL, _04_FULL, _1E_FULL, _05_FULL)
    }

    /**
     * Get recommended scan plan for EGRCIT discovery.
     */
    fun getEgrcitDiscoveryPlan(): ScanPlan {
        return ScanPlan(
            name = "EGRCIT Discovery",
            description = "Find EGR Cooler Inlet Temperature candidates",
            stages = listOf(
                ScanPlanStage(
                    name = "Stage A: F40x (F40C EGR Inlet)",
                    ranges = listOf(
                        NeighborhoodScan.getF40xFamily()
                    )
                ),
                ScanPlanStage(
                    name = "Stage B: F468-F4A0 Comprehensive",
                    ranges = listOf(
                        NeighborhoodScan.getEgrComprehensive()
                    )
                ),
                ScanPlanStage(
                    name = "Stage C: EGR/EGT Families",
                    ranges = listOf(
                        NeighborhoodScan.getEgrFamily(),
                        NeighborhoodScan.getEgtFamily()
                    )
                ),
                ScanPlanStage(
                    name = "Stage D: Widen from F480",
                    ranges = SparseWiden.getEgrWidenRanges()
                )
            )
        )
    }

    /**
     * Get default scan plan for a model year.
     */
    fun getDefaultPlan(year: Int): ScanPlan {
        return ScanPlan(
            name = "$year Default Scan",
            description = "Safe default ranges for $year 6.7L Powerstroke",
            stages = listOf(
                ScanPlanStage(
                    name = "Safe Ranges",
                    ranges = SafeRanges.forYear(year)
                )
            )
        )
    }
}

/**
 * Scan stage classification.
 */
enum class ScanStage {
    /** Stage A: Near known-good DIDs */
    NEIGHBORHOOD,
    /** Stage B: Expanding from confirmed DIDs */
    SPARSE_WIDEN,
    /** Stage C: Default safe ranges */
    SAFE_DEFAULT,
    /** Developer-only ranges */
    DEVELOPER_ONLY
}

/**
 * Priority for scan ordering.
 */
enum class ScanPriority {
    HIGH, MEDIUM, LOW
}

/**
 * A DID range to scan.
 */
data class ScanRange(
    val name: String,
    val range: IntRange,
    val priority: ScanPriority,
    val stage: ScanStage
) {
    val size: Int get() = range.count()

    fun toDiscoveryConfig(intervalMs: Long = 500L): DiscoveryConfig {
        return DiscoveryConfig(
            didRange = range,
            intervalMs = intervalMs,
            maxNoDataCount = 10
        )
    }
}

/**
 * A stage within a scan plan.
 */
data class ScanPlanStage(
    val name: String,
    val ranges: List<ScanRange>
) {
    val totalDids: Int get() = ranges.sumOf { it.size }
}

/**
 * A complete scan plan with multiple stages.
 */
data class ScanPlan(
    val name: String,
    val description: String,
    val stages: List<ScanPlanStage>
) {
    val totalDids: Int get() = stages.sumOf { it.totalDids }
    val totalRanges: Int get() = stages.sumOf { it.ranges.size }

    /**
     * Get all ranges flattened and sorted by priority.
     */
    fun getAllRangesSorted(): List<ScanRange> {
        return stages.flatMap { it.ranges }
            .sortedBy { it.priority.ordinal }
    }
}
