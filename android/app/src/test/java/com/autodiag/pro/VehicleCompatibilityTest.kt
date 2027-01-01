package com.autodiag.pro

import com.autodiag.pro.utils.VehicleCompatibilityManager
import org.junit.Assert.*
import org.junit.Test

class VehicleCompatibilityTest {

    @Test
    fun testValidVinDecoding() {
        // Mode 09 PID 02 response with valid 17-char VIN
        val vinString = "VF77BRHZHGJ123456"
        val bytes = vinString.toByteArray(Charsets.US_ASCII)
        val measured = VehicleCompatibilityManager.decodeVin(bytes)
        assertTrue(measured.isAvailable)
        assertEquals("VF77BRHZHGJ123456", measured.value)
    }

    @Test
    fun testInvalidOrShortVinRejected() {
        val shortVin = "SHORT123"
        val bytes = shortVin.toByteArray(Charsets.US_ASCII)
        val measured = VehicleCompatibilityManager.decodeVin(bytes)
        assertFalse(measured.isAvailable)
        assertEquals("N/A", measured.displayString)
    }
}
