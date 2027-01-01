package com.autodiag.pro.utils

data class TelemetryPoint(
    val timestampMs: Long,
    val rpm: Double,
    val coolantTemp: Double,
    val speed: Double,
    val load: Double,
    val voltage: Double
)

data class TripSummary(
    val tripId: String,
    val startTimeMs: Long,
    val durationMs: Long,
    val distanceKm: Double,
    val averageSpeedKmh: Double,
    val maxSpeedKmh: Double,
    val fuelConsumedLiters: Double,
    val fuelCostMad: Double
)

class TelemetryRecordingManager(private val fuelPricePerLiterMad: Double = 12.5) {
    private val points = mutableListOf<TelemetryPoint>()
    private var startTimeMs: Long = 0

    fun startTrip() {
        points.clear()
        startTimeMs = System.currentTimeMillis()
    }

    fun recordPoint(rpm: Double, coolantTemp: Double, speed: Double, load: Double, voltage: Double, timestampMs: Long = System.currentTimeMillis()) {
        if (startTimeMs == 0L) startTimeMs = timestampMs
        points.add(TelemetryPoint(timestampMs, rpm, coolantTemp, speed, load, voltage))
    }

    fun getRecordedPoints(): List<TelemetryPoint> = points.toList()

    fun calculateTripSummary(tripId: String): TripSummary {
        if (points.isEmpty()) {
            return TripSummary(tripId, startTimeMs, 0L, 0.0, 0.0, 0.0, 0.0, 0.0)
        }

        val endTime = points.last().timestampMs
        val durationMs = maxOf(0L, endTime - startTimeMs)
        val speeds = points.map { it.speed }
        val maxSpeed = speeds.maxOrNull() ?: 0.0
        val avgSpeed = if (speeds.isNotEmpty()) speeds.average() else 0.0

        // Distance = integral of speed over time (speed in km/h, time in hours)
        var distanceKm = 0.0
        for (i in 1 until points.size) {
            val dtHours = (points[i].timestampMs - points[i - 1].timestampMs) / 3600000.0
            val meanSpeed = (points[i].speed + points[i - 1].speed) / 2.0
            distanceKm += meanSpeed * dtHours
        }

        // Estimated fuel consumption based on average load & distance (approx 7.0 L/100km base * load factor)
        val avgLoad = points.map { it.load }.average()
        val fuelConsumed = (distanceKm * 0.07) * (0.5 + (avgLoad / 200.0))
        val fuelCost = fuelConsumed * fuelPricePerLiterMad

        return TripSummary(
            tripId = tripId,
            startTimeMs = startTimeMs,
            durationMs = durationMs,
            distanceKm = distanceKm,
            averageSpeedKmh = avgSpeed,
            maxSpeedKmh = maxSpeed,
            fuelConsumedLiters = fuelConsumed,
            fuelCostMad = fuelCost
        )
    }

    fun exportToJson(): String {
        val sb = StringBuilder()
        sb.append("[\n")
        for ((idx, p) in points.withIndex()) {
            sb.append("  {\"time\": ${p.timestampMs}, \"rpm\": ${p.rpm}, \"coolant\": ${p.coolantTemp}, \"speed\": ${p.speed}, \"load\": ${p.load}, \"voltage\": ${p.voltage}}")
            if (idx < points.size - 1) sb.append(",")
            sb.append("\n")
        }
        sb.append("]")
        return sb.toString()
    }
}
