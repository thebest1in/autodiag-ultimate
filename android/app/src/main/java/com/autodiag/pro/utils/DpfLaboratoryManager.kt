package com.autodiag.pro.utils

data class DpfStatus(
    val sootLoadPercent: Double,
    val ashLoadPercent: Double,
    val differentialPressureKpa: Double,
    val exhaustTempBeforeTurbineC: Double,
    val exhaustTempBeforeDpfC: Double,
    val exhaustTempAfterDpfC: Double,
    val regenerationStatus: String, // "PASSIVE", "ACTIVE", "IDLE"
    val lastRegenerationKm: Double,
    val egrPositionPercent: Double,
    val boostPressureKpa: Double,
    val railPressureBar: Double,
    val injectorCorrections: List<Double> // Cylinder 1-4
)

object DpfLaboratoryManager {
    fun analyzeDpf(
        soot: Double,
        ash: Double,
        diffPressure: Int,
        tempBefore: Double,
        tempAfter: Double
    ): DpfStatus {
        val regenState = when {
            tempAfter > 600.0 && diffPressure > 15 -> "ACTIVE"
            soot > 70.0 -> "PENDING_REGENERATION"
            else -> "PASSIVE"
        }

        return DpfStatus(
            sootLoadPercent = soot,
            ashLoadPercent = ash,
            differentialPressureKpa = diffPressure.toDouble() / 10.0,
            exhaustTempBeforeTurbineC = tempBefore + 50.0,
            exhaustTempBeforeDpfC = tempBefore,
            exhaustTempAfterDpfC = tempAfter,
            regenerationStatus = regenState,
            lastRegenerationKm = 150.0,
            egrPositionPercent = 35.0,
            boostPressureKpa = 180.0,
            railPressureBar = 1450.0,
            injectorCorrections = listOf(0.02, -0.01, 0.03, -0.02)
        )
    }
}
