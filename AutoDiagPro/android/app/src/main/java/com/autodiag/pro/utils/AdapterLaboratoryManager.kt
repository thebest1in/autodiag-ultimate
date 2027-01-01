package com.autodiag.pro.utils

enum class AdapterStatus {
    READY,
    DISCONNECTED,
    INSUFFICIENT_DATA,
    ERROR
}

data class AdapterDiagnosticReport(
    val adapterName: String,
    val averageLatencyMs: Double,
    val droppedResponseRate: Double,
    val detectedProtocol: String,
    val voltageV: Double?,
    val status: AdapterStatus,
    val isCompatible: Boolean,
    val reliabilityScore: Int
)

object AdapterLaboratoryManager {
    fun evaluateAdapter(
        latenciesMs: List<Long>,
        droppedResponses: Int,
        totalRequests: Int,
        voltage: Double?,
        rawProtocolResponse: String?,
        adapterName: String
    ): AdapterDiagnosticReport {
        if (totalRequests <= 0 || latenciesMs.isEmpty() || droppedResponses < 0 || totalRequests < droppedResponses) {
            return AdapterDiagnosticReport(
                adapterName = adapterName,
                averageLatencyMs = 0.0,
                droppedResponseRate = 0.0,
                detectedProtocol = "UNKNOWN",
                voltageV = voltage,
                status = AdapterStatus.INSUFFICIENT_DATA,
                isCompatible = false,
                reliabilityScore = 0
            )
        }

        val avgLatency = latenciesMs.average()
        val dropRate = droppedResponses.toDouble() / totalRequests.toDouble()
        val validVoltage = voltage != null && voltage in 10.0..15.5
        val protocol = parseStrictProtocol(rawProtocolResponse)

        val isCompat = validVoltage && dropRate < 0.1 && avgLatency < 250.0 && protocol != "UNKNOWN"
        val score = maxOf(0, minOf(100, ((100.0 * (1.0 - dropRate)) - (avgLatency / 5.0)).toInt()))

        return AdapterDiagnosticReport(
            adapterName = adapterName,
            averageLatencyMs = avgLatency,
            droppedResponseRate = dropRate,
            detectedProtocol = protocol,
            voltageV = voltage,
            status = if (isCompat) AdapterStatus.READY else AdapterStatus.ERROR,
            isCompatible = isCompat,
            reliabilityScore = score
        )
    }

    private fun parseStrictProtocol(rawResponse: String?): String {
        if (rawResponse.isNullOrBlank()) return "UNKNOWN"
        val clean = rawResponse.trim().uppercase()
        return when {
            clean.contains("ISO 15765-4") || clean.contains("CAN") -> "ISO 15765-4 CAN"
            clean.contains("ISO 14230-4") || clean.contains("KWP") -> "ISO 14230-4 KWP2000"
            clean.contains("ISO 9141-2") -> "ISO 9141-2"
            clean.contains("SAE J1850") -> "SAE J1850"
            else -> "UNKNOWN"
        }
    }
}
