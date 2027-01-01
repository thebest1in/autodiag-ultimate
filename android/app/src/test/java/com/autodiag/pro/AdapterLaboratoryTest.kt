package com.autodiag.pro

import com.autodiag.pro.utils.AdapterLaboratoryManager
import com.autodiag.pro.utils.AdapterStatus
import org.junit.Assert.*
import org.junit.Test

class AdapterLaboratoryTest {

    @Test
    fun testAdapterEvaluationValidCan() {
        val latencies = listOf(45L, 50L, 55L, 48L)
        val report = AdapterLaboratoryManager.evaluateAdapter(latencies, 1, 100, 12.6, "ISO 15765-4 (CAN 11/500)", "ELM327 v1.5")
        
        assertTrue(report.isCompatible)
        assertEquals(AdapterStatus.READY, report.status)
        assertEquals("ISO 15765-4 CAN", report.detectedProtocol)
        assertEquals(12.6, report.voltageV ?: 0.0, 0.001)
    }

    @Test
    fun testInsufficientDataAndZeroRequests() {
        val report = AdapterLaboratoryManager.evaluateAdapter(emptyList(), 0, 0, null, "", "Disconnected")
        assertEquals(AdapterStatus.INSUFFICIENT_DATA, report.status)
        assertFalse(report.isCompatible)
        assertEquals("UNKNOWN", report.detectedProtocol)
    }

    @Test
    fun testIncompatibleVoltageAndMalformedProtocol() {
        val latencies = listOf(100L, 120L)
        val report = AdapterLaboratoryManager.evaluateAdapter(latencies, 2, 50, 18.0, "UNKNOWN PROTOCOL", "Bad Adapter")
        assertFalse(report.isCompatible)
        assertEquals(AdapterStatus.ERROR, report.status)
        assertEquals("UNKNOWN", report.detectedProtocol)
    }
}
