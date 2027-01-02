package com.autodiag.pro

import com.autodiag.pro.utils.AdapterPowerManager
import com.autodiag.pro.utils.VehiclePowerState
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class ProductionIntegrationTest {

    private var fakeTimeMs = 1000L
    private lateinit var powerManager: AdapterPowerManager

    @Before
    fun setUp() {
        fakeTimeMs = 1000L
        powerManager = AdapterPowerManager(null, clock = { fakeTimeMs })
    }

    @Test
    fun testDistinctVoltageSourcesAndFallback() {
        // Evaluate ECU Voltage (0142) via evaluateEcuVoltage
        powerManager.evaluateEcuVoltage(13.2f, fakeTimeMs)
        powerManager.evaluateTelemetry(0f, null, 0f, true, null, fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_STOPPED, powerManager.powerState.value)

        // Evaluate Adapter Supply Voltage (ATRV) distinctly as safe fallback when ECU voltage is stale
        fakeTimeMs += 35_000L // 35 seconds later (> 30s inactivity timeout)
        powerManager.evaluateAdapterVoltage(13.3f, fakeTimeMs)
        powerManager.evaluateTelemetry(0f, null, 0f, true, null, fakeTimeMs)
        // Should use adapter voltage via safe fallback
        assertNotEquals(VehiclePowerState.UNKNOWN, powerManager.powerState.value)
    }

    @Test
    fun testSessionResetClearsStateAndDebounce() {
        // Trigger low voltage warning with debounce
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, null, fakeTimeMs)
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(0f, 11.4f, 0f, true, null, fakeTimeMs)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))

        // Reset session
        powerManager.reset()
        assertEquals(VehiclePowerState.DISCONNECTED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testPersistentLowVoltageDuringDrivingPreservesPolling() {
        // Low voltage detected while driving (RPM > 300 or Speed > 2.0)
        powerManager.evaluateTelemetry(2500f, 11.5f, 60f, true, null, fakeTimeMs)
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(2500f, 11.4f, 60f, true, null, fakeTimeMs)

        // State is LOW_BATTERY_WARNING because of voltage < 11.8V (engine-running state does not suppress electrical warnings)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)

        // But because engine is active (RPM 2500 > 300), shouldStopPolling must return FALSE (active driving telemetry must continue)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testSuspensionAndResumptionFlow() {
        // Parked low battery warning -> should stop polling
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, null, fakeTimeMs)
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(0f, 11.4f, 0f, true, null, fakeTimeMs)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))

        // Driver starts engine (RPM > 300) -> controlled resumption / engine running
        fakeTimeMs += 2000L
        powerManager.evaluateTelemetry(2000f, 14.2f, 0f, true, null, fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }
}
