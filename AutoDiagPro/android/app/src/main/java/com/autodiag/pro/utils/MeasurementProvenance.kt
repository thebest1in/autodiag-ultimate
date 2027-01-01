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
