package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Test

class ProfessionalDiagnosticsTest {

    @Test
    fun testDecodeStoredDtcs() {
        // P0401 -> b1=0x04, b2=0x01
        // P0300 -> b1=0x03, b2=0x00
        val rawBytes = byteArrayOf(0x04.toByte(), 0x01.toByte(), 0x03.toByte(), 0x00.toByte())
        val dtcs = ProfessionalDiagnosticsManager.decodeDtcs(rawBytes, DtcType.STORED)
        
        assertEquals(2, dtcs.size)
        assertEquals("P0401", dtcs[0].code)
        assertEquals("Exhaust Gas Recirculation", dtcs[0].system)
        assertEquals(DtcType.STORED, dtcs[0].type)

        assertEquals("P0300", dtcs[1].code)
        assertEquals("Ignition System", dtcs[1].system)
    }

    @Test
    fun testDecodeFreezeFrame() {
        // Mode 02 response with PID 0C (RPM), 05 (Coolant), 0D (Speed), 04 (Load)
        val rawBytes = byteArrayOf(0x42.toByte(), 0x0C.toByte(), 0x0B.toByte(), 0xB8.toByte(), 0x5A.toByte(), 0x32.toByte(), 0x80.toByte())
        // 0x0BB8 = 3000 / 4 = 750 RPM
        // 0x5A = 90 - 40 = 50 °C
        // 0x32 = 50 km/h
        // 0x80 = 128 * 100 / 255 = 50.19%
        val ff = ProfessionalDiagnosticsManager.decodeFreezeFrame(rawBytes, "P0401")
        
        assertEquals("P0401", ff.dtcTriggered)
        assertTrue(ff.rpm.isAvailable)
        assertEquals(750.0, ff.rpm.value ?: 0.0, 0.001)
        assertTrue(ff.coolantTemp.isAvailable)
        assertEquals(50.0, ff.coolantTemp.value ?: 0.0, 0.001)
    }

    @Test
    fun testReadinessMonitors() {
        val monitors = ProfessionalDiagnosticsManager.getReadinessMonitors()
        assertTrue(monitors.isNotEmpty())
        assertTrue(monitors.any { it.monitorName.contains("Misfire") })
    }
}
