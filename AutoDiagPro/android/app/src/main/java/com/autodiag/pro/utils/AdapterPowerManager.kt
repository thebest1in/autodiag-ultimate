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
    private var lastEcuVoltageSample: TelemetrySample? = null      // 0142 ECU Control Voltage (Primary)
    private var lastAdapterVoltageSample: TelemetrySample? = null  // ATRV Adapter Supply Voltage (Safe Fallback)
    private var lastSpeedSample: TelemetrySample? = null

    private val inactivityTimeoutMs: Long = 30_000L // 30 seconds
    private var consecutiveLowVoltageCount: Int = 0
    private var lastProcessedVoltageMeasurementTimestamp: Long = -1L

    fun reset() {
        _powerState.value = VehiclePowerState.DISCONNECTED
        allowEngineOffDiagnostics = false
        diagnosticsStartTimeMs = 0L
        lastRpmSample = null
        lastEcuVoltageSample = null
        lastAdapterVoltageSample = null
        lastSpeedSample = null
        consecutiveLowVoltageCount = 0
        lastProcessedVoltageMeasurementTimestamp = -1L
    }

    fun setEngineOffDiagnosticsAllowed(allowed: Boolean) {
        allowEngineOffDiagnostics = allowed
        if (allowed) {
            diagnosticsStartTimeMs = clock()
        }
    }

    fun evaluateEcuVoltage(voltage: Float?, measurementTimestampMs: Long = clock()) {
        if (voltage != null) {
            lastEcuVoltageSample = TelemetrySample(null, voltage, null, measurementTimestampMs)
        }
    }

    fun evaluateAdapterVoltage(voltage: Float?, measurementTimestampMs: Long = clock()) {
        if (voltage != null) {
            lastAdapterVoltageSample = TelemetrySample(null, voltage, null, measurementTimestampMs)
        }
    }

    // Original signature for 100% backward compatibility with existing unit tests
    fun evaluateTelemetry(
        rpm: Float?,
        voltage: Float?,
        speed: Float?,
        isConnected: Boolean,
        ignitionOn: Boolean? = null,
        measurementTimestampMs: Long = clock()
    ) {
        if (!isConnected) {
            reset()
            return
        }

        if (rpm != null) {
            lastRpmSample = TelemetrySample(rpm, null, null, measurementTimestampMs)
        }
        if (voltage != null) {
            evaluateEcuVoltage(voltage, measurementTimestampMs)
        }
        if (speed != null) {
            lastSpeedSample = TelemetrySample(null, null, speed, measurementTimestampMs)
        }

        runEvaluation(isConnected, ignitionOn, measurementTimestampMs)
    }

    private fun runEvaluation(isConnected: Boolean, ignitionOn: Boolean?, measurementTimestampMs: Long) {
        val now = clock()

        // Freshness check: ECU voltage (0142) is primary battery protection source; ATRV is safe fallback.
        val ecuAge = if (lastEcuVoltageSample != null) now - lastEcuVoltageSample!!.timestampMs else Long.MAX_VALUE
        val adapterAge = if (lastAdapterVoltageSample != null) now - lastAdapterVoltageSample!!.timestampMs else Long.MAX_VALUE

        val activeVoltageSample = when {
            lastEcuVoltageSample != null && ecuAge <= inactivityTimeoutMs -> lastEcuVoltageSample
            lastAdapterVoltageSample != null && adapterAge <= inactivityTimeoutMs -> lastAdapterVoltageSample
            lastEcuVoltageSample != null -> lastEcuVoltageSample
            else -> lastAdapterVoltageSample
        }

        val rpmAge = if (lastRpmSample != null) now - lastRpmSample!!.timestampMs else Long.MAX_VALUE
        val voltageAge = if (activeVoltageSample != null) now - activeVoltageSample.timestampMs else Long.MAX_VALUE

        if (rpmAge > inactivityTimeoutMs || voltageAge > inactivityTimeoutMs || lastRpmSample == null || activeVoltageSample == null) {
            _powerState.value = VehiclePowerState.UNKNOWN
            return
        }

        val activeRpm = lastRpmSample?.rpm
        val activeVoltage = activeVoltageSample?.voltage
        val activeSpeed = lastSpeedSample?.speed

        // Voltage debounce checked FIRST so engine-running state does not suppress electrical warnings
        if (activeVoltage != null && activeVoltage > 0f && activeVoltage < 11.8f) {
            val currentVoltageTimestamp = activeVoltageSample.timestampMs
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
            if (activeVoltageSample != null) {
                lastProcessedVoltageMeasurementTimestamp = activeVoltageSample.timestampMs
            }
        }

        // Controlled resumption: active engine running when voltage is normal
        if (activeRpm != null && activeRpm > 300f) {
            _powerState.value = VehiclePowerState.ENGINE_RUNNING
            return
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
            val ecuAge = if (lastEcuVoltageSample != null) now - lastEcuVoltageSample!!.timestampMs else Long.MAX_VALUE
            val adapterAge = if (lastAdapterVoltageSample != null) now - lastAdapterVoltageSample!!.timestampMs else Long.MAX_VALUE
            val voltageAge = minOf(ecuAge, adapterAge)
            if (rpmAge > inactivityTimeoutMs || voltageAge > inactivityTimeoutMs) {
                _powerState.value = VehiclePowerState.UNKNOWN
            }
        }
    }

    fun shouldStopPolling(state: VehiclePowerState): Boolean {
        return when (state) {
            VehiclePowerState.DISCONNECTED -> true
            VehiclePowerState.CONFIRMED_PARKED -> true
            VehiclePowerState.LOW_BATTERY_WARNING -> {
                // Separate persistent low-voltage warnings from polling suspension during active driving.
                // Engine-running or active driving telemetry (RPM > 300 or Speed > 2.0) must NOT stop polling.
                val rpm = lastRpmSample?.rpm ?: 0f
                val speed = lastSpeedSample?.speed ?: 0f
                val isEngineActive = rpm > 300f || speed > 2.0f
                if (isEngineActive) {
                    false // Keep polling active to preserve driving telemetry while warning is active
                } else {
                    true // Stop polling when parked with low battery to protect battery
                }
            }
            VehiclePowerState.ENGINE_RUNNING -> false
            VehiclePowerState.TRAFFIC_STOP -> false
            VehiclePowerState.ENGINE_STOPPED -> false
            VehiclePowerState.INFERRED_PARKED -> false
            VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS -> false
            VehiclePowerState.UNKNOWN -> false
        }
    }
}
