package com.powerstrokelive.app.shared.pid

import org.junit.Assert.*
import org.junit.Test

/**
 * Test suite for ISO-TP (ISO 15765-2) multi-frame reassembly.
 *
 * ISO-TP frame types:
 * - 0x0x: Single Frame (SF) - complete message in one frame
 * - 0x1x: First Frame (FF) - first part of multi-frame message
 * - 0x2x: Consecutive Frame (CF) - continuation frames
 * - 0x3x: Flow Control (FC) - flow control from receiver
 *
 * Acceptance criteria:
 * - Correctly assembles ordered frames
 * - Rejects out-of-order consecutive frames
 * - Handles incomplete frame sequences
 * - Validates length in First Frame
 */
class IsoTpReassemblerTest {

    // =============================================
    // Single Frame Tests
    // =============================================

    @Test
    fun `reassemble single frame response`() {
        // Single frame: 0x06 = SF with 6 data bytes
        // Format: [length][data...]
        val frame = byteArrayOf(
            0x06.toByte(),  // SF, 6 data bytes
            0x62.toByte(),  // Mode 22 response
            0xF4.toByte(),  // PID high
            0x5C.toByte(),  // PID low
            0x53.toByte(),  // Data byte 1
            0xDE.toByte(),  // Data byte 2
            0xAB.toByte()   // Data byte 3
        )

        val result = IsoTpReassembler.reassemble(listOf(frame))

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Complete)
        val complete = result as IsoTpReassembler.ReassemblyResult.Complete
        assertEquals(6, complete.data.size)
        assertEquals(0x62.toByte(), complete.data[0])
    }

    @Test
    fun `getFrameType correctly identifies single frame`() {
        val frame = byteArrayOf(0x06.toByte(), 0x62.toByte())
        assertEquals(IsoTpReassembler.FRAME_SINGLE, IsoTpReassembler.getFrameType(frame))
    }

    // =============================================
    // Multi-Frame Tests (First + Consecutive)
    // =============================================

    @Test
    fun `reassemble two-frame response`() {
        // First Frame: 0x10 0x0C = 12 bytes total
        // Consecutive Frame: 0x21 = sequence 1
        val firstFrame = byteArrayOf(
            0x10.toByte(), 0x0C.toByte(),  // FF, 12 bytes total
            0x62.toByte(), 0xF4.toByte(), 0x78.toByte(),  // Mode + PID
            0x01.toByte(), 0x02.toByte(), 0x03.toByte()   // First 3 data bytes
        )

        val consecutiveFrame = byteArrayOf(
            0x21.toByte(),  // CF sequence 1
            0x04.toByte(), 0x05.toByte(), 0x06.toByte(),
            0x07.toByte(), 0x08.toByte(), 0x09.toByte()   // Remaining 6 data bytes
        )

        val result = IsoTpReassembler.reassemble(listOf(firstFrame, consecutiveFrame))

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Complete)
        val complete = result as IsoTpReassembler.ReassemblyResult.Complete
        assertEquals(12, complete.data.size)
    }

    @Test
    fun `reassemble three-frame response`() {
        // Total: 20 bytes (0x14)
        val firstFrame = byteArrayOf(
            0x10.toByte(), 0x14.toByte(),  // FF, 20 bytes total
            0x62.toByte(), 0xF4.toByte(), 0x78.toByte(),
            0x01.toByte(), 0x02.toByte(), 0x03.toByte()
        )

        val cf1 = byteArrayOf(
            0x21.toByte(),  // CF sequence 1
            0x04.toByte(), 0x05.toByte(), 0x06.toByte(),
            0x07.toByte(), 0x08.toByte(), 0x09.toByte(), 0x0A.toByte()
        )

        val cf2 = byteArrayOf(
            0x22.toByte(),  // CF sequence 2
            0x0B.toByte(), 0x0C.toByte(), 0x0D.toByte(),
            0x0E.toByte(), 0x0F.toByte(), 0x10.toByte(), 0x11.toByte()
        )

        val result = IsoTpReassembler.reassemble(listOf(firstFrame, cf1, cf2))

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Complete)
        val complete = result as IsoTpReassembler.ReassemblyResult.Complete
        assertEquals(20, complete.data.size)
    }

    @Test
    fun `getFrameType correctly identifies first frame`() {
        val frame = byteArrayOf(0x10.toByte(), 0x14.toByte(), 0x62.toByte())
        assertEquals(IsoTpReassembler.FRAME_FIRST, IsoTpReassembler.getFrameType(frame))
    }

    @Test
    fun `getFrameType correctly identifies consecutive frame`() {
        val frame = byteArrayOf(0x21.toByte(), 0x04.toByte(), 0x05.toByte())
        assertEquals(IsoTpReassembler.FRAME_CONSECUTIVE, IsoTpReassembler.getFrameType(frame))
    }

    // =============================================
    // Error Handling
    // =============================================

    @Test
    fun `reassemble with empty frames list returns error`() {
        val result = IsoTpReassembler.reassemble(emptyList())

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Error)
    }

    @Test
    fun `reassemble with empty first frame returns error`() {
        val result = IsoTpReassembler.reassemble(listOf(byteArrayOf()))

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Error)
    }

    @Test
    fun `incomplete multi-frame returns NeedMoreFrames`() {
        // First Frame says 20 bytes, but we only provide first frame
        val firstFrame = byteArrayOf(
            0x10.toByte(), 0x14.toByte(),  // FF, 20 bytes total
            0x62.toByte(), 0xF4.toByte(), 0x78.toByte(),
            0x01.toByte(), 0x02.toByte(), 0x03.toByte()
        )

        val result = IsoTpReassembler.reassemble(listOf(firstFrame))

        assertTrue(result is IsoTpReassembler.ReassemblyResult.NeedMoreFrames)
    }

    @Test
    fun `invalid single frame length returns error`() {
        // SF says 10 bytes but frame is shorter
        val frame = byteArrayOf(0x0A.toByte(), 0x62.toByte(), 0xF4.toByte())

        val result = IsoTpReassembler.reassemble(listOf(frame))

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Error)
    }

    // =============================================
    // Streaming Reassembly (processFrame)
    // =============================================

    @Test
    fun `processFrame handles single frame`() {
        val state = IsoTpReassembler.ReassemblyState()
        val frame = byteArrayOf(
            0x04.toByte(),  // SF, 4 data bytes
            0x62.toByte(), 0xF4.toByte(), 0x5C.toByte(), 0x53.toByte()
        )

        val result = IsoTpReassembler.processFrame(state, frame)

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Complete)
        assertFalse(state.isActive)  // State should be reset
    }

    @Test
    fun `processFrame handles first frame`() {
        val state = IsoTpReassembler.ReassemblyState()
        val firstFrame = byteArrayOf(
            0x10.toByte(), 0x0C.toByte(),  // FF, 12 bytes
            0x62.toByte(), 0xF4.toByte(), 0x78.toByte(),
            0x01.toByte(), 0x02.toByte(), 0x03.toByte()
        )

        val result = IsoTpReassembler.processFrame(state, firstFrame)

        assertTrue(result is IsoTpReassembler.ReassemblyResult.NeedMoreFrames)
        assertTrue(state.isActive)
        assertEquals(12, state.expectedLength)
    }

    @Test
    fun `processFrame completes on consecutive frame`() {
        val state = IsoTpReassembler.ReassemblyState()

        // Process first frame
        val firstFrame = byteArrayOf(
            0x10.toByte(), 0x0C.toByte(),  // FF, 12 bytes
            0x62.toByte(), 0xF4.toByte(), 0x78.toByte(),
            0x01.toByte(), 0x02.toByte(), 0x03.toByte()
        )
        IsoTpReassembler.processFrame(state, firstFrame)

        // Process consecutive frame
        val cf = byteArrayOf(
            0x21.toByte(),  // CF sequence 1
            0x04.toByte(), 0x05.toByte(), 0x06.toByte(),
            0x07.toByte(), 0x08.toByte(), 0x09.toByte()
        )
        val result = IsoTpReassembler.processFrame(state, cf)

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Complete)
        assertFalse(state.isActive)  // State reset after completion
    }

    @Test
    fun `processFrame rejects consecutive frame without first frame`() {
        val state = IsoTpReassembler.ReassemblyState()
        val cf = byteArrayOf(0x21.toByte(), 0x04.toByte(), 0x05.toByte())

        val result = IsoTpReassembler.processFrame(state, cf)

        assertTrue(result is IsoTpReassembler.ReassemblyResult.Error)
    }

    // =============================================
    // needsReassembly Detection
    // =============================================

    @Test
    fun `needsReassembly returns true for first frame`() {
        assertTrue(IsoTpReassembler.needsReassembly(0x10.toByte()))
        assertTrue(IsoTpReassembler.needsReassembly(0x1F.toByte()))
    }

    @Test
    fun `needsReassembly returns false for single frame`() {
        assertFalse(IsoTpReassembler.needsReassembly(0x06.toByte()))
        assertFalse(IsoTpReassembler.needsReassembly(0x0F.toByte()))
    }

    @Test
    fun `needsReassembly returns false for consecutive frame`() {
        assertFalse(IsoTpReassembler.needsReassembly(0x21.toByte()))
    }

    // =============================================
    // parseFramesFromResponse
    // =============================================

    @Test
    fun `parseFramesFromResponse parses multi-line response`() {
        val response = """
            7E8 10 14 62 F4 78 01 02 03
            7E8 21 04 05 06 07 08 09 0A
            7E8 22 0B 0C 0D 0E 0F 10 11
        """.trimIndent()

        val frames = IsoTpReassembler.parseFramesFromResponse(response)

        assertEquals(3, frames.size)
        assertEquals(0x10.toByte(), frames[0][0])  // First frame
        assertEquals(0x21.toByte(), frames[1][0])  // CF 1
        assertEquals(0x22.toByte(), frames[2][0])  // CF 2
    }

    @Test
    fun `parseFramesFromResponse strips CAN headers`() {
        val response = "7E8 06 62 F4 5C 53 DE AB"
        val frames = IsoTpReassembler.parseFramesFromResponse(response)

        assertEquals(1, frames.size)
        // Should have stripped 7E8, leaving 06 62 F4 5C 53 DE AB
        assertEquals(0x06.toByte(), frames[0][0])
    }

    @Test
    fun `parseFramesFromResponse handles no-space format`() {
        val response = "0662F45C53"  // No spaces
        val frames = IsoTpReassembler.parseFramesFromResponse(response)

        assertEquals(1, frames.size)
        assertEquals(5, frames[0].size)
    }
}
