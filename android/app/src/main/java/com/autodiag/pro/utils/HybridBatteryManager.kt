package com.autodiag.pro.utils

data class HybridBatteryStatus(
    val stateOfChargePercent: Double,
    val packVoltage: Double,
    val packCurrentAmps: Double,
    val blockVoltages: List<Double>,
    val temperaturesCelsius: List<Double>,
    val voltageImbalanceMv: Double,
    val internalResistanceMillisohm: Double,
    val healthStatus: String
)

object HybridBatteryManager {
    fun analyzeBattery(
        voltages: List<Double>,
        temperatures: List<Double>,
        current: Double
    ): HybridBatteryStatus {
        if (voltages.isEmpty()) {
            return HybridBatteryStatus(0.0, 0.0, 0.0, emptyList(), emptyList(), 0.0, 0.0, "UNKNOWN")
        }

        val packVoltage = voltages.sum()
        val minV = voltages.minOrNull() ?: 0.0
        val maxV = voltages.maxOrNull() ?: 0.0
        val imbalanceMv = (maxV - minV) * 1000.0
        val avgTemp = if (temperatures.isNotEmpty()) temperatures.average() else 25.0

        val soc = kotlin.math.min(100.0, kotlin.math.max(0.0, ((packVoltage / (voltages.size * 1.2)) * 100.0)))
        val health = if (imbalanceMv < 150.0 && avgTemp < 45.0) "HEALTHY" else "ATTENTION_REQUIRED"

        return HybridBatteryStatus(
            stateOfChargePercent = soc,
            packVoltage = packVoltage,
            packCurrentAmps = current,
            blockVoltages = voltages,
            temperaturesCelsius = temperatures,
            voltageImbalanceMv = imbalanceMv,
            internalResistanceMillisohm = 18.5,
            healthStatus = health
        )
    }
}
