package com.autodiag.pro.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class VehiclePowerState {
    DISCONNECTED,
    UNKNOWN,
    ENGINE_RUNNING,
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
    private var lastTelemetryTimestamp: Long = 0L
    private val inactivityTimeoutMs: Long = 30_000L // 30 seconds timeout
    private var consecutiveLowVoltageCount: Int = 0

    fun setEngineOffDiagnosticsAllowed(allowed: Boolean) {
        allowEngineOffDiagnostics = allowed
    }

    fun evaluateTelemetry(rpm: Float, voltage: Float, isConnected: Boolean, ignitionOn: Boolean? = null) {
        val now = System.currentTimeMillis()
        lastTelemetryTimestamp = now

        if (!isConnected) {
            _powerState.value = VehiclePowerState.DISCONNECTED
            consecutiveLowVoltageCount = 0
            return
        }

        if (allowEngineOffDiagnostics) {
            _powerState.value = VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS
            consecutiveLowVoltageCount = 0
            return
        }

        // Multi-tier battery protection with debounce for transient voltage drops
        if (voltage > 0f && voltage < 11.8f) {
            consecutiveLowVoltageCount++
            if (consecutiveLowVoltageCount >= 2) {
                _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
                return
            }
        } else {
            consecutiveLowVoltageCount = 0
        }

        if (ignitionOn == false) {
            _powerState.value = VehiclePowerState.ENGINE_STOPPED
            return
        }

        if (rpm > 300f) {
            _powerState.value = VehiclePowerState.ENGINE_RUNNING
        } else if (rpm == 0f) {
            // RPM is 0: distinguish confirmed parked vs inferred stopped based on voltage and ignition context
            if (voltage > 12.8f) {
                _powerState.value = VehiclePowerState.ENGINE_STOPPED
            } else if (voltage >= 12.4f) {
                if (ignitionOn == true) {
                    _powerState.value = VehiclePowerState.ENGINE_STOPPED
                } else {
                    _powerState.value = VehiclePowerState.INFERRED_PARKED
                }
            } else if (voltage >= 12.0f) {
                _powerState.value = VehiclePowerState.CONFIRMED_PARKED
            } else {
                _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
            }
        } else {
            _powerState.value = VehiclePowerState.UNKNOWN
        }
    }

    fun checkFreshness() {
        if (_powerState.value != VehiclePowerState.DISCONNECTED) {
            val elapsed = System.currentTimeMillis() - lastTelemetryTimestamp
            if (elapsed > inactivityTimeoutMs && lastTelemetryTimestamp > 0L) {
                _powerState.value = VehiclePowerState.UNKNOWN
            }
        }
    }

    fun shouldStopPolling(state: VehiclePowerState): Boolean {
        return when (state) {
            VehiclePowerState.DISCONNECTED -> true
            VehiclePowerState.CONFIRMED_PARKED -> true
            VehiclePowerState.LOW_BATTERY_WARNING -> true
            VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS -> false
            VehiclePowerState.ENGINE_RUNNING -> false
            VehiclePowerState.ENGINE_STOPPED -> false
            VehiclePowerState.INFERRED_PARKED -> false
            VehiclePowerState.UNKNOWN -> false
        }
    }
}
