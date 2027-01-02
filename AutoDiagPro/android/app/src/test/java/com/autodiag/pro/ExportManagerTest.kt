package com.autodiag.pro

import com.autodiag.pro.utils.ExportManager
import org.junit.Assert.*
import org.junit.Test

class ExportManagerTest {

    @Test
    fun testExcelColumnNames() {
        assertEquals("A", ExportManager.getExcelColumnName(0))
        assertEquals("Z", ExportManager.getExcelColumnName(25))
        assertEquals("AA", ExportManager.getExcelColumnName(26))
        assertEquals("AZ", ExportManager.getExcelColumnName(51))
        assertEquals("BA", ExportManager.getExcelColumnName(52))
        assertEquals("ZZ", ExportManager.getExcelColumnName(701))
    }

    @Test
    fun testCoordinateValidationAndXmlEscaping() {
        assertTrue(ExportManager.isValidCoordinate(33.573, -7.590))
        assertFalse(ExportManager.isValidCoordinate(95.0, 10.0))
        assertFalse(ExportManager.isValidCoordinate(10.0, 185.0))

        val escaped = ExportManager.escapeXml("Test & Co <Report> \"Quote\" 'A'")
        assertEquals("Test &amp; Co &lt;Report&gt; &quot;Quote&quot; &apos;A&apos;", escaped)
    }
}
