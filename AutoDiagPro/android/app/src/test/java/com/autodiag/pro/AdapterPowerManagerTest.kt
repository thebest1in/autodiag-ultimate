package com.autodiag.pro

import com.autodiag.pro.utils.AdapterPowerManager
import com.autodiag.pro.utils.VehiclePowerState
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test

class AdapterPowerManagerTest {

    private var fakeTimeMs = 1000L
    private lateinit var powerManager: AdapterPowerManager

    @Before
    fun setUp() {
        fakeTimeMs = 1000L
        powerManager = AdapterPowerManager(null, clock = { fakeTimeMs })
    }

    @Test
    fun testDisconnectedState() {
        powerManager.evaluateTelemetry(null, null, null, false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.DISCONNECTED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testLowVoltageDebounceRequiresTwoDistinctReadings() {
        // First low voltage reading (< 11.8V) -> count becomes 1, does NOT immediately trigger warning
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.CONFIRMED_PARKED, powerManager.powerState.value)

        // Duplicate voltage reading (11.5f again) -> should NOT advance debounce count
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertNotEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)

        // Second distinct fresh low voltage reading (11.4f) -> advances debounce count to 2 -> triggers warning
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(0f, 11.4f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testStaleTelemetryTimeoutWithInjectedClock() {
        powerManager.evaluateTelemetry(2500f, 14.2f, 50f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)

        // Advance fake time past inactivity timeout (30,000ms)
        fakeTimeMs += 35_000L
        powerManager.evaluateTelemetry(null, null, null, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.UNKNOWN, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testUnknownIgnitionNeverClassifiesParkingAsConfirmed() {
        powerManager.evaluateTelemetry(0f, 12.1f, 0f, true, ignitionOn = null, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.UNKNOWN, powerManager.powerState.value)
    }

    @Test
    fun testIntentionalDiagnosticsTimeout() {
        powerManager.setEngineOffDiagnosticsAllowed(true)
        powerManager.evaluateTelemetry(0f, 12.2f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS, powerManager.powerState.value)

        fakeTimeMs += 16 * 60 * 1000L
        powerManager.evaluateTelemetry(0f, 12.2f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertNotEquals(VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS, powerManager.powerState.value)
    }
}
