package com.autodiag.pro.utils

import android.content.Context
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

class AdapterPowerManager(private val context: Context?) {
    private val _powerState = MutableStateFlow<VehiclePowerState>(VehiclePowerState.DISCONNECTED)
    val powerState: StateFlow<VehiclePowerState> = _powerState

    private var allowEngineOffDiagnostics: Boolean = false
    private var diagnosticsStartTimeMs: Long = 0L
    private val maxDiagnosticsDurationMs: Long = 15 * 60 * 1000L // 15 minutes hard timeout

    private var lastTelemetryTimestampMs: Long = 0L
    private val inactivityTimeoutMs: Long = 30_000L // 30 seconds
    private var consecutiveLowVoltageCount: Int = 0

    fun setEngineOffDiagnosticsAllowed(allowed: Boolean) {
        allowEngineOffDiagnostics = allowed
        if (allowed) {
            diagnosticsStartTimeMs = System.currentTimeMillis()
        }
    }

    fun evaluateTelemetry(
        rpm: Float?,
        voltage: Float?,
        speed: Float?,
        isConnected: Boolean,
        ignitionOn: Boolean? = null,
        timestampMs: Long = System.currentTimeMillis()
    ) {
        lastTelemetryTimestampMs = timestampMs

        if (!isConnected) {
            _powerState.value = VehiclePowerState.DISCONNECTED
            consecutiveLowVoltageCount = 0
            return
        }

        if (timestampMs - lastTelemetryTimestampMs > inactivityTimeoutMs && lastTelemetryTimestampMs > 0L) {
            _powerState.value = VehiclePowerState.UNKNOWN
            return
        }

        if (voltage != null && voltage > 0f && voltage < 11.8f) {
            consecutiveLowVoltageCount++
            if (consecutiveLowVoltageCount >= 2) {
                _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
                allowEngineOffDiagnostics = false
                return
            }
        } else {
            consecutiveLowVoltageCount = 0
        }

        if (allowEngineOffDiagnostics) {
            val elapsedDiag = timestampMs - diagnosticsStartTimeMs
            if (elapsedDiag < maxDiagnosticsDurationMs) {
                _powerState.value = VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS
                return
            } else {
                allowEngineOffDiagnostics = false
            }
        }

        if (rpm == null || voltage == null) {
            _powerState.value = VehiclePowerState.UNKNOWN
            return
        }

        if (rpm > 300f) {
            _powerState.value = VehiclePowerState.ENGINE_RUNNING
        } else if (rpm == 0f) {
            if (speed != null && speed > 2.0f) {
                _powerState.value = VehiclePowerState.ENGINE_STOPPED
            } else if (ignitionOn == true) {
                if (voltage > 12.8f) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else {
                    _powerState.value = VehiclePowerState.TRAFFIC_STOP
                }
            } else if (ignitionOn == false) {
                if (voltage >= 12.4f) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else {
                    _powerState.value = VehiclePowerState.CONFIRMED_PARKED
                }
            } else {
                // Ignition unknown
                if (voltage > 12.8f) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else if (voltage >= 12.4f) {
                    _powerState.value = VehiclePowerState.INFERRED_PARKED
                } else {
                    _powerState.value = VehiclePowerState.CONFIRMED_PARKED
                }
            }
        } else {
            _powerState.value = VehiclePowerState.UNKNOWN
        }
    }

    fun checkFreshness(currentTimestampMs: Long = System.currentTimeMillis()) {
        if (_powerState.value != VehiclePowerState.DISCONNECTED) {
            val elapsed = currentTimestampMs - lastTelemetryTimestampMs
            if (elapsed > inactivityTimeoutMs && lastTelemetryTimestampMs > 0L) {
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
