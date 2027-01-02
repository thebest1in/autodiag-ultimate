package com.autodiag.pro.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class VehiclePowerState {
    DISCONNECTED,
    UNKNOWN,
    ENGINE_RUNNING,
    ENGINE_STOPPED,
    CONFIRMED_PARKED,
    INTENTIONAL_ENGINE_OFF_DIAGNOSTICS,
    LOW_BATTERY_WARNING
}

class AdapterPowerManager(private val context: Context?) {
    private val _powerState = MutableStateFlow<VehiclePowerState>(VehiclePowerState.DISCONNECTED)
    val powerState: StateFlow<VehiclePowerState> = _powerState

    private var allowEngineOffDiagnostics: Boolean = false

    fun setEngineOffDiagnosticsAllowed(allowed: Boolean) {
        allowEngineOffDiagnostics = allowed
    }

    fun evaluateTelemetry(rpm: Float, voltage: Float, isConnected: Boolean, ignitionOn: Boolean? = null) {
        if (!isConnected) {
            _powerState.value = VehiclePowerState.DISCONNECTED
            return
        }

        // Multi-tier battery protection threshold evaluation (11.8V critical, 12.0V warning)
        if (voltage > 0f && voltage < 11.8f) {
            _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
            return
        }

        if (allowEngineOffDiagnostics) {
            _powerState.value = VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS
            return
        }

        if (ignitionOn == false) {
            _powerState.value = VehiclePowerState.ENGINE_STOPPED
            return
        }

        if (rpm > 300f) {
            _powerState.value = VehiclePowerState.ENGINE_RUNNING
        } else if (rpm == 0f) {
            if (voltage > 12.8f) {
                // Charging or recently running
                _powerState.value = VehiclePowerState.ENGINE_STOPPED
            } else if (voltage >= 12.0f) {
                _powerState.value = VehiclePowerState.CONFIRMED_PARKED
            } else {
                _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
            }
        } else {
            _powerState.value = VehiclePowerState.UNKNOWN
        }
    }

    fun shouldStopPolling(state: VehiclePowerState): Boolean {
        return when (state) {
            VehiclePowerState.DISCONNECTED -> true
            VehiclePowerState.CONFIRMED_PARKED -> true
            VehiclePowerState.LOW_BATTERY_WARNING -> true
            VehiclePowerState.ENGINE_STOPPED -> true
            VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS -> false
            VehiclePowerState.ENGINE_RUNNING -> false
            VehiclePowerState.UNKNOWN -> false
        }
    }
}
