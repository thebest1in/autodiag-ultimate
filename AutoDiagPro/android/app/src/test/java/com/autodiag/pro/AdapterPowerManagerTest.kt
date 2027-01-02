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
        powerManager.evaluateTelemetry(null, null, null, false)
        assertEquals(VehiclePowerState.DISCONNECTED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testEngineRunningState() {
        powerManager.evaluateTelemetry(2500f, 14.2f, 60f, true, ignitionOn = true)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testTrafficStopState() {
        // RPM 0, Speed 0, Voltage 12.6f, Ignition ON -> Traffic stop (polling continues)
        powerManager.evaluateTelemetry(0f, 12.6f, 0f, true, ignitionOn = true)
        assertEquals(VehiclePowerState.TRAFFIC_STOP, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testLowVoltageDebounce() {
        // First low voltage reading (< 11.8V) - debounce requires 2 consecutive readings
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false)
        // Second consecutive reading triggers LOW_BATTERY_WARNING
        powerManager.evaluateTelemetry(0f, 11.4f, 0f, true, ignitionOn = false)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testStaleTelemetryTimeout() {
        powerManager.evaluateTelemetry(2000f, 14.0f, 40f, true, true, timestampMs = 1000L)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)

        // Check freshness with elapsed time > 30,000ms
        powerManager.checkFreshness(currentTimestampMs = 45_000L)
        assertEquals(VehiclePowerState.UNKNOWN, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testConfirmedParkedState() {
        powerManager.evaluateTelemetry(0f, 12.1f, 0f, true, ignitionOn = false)
        assertEquals(VehiclePowerState.CONFIRMED_PARKED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }
}
