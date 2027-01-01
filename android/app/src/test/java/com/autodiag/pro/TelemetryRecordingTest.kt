package com.autodiag.pro

import com.autodiag.pro.utils.TelemetryRecordingManager
import org.junit.Assert.*
import org.junit.Test

class TelemetryRecordingTest {

    @Test
    fun testTelemetryRecordingAndTripSummary() {
        val manager = TelemetryRecordingManager(fuelPricePerLiterMad = 12.0)
        manager.startTrip()

        val t0 = System.currentTimeMillis()
        manager.recordPoint(800.0, 85.0, 0.0, 20.0, 12.6, t0)
        manager.recordPoint(2500.0, 90.0, 80.0, 45.0, 14.2, t0 + 60000) // 1 minute later, 80 km/h
        manager.recordPoint(2000.0, 90.0, 60.0, 30.0, 14.0, t0 + 120000) // 2 minutes later, 60 km/h

        val points = manager.getRecordedPoints()
        assertEquals(3, points.size)

        val summary = manager.calculateTripSummary("trip_001")
        assertEquals("trip_001", summary.tripId)
        assertTrue(summary.distanceKm > 0.0)
        assertTrue(summary.fuelConsumedLiters > 0.0)
        assertTrue(summary.fuelCostMad > 0.0)

        val json = manager.exportToJson()
        assertTrue(json.contains("rpm"))
        assertTrue(json.contains("coolant"))
    }
}
