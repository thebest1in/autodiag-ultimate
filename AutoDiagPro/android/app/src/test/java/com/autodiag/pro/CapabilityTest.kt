package com.autodiag.pro

import com.autodiag.pro.utils.CapabilityManager
import org.junit.Assert.*
import org.junit.Test

class CapabilityTest {

    @Test
    fun testEmptyAndMalformedBitmask() {
        val manager = CapabilityManager()
        val emptyResponse = byteArrayOf(0x41.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte())
        val supported = manager.decodeBitmask("07E0", emptyResponse, 0x00)
        assertTrue(supported.isEmpty())

        val malformed = byteArrayOf(0x41.toByte(), 0x00.toByte(), 0x01.toByte())
        val malformedSupported = manager.decodeBitmask("07E0", malformed, 0x00)
        assertTrue(malformedSupported.isEmpty())
    }

    @Test
    fun testIndividualSupportedBitsAndMultipleRanges() {
        val manager = CapabilityManager()
        // PID 04 -> i = 3 -> byte 2 gets 0x10 (bit 4)
        val responseRange0 = byteArrayOf(0x41.toByte(), 0x00.toByte(), 0x10.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte())
        val supported0 = manager.decodeBitmask("07E0", responseRange0, 0x00)
        assertTrue(supported0.contains("0104"))

        // PID 21 (basePid 0x20) -> i = 0 -> byte 2 gets 0x80 (bit 7)
        val responseRange20 = byteArrayOf(0x41.toByte(), 0x20.toByte(), 0x80.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte())
        val supported20 = manager.decodeBitmask("07E0", responseRange20, 0x20)
        assertTrue(supported20.contains("0121"))
    }

    @Test
    fun testMultipleEcus() {
        val manager = CapabilityManager()
        val ecu1Response = byteArrayOf(0x41.toByte(), 0x00.toByte(), 0x10.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte()) // PID 04 for ECU1
        val ecu2Response = byteArrayOf(0x41.toByte(), 0x00.toByte(), 0x80.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte()) // PID 01 for ECU2

        manager.decodeBitmask("07E0", ecu1Response, 0x00)
        manager.decodeBitmask("07E2", ecu2Response, 0x00)

        assertTrue(manager.isSupported("07E0", "0104"))
        assertFalse(manager.isSupported("07E0", "0101"))

        assertTrue(manager.isSupported("07E2", "0101"))
        assertFalse(manager.isSupported("07E2", "0104"))
    }
}
