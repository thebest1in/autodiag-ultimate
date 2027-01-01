package com.autodiag.pro.utils

enum class Provenance {
    MEASURED,
    DERIVED,
    MANUAL,
    UNAVAILABLE
}

data class MeasuredValue<T>(
    val value: T?,
    val unit: String,
    val ecu: String,
    val pid: String,
    val timestampMs: Long,
    val isAvailable: Boolean,
    val provenance: Provenance
) {
    val displayString: String
        get() = if (isAvailable && value != null) "$value $unit" else "N/A"

    companion object {
        fun <T> success(value: T, unit: String, ecu: String, pid: String, timestampMs: Long, provenance: Provenance = Provenance.MEASURED): MeasuredValue<T> {
            return MeasuredValue(value, unit, ecu, pid, timestampMs, true, provenance)
        }

        fun <T> unavailable(unit: String, ecu: String, pid: String, timestampMs: Long): MeasuredValue<T> {
            return MeasuredValue(null, unit, ecu, pid, timestampMs, false, Provenance.UNAVAILABLE)
        }
    }
}

data class DpfLaboratoryStatus(
    val sootLoad: MeasuredValue<Double>,
    val ashLoad: MeasuredValue<Double>,
    val differentialPressure: MeasuredValue<Double>,
    val exhaustTempBefore: MeasuredValue<Double>,
    val exhaustTempAfter: MeasuredValue<Double>,
    val regenerationStatus: MeasuredValue<String>,
    val egrPosition: MeasuredValue<Double>,
    val boostPressure: MeasuredValue<Double>,
    val railPressure: MeasuredValue<Double>,
    val injectorCorrections: List<MeasuredValue<Double>>
)

object DpfLaboratoryManager {
    fun evaluateDpf(
        rawBytesMap: Map<String, ByteArray>,
        ecuAddress: String = "07E0",
        timestampMs: Long = System.currentTimeMillis()
    ): DpfLaboratoryStatus {
        // Enforce strict provenance: No unverified or heuristic manufacturer PIDs.
        // Unvalidated manufacturer measurements return UNAVAILABLE (N/A).
        
        val sootLoad = MeasuredValue.unavailable<Double>("%", ecuAddress, "221101", timestampMs)
        val ashLoad = MeasuredValue.unavailable<Double>("%", ecuAddress, "221102", timestampMs)
        val differentialPressure = MeasuredValue.unavailable<Double>("kPa", ecuAddress, "221103", timestampMs)
        val exhaustTempBefore = MeasuredValue.unavailable<Double>("°C", ecuAddress, "221104", timestampMs)
        val exhaustTempAfter = MeasuredValue.unavailable<Double>("°C", ecuAddress, "221105", timestampMs)
        val regenerationStatus = MeasuredValue.unavailable<String>("", ecuAddress, "DERIVED_REGEN", timestampMs)
        val egrPosition = MeasuredValue.unavailable<Double>("%", ecuAddress, "0111", timestampMs)
        val boostPressure = MeasuredValue.unavailable<Double>("kPa", ecuAddress, "0170", timestampMs)
        val railPressure = MeasuredValue.unavailable<Double>("bar", ecuAddress, "221234", timestampMs)
        
        val injectorCorrections = (1..4).map { cyl ->
            MeasuredValue.unavailable<Double>("mg/stroke", ecuAddress, "22130$cyl", timestampMs)
        }

        return DpfLaboratoryStatus(
            sootLoad = sootLoad,
            ashLoad = ashLoad,
            differentialPressure = differentialPressure,
            exhaustTempBefore = exhaustTempBefore,
            exhaustTempAfter = exhaustTempAfter,
            regenerationStatus = regenerationStatus,
            egrPosition = egrPosition,
            boostPressure = boostPressure,
            railPressure = railPressure,
            injectorCorrections = injectorCorrections
        )
    }
}
