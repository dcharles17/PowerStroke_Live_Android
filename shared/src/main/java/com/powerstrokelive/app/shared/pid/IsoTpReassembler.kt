package com.powerstrokelive.app.shared.pid

import android.util.Log

/**
 * ISO-TP (ISO 15765-2) multi-frame reassembler.
 *
 * ISO-TP is used for CAN messages that exceed the 8-byte CAN frame limit.
 * This handles reassembly of First Frame (FF) and Consecutive Frame (CF) sequences.
 *
 * Frame Types (first nibble of first byte):
 * - 0x0x: Single Frame (SF) - complete message in one frame
 * - 0x1x: First Frame (FF) - first part of multi-frame message
 * - 0x2x: Consecutive Frame (CF) - continuation frames
 * - 0x3x: Flow Control (FC) - flow control from receiver
 *
 * Example multi-frame response:
 * Frame 1 (FF): 10 14 62 F4 78 01 02 03  (0x10 = FF, 0x14 = 20 bytes total)
 * Frame 2 (CF): 21 04 05 06 07 08 09 0A  (0x21 = CF seq 1)
 * Frame 3 (CF): 22 0B 0C 0D 0E 0F 10 11  (0x22 = CF seq 2)
 */
object IsoTpReassembler {

    private const val TAG = "IsoTpReassembler"

    // Frame type constants (first nibble)
    const val FRAME_SINGLE = 0x0
    const val FRAME_FIRST = 0x1
    const val FRAME_CONSECUTIVE = 0x2
    const val FRAME_FLOW_CONTROL = 0x3

    /**
     * Result of reassembly attempt.
     */
    sealed class ReassemblyResult {
        /** Successfully reassembled complete message */
        data class Complete(val data: ByteArray) : ReassemblyResult() {
            override fun equals(other: Any?): Boolean {
                if (this === other) return true
                if (other !is Complete) return false
                return data.contentEquals(other.data)
            }
            override fun hashCode(): Int = data.contentHashCode()
        }

        /** Need more frames to complete */
        data class NeedMoreFrames(val receivedFrames: Int, val expectedLength: Int) : ReassemblyResult()

        /** Invalid or corrupted frame sequence */
        data class Error(val message: String) : ReassemblyResult()
    }

    /**
     * Holds state during multi-frame reassembly.
     */
    class ReassemblyState {
        var expectedLength: Int = 0
        var receivedData: ByteArray = ByteArray(0)
        var nextSequence: Int = 1  // CF sequence starts at 1 (0x21)
        var isActive: Boolean = false

        fun reset() {
            expectedLength = 0
            receivedData = ByteArray(0)
            nextSequence = 1
            isActive = false
        }
    }

    /**
     * Reassemble multiple ISO-TP frames into a complete message.
     *
     * @param frames List of frame data (each frame is the CAN payload bytes)
     * @return ReassemblyResult with complete data or error
     */
    fun reassemble(frames: List<ByteArray>): ReassemblyResult {
        if (frames.isEmpty()) {
            return ReassemblyResult.Error("No frames provided")
        }

        val firstFrame = frames[0]
        if (firstFrame.isEmpty()) {
            return ReassemblyResult.Error("Empty first frame")
        }

        val frameType = getFrameType(firstFrame)

        return when (frameType) {
            FRAME_SINGLE -> {
                // Single frame - data is complete
                val length = firstFrame[0].toInt() and 0x0F
                if (length == 0 || length > firstFrame.size - 1) {
                    ReassemblyResult.Error("Invalid single frame length: $length")
                } else {
                    ReassemblyResult.Complete(firstFrame.copyOfRange(1, 1 + length))
                }
            }
            FRAME_FIRST -> {
                reassembleMultiFrame(frames)
            }
            else -> {
                ReassemblyResult.Error("Unexpected frame type: $frameType")
            }
        }
    }

    /**
     * Reassemble multi-frame sequence starting with First Frame.
     */
    private fun reassembleMultiFrame(frames: List<ByteArray>): ReassemblyResult {
        val firstFrame = frames[0]

        // First Frame format: 1L LL DD DD DD DD DD DD
        // First nibble = 1 (FF), remaining 12 bits = total length
        val lengthHigh = (firstFrame[0].toInt() and 0x0F) shl 8
        val lengthLow = firstFrame[1].toInt() and 0xFF
        val totalLength = lengthHigh or lengthLow

        Log.d(TAG, "First Frame: total length = $totalLength bytes")

        if (totalLength == 0 || totalLength > 4095) {
            return ReassemblyResult.Error("Invalid FF length: $totalLength")
        }

        // First frame contains first 6 bytes of data (after 2 header bytes)
        val result = ByteArray(totalLength)
        val ffDataLength = minOf(firstFrame.size - 2, totalLength)
        System.arraycopy(firstFrame, 2, result, 0, ffDataLength)

        var position = ffDataLength
        var expectedSequence = 1

        // Process consecutive frames
        for (i in 1 until frames.size) {
            if (position >= totalLength) break

            val cf = frames[i]
            if (cf.isEmpty()) continue

            val cfType = getFrameType(cf)
            if (cfType != FRAME_CONSECUTIVE) {
                Log.w(TAG, "Expected CF, got type $cfType at frame $i")
                continue
            }

            val cfSequence = cf[0].toInt() and 0x0F
            if (cfSequence != (expectedSequence and 0x0F)) {
                Log.w(TAG, "Sequence mismatch: expected ${expectedSequence and 0x0F}, got $cfSequence")
            }

            // CF data starts at byte 1
            val cfDataLength = minOf(cf.size - 1, totalLength - position)
            System.arraycopy(cf, 1, result, position, cfDataLength)
            position += cfDataLength
            expectedSequence++
        }

        if (position < totalLength) {
            Log.w(TAG, "Incomplete reassembly: got $position of $totalLength bytes")
            return ReassemblyResult.NeedMoreFrames(frames.size, totalLength)
        }

        Log.d(TAG, "Reassembly complete: $totalLength bytes from ${frames.size} frames")
        return ReassemblyResult.Complete(result)
    }

