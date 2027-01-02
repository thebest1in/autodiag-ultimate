package com.autodiag.pro

import android.content.Context
import com.autodiag.pro.utils.AdapterPowerManager
import com.autodiag.pro.utils.VehiclePowerState
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AdapterPowerManagerTest {

    private lateinit var powerManager: AdapterPowerManager

    @Before
    fun setUp() {
        powerManager = AdapterPowerManager(null)
    }

    @Test
    fun testDisconnectedState() {
        powerManager.evaluateTelemetry(0f, 12.6f, false)
        assertEquals(VehiclePowerState.DISCONNECTED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testEngineRunningState() {
        powerManager.evaluateTelemetry(2500f, 14.2f, true)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testLowBatteryWarningState() {
        powerManager.evaluateTelemetry(0f, 11.5f, true)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testIntentionalEngineOffDiagnostics() {
        powerManager.setEngineOffDiagnosticsAllowed(true)
        powerManager.evaluateTelemetry(0f, 12.4f, true)
        assertEquals(VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testConfirmedParkedState() {
        powerManager.evaluateTelemetry(0f, 12.5f, true)
        assertEquals(VehiclePowerState.CONFIRMED_PARKED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }
}
