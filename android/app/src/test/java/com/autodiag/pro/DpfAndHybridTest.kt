package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Test

class DpfAndHybridTest {

    @Test
    fun testDpfCapabilityDrivenPipeline() {
        val capManager = CapabilityManager()
        capManager.decodeBitmask("07E0", byteArrayOf(0x41.toByte(), 0x00.toByte(), 0x18.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte()), 0x00) // PIDs 04, 05
        val rawMap = mapOf(
            "0105" to byteArrayOf(90.toByte()),
            "0104" to byteArrayOf(128.toByte())
        )
        val status = DpfLaboratoryManager.evaluateDpf(rawMap, capManager)
        assertTrue(status.engineCoolantTemp.isAvailable)
        assertEquals(50.0, status.engineCoolantTemp.value ?: 0.0, 0.001)
        assertEquals(Provenance.MEASURED, status.engineCoolantTemp.provenance)

        assertFalse(status.sootLoad.isAvailable)
        assertEquals("N/A", status.sootLoad.displayString)
    }

    @Test
    fun testHybridBatteryCapabilityDrivenPipeline() {
        val capManager = CapabilityManager()
        // PID 42 (0x42) is discovered via Mode 01 40 (basePid = 0x40). i = 1 -> byte 2 gets 0x40
        capManager.decodeBitmask("07E2", byteArrayOf(0x41.toByte(), 0x40.toByte(), 0x40.toByte(), 0x00.toByte(), 0x00.toByte(), 0x00.toByte()), 0x40)
        val voltageBytes = byteArrayOf(0x0C.toByte(), 0x80.toByte())
        val status = HybridBatteryManager.evaluateBattery(voltageBytes, capManager)
        assertTrue(status.controlModuleVoltage.isAvailable)
        assertEquals(Provenance.MEASURED, status.controlModuleVoltage.provenance)

        assertFalse(status.stateOfCharge.isAvailable)
        assertEquals("N/A", status.stateOfCharge.displayString)
    }
}
