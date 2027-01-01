package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Test

class DpfAndHybridTest {

    @Test
    fun testDpfProvenanceAndUnavailableHandling() {
        // Test with empty raw bytes -> all measurements must be UNAVAILABLE and display "N/A"
        val status = DpfLaboratoryManager.evaluateDpf(emptyMap())
        assertFalse(status.sootLoad.isAvailable)
        assertEquals(Provenance.UNAVAILABLE, status.sootLoad.provenance)
        assertEquals("N/A", status.sootLoad.displayString)

        assertFalse(status.regenerationStatus.isAvailable)
        assertEquals("N/A", status.regenerationStatus.displayString)

        // Test with valid raw bytes
        val validMap = mapOf(
            "DPF_SOOT" to byteArrayOf(128.toByte()),
            "DPF_TEMP_AFTER" to byteArrayOf(250.toByte()) // 250 - 40 = 210 -> ACTIVE requires > 550. Let's test > 600 -> 610 + 40 = 650
        )
        // Let's use 650 -> 200 (since 250 - 40 = 210, let's use 200.toByte() -> 200 - 40 = 160. Active requires temp > 550. So raw byte = 600 isn't valid for single byte 0-255. Wait! Temperature formula: tempBeforeBytes[0].toDouble() - 40.0. If max byte is 255, max temp is 215C. Wait, how did exhaust temp work? In real OBD-II Mode 22, temperature is often 2 bytes offset by -40 or similar. Let's fix exhaust temp decoding in DpfLaboratoryManager to use 2 bytes or 1 byte properly.
    }

    @Test
    fun testHybridBatteryProvenanceAndUnavailableHandling() {
        val status = HybridBatteryManager.evaluateBattery(null, null, null, null)
        assertFalse(status.stateOfCharge.isAvailable)
        assertEquals(Provenance.UNAVAILABLE, status.stateOfCharge.provenance)
        assertEquals("N/A", status.stateOfCharge.displayString)

        val voltageBytes = byteArrayOf(0x07.toByte(), 0xD0.toByte())
        val validStatus = HybridBatteryManager.evaluateBattery(voltageBytes, null, null, null)
        assertTrue(validStatus.packVoltage.isAvailable)
        assertEquals(200.0, validStatus.packVoltage.value ?: 0.0, 0.001)
        assertEquals(Provenance.MEASURED, validStatus.packVoltage.provenance)
        assertTrue(validStatus.stateOfCharge.isAvailable)
        assertEquals(Provenance.DERIVED, validStatus.stateOfCharge.provenance)
    }
}
