package com.autodiag.pro.utils

data class TripSample(
    val timestampMs: Long,
    val speedKmH: Double?,
    val fuelRateLH: Double?,
    val rpm: Double?,
    val loadPct: Double?
)

data class TripStatistics(
    val durationSeconds: Long,
    val distanceKm: Double,
    val avgSpeedKmH: Double,
    val maxSpeedKmH: Double,
    val fuelConsumedLiters: Double,
    val estimatedCostMad: Double,
    val movingTimeSeconds: Long,
    val standingTimeSeconds: Long,
    val fuelEstimationType: String
)

object TripCalculator {

    fun calculateTrip(startTimeMs: Long, endTimeMs: Long, samples: List<TripSample>, pricePerLiterMad: Double): TripStatistics {
        if (samples.isEmpty() || endTimeMs <= startTimeMs) {
            val totalSec = if (endTimeMs > startTimeMs) (endTimeMs - startTimeMs) / 1000L else 0L
            return TripStatistics(
                durationSeconds = totalSec,
                distanceKm = 0.0,
                avgSpeedKmH = 0.0,
                maxSpeedKmH = 0.0,
                fuelConsumedLiters = 0.0,
                estimatedCostMad = 0.0,
                movingTimeSeconds = 0.0.toLong(),
                standingTimeSeconds = totalSec,
                fuelEstimationType = "NONE"
            )
        }

        var totalDistanceKm = 0.0
        var totalFuelLiters = 0.0
        var maxSpeed = 0.0
        var speedSum = 0.0
        var speedCount = 0
        var movingTimeSec = 0L
        var standingTimeSec = 0L
        var usedDirectFuelRate = false

        val sorted = samples.sortedBy { it.timestampMs }
        for (i in 0 until sorted.size - 1) {
            val curr = sorted[i]
            val next = sorted[i + 1]
            val deltaMs = next.timestampMs - curr.timestampMs
            if (deltaMs <= 0 || deltaMs > 60000) continue // Skip invalid or large gaps (> 60s disconnects)

            val deltaHours = deltaMs / 3600000.0
            val speed = curr.speedKmH ?: 0.0
            if (speed > 0.0) {
                totalDistanceKm += speed * deltaHours
                movingTimeSec += deltaMs / 1000L
                speedSum += speed
                speedCount++
                if (speed > maxSpeed) maxSpeed = speed
            } else {
                standingTimeSec += deltaMs / 1000L
            }

            // Fuel integration
            if (curr.fuelRateLH != null && curr.fuelRateLH >= 0.0) {
                usedDirectFuelRate = true
                totalFuelLiters += curr.fuelRateLH * deltaHours
            } else if (curr.rpm != null || curr.loadPct != null) {
                // Estimated fuel consumption (e.g. Diesel 1.6 HDi idle ~0.5L/h, scaling with load/rpm)
                val rpm = curr.rpm ?: 800.0
                val load = curr.loadPct ?: 20.0
                val estimatedRateLH = 0.4 + (rpm / 4000.0) * (load / 100.0) * 4.0
                totalFuelLiters += estimatedRateLH * deltaHours
            } else {
                // No fuel rate or telemetry model available (disconnected/stale), do not fabricate fuel
            }
        }

        val totalDurationSec = (endTimeMs - startTimeMs) / 1000L
        val avgSpeed = if (speedCount > 0) speedSum / speedCount else 0.0
        val cost = totalFuelLiters * pricePerLiterMad
        val estimationType = if (usedDirectFuelRate) "EXACT (PID 015E)" else if (totalFuelLiters > 0.0) "ESTIMATED (RPM/Load Model)" else "NONE"

        return TripStatistics(
            durationSeconds = totalDurationSec,
            distanceKm = totalDistanceKm,
            avgSpeedKmH = avgSpeed,
            maxSpeedKmH = maxSpeed,
            fuelConsumedLiters = totalFuelLiters,
            estimatedCostMad = cost,
            movingTimeSeconds = movingTimeSec,
            standingTimeSeconds = standingTimeSec,
            fuelEstimationType = estimationType
        )
    }
}