    /**
     * Process a single frame in a streaming reassembly context.
     *
     * @param state Current reassembly state
     * @param frame New frame data
     * @return ReassemblyResult (Complete, NeedMoreFrames, or Error)
     */
    fun processFrame(state: ReassemblyState, frame: ByteArray): ReassemblyResult {
        if (frame.isEmpty()) {
            return ReassemblyResult.Error("Empty frame")
        }

        val frameType = getFrameType(frame)

        return when (frameType) {
            FRAME_SINGLE -> {
                state.reset()
                val length = frame[0].toInt() and 0x0F
                if (length == 0 || length > frame.size - 1) {
                    ReassemblyResult.Error("Invalid SF length")
                } else {
                    ReassemblyResult.Complete(frame.copyOfRange(1, 1 + length))
                }
            }
            FRAME_FIRST -> {
                // Start new multi-frame sequence
                val lengthHigh = (frame[0].toInt() and 0x0F) shl 8
                val lengthLow = frame[1].toInt() and 0xFF
                state.expectedLength = lengthHigh or lengthLow
                state.isActive = true
                state.nextSequence = 1

                // Copy first frame data (bytes 2+)
                val ffDataLength = minOf(frame.size - 2, state.expectedLength)
                state.receivedData = frame.copyOfRange(2, 2 + ffDataLength)

                if (state.receivedData.size >= state.expectedLength) {
                    val result = state.receivedData.copyOf()
                    state.reset()
                    ReassemblyResult.Complete(result)
                } else {
                    ReassemblyResult.NeedMoreFrames(1, state.expectedLength)
                }
            }
            FRAME_CONSECUTIVE -> {
                if (!state.isActive) {
                    return ReassemblyResult.Error("CF without active FF")
                }

                val cfSequence = frame[0].toInt() and 0x0F
                val expectedSeq = state.nextSequence and 0x0F

                if (cfSequence != expectedSeq) {
                    Log.w(TAG, "CF sequence mismatch: expected $expectedSeq, got $cfSequence")
                }

                // Append CF data
                val cfData = frame.copyOfRange(1, frame.size)
                val newData = state.receivedData + cfData
                state.receivedData = if (newData.size > state.expectedLength) {
                    newData.copyOf(state.expectedLength)
                } else {
                    newData
                }
                state.nextSequence++

                if (state.receivedData.size >= state.expectedLength) {
                    val result = state.receivedData.copyOf()
                    state.reset()
                    ReassemblyResult.Complete(result)
                } else {
                    ReassemblyResult.NeedMoreFrames(
                        state.nextSequence,
                        state.expectedLength
                    )
                }
            }
            FRAME_FLOW_CONTROL -> {
                // Flow control is sent by receiver, not relevant for reassembly
                ReassemblyResult.Error("Unexpected FC frame")
            }
            else -> {
                ReassemblyResult.Error("Unknown frame type: $frameType")
            }
        }
    }

    /**
     * Get the frame type from first byte.
     */
    fun getFrameType(frame: ByteArray): Int {
        if (frame.isEmpty()) return -1
        return (frame[0].toInt() and 0xF0) shr 4
    }

    /**
     * Check if a response needs ISO-TP reassembly.
     */
    fun needsReassembly(firstByte: Byte): Boolean {
        val frameType = (firstByte.toInt() and 0xF0) shr 4
        return frameType == FRAME_FIRST
    }

    /**
     * Parse ISO-TP frames from raw response string.
     * Handles formats like "7E8 10 14 62 F4 78..." or "101462F478..."
     */
    fun parseFramesFromResponse(response: String): List<ByteArray> {
        val frames = mutableListOf<ByteArray>()

        // Split into lines (each line is typically a frame)
        val lines = response.lines()
            .map { it.trim() }
            .filter { it.isNotBlank() }

        for (line in lines) {
            // Remove CAN header if present (7E8, 7E0, etc.)
            var cleaned = line.replace(Regex("""^7[EFef][0-9A-Fa-f]\s*"""), "")

            // Remove spaces and convert to bytes
            cleaned = cleaned.replace(" ", "")

            if (cleaned.length < 2) continue

            try {
                val bytes = cleaned.chunked(2).map {
                    it.toInt(16).toByte()
                }.toByteArray()

                if (bytes.isNotEmpty()) {
                    frames.add(bytes)
                }
            } catch (e: NumberFormatException) {
                Log.w(TAG, "Failed to parse frame: $line")
            }
        }

        return frames
    }
}
