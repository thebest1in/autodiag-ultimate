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
    fun testEngineRunningPreservesNormalPolling() {
        powerManager.evaluateTelemetry(2500f, 14.2f, 60f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testTrafficStopPreservesPolling() {
        // First establish engine running
        powerManager.evaluateTelemetry(2000f, 14.0f, 40f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        // Traffic stop: RPM 0, Speed 0, Voltage 12.5V, Ignition ON
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(0f, 12.5f, 0f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.TRAFFIC_STOP, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testTwoFreshIdenticalLowVoltageMeasurementsTriggerProtection() {
        // First low voltage measurement (< 11.8V) at t = 1000
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.CONFIRMED_PARKED, powerManager.powerState.value)

        // Second independent fresh low voltage measurement (< 11.8V) at t = 2000
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testRepeatedProcessingOfOneCachedMeasurementDoesNotTriggerProtection() {
        // First low voltage measurement at t = 1000
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.CONFIRMED_PARKED, powerManager.powerState.value)

        // Re-evaluating the exact same measurement timestamp (e.g. repeated loop iteration without new sample)
        powerManager.evaluateTelemetry(0f, 11.5f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        // Should NOT trigger low battery warning because timestamp didn't advance
        assertNotEquals(VehiclePowerState.LOW_BATTERY_WARNING, powerManager.powerState.value)
    }

    @Test
    fun testFreshSpeedDoesNotMakeStaleRpmOrVoltageFresh() {
        // Establish initial valid samples at t = 1000
        powerManager.evaluateTelemetry(2000f, 14.0f, 50f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)

        // Advance time past inactivity timeout (30s) for RPM and voltage
        fakeTimeMs += 35_000L

        // Provide fresh speed update *only*, without RPM or voltage update
        powerManager.evaluateTelemetry(null, null, 60f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        // Because RPM and voltage are stale (> 30s old), state must be UNKNOWN
        assertEquals(VehiclePowerState.UNKNOWN, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testMissingIgnitionInformationNeverConfirmsParking() {
        // RPM 0, Voltage 12.1V, Ignition status unknown (null)
        powerManager.evaluateTelemetry(0f, 12.1f, 0f, true, ignitionOn = null, measurementTimestampMs = fakeTimeMs)
        // Should be UNKNOWN, NOT CONFIRMED_PARKED
        assertEquals(VehiclePowerState.UNKNOWN, powerManager.powerState.value)
    }

    @Test
    fun testIntentionalDiagnosticsExpireAfterTimeout() {
        powerManager.setEngineOffDiagnosticsAllowed(true)
        powerManager.evaluateTelemetry(0f, 12.2f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS, powerManager.powerState.value)

        // Advance time past 15 minutes hard timeout
        fakeTimeMs += 16 * 60 * 1000L
        powerManager.evaluateTelemetry(0f, 12.2f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertNotEquals(VehiclePowerState.INTENTIONAL_ENGINE_OFF_DIAGNOSTICS, powerManager.powerState.value)
    }

    @Test
    fun testSingleTransientVoltageDropDoesNotPrematurelySuspendActiveDriving() {
        // Active driving (Engine running)
        powerManager.evaluateTelemetry(2500f, 14.2f, 60f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)

        // Single transient voltage dip (< 11.8V) while driving (e.g. starter click / electrical glitch)
        fakeTimeMs += 1000L
        powerManager.evaluateTelemetry(2500f, 11.5f, 60f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        // Because engine is running (RPM > 300), engine running takes precedence and prevents low battery shutdown mid-drive
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }

    @Test
    fun testPollingSuspensionAndControlledResumption() {
        // Trigger confirmed parked (polling suspended)
        powerManager.evaluateTelemetry(0f, 12.1f, 0f, true, ignitionOn = false, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.CONFIRMED_PARKED, powerManager.powerState.value)
        assertTrue(powerManager.shouldStopPolling(powerManager.powerState.value))

        // Controlled resumption: driver starts engine (RPM > 300)
        fakeTimeMs += 2000L
        powerManager.evaluateTelemetry(2000f, 14.2f, 0f, true, ignitionOn = true, measurementTimestampMs = fakeTimeMs)
        assertEquals(VehiclePowerState.ENGINE_RUNNING, powerManager.powerState.value)
        assertFalse(powerManager.shouldStopPolling(powerManager.powerState.value))
    }
}
