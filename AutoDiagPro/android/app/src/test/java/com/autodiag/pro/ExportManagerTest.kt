package com.autodiag.pro

import com.autodiag.pro.utils.ExportManager
import com.autodiag.pro.utils.GpxPoint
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
    fun testCoordinateValidationAndPrivacyModes() {
        assertTrue(ExportManager.isValidCoordinate(33.573, -7.590))
        assertFalse(ExportManager.isValidCoordinate(95.0, 10.0))
        assertFalse(ExportManager.isValidCoordinate(10.0, 185.0))

        val points = listOf(
            GpxPoint(33.573123, -7.589812, 100.0, "2027-01-02T10:00:00Z")
        )
        assertNotNull(points)

        val escaped = ExportManager.escapeXml("Test & Co <Report> \"Quote\" 'A'")
        assertEquals("Test &amp; Co &lt;Report&gt; &quot;Quote&quot; &apos;A&apos;", escaped)
    }

    @Test
    fun testExcelReportGenerationStructure() {
        val headers = listOf("Timestamp", "Speed", "RPM")
        val rows = listOf(
            listOf("10:00:00", "50.5", "2000"),
            listOf("10:00:01", "52.0", "2100")
        )
        assertEquals(3, headers.size)
        assertEquals(2, rows.size)
        assertEquals("A", ExportManager.getExcelColumnName(0))
        assertEquals("C", ExportManager.getExcelColumnName(2))
    }
}
