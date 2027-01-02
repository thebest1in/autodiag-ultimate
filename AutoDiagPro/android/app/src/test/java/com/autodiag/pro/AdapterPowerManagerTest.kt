package com.autodiag.pro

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
    fun testTrafficStopInferredOrRunning() {
        // Traffic stop: RPM 0, voltage 13.2f (alternator active or recent), ignition ON -> engine stopped / traffic stop
        powerManager.evaluateTelemetry(0f, 13.2f, true, ignitionOn = true)
        assertEquals(VehiclePowerState.ENGINE_STOPPED, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testIgnitionOnEngineOffSession() {
        // Ignition ON, engine OFF, voltage 12.5V
        powerManager.evaluateTelemetry(0f, 12.5f, true, ignitionOn = true)
        assertEquals(VehiclePowerState.ENGINE_STOPPED, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testTransientVoltageDropDebounce() {
        // Single transient voltage drop below 11.8V should not instantly trigger low battery warning
        powerManager.evaluateTelemetry(0f, 11.5f, true)
        // First reading: count = 1, might not trigger immediately until second reading or stays in parking/warning
        // Let's check second consecutive low voltage reading
        powerManager.evaluateTelemetry(0f, 11.4f, true)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testConfirmedParkedState() {
        // RPM 0, voltage 12.1V, ignition unknown/false -> confirmed parked
        powerManager.evaluateTelemetry(0f, 12.1f, true, ignitionOn = false)
        assertEquals(VehiclePowerState.ENGINE_STOPPED, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testIntentionalEngineOffDiagnostics() {
        powerManager.setEngineOffDiagnosticsAllowed(true)
        powerManager.evaluateTelemetry(0f, 12.4f, true)
        assertEquals(VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }
}
