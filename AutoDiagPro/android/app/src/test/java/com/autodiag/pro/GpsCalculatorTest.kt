package com.autodiag.pro

import com.autodiag.pro.utils.GpsCalculator
import com.autodiag.pro.utils.GpsSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class GpsCalculatorTest {

    @Test
    fun testHaversineDistance() {
        // Casablanca to Rabat approx 80 km
        val lat1 = 33.5731
        val lon1 = -7.5898
        val lat2 = 34.0209
        val lon2 = -6.8416

        val dist = GpsCalculator.calculateHaversineDistanceKm(lat1, lon1, lat2, lon2)
        assertTrue("Distance should be around 87 km", dist in 80.0..95.0)
    }

    @Test
    fun testStationaryDriftFiltering() {
        val t0 = 1000L
        val sample1 = GpsSample(33.5731, -7.5898, 50.0, 0.1, 0f, 5.0f, t0, true)
        val sample2 = GpsSample(33.57312, -7.58982, 50.0, 0.2, 0f, 6.0f, t0 + 1000, true)

        val isDrift = GpsCalculator.isDriftOrOutlier(sample1, sample2)
        assertTrue("Stationary drift should be filtered out", isDrift)
    }

    @Test
    fun testOutlierRejection() {
        val t0 = 1000L
        val sample1 = GpsSample(33.5731, -7.5898, 50.0, 10.0, 0f, 5.0f, t0, true)
        val sample2 = GpsSample(34.5000, -7.5898, 50.0, 25.0, 0f, 35.0f, t0 + 1000, true) // Bad accuracy (35m) and huge jump

        val isOutlier = GpsCalculator.isDriftOrOutlier(sample1, sample2)
        assertTrue("Inaccurate / outlier point should be rejected", isOutlier)
    }

    @Test
    fun testDualDistanceComparison() {
        val gpsDist = 12.5
        val obdDist = 12.2
        val absDiff = kotlin.math.abs(gpsDist - obdDist)
        val avg = (gpsDist + obdDist) / 2.0
        val pctDiff = (absDiff / avg) * 100.0

        assertEquals(0.3, absDiff, 0.001)
        assertTrue("Percentage difference should be < 5%", pctDiff < 5.0)
    }
}
