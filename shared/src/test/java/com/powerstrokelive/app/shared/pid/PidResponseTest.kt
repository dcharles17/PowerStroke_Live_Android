package com.powerstrokelive.app.shared.pid

import org.junit.Assert.*
import org.junit.Test

/**
 * Golden test suite for PidResponse parsing.
 *
 * These tests ensure deterministic parsing across all response formats:
 * - Spaces on/off (ATS0/ATS1)
 * - Headers on/off (ATH0/ATH1)
 * - ISO-TP multi-frame
 * - FORScan style formatting
 * - Noise patterns (SEARCHING..., OK, etc.)
 *
 * Acceptance criteria:
 * - parse() returns identical bytes for same payload across all formats
 * - Error responses return isValid=false
 * - All tests should pass without real adapter connection
 */
class PidResponseTest {

    // =============================================
    // Basic Response Formats
    // =============================================

    @Test
    fun `parse Mode 22 response with spaces on headers off`() {
        // Standard format with spaces (ATS1 default)
        val response = "62 F4 5C 53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        assertArrayEquals(byteArrayOf(0x53.toByte()), result.data)
        assertTrue(result.isValid)
    }

    @Test
    fun `parse Mode 22 response with spaces off headers off`() {
        // ATS0 mode - no spaces in response
        val response = "62F45C53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        assertArrayEquals(byteArrayOf(0x53.toByte()), result.data)
        assertTrue(result.isValid)
    }

    @Test
    fun `parse Mode 22 response with multiple data bytes`() {
        val response = "62 F4 5C 53 DE AB"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        assertArrayEquals(
            byteArrayOf(0x53.toByte(), 0xDE.toByte(), 0xAB.toByte()),
            result.data
        )
    }

    @Test
    fun `parse Mode 01 response with spaces on`() {
        // Mode 01 (coolant temp) - single byte PID
        val response = "41 05 7C"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("41", result!!.mode)
        assertEquals("05", result.pid)
        assertArrayEquals(byteArrayOf(0x7C.toByte()), result.data)
        assertTrue(result.isValid)
    }

    @Test
    fun `parse Mode 01 response without spaces`() {
        val response = "41057C"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("41", result!!.mode)
        assertEquals("05", result.pid)
        assertArrayEquals(byteArrayOf(0x7C.toByte()), result.data)
    }

    // =============================================
    // Headers On (ATH1) Formats
    // =============================================

    @Test
    fun `parse response with CAN header 7E8`() {
        // ATH1 mode - includes CAN header
        val response = "7E8 06 62 F4 5C 53 DE AB"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        // Note: 06 is the length byte, should be stripped
        assertTrue(result.isValid)
    }

    @Test
    fun `parse response with CAN header 7E0`() {
        val response = "7E0 04 62 F4 5C 53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
    }

    // =============================================
    // Command Echo Removal
    // =============================================

    @Test
    fun `parse response with command echo`() {
        // Some adapters echo the command before the response
        val response = "22 F45C 62 F4 5C 53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        assertArrayEquals(byteArrayOf(0x53.toByte()), result.data)
    }

    @Test
    fun `parse response with command echo no spaces`() {
        val response = "22F45C62F45C53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
    }

    // =============================================
    // FORScan / Multi-line Formats
    // =============================================

    @Test
    fun `parse FORScan style multiline response`() {
        // Some tools show 0: 1: prefixes
        val response = "0: 62 F4 5C 53\n1: 2D 30"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        // Should concatenate data from multiple lines
        assertTrue(result.data.isNotEmpty())
    }

    @Test
    fun `parse response with 00A prefix`() {
        // Some adapters use 00A style line numbering
        val response = "00A 0: 62 F4 5C 53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
    }

    // =============================================
    // Noise Filtering
    // =============================================

