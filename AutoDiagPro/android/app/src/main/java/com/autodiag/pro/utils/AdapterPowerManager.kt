package com.autodiag.pro.utils

import android.content.Context
import android.os.SystemClock
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class VehiclePowerState {
    DISCONNECTED,
    UNKNOWN,
    ENGINE_RUNNING,
    TRAFFIC_STOP,
    ENGINE_STOPPED,
    INFERRED_PARKED,
    CONFIRMED_PARKED,
    INTENTIONAL_ENGINE_OFF_DIAGNOSTICS,
    LOW_BATTERY_WARNING
}

data class TelemetrySample(
    val rpm: Float?,
    val voltage: Float?,
    val speed: Float?,
    val timestampMs: Long
)

class AdapterPowerManager(
    private val context: Context?,
    private val clock: () -> Long = { SystemClock.elapsedRealtime() }
) {
    private val _powerState = MutableStateFlow<VehiclePowerState>(VehiclePowerState.DISCONNECTED)
    val powerState: StateFlow<VehiclePowerState> = _powerState

    private var allowEngineOffDiagnostics: Boolean = false
    private var diagnosticsStartTimeMs: Long = 0L
    private val maxDiagnosticsDurationMs: Long = 15 * 60 * 1000L // 15 minutes hard timeout

    private var lastRpmSample: TelemetrySample? = null
    private var lastVoltageSample: TelemetrySample? = null
    private var lastSpeedSample: TelemetrySample? = null

    private val inactivityTimeoutMs: Long = 30_000L // 30 seconds
    private var consecutiveLowVoltageCount: Int = 0
    private var lastProcessedVoltageMeasurementTimestamp: Long = -1L

    fun setEngineOffDiagnosticsAllowed(allowed: Boolean) {
        allowEngineOffDiagnostics = allowed
        if (allowed) {
            diagnosticsStartTimeMs = clock()
        }
    }

    fun evaluateTelemetry(
        rpm: Float? ,
        voltage: Float?,
        speed: Float?,
        isConnected: Boolean,
        ignitionOn: Boolean? = null,
        measurementTimestampMs: Long = clock()
    ) {
        if (!isConnected) {
            _powerState.value = VehiclePowerState.DISCONNECTED
            consecutiveLowVoltageCount = 0
            lastProcessedVoltageMeasurementTimestamp = -1L
            lastRpmSample = null
            lastVoltageSample = null
            lastSpeedSample = null
            return
        }

        // Track actual acquisition timestamps for each measurement without overwriting or refreshing un-updated sensors
        if (rpm != null) {
            lastRpmSample = TelemetrySample(rpm, null, null, measurementTimestampMs)
        }
        if (voltage != null) {
            lastVoltageSample = TelemetrySample(null, voltage, null, measurementTimestampMs)
        }
        if (speed != null) {
            lastSpeedSample = TelemetrySample(null, null, speed, measurementTimestampMs)
        }

        val now = clock()

        // Freshness check FIRST: fresh speed does NOT make stale RPM or voltage fresh
        val rpmAge = if (lastRpmSample != null) now - lastRpmSample!!.timestampMs else Long.MAX_VALUE
        val voltageAge = if (lastVoltageSample != null) now - lastVoltageSample!!.timestampMs else Long.MAX_VALUE

        if (rpmAge > inactivityTimeoutMs || voltageAge > inactivityTimeoutMs || lastRpmSample == null || lastVoltageSample == null) {
            _powerState.value = VehiclePowerState.UNKNOWN
            return
        }

        val activeRpm = lastRpmSample?.rpm
        val activeVoltage = lastVoltageSample?.voltage
        val activeSpeed = lastSpeedSample?.speed

        // Controlled resumption: active engine running or recovered voltage resumes normal polling state
        if (activeRpm != null && activeRpm > 300f) {
            _powerState.value = VehiclePowerState.ENGINE_RUNNING
            consecutiveLowVoltageCount = 0
            return
        }

        // Voltage debounce: two distinct independent measurements of < 11.8V count as two; reprocessing same cached measurement counts only once
        if (activeVoltage != null && activeVoltage > 0f && activeVoltage < 11.8f) {
            val currentVoltageTimestamp = lastVoltageSample!!.timestampMs
            if (currentVoltageTimestamp != lastProcessedVoltageMeasurementTimestamp) {
                consecutiveLowVoltageCount++
                lastProcessedVoltageMeasurementTimestamp = currentVoltageTimestamp
            }
            if (consecutiveLowVoltageCount >= 2) {
                _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
                allowEngineOffDiagnostics = false
                return
            }
        } else {
            consecutiveLowVoltageCount = 0
            if (activeVoltage != null && lastVoltageSample != null) {
                lastProcessedVoltageMeasurementTimestamp = lastVoltageSample!!.timestampMs
            }
        }

        // Intentional engine-off diagnostics with timeout expiration
        if (allowEngineOffDiagnostics) {
            val elapsedDiag = now - diagnosticsStartTimeMs
            if (elapsedDiag < maxDiagnosticsDurationMs) {
                _powerState.value = VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS
                return
            } else {
                allowEngineOffDiagnostics = false
            }
        }

        if (activeRpm == 0f) {
            val speedFresh = activeSpeed != null && lastSpeedSample != null && (now - lastSpeedSample!!.timestampMs <= inactivityTimeoutMs)
            val currentSpeed = if (speedFresh) activeSpeed!! else 0f
            val voltageVal = activeVoltage ?: 12.0f

            if (currentSpeed > 2.0f) {
                _powerState.value = VehiclePowerState.ENGINE_STOPPED
            } else if (ignitionOn == true) {
                if (voltageVal > 12.8f) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else {
                    _powerState.value = VehiclePowerState.TRAFFIC_STOP
                }
            } else if (ignitionOn == false) {
                if (voltageVal >= 12.4f) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else {
                    _powerState.value = VehiclePowerState.CONFIRMED_PARKED
                }
            } else {
                // Missing / unknown ignition information NEVER confirms parking
                if (voltageVal > 12.8f) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else {
                    _powerState.value = VehiclePowerState.UNKNOWN
                }
            }
        } else {
            _powerState.value = VehiclePowerState.UNKNOWN
        }
    }

    fun checkFreshness() {
        if (_powerState.value != VehiclePowerState.DISCONNECTED) {
            val now = clock()
            val rpmAge = if (lastRpmSample != null) now - lastRpmSample!!.timestampMs else Long.MAX_VALUE
            val voltageAge = if (lastVoltageSample != null) now - lastVoltageSample!!.timestampMs else Long.MAX_VALUE
            if (rpmAge > inactivityTimeoutMs || voltageAge > inactivityTimeoutMs) {
                _powerState.value = VehiclePowerState.UNKNOWN
            }
        }
    }

    fun shouldStopPolling(state: VehiclePowerState): Boolean {
        return when (state) {
            VehiclePowerState.DISCONNECTED -> true
            VehiclePowerState.CONFIRMED_PARKED -> true
            VehiclePowerState.LOW_BATTERY_WARNING -> true
            VehiclePowerState.ENGINE_RUNNING -> false
            VehiclePowerState.TRAFFIC_STOP -> false
            VehiclePowerState.ENGINE_STOPPED -> false
            VehiclePowerState.INFERRED_PARKED -> false
            VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS -> false
            VehiclePowerState.UNKNOWN -> false
        }
    }
}
