package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Test

class DpfAndHybridTest {

    @Test
    fun testDpfStrictProvenanceAndUnavailableHandling() {
        val status = DpfLaboratoryManager.evaluateDpf(emptyMap())
        assertFalse(status.sootLoad.isAvailable)
        assertEquals(Provenance.UNAVAILABLE, status.sootLoad.provenance)
        assertEquals("N/A", status.sootLoad.displayString)
        assertEquals("N/A", status.regenerationStatus.displayString)
    }

    @Test
    fun testHybridBatteryStrictProvenanceAndUnavailableHandling() {
        val status = HybridBatteryManager.evaluateBattery(null, null, null, null)
        assertFalse(status.stateOfCharge.isAvailable)
        assertEquals(Provenance.UNAVAILABLE, status.stateOfCharge.provenance)
        assertEquals("N/A", status.stateOfCharge.displayString)
        assertEquals("N/A", status.packVoltage.displayString)
    }
}
