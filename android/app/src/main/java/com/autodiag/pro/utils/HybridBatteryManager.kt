package com.autodiag.pro.utils

data class HybridBatteryStatus(
    val stateOfCharge: MeasuredValue<Double>,
    val packVoltage: MeasuredValue<Double>,
    val packCurrent: MeasuredValue<Double>,
    val blockVoltages: List<MeasuredValue<Double>>,
    val temperatures: List<MeasuredValue<Double>>,
    val voltageImbalance: MeasuredValue<Double>,
    val internalResistance: MeasuredValue<Double>,
    val healthStatus: MeasuredValue<String>,
    val controlModuleVoltage: MeasuredValue<Double>
)

object HybridBatteryManager {
    fun evaluateBattery(
        rawVoltageBytes: ByteArray?,
        capabilityManager: CapabilityManager,
        ecuAddress: String = "07E2",
        timestampMs: Long = System.currentTimeMillis()
    ): HybridBatteryStatus {
        val moduleVoltBytes = rawVoltageBytes
        val controlModuleVoltage = if (capabilityManager.isPidSupported("0142") && moduleVoltBytes != null && moduleVoltBytes.size >= 2) {
            val v = (((moduleVoltBytes[0].toInt() and 0xFF) * 256) + (moduleVoltBytes[1].toInt() and 0xFF)) / 1000.0
            MeasuredValue.success(v, "V", ecuAddress, "0142", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("V", ecuAddress, "0142", timestampMs)
        }

        val packVoltage = MeasuredValue.unavailable<Double>("V", ecuAddress, "223B01", timestampMs)
        val packCurrent = MeasuredValue.unavailable<Double>("A", ecuAddress, "223B02", timestampMs)
        val blockVoltages = emptyList<MeasuredValue<Double>>()
        val temperatures = emptyList<MeasuredValue<Double>>()
        val voltageImbalance = MeasuredValue.unavailable<Double>("mV", ecuAddress, "DERIVED_IMBALANCE", timestampMs)
        val stateOfCharge = MeasuredValue.unavailable<Double>("%", ecuAddress, "DERIVED_SOC", timestampMs)
        val internalResistance = MeasuredValue.unavailable<Double>("mΩ", ecuAddress, "223B30", timestampMs)
        val healthStatus = MeasuredValue.unavailable<String>("", ecuAddress, "DERIVED_HEALTH", timestampMs)

        return HybridBatteryStatus(
            stateOfCharge = stateOfCharge,
            packVoltage = packVoltage,
            packCurrent = packCurrent,
            blockVoltages = blockVoltages,
            temperatures = temperatures,
            voltageImbalance = voltageImbalance,
            internalResistance = internalResistance,
            healthStatus = healthStatus,
            controlModuleVoltage = controlModuleVoltage
        )
    }
}
