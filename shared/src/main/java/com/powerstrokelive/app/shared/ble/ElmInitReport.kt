package com.powerstrokelive.app.shared.ble

/**
 * Detailed report of ELM adapter initialization.
 *
 * This provides full visibility into the init process for debugging and support.
 * Can be logged as a single block that shows exactly where initialization failed.
 */
data class ElmInitReport(
    /** Adapter identification from ATI response (e.g., "ELM327 v1.5") */
    val adapterName: String?,

    /** Current protocol from ATDP (e.g., "ISO 15765-4 (CAN 11/500)") */
    val protocol: String?,

    /** Protocol number from ATDPN (e.g., "6" for ISO 15765-4 CAN 11/500) */
    val protocolNumber: String?,

    /** Battery voltage from ATRV (e.g., "12.6V") */
    val voltage: String?,

    /** Results for each initialization step */
    val steps: List<ElmInitStepResult>,

    /** Total time for entire init sequence in milliseconds */
    val totalDurationMs: Long,

    /** Whether initialization completed successfully */
    val success: Boolean,

    /** If failed, the step that caused failure */
    val failedStep: String? = null,

    /** If failed, the error message */
    val failureReason: String? = null
) {
    /**
     * Generate a compact log string for easy copy/paste debugging.
     */
    fun toLogString(): String = buildString {
        appendLine("=== ELM INIT REPORT ===")
        appendLine("Success: $success")
        appendLine("Duration: ${totalDurationMs}ms")
        appendLine()
        appendLine("Adapter: ${adapterName ?: "unknown"}")
        appendLine("Protocol: ${protocol ?: "unknown"} (${protocolNumber ?: "?"})")
        appendLine("Voltage: ${voltage ?: "unknown"}")
        appendLine()
        appendLine("Steps:")
        steps.forEach { step ->
            val status = if (step.ok) "OK" else "FAIL"
            val note = step.note?.let { " ($it)" } ?: ""
            appendLine("  [${step.ms}ms] ${step.cmd}: $status$note")
            if (step.raw.isNotBlank()) {
                appendLine("         -> ${step.raw.take(60)}${if (step.raw.length > 60) "..." else ""}")
            }
        }
        if (!success) {
            appendLine()
            appendLine("FAILED at: $failedStep")
            appendLine("Reason: $failureReason")
        }
        appendLine("=======================")
    }

    companion object {
        /**
         * Create a failed report without any steps.
         */
        fun failed(reason: String): ElmInitReport = ElmInitReport(
            adapterName = null,
            protocol = null,
            protocolNumber = null,
            voltage = null,
            steps = emptyList(),
            totalDurationMs = 0,
            success = false,
            failedStep = "connection",
            failureReason = reason
        )
    }
}

/**
 * Result of a single initialization step.
 */
data class ElmInitStepResult(
    /** Command sent (e.g., "ATZ", "ATE0") */
    val cmd: String,

    /** Whether step completed successfully */
    val ok: Boolean,

    /** Duration of this step in milliseconds */
    val ms: Long,

    /** Raw response from adapter */
    val raw: String,

    /** Optional note (e.g., "timeout", "unexpected response") */
    val note: String? = null
) {
    companion object {
        /**
         * Create a successful step result.
         */
        fun success(cmd: String, ms: Long, raw: String): ElmInitStepResult =
            ElmInitStepResult(cmd = cmd, ok = true, ms = ms, raw = raw)

        /**
         * Create a failed step result.
         */
        fun failure(cmd: String, ms: Long, raw: String, note: String): ElmInitStepResult =
            ElmInitStepResult(cmd = cmd, ok = false, ms = ms, raw = raw, note = note)

        /**
         * Create a timeout step result.
         */
        fun timeout(cmd: String, ms: Long): ElmInitStepResult =
            ElmInitStepResult(cmd = cmd, ok = false, ms = ms, raw = "", note = "timeout")
    }
}
