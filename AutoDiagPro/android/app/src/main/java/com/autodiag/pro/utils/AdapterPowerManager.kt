package com.autodiag.pro.utils

import android.content.Context
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow

enum class VehiclePowerState {
    IGNITION_OFF,
    PARKED_IDLE,
    ENGINE_RUNNING,
    LOW_BATTERY_WARNING
}

class AdapterPowerManager(private val context: Context) {
    private val _powerState = MutableStateFlow<VehiclePowerState>(VehiclePowerState.PARKED_IDLE)
    val powerState: StateFlow<VehiclePowerState> = _powerState

    private var lastRpm: Float = 0f
    private var lastVoltage: Float = 12.6f

    fun evaluateTelemetry(rpm: Float, voltage: Float, isConnected: Boolean) {
        lastRpm = rpm
        lastVoltage = voltage

        if (!isConnected) {
            _powerState.value = VehiclePowerState.PARKED_IDLE
            return
        }

        if (voltage > 0f && voltage < 11.8f) {
            _powerState.value = VehiclePowerState.LOW_BATTERY_WARNING
            return
        }

        if (rpm > 300f) {
            _powerState.value = VehiclePowerState.ENGINE_RUNNING
        } else if (rpm == 0f && voltage >= 12.0f) {
            _powerState.value = VehiclePowerState.PARKED_IDLE
        } else {
            _powerState.value = VehiclePowerState.IGNITION_OFF
        }
    }

    fun shouldStopPolling(powerState: VehiclePowerState): Boolean {
        // Battery protection: stop active background polling if ignition is off or battery is low to prevent discharge
        return powerState == VehiclePowerState.IGNITION_OFF || powerState == VehiclePowerState.LOW_BATTERY_WARNING
    }
}
