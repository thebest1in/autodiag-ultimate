package com.autodiag.pro

import com.autodiag.pro.utils.TripCalculator
import com.autodiag.pro.utils.TripSample
import org.junit.Assert.assertEquals
import org.junit.Test

class TripCalculatorTest {

    @Test
    fun testStationaryVehicle40Seconds() {
        val startTime = 1000L
        val samples = listOf(
            TripSample(startTime, 0.0, 0.5, 800.0, 20.0),
            TripSample(startTime + 20000, 0.0, 0.5, 800.0, 20.0),
            TripSample(startTime + 40000, 0.0, 0.5, 800.0, 20.0)
        )
        val stats = TripCalculator.calculateTrip(startTime, startTime + 40000, samples, 12.5)
        assertEquals(0.0, stats.distanceKm, 0.0001)
        assertEquals(40L, stats.durationSeconds)
    }

    @Test
    fun testConstantSpeed36KmhFor40Seconds() {
        val startTime = 1000L
        // 36 km/h for 40 seconds should be 36 * (40 / 3600) = 0.4 km
        val samples = listOf(
            TripSample(startTime, 36.0, 1.0, 2000.0, 40.0),
            TripSample(startTime + 40000, 36.0, 1.0, 2000.0, 40.0)
        )
        val stats = TripCalculator.calculateTrip(startTime, startTime + 40000, samples, 12.5)
        assertEquals(0.4, stats.distanceKm, 0.001)
    }

    @Test
    fun testConstantFuelRate09LhFor40Seconds() {
        val startTime = 1000L
        // 0.9 L/h for 40 seconds should be 0.9 * (40 / 3600) = 0.01 L
        val samples = listOf(
            TripSample(startTime, 0.0, 0.9, 800.0, 20.0),
            TripSample(startTime + 40000, 0.0, 0.9, 800.0, 20.0)
        )
        val stats = TripCalculator.calculateTrip(startTime, startTime + 40000, samples, 12.5)
        assertEquals(0.01, stats.fuelConsumedLiters, 0.0001)
    }

    @Test
    fun testMultipleSamplesDoNotMultiplyDistance() {
        val startTime = 1000L
        // Sending 10 telemetry samples at 36 km/h over the exact same 40-second interval
        // should still compute 0.4 km total distance, NOT 10x distance.
        val samples = mutableListOf<TripSample>()
        for (i in 0..10) {
            samples.add(TripSample(startTime + (i * 4000L), 36.0, 1.0, 2000.0, 40.0))
        }
        val stats = TripCalculator.calculateTrip(startTime, startTime + 40000, samples, 12.5)
        assertEquals(0.4, stats.distanceKm, 0.001)
    }

    @Test
    fun testDisconnectReconnectGapIgnored() {
        val startTime = 1000L
        val samples = listOf(
            TripSample(startTime, 36.0, 1.0, 2000.0, 40.0),
            TripSample(startTime + 5000, 36.0, 1.0, 2000.0, 40.0),
            // 75 second gap (simulating disconnect/reconnect > 60s)
            TripSample(startTime + 80000, 36.0, 1.0, 2000.0, 40.0),
            TripSample(startTime + 85000, 36.0, 1.0, 2000.0, 40.0)
        )
        val stats = TripCalculator.calculateTrip(startTime, startTime + 85000, samples, 12.5)
        // Expected distance: (5s at 36 km/h) + (5s at 36 km/h) = 0.05 + 0.05 = 0.1 km (the 75s gap is ignored)
        assertEquals(0.1, stats.distanceKm, 0.001)
    }
}
