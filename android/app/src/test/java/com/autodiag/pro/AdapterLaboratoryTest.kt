package com.autodiag.pro

import com.autodiag.pro.utils.AdapterLaboratoryManager
import org.junit.Assert.*
import org.junit.Test

class AdapterLaboratoryTest {

    @Test
    fun testAdapterEvaluation() {
        val latencies = listOf(45L, 50L, 55L, 48L)
        val report = AdapterLaboratoryManager.evaluateAdapter(latencies, 1, 100, 12.6, "ELM327 v1.5 OBD2")
        
        assertTrue(report.isCompatible)
        assertEquals(49.5, report.averageLatencyMs, 0.001)
        assertEquals(0.01, report.droppedResponseRate, 0.001)
        assertTrue(report.reliabilityScore > 80)
    }

    @Test
    fun testIncompatibleAdapterVoltage() {
        val latencies = listOf(300L, 350L)
        val report = AdapterLaboratoryManager.evaluateAdapter(latencies, 25, 100, 17.2, "Faulty Adapter")

        assertFalse(report.isCompatible)
        assertEquals(0.25, report.droppedResponseRate, 0.001)
    }
}
