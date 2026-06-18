package com.powerstrokelive.app.shared.ble

import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.TimeoutCancellationException

/**
 * Indicates how a command response was determined to be complete.
 */
sealed class CompletionTrigger {
    /** Standard ELM327 '>' prompt was received */
    data object PromptReceived : CompletionTrigger()

    /** No data received for SILENCE_WINDOW_MS - response assumed complete */
    data object SilenceWindow : CompletionTrigger()

    /** Hard timeout reached - response may be incomplete */
    data object Timeout : CompletionTrigger()

    /** Response looks complete based on content heuristics */
    data object ContentComplete : CompletionTrigger()
}

/**
 * Recovery action to take after a command timeout.
 */
sealed class TimeoutRecovery {
    /** Just clear the buffer and continue */
    data object ClearBuffer : TimeoutRecovery()

    /** Send soft resync (\r or AT\r) and wait for prompt */
    data object SoftResync : TimeoutRecovery()

    /** Send hard resync (ATZ) - use sparingly */
    data object HardResync : TimeoutRecovery()
}

/**
 * Result of a queued command execution.
 */
data class CommandResult(
    val command: String,
    val response: String,
    val completionTrigger: CompletionTrigger,
    val durationMs: Long,
    val isComplete: Boolean = true
)

/**
 * Command queue that enforces single-command-at-a-time execution with
 * robust response completion detection.
 *
 * This queue ensures:
 * - Only one command is active at any time (mutex-based)
 * - Response completion is detected via multiple triggers:
 *   1. '>' prompt (standard ELM behavior)
 *   2. Silence window (no bytes for SILENCE_WINDOW_MS)
 *   3. Hard timeout
 * - Commands can be safely cancelled on timeout
 */
class CommandQueue {

    private val mutex = Mutex()

    /**
     * Execute a command with exclusive access.
     * Only one command can be executing at a time.
     *
     * @param command The command to execute
     * @param timeoutMs Maximum time to wait for response
     * @param execute Function that sends the command and returns the response
     * @return Result of the command execution
     */
    suspend fun <T> withCommand(
        command: String,
        timeoutMs: Long = BleConstants.RESPONSE_TIMEOUT_MS,
        execute: suspend () -> T
    ): T = mutex.withLock {
        withTimeout(timeoutMs) {
            execute()
        }
    }

    /**
     * Execute a command with detailed result tracking.
     *
     * @param command The command to execute
     * @param timeoutMs Maximum time to wait for response
     * @param execute Function that sends the command and returns (response, trigger) pair
     * @return CommandResult with timing and completion info
     */
    suspend fun executeCommand(
        command: String,
        timeoutMs: Long = BleConstants.RESPONSE_TIMEOUT_MS,
        execute: suspend () -> Pair<String, CompletionTrigger>
    ): CommandResult = mutex.withLock {
        val startTime = System.currentTimeMillis()

        try {
            val (response, trigger) = withTimeout(timeoutMs) {
                execute()
            }

            CommandResult(
                command = command,
                response = response,
                completionTrigger = trigger,
                durationMs = System.currentTimeMillis() - startTime,
                isComplete = true
            )
        } catch (e: TimeoutCancellationException) {
            CommandResult(
                command = command,
                response = "",
                completionTrigger = CompletionTrigger.Timeout,
                durationMs = System.currentTimeMillis() - startTime,
                isComplete = false
            )
        }
    }

    /**
     * Check if queue is currently executing a command.
     */
    fun isExecuting(): Boolean = mutex.isLocked

    companion object {
        /**
         * Determines if a response buffer appears complete based on content.
         *
         * @param buffer Current response buffer content
         * @return Pair of (isComplete, trigger) or null if not determinable
         */
        fun checkCompletion(buffer: String): Pair<Boolean, CompletionTrigger>? {
            // Check for standard ELM prompt
            if (buffer.contains(">")) {
                return true to CompletionTrigger.PromptReceived
            }

            // Check for error responses (these are complete)
            val errorPatterns = listOf(
                "NO DATA",
                "UNABLE TO CONNECT",
                "CAN ERROR",
                "BUS INIT",
                "STOPPED",
                "?"
            )
            for (pattern in errorPatterns) {
                if (buffer.contains(pattern, ignoreCase = true)) {
                    return true to CompletionTrigger.ContentComplete
                }
            }

            // Check for complete OBD response patterns
            // Mode 41/42/62 responses with proper length
            val cleaned = buffer.replace(Regex("\\s+"), "")
            if (cleaned.matches(Regex("^(41|42|62)[0-9A-Fa-f]+$"))) {
                // Looks like a valid response, but we can't be sure it's complete
                // without knowing expected length - let silence window decide
                return null
            }

            return null
        }
    }
}
