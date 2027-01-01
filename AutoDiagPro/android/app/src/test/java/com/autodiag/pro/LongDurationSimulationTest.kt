package com.autodiag.pro

import com.autodiag.pro.utils.TripCalculator
import com.autodiag.pro.utils.TripSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LongDurationSimulationTest {

    @Test
    fun testSixHourSimulatedJourney() {
        val startTime = 1704067200000L // 2024-01-01 00:00:00
        val samples = mutableListOf<TripSample>()
        
        // Simulate 6 hours (21,600 seconds) with polling every 1.5 seconds (~14,400 samples)
        // 2 hours city driving (30 km/h, fuel rate 1.2 L/h)
        // 3 hours highway driving (100 km/h, fuel rate 6.5 L/h)
        // 1 hour stationary / traffic jam (0 km/h, fuel rate 0.5 L/h)
        
        var currentTime = startTime
        val totalIntervals = 14400
        for (i in 0 until totalIntervals) {
            val speed = when {
                i < 4800 -> 30.0   // City
                i < 12000 -> 100.0 // Highway
                else -> 0.0        // Stationary
            }
            val fuelRate = when {
                i < 4800 -> 1.2
                i < 12000 -> 6.5
                else -> 0.5
            }
            samples.add(TripSample(currentTime, speed, fuelRate, 2000.0, 35.0))
            currentTime += 1500L // 1.5 second intervals
        }

        val endTime = currentTime
        val stats = TripCalculator.calculateTrip(startTime, endTime, samples, 12.5)

        // Verify duration is 6 hours (21,600 seconds)
        assertEquals(21600L, stats.durationSeconds)

        // Verify distance is greater than 0 and mathematically sound
        // City: 4800 * 1.5s = 7200s = 2 hours at 30 km/h = 60 km
        // Highway: 7200 * 1.5s = 10800s = 3 hours at 100 km/h = 300 km
        // Stationary: 2400 * 1.5s = 3600s = 1 hour at 0 km/h = 0 km
        // Total expected distance = 360 km
        assertTrue("Distance should be approximately 360 km", stats.distanceKm in 355.0..365.0)

        // Verify fuel consumption is calculated correctly
        assertTrue("Fuel consumed should be > 0", stats.fuelConsumedLiters > 0.0)
        assertTrue("Estimated cost should be > 0", stats.estimatedCostMad > 0.0)

        println("Simulation Results: Duration=${stats.durationSeconds}s, Distance=${stats.distanceKm}km, Fuel=${stats.fuelConsumedLiters}L, Cost=${stats.estimatedCostMad}MAD, Samples=${samples.size}")
    }
}
