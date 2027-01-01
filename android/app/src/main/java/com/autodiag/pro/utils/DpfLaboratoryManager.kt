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
        val sootBytes = rawBytesMap["DPF_SOOT"]
        val sootLoad = if (sootBytes != null && sootBytes.isNotEmpty()) {
            val v = (sootBytes[0].toDouble() * 100.0) / 255.0
            MeasuredValue.success(v, "%", ecuAddress, "221101", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("%", ecuAddress, "221101", timestampMs)
        }

        val ashBytes = rawBytesMap["DPF_ASH"]
        val ashLoad = if (ashBytes != null && ashBytes.isNotEmpty()) {
            val v = (ashBytes[0].toDouble() * 100.0) / 255.0
            MeasuredValue.success(v, "%", ecuAddress, "221102", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("%", ecuAddress, "221102", timestampMs)
        }

        val diffPressBytes = rawBytesMap["DPF_DIFF_PRESSURE"]
        val differentialPressure = if (diffPressBytes != null && diffPressBytes.size >= 2) {
            val v = (((diffPressBytes[0].toInt() and 0xFF) * 256) + (diffPressBytes[1].toInt() and 0xFF)) * 0.1
            MeasuredValue.success(v, "kPa", ecuAddress, "221103", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("kPa", ecuAddress, "221103", timestampMs)
        }

        val tempBeforeBytes = rawBytesMap["DPF_TEMP_BEFORE"]
        val exhaustTempBefore = if (tempBeforeBytes != null && tempBeforeBytes.size >= 2) {
            val v = (((tempBeforeBytes[0].toInt() and 0xFF) * 256) + (tempBeforeBytes[1].toInt() and 0xFF)) * 0.1 - 40.0
            MeasuredValue.success(v, "°C", ecuAddress, "221104", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("°C", ecuAddress, "221104", timestampMs)
        }

        val tempAfterBytes = rawBytesMap["DPF_TEMP_AFTER"]
        val exhaustTempAfter = if (tempAfterBytes != null && tempAfterBytes.size >= 2) {
            val v = (((tempAfterBytes[0].toInt() and 0xFF) * 256) + (tempAfterBytes[1].toInt() and 0xFF)) * 0.1 - 40.0
            MeasuredValue.success(v, "°C", ecuAddress, "221105", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("°C", ecuAddress, "221105", timestampMs)
        }

        val regenStatus = if (exhaustTempAfter.isAvailable && exhaustTempAfter.value != null && exhaustTempAfter.value > 550.0) {
            MeasuredValue.success("ACTIVE", "", ecuAddress, "DERIVED_REGEN", timestampMs, Provenance.DERIVED)
        } else if (sootLoad.isAvailable && sootLoad.value != null && sootLoad.value > 70.0) {
            MeasuredValue.success("PENDING_REGENERATION", "", ecuAddress, "DERIVED_REGEN", timestampMs, Provenance.DERIVED)
        } else if (sootLoad.isAvailable) {
            MeasuredValue.success("PASSIVE", "", ecuAddress, "DERIVED_REGEN", timestampMs, Provenance.DERIVED)
        } else {
            MeasuredValue.unavailable<String>("", ecuAddress, "DERIVED_REGEN", timestampMs)
        }

        val egrBytes = rawBytesMap["EGR_POSITION"]
        val egrPosition = if (egrBytes != null && egrBytes.isNotEmpty()) {
            MeasuredValue.success((egrBytes[0].toDouble() * 100.0) / 255.0, "%", ecuAddress, "0111", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("%", ecuAddress, "0111", timestampMs)
        }

        val boostBytes = rawBytesMap["BOOST_PRESSURE"]
        val boostPressure = if (boostBytes != null && boostBytes.isNotEmpty()) {
            MeasuredValue.success(boostBytes[0].toDouble(), "kPa", ecuAddress, "0170", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("kPa", ecuAddress, "0170", timestampMs)
        }

        val railBytes = rawBytesMap["RAIL_PRESSURE"]
        val railPressure = if (railBytes != null && railBytes.size >= 2) {
            val v = (((railBytes[0].toInt() and 0xFF) * 256) + (railBytes[1].toInt() and 0xFF)) * 10.0
            MeasuredValue.success(v, "bar", ecuAddress, "221234", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("bar", ecuAddress, "221234", timestampMs)
        }

        val injectorCorrections = (1..4).map { cyl ->
            val injBytes = rawBytesMap["INJ_CORR_$cyl"]
            if (injBytes != null && injBytes.isNotEmpty()) {
                val v = (injBytes[0].toDouble() - 128.0) * 0.01
                MeasuredValue.success(v, "mg/stroke", ecuAddress, "22130$cyl", timestampMs, Provenance.MEASURED)
            } else {
                MeasuredValue.unavailable<Double>("mg/stroke", ecuAddress, "22130$cyl", timestampMs)
            }
        }

        return DpfLaboratoryStatus(
            sootLoad = sootLoad,
            ashLoad = ashLoad,
            differentialPressure = differentialPressure,
            exhaustTempBefore = exhaustTempBefore,
            exhaustTempAfter = exhaustTempAfter,
            regenerationStatus = regenStatus,
            egrPosition = egrPosition,
            boostPressure = boostPressure,
            railPressure = railPressure,
            injectorCorrections = injectorCorrections
        )
    }
}