    @Test
    fun `parse response with SEARCHING noise`() {
        val response = "SEARCHING...\n62 F4 5C 53\n>"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)
        assertArrayEquals(byteArrayOf(0x53.toByte()), result.data)
    }

    @Test
    fun `parse response with OK noise`() {
        val response = "OK\n62 F4 5C 53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
    }

    @Test
    fun `parse response with multiple noise lines`() {
        val response = "SEARCHING...\nBUS INIT\n62 F4 5C 53\n>"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
    }

    @Test
    fun `parse response with prompt character`() {
        val response = "62 F4 5C 53>"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
    }

    // =============================================
    // Error Responses
    // =============================================

    @Test
    fun `parse NO DATA error response`() {
        val response = "NO DATA"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertFalse(result!!.isValid)
    }

    @Test
    fun `parse UNABLE TO CONNECT error`() {
        val response = "UNABLE TO CONNECT"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertFalse(result!!.isValid)
    }

    @Test
    fun `parse CAN ERROR response`() {
        val response = "CAN ERROR"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertFalse(result!!.isValid)
    }

    @Test
    fun `parse question mark error`() {
        val response = "?"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertFalse(result!!.isValid)
    }

    @Test
    fun `parse STOPPED response`() {
        val response = "STOPPED"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertFalse(result!!.isValid)
    }

    // =============================================
    // Edge Cases
    // =============================================

    @Test
    fun `parse empty response returns null`() {
        val response = ""
        val result = PidResponse.parse(response)
        assertNull(result)
    }

    @Test
    fun `parse whitespace only response returns null`() {
        val response = "   \n  \r  "
        val result = PidResponse.parse(response)
        assertNull(result)
    }

    @Test
    fun `parse just prompt character returns null`() {
        val response = ">"
        val result = PidResponse.parse(response)
        assertNull(result)
    }

    @Test
    fun `parse lowercase hex is normalized to uppercase`() {
        val response = "62 f4 5c 53"
        val result = PidResponse.parse(response)

        assertNotNull(result)
        assertEquals("62", result!!.mode)
        assertEquals("F45C", result.pid)  // Should be uppercase
    }

    // =============================================
    // ISO-TP Frame Detection
    // =============================================

    @Test
    fun `isFirstFrame detects ISO-TP first frame`() {
        // 0x10 = First Frame type
        val data = byteArrayOf(0x10.toByte(), 0x14.toByte(), 0x62.toByte())
        assertTrue(PidResponse.isFirstFrame(data))
    }

    @Test
    fun `isFirstFrame returns false for single frame`() {
        // 0x06 = Single Frame with 6 data bytes
        val data = byteArrayOf(0x06.toByte(), 0x62.toByte(), 0xF4.toByte())
        assertFalse(PidResponse.isFirstFrame(data))
    }

    @Test
    fun `isConsecutiveFrame detects ISO-TP consecutive frame`() {
        // 0x21 = Consecutive Frame seq 1
        val data = byteArrayOf(0x21.toByte(), 0x04.toByte(), 0x05.toByte())
        assertTrue(PidResponse.isConsecutiveFrame(data))
    }

    @Test
    fun `isConsecutiveFrame returns false for first frame`() {
        val data = byteArrayOf(0x10.toByte(), 0x14.toByte(), 0x62.toByte())
        assertFalse(PidResponse.isConsecutiveFrame(data))
    }

    // =============================================
    // Consistency Tests
    // =============================================

    @Test
    fun `same payload returns identical data across all formats`() {
        // All these should produce mode=62, pid=F45C, data=[0x53, 0xDE]
        val formats = listOf(
            "62 F4 5C 53 DE",           // Spaces on, headers off
            "62F45C53DE",               // Spaces off, headers off
            "7E8 05 62 F4 5C 53 DE",    // Headers on with length byte
            "22 F45C 62 F4 5C 53 DE",   // With command echo
            "SEARCHING...\n62 F4 5C 53 DE\n>",  // With noise
            "0: 62 F4 5C 53 DE"         // FORScan style
        )

        val expectedData = byteArrayOf(0x53.toByte(), 0xDE.toByte())

        for (format in formats) {
            val result = PidResponse.parse(format)
            assertNotNull("Failed to parse: $format", result)
            assertEquals("Mode mismatch for: $format", "62", result!!.mode)
            assertEquals("PID mismatch for: $format", "F45C", result.pid)
            assertArrayEquals(
                "Data mismatch for: $format",
                expectedData,
                result.data
            )
        }
    }
}
