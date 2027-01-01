package com.autodiag.pro.utils

data class AdapterDiagnosticReport(
    val adapterName: String,
    val averageLatencyMs: Double,
    val droppedResponseRate: Double,
    val protocolSupported: String,
    val voltageRangeV: Double,
    val isCompatible: Boolean,
    val reliabilityScore: Int
)

object AdapterLaboratoryManager {
    fun evaluateAdapter(
        latenciesMs: List<Long>,
        droppedResponses: Int,
        totalRequests: Int,
        voltage: Double,
        adapterName: String
    ): AdapterDiagnosticReport {
        val avgLatency = if (latenciesMs.isNotEmpty()) latenciesMs.average() else 0.0
        val dropRate = if (totalRequests > 0) droppedResponses.toDouble() / totalRequests.toDouble() else 0.0
        val isCompat = voltage in 10.0..15.5 && dropRate < 0.1 && avgLatency < 250.0
        val score = maxOf(0, minOf(100, ((100.0 * (1.0 - dropRate)) - (avgLatency / 5.0)).toInt()))

        return AdapterDiagnosticReport(
            adapterName = adapterName,
            averageLatencyMs = avgLatency,
            droppedResponseRate = dropRate,
            protocolSupported = "ISO 15765-4 CAN",
            voltageRangeV = voltage,
            isCompatible = isCompat,
            reliabilityScore = score
        )
    }
}
