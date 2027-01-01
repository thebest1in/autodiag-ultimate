package com.autodiag.pro

import com.autodiag.pro.utils.Elm327Parser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Test

class Elm327ParserTest {

    @Test
    fun testCoolantRegressionFixture() {
        val fixture = "7E80341055C"
        val temp = Elm327Parser.parseCoolantTemp(fixture)
        assertNotNull(temp)
        assertEquals(52.0, temp!!, 0.01)
    }

    @Test
    fun testSpeedRegressionFixture() {
        val fixture = "7E803410D00"
        val speed = Elm327Parser.parseVehicleSpeed(fixture)
        assertNotNull(speed)
        assertEquals(0.0, speed!!, 0.01)
    }

    @Test
    fun testEngineLoadRegressionFixture() {
        val fixture = "7E80341044A"
        val load = Elm327Parser.parseEngineLoad(fixture)
        assertNotNull(load)
        assertEquals(29.019, load!!, 0.01)
    }

    @Test
    fun testRpmRegressionFixture() {
        val fixture = "7E804410C0C14"
        val rpm = Elm327Parser.parseRpm(fixture)
        assertNotNull(rpm)
        assertEquals(773.0, rpm!!, 0.01)
    }

    @Test
    fun testVoltageRegressionFixture() {
        val fixture = "7E80441423908"
        val voltage = Elm327Parser.parseControlModuleVoltage(fixture)
        assertNotNull(voltage)
        assertEquals(14.6, voltage!!, 0.01)
    }

    @Test
    fun testAdapterVoltageATRV() {
        val atrv = "14.5V\r>"
        val volt = Elm327Parser.parseAdapterVoltage(atrv)
        assertNotNull(volt)
        assertEquals(14.5, volt!!, 0.01)
    }

    @Test
    fun testMafParser() {
        val fixture = "7E804411003E8"
        val maf = Elm327Parser.parseMaf(fixture)
        assertNotNull(maf)
        assertEquals(10.0, maf!!, 0.01)
    }

    @Test
    fun testIntakeTempParser() {
        val fixture = "7E803410F5A"
        val temp = Elm327Parser.parseIntakeTemp(fixture)
        assertNotNull(temp)
        assertEquals(50.0, temp!!, 0.01)
    }
}
