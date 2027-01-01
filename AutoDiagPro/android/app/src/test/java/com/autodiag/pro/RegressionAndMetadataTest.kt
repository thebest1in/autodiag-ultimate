package com.autodiag.pro

import com.autodiag.pro.data.TripEntity
import com.autodiag.pro.utils.TripCalculator
import com.autodiag.pro.utils.TripSample
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.Locale

class RegressionAndMetadataTest {

    @Test
    fun testVersionMetadataDynamicFormatting() {
        val versionName = BuildConfig.VERSION_NAME
        val versionCode = BuildConfig.VERSION_CODE
        assertTrue("VersionName should not be empty", versionName.isNotBlank())
        assertTrue("VersionCode should be >= 99 for v9.0.2", versionCode >= 99)

        val notes = "Recorded session v$versionName (101 samples, EXACT)"
        assertTrue(notes.contains(versionName))
        assertTrue(!notes.contains("8.6.2"))
    }

    @Test
    fun testNumericFormattingPrecision() {
        val distance = 0.80136
        val speed = 72.1224
        val fuel = 0.040068
        val cost = 0.50085

        val formattedDistance = String.format(Locale.US, "%.2f", distance)
        val formattedSpeed = String.format(Locale.US, "%.1f", speed)
        val formattedFuel = String.format(Locale.US, "%.3f", fuel)
        val formattedCost = String.format(Locale.US, "%.2f", cost)

        assertEquals("0.80", formattedDistance)
        assertEquals("72.1", formattedSpeed)
        assertEquals("0.040", formattedFuel)
        assertEquals("0.50", formattedCost)
    }

    @Test
    fun testTripEntityPrecisionPreservation() {
        val trip = TripEntity(
            id = 3,
            startTime = System.currentTimeMillis(),
            durationSeconds = 40,
            distanceKm = 0.80136,
            avgSpeed = 72.1224,
            maxSpeed = 85.0,
            fuelConsumedLiters = 0.040068,
            estimatedCostMad = 0.50085,
            notes = "Recorded session v${BuildConfig.VERSION_NAME} (101 samples, EXACT)"
        )

        assertEquals(0.80136, trip.distanceKm, 0.00001)
        assertEquals(0.040068, trip.fuelConsumedLiters, 0.000001)
        assertEquals(0.50085, trip.estimatedCostMad, 0.00001)
        assertTrue(trip.notes.contains("v${BuildConfig.VERSION_NAME}"))
    }

    @Test
    fun testStaleAndDisconnectedIntervalSafety() {
        // Verify that stale samples (>4000ms old or null speed/fuel) do not produce fabricated distance or fuel
        val startTime = 1000L
        val samples = listOf(
            TripSample(startTime, null, null, null, null),
            TripSample(startTime + 5000, 0.0, 0.0, 800.0, 20.0),
            TripSample(startTime + 10000, null, null, null, null)
        )
        val stats = TripCalculator.calculateTrip(startTime, startTime + 10000, samples, 12.5)
        assertEquals(0.0, stats.distanceKm, 0.0001)
        assertEquals(0.0, stats.fuelConsumedLiters, 0.0001)
        assertEquals(10L, stats.durationSeconds)
    }

    @Test
    fun testUnsupportedPidExclusionLogic() {
        val unsupportedPids = mutableSetOf("0120", "0130")
        val polledPids = listOf("010D", "010C", "0120", "015E", "0130")
        
        val activePids = polledPids.filter { it !in unsupportedPids }
        assertEquals(listOf("010D", "010C", "015E"), activePids)
    }
}
