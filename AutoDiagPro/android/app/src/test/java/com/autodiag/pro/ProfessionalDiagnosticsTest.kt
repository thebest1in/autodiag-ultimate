package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Test

class ProfessionalDiagnosticsTest {

    @Test
    fun testDecodeStoredDtcsWithServiceEcho() {
        val rawBytes = byteArrayOf(0x43.toByte(), 0x04.toByte(), 0x01.toByte(), 0x03.toByte(), 0x00.toByte())
        val dtcs = ProfessionalDiagnosticsManager.decodeDtcs(rawBytes, DtcType.STORED)
        
        assertEquals(2, dtcs.size)
        assertEquals("P0401", dtcs[0].code)
        assertEquals("Medium", dtcs[0].severity)

        assertEquals("P0300", dtcs[1].code)
        assertEquals("High", dtcs[1].severity)
    }

    @Test
    fun testUnknownDtcSeverityIsUnknown() {
        val info = ProfessionalDiagnosticsManager.lookupDtcInfo("P9999", DtcType.STORED)
        assertEquals("UNKNOWN", info.severity)
    }

    @Test
    fun testDecodeReadinessMonitors() {
        val rawBytes = byteArrayOf(0x41.toByte(), 0x01.toByte(), 0x07.toByte(), 0x65.toByte(), 0x04.toByte(), 0x11.toByte())
        val monitors = ProfessionalDiagnosticsManager.decodeReadinessMonitors(rawBytes)
        assertTrue(monitors.isNotEmpty())
        assertEquals(Provenance.MEASURED, monitors[0].provenance)
    }
}
