package com.autodiag.pro.utils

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
    val engineCoolantTemp: MeasuredValue<Double>,
    val engineLoad: MeasuredValue<Double>
)

object DpfLaboratoryManager {
    fun evaluateDpf(
        rawBytesMap: Map<String, ByteArray>,
        capabilityManager: CapabilityManager,
        ecuAddress: String = "07E0",
        timestampMs: Long = System.currentTimeMillis()
    ): DpfLaboratoryStatus {
        val coolantBytes = rawBytesMap["0105"]
        val engineCoolantTemp = if (capabilityManager.isPidSupported("0105") && coolantBytes != null && coolantBytes.isNotEmpty()) {
            val v = (coolantBytes[0].toInt() and 0xFF) - 40.0
            MeasuredValue.success(v, "°C", ecuAddress, "0105", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("°C", ecuAddress, "0105", timestampMs)
        }

        val loadBytes = rawBytesMap["0104"]
        val engineLoad = if (capabilityManager.isPidSupported("0104") && loadBytes != null && loadBytes.isNotEmpty()) {
            val v = ((loadBytes[0].toInt() and 0xFF) * 100.0) / 255.0
            MeasuredValue.success(v, "%", ecuAddress, "0104", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("%", ecuAddress, "0104", timestampMs)
        }

        val sootLoad = MeasuredValue.unavailable<Double>("%", ecuAddress, "221101", timestampMs)
        val ashLoad = MeasuredValue.unavailable<Double>("%", ecuAddress, "221102", timestampMs)
        val differentialPressure = MeasuredValue.unavailable<Double>("kPa", ecuAddress, "221103", timestampMs)
        val exhaustTempBefore = MeasuredValue.unavailable<Double>("°C", ecuAddress, "221104", timestampMs)
        val exhaustTempAfter = MeasuredValue.unavailable<Double>("°C", ecuAddress, "221105", timestampMs)
        val regenerationStatus = MeasuredValue.unavailable<String>("", ecuAddress, "DERIVED_REGEN", timestampMs)
        val egrPosition = MeasuredValue.unavailable<Double>("%", ecuAddress, "0111", timestampMs)
        val boostPressure = MeasuredValue.unavailable<Double>("kPa", ecuAddress, "0170", timestampMs)
        val railPressure = MeasuredValue.unavailable<Double>("bar", ecuAddress, "221234", timestampMs)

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
            engineCoolantTemp = engineCoolantTemp,
            engineLoad = engineLoad
        )
    }
}
