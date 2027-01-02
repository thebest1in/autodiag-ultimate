package com.autodiag.pro.utils

class SensorFilter(private val smoothingFactor: Float = 0.2f) {
    private var filteredValue: Float? = null

    fun smooth(raw: Float): Float {
        val current = filteredValue
        if (current == null) {
            filteredValue = raw
            return raw
        }
        val smoothed = current + smoothingFactor * (raw - current)
        filteredValue = smoothed
        return smoothed
    }

    fun reset() {
        filteredValue = null
    }
}
