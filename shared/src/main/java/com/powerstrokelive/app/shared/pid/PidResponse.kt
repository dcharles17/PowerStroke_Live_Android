package com.powerstrokelive.app.shared.pid

/**
 * Represents a response from an OBD-II PID request
 */
data class PidResponse(
    val mode: String,
    val pid: String,
    val data: ByteArray,
    val rawResponse: String,
    val isValid: Boolean = true
) {
    override fun equals(other: Any?): Boolean {
        if (this === other) return true
        if (javaClass != other?.javaClass) return false

        other as PidResponse

        if (mode != other.mode) return false
        if (pid != other.pid) return false
        if (!data.contentEquals(other.data)) return false
        if (rawResponse != other.rawResponse) return false
        if (isValid != other.isValid) return false

        return true
    }

    override fun hashCode(): Int {
        var result = mode.hashCode()
        result = 31 * result + pid.hashCode()
        result = 31 * result + data.contentHashCode()
        result = 31 * result + rawResponse.hashCode()
        result = 31 * result + isValid.hashCode()
        return result
    }

    companion object {
        private const val TAG = "PidResponse"

        /**
         * Noise patterns to filter from responses.
         * These are status messages, not actual data.
         */
        private val NOISE_PATTERNS = listOf(
            "SEARCHING...",
            "SEARCHING",
            "OK",
            "BUS INIT",
            "UNABLE TO CONNECT",
            "CAN ERROR",
            "STOPPED"
        )

        /**
         * CAN header patterns (7E0-7EF, 7F0-7FF are ECU addresses).
         * When headers are ON, responses are prefixed with these.
         */
        private val CAN_HEADER_PATTERN = Regex("""^7[EF][0-9A-Fa-f]\s*""")

        /**
         * ISO-TP frame type patterns.
         * First nibble indicates frame type.
         */
        private val ISO_TP_FIRST_FRAME_PATTERN = Regex("""^10[0-9A-Fa-f]{2}""")  // 10xx = First Frame
        private val ISO_TP_CONSECUTIVE_PATTERN = Regex("""^2[0-9A-Fa-f]""")       // 2x = Consecutive Frame

        /**
         * Parse a raw OBD-II response string.
         *
         * Handles multiple response formats:
         * - With spaces: "62 F4 5C 53"
         * - Without spaces (ATS0): "62F45C53"
         * - With CAN headers: "7E8 06 62 F4 5C 53"
         * - Multi-line ISO-TP: "7E8 10 14 62..." + "7E8 21..."
         *
         * @param response Raw response string from ELM adapter
         * @return Parsed PidResponse or null if parsing fails
         */
        fun parse(response: String): PidResponse? {
            android.util.Log.d(TAG, "Raw response: '$response'")

            // Step 1: Preprocess - remove prompts, normalize whitespace
            var cleaned = preprocess(response)

            android.util.Log.d(TAG, "After preprocess: '$cleaned'")

            // Step 2: Check for error responses early
            if (isErrorResponse(cleaned)) {
                return PidResponse(
                    mode = "",
                    pid = "",
                    data = ByteArray(0),
                    rawResponse = response,
                    isValid = false
                )
            }

            // Step 3: Remove CAN headers if present (ATH1 mode)
            cleaned = removeCAnHeaders(cleaned)

            android.util.Log.d(TAG, "After header removal: '$cleaned'")

            // Step 4: Handle no-space format (ATS0) - convert to spaced format
            cleaned = normalizeToSpacedFormat(cleaned)

            android.util.Log.d(TAG, "After normalization: '$cleaned'")

            // Step 5: Remove command echo and find response start
            val parts = cleaned.split(" ").filter { it.isNotBlank() }

            // Find the response mode byte (41, 42, 61, 62, etc.)
            val responseStartIndex = parts.indexOfFirst {
                it.length == 2 && it.matches(Regex("^[46][0-9A-Fa-f]$", RegexOption.IGNORE_CASE))
            }

            if (responseStartIndex < 0) {
                android.util.Log.d(TAG, "No valid response mode found in: $cleaned")
                return null
            }

            // Extract response bytes starting from mode
            val responseParts = parts.drop(responseStartIndex)

            if (responseParts.size < 2) {
                android.util.Log.d(TAG, "Response too short: ${responseParts.joinToString(" ")}")
                return null
            }

            // Step 6: Parse mode, PID, and data
            val mode = responseParts[0].uppercase()
            val isMode22 = mode == "62"
            val pidByteCount = if (isMode22) 2 else 1

            // Combine PID bytes
            val pid = if (responseParts.size > pidByteCount) {
                responseParts.subList(1, 1 + pidByteCount).joinToString("").uppercase()
            } else {
                responseParts.getOrNull(1)?.uppercase() ?: ""
            }

            // Extract data bytes (everything after mode + PID)
            val dataStartIndex = 1 + pidByteCount
            val dataBytes = if (responseParts.size > dataStartIndex) {
                responseParts.drop(dataStartIndex).mapNotNull { hexByte ->
                    try {
                        hexByte.toInt(16).toByte()
                    } catch (e: NumberFormatException) {
                        android.util.Log.w(TAG, "Invalid hex byte: $hexByte")
                        null
                    }
                }.toByteArray()
            } else {
                ByteArray(0)
            }

            val result = PidResponse(
                mode = mode,
                pid = pid,
                data = dataBytes,
                rawResponse = response,
                isValid = true
            )

            android.util.Log.d(TAG, "Parsed: mode=$mode, pid=$pid, data=${dataBytes.joinToString(" ") { "%02X".format(it) }}")

            return result
        }

        /**
         * Preprocess response: remove prompts, filter noise lines, normalize whitespace.
         */
        private fun preprocess(response: String): String {
            var cleaned = response
                .replace(">", "")
                .replace("\r", " ")
                .replace("\n", " ")

            // Filter out noise lines
            cleaned = cleaned.lines()
                .map { it.trim() }
                .filterNot { line ->
                    NOISE_PATTERNS.any { pattern ->
                        line.contains(pattern, ignoreCase = true)
                    }
                }
                .joinToString(" ")

            // Remove ISO-TP multiline formatting (00A, 0:, 1:, etc.)
            cleaned = cleaned.replace(Regex("""00[0-9A-Fa-f]\s+"""), "")
            cleaned = cleaned.replace(Regex("""\d+:\s*"""), " ")

            // Normalize whitespace
            cleaned = cleaned.replace(Regex("""\s+"""), " ").trim()

            return cleaned
        }

        /**
         * Check if response is an error/no-data response.
         */
        private fun isErrorResponse(response: String): Boolean {
            val errorPatterns = listOf("NO DATA", "ERROR", "?", "UNABLE", "CAN ERROR", "STOPPED")
            return errorPatterns.any { response.contains(it, ignoreCase = true) }
        }

        /**
         * Remove CAN headers (7E8, 7E0, etc.) from response.
         * Headers appear when ATH1 is set.
         */
        private fun removeCAnHeaders(response: String): String {
            var cleaned = response

            // Remove all CAN header prefixes (7E0-7EF, 7F0-7FF)
            cleaned = cleaned.replace(Regex("""7[EFef][0-9A-Fa-f]\s*"""), "")

            // Also remove ISO-TP length byte that follows header (e.g., "06" in "7E8 06 62...")
            // This is tricky - the length byte is only present with certain adapters
            // For now, let the normal parsing handle it

            return cleaned.trim()
        }

        /**
         * Normalize response to spaced format.
         * If response has no spaces (ATS0 mode), split into 2-char hex pairs.
         */
        private fun normalizeToSpacedFormat(response: String): String {
            // If already has spaces, return as-is
            if (response.contains(" ")) {
                return response
            }

            // No spaces - split into 2-char chunks
            return response.chunked(2).joinToString(" ")
        }

        /**
         * Check if this is an ISO-TP First Frame (multi-frame response).
         */
        fun isFirstFrame(data: ByteArray): Boolean {
            if (data.isEmpty()) return false
            val firstNibble = (data[0].toInt() and 0xF0) shr 4
            return firstNibble == 1  // 0x10 = First Frame
        }

        /**
         * Check if this is an ISO-TP Consecutive Frame.
         */
        fun isConsecutiveFrame(data: ByteArray): Boolean {
            if (data.isEmpty()) return false
            val firstNibble = (data[0].toInt() and 0xF0) shr 4
            return firstNibble == 2  // 0x2x = Consecutive Frame
        }
    }
}
