package com.autodiag.pro.utils

data class HybridBatteryStatus(
    val stateOfCharge: MeasuredValue<Double>,
    val packVoltage: MeasuredValue<Double>,
    val packCurrent: MeasuredValue<Double>,
    val blockVoltages: List<MeasuredValue<Double>>,
    val temperatures: List<MeasuredValue<Double>>,
    val voltageImbalance: MeasuredValue<Double>,
    val internalResistance: MeasuredValue<Double>,
    val healthStatus: MeasuredValue<String>
)

object HybridBatteryManager {
    fun evaluateBattery(
        rawVoltageBytes: ByteArray?,
        rawCurrentBytes: ByteArray?,
        rawBlockVoltageList: List<ByteArray?>?,
        rawTempList: List<ByteArray?>?,
        ecuAddress: String = "07E2",
        timestampMs: Long = System.currentTimeMillis()
    ): HybridBatteryStatus {
        val packVoltage = if (rawVoltageBytes != null && rawVoltageBytes.size >= 2) {
            val v = (((rawVoltageBytes[0].toInt() and 0xFF) * 256) + (rawVoltageBytes[1].toInt() and 0xFF)) * 0.1
            MeasuredValue.success(v, "V", ecuAddress, "223B01", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("V", ecuAddress, "223B01", timestampMs)
        }

        val packCurrent = if (rawCurrentBytes != null && rawCurrentBytes.size >= 2) {
            val raw = (((rawCurrentBytes[0].toInt() and 0xFF) * 256) + (rawCurrentBytes[1].toInt() and 0xFF))
            val v = (raw - 32768) * 0.1
            MeasuredValue.success(v, "A", ecuAddress, "223B02", timestampMs, Provenance.MEASURED)
        } else {
            MeasuredValue.unavailable<Double>("A", ecuAddress, "223B02", timestampMs)
        }

        val blockVoltages = (rawBlockVoltageList ?: emptyList()).mapIndexed { idx, bytes ->
            if (bytes != null && bytes.isNotEmpty()) {
                val v = (bytes[0].toInt() and 0xFF) * 0.02
                MeasuredValue.success(v, "V", ecuAddress, "223B1${idx + 1}", timestampMs, Provenance.MEASURED)
            } else {
                MeasuredValue.unavailable<Double>("V", ecuAddress, "223B1${idx + 1}", timestampMs)
            }
        }

        val temperatures = (rawTempList ?: emptyList()).mapIndexed { idx, bytes ->
            if (bytes != null && bytes.isNotEmpty()) {
                val v = (bytes[0].toInt() and 0xFF) - 40.0
                MeasuredValue.success(v, "°C", ecuAddress, "223B2${idx + 1}", timestampMs, Provenance.MEASURED)
            } else {
                MeasuredValue.unavailable<Double>("°C", ecuAddress, "223B2${idx + 1}", timestampMs)
            }
        }

        val validBlocks = blockVoltages.mapNotNull { it.value }
        val voltageImbalance = if (validBlocks.size >= 2) {
            val minV = validBlocks.minOrNull() ?: 0.0
            val maxV = validBlocks.maxOrNull() ?: 0.0
            MeasuredValue.success((maxV - minV) * 1000.0, "mV", ecuAddress, "DERIVED_IMBALANCE", timestampMs, Provenance.DERIVED)
        } else {
            MeasuredValue.unavailable<Double>("mV", ecuAddress, "DERIVED_IMBALANCE", timestampMs)
        }

        val stateOfCharge = if (packVoltage.isAvailable && packVoltage.value != null) {
            val socVal = kotlin.math.min(100.0, kotlin.math.max(0.0, ((packVoltage.value - 170.0) / (220.0 - 170.0)) * 100.0))
            MeasuredValue.success(socVal, "%", ecuAddress, "DERIVED_SOC", timestampMs, Provenance.DERIVED)
        } else {
            MeasuredValue.unavailable<Double>("%", ecuAddress, "DERIVED_SOC", timestampMs)
        }

        val internalResistance = MeasuredValue.unavailable<Double>("mΩ", ecuAddress, "223B30", timestampMs)

        val healthStatus = if (voltageImbalance.isAvailable && voltageImbalance.value != null) {
            val h = if (voltageImbalance.value < 200.0) "HEALTHY" else "ATTENTION_REQUIRED"
            MeasuredValue.success(h, "", ecuAddress, "DERIVED_HEALTH", timestampMs, Provenance.DERIVED)
        } else {
            MeasuredValue.unavailable<String>("", ecuAddress, "DERIVED_HEALTH", timestampMs)
        }

        return HybridBatteryStatus(
            stateOfCharge = stateOfCharge,
            packVoltage = packVoltage,
            packCurrent = packCurrent,
            blockVoltages = blockVoltages,
            temperatures = temperatures,
            voltageImbalance = voltageImbalance,
            internalResistance = internalResistance,
            healthStatus = healthStatus
        )
    }
}
