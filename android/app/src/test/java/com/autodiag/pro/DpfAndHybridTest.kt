package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Test

class DpfAndHybridTest {

    @Test
    fun testDpfCapabilityDrivenPipeline() {
        val capManager = CapabilityManager(setOf("0104", "0105"))
        val rawMap = mapOf(
            "0105" to byteArrayOf(90.toByte()), // 90 - 40 = 50°C
            "0104" to byteArrayOf(128.toByte())  // 128 * 100 / 255 = 50.19%
        )
        val status = DpfLaboratoryManager.evaluateDpf(rawMap, capManager)
        assertTrue(status.engineCoolantTemp.isAvailable)
        assertEquals(50.0, status.engineCoolantTemp.value ?: 0.0, 0.001)
        assertEquals(Provenance.MEASURED, status.engineCoolantTemp.provenance)

        // Unverified DPF manufacturer PIDs remain UNAVAILABLE
        assertFalse(status.sootLoad.isAvailable)
        assertEquals("N/A", status.sootLoad.displayString)
    }

    @Test
    fun testHybridBatteryCapabilityDrivenPipeline() {
        val capManager = CapabilityManager(setOf("0142"))
        val voltageBytes = byteArrayOf(0x0C.toByte(), 0x80.toByte()) // 3200 -> 3.2V
        val status = HybridBatteryManager.evaluateBattery(voltageBytes, capManager)
        assertTrue(status.controlModuleVoltage.isAvailable)
        assertEquals(Provenance.MEASURED, status.controlModuleVoltage.provenance)

        // Unverified hybrid pack blocks remain UNAVAILABLE
        assertFalse(status.stateOfCharge.isAvailable)
        assertEquals("N/A", status.stateOfCharge.displayString)
    }
}
