package com.autodiag.pro

import com.autodiag.pro.utils.AdapterLaboratoryManager
import com.autodiag.pro.utils.AdapterStatus
import org.junit.Assert.*
import org.junit.Test

class AdapterLaboratoryTest {

    @Test
    fun testStrictProtocolParsingAndValidation() {
        val latencies = listOf(30L, 40L, 35L)
        val report = AdapterLaboratoryManager.evaluateAdapter(latencies, 0, 50, 12.4, "ISO 15765-4 (CAN 11/500)", "ELM327")
        assertTrue(report.isCompatible)
        assertEquals("ISO 15765-4 CAN", report.detectedProtocol)
        assertEquals(AdapterStatus.READY, report.status)
    }

    @Test
    fun testInvalidRequestsAndNegativeDrops() {
        val report = AdapterLaboratoryManager.evaluateAdapter(listOf(50L), -1, 10, 12.0, "CAN", "Bad Input")
        assertEquals(AdapterStatus.INSUFFICIENT_DATA, report.status)
        assertFalse(report.isCompatible)
    }

    @Test
    fun testUnknownProtocolReturnsUnknown() {
        val latencies = listOf(40L)
        val report = AdapterLaboratoryManager.evaluateAdapter(latencies, 0, 10, 12.5, "UNKNOWN_PROTO_XYZ", "Unknown")
        assertEquals("UNKNOWN", report.detectedProtocol)
        assertFalse(report.isCompatible)
    }
}
