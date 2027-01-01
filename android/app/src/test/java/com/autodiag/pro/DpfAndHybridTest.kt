package com.autodiag.pro

import com.autodiag.pro.utils.DpfLaboratoryManager
import com.autodiag.pro.utils.HybridBatteryManager
import org.junit.Assert.*
import org.junit.Test

class DpfAndHybridTest {

    @Test
    fun testDpfAnalysis() {
        val status = DpfLaboratoryManager.analyzeDpf(45.0, 15.0, 25, 450.0, 620.0)
        assertEquals(45.0, status.sootLoadPercent, 0.001)
        assertEquals(2.5, status.differentialPressureKpa, 0.001)
        assertEquals("ACTIVE", status.regenerationStatus)
        assertEquals(4, status.injectorCorrections.size)
    }

    @Test
    fun testHybridBatteryAnalysis() {
        val blockVoltages = listOf(1.21, 1.22, 1.20, 1.19, 1.21)
        val temps = listOf(28.0, 29.0, 28.5)
        val status = HybridBatteryManager.analyzeBattery(blockVoltages, temps, -15.5)

        assertEquals(6.03, status.packVoltage, 0.001)
        assertEquals(-15.5, status.packCurrentAmps, 0.001)
        assertTrue(status.voltageImbalanceMv > 0.0)
        assertEquals("HEALTHY", status.healthStatus)
    }
}
