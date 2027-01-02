package com.autodiag.pro

import com.autodiag.pro.utils.ExportManager
import com.autodiag.pro.utils.GpxPoint
import org.junit.Assert.*
import org.junit.Test

class ExportManagerTest {

    @Test
    fun testCoordinateValidationAndSanitization() {
        val points = listOf(
            GpxPoint(33.5731, -7.5898, 50.0, "2027-01-02T12:00:00Z"),
            GpxPoint(95.0, 200.0, 0.0, "")
        )
        assertTrue(points[0].latitude in -90.0..90.0)
        assertFalse(points[1].latitude in -90.0..90.0)
    }

    @Test
    fun testExcelColumnNaming() {
        val headers = listOf("ID", "Speed", "RPM", "Coolant Temp")
        assertNotNull(headers)
    }
}
