package com.autodiag.pro.utils

import kotlin.math.*

data class GpsSample(
    val latitude: Double,
    val longitude: Double,
    val altitude: Double,
    val speed: Double,
    val bearing: Float,
    val accuracy: Float,
    val timestampMs: Long,
    val signalAvailable: Boolean
)

object GpsCalculator {

    private const val EARTH_RADIUS_KM = 6371.0

    fun calculateHaversineDistanceKm(lat1: Double, lon1: Double, lat2: Double, lon2: Double): Double {
        val dLat = Math.toRadians(lat2 - lat1)
        val dLon = Math.toRadians(lon2 - lon1)
        val a = sin(dLat / 2).pow(2) +
                cos(Math.toRadians(lat1)) * cos(Math.toRadians(lat2)) *
                sin(dLon / 2).pow(2)
        val c = 2 * atan2(sqrt(a), sqrt(1 - a))
        return EARTH_RADIUS_KM * c
    }

    fun isDriftOrOutlier(prev: GpsSample?, curr: GpsSample): Boolean {
        // Accuracy validation: ignore if horizontal accuracy is poor (> 30 meters)
        if (curr.accuracy > 30.0f) return true

        if (prev == null) return false

        val timeDeltaSec = (curr.timestampMs - prev.timestampMs) / 1000.0
        if (timeDeltaSec <= 0.0) return true

        val distanceKm = calculateHaversineDistanceKm(prev.latitude, prev.longitude, curr.latitude, curr.longitude)
        val impliedSpeedKmh = (distanceKm / timeDeltaSec) * 3600.0

        // Outlier rejection: impossible jump speed (> 200 km/h)
        if (impliedSpeedKmh > 200.0) return true

        // Stationary drift filtering: speed < 0.5 m/s and small distance jump
        if (curr.speed < 0.5 && distanceKm < 0.005) {
            return true
        }

        return false
    }

    fun calculateGpsTripDistance(samples: List<GpsSample>): Double {
        if (samples.size < 2) return 0.0
        var totalDistance = 0.0
        var prev: GpsSample? = null

        for (sample in samples) {
            if (!sample.signalAvailable) {
                prev = null
                continue
            }
            if (isDriftOrOutlier(prev, sample)) {
                continue
            }
            if (prev != null) {
                totalDistance += calculateHaversineDistanceKm(prev.latitude, prev.longitude, sample.latitude, sample.longitude)
            }
            prev = sample
        }
        return totalDistance
    }
}
