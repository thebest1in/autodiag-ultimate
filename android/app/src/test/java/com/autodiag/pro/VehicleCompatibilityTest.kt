package com.autodiag.pro

import com.autodiag.pro.utils.VehicleCompatibilityManager
import org.junit.Assert.*
import org.junit.Test

class VehicleCompatibilityTest {

    @Test
    fun testDecodeVin() {
        // Sample ASCII bytes for a valid 17-char VIN plus headers
        val vinString = "VF77BRHZHGJ123456"
        val bytes = vinString.toByteArray(Charsets.US_ASCII)
        val decoded = VehicleCompatibilityManager.decodeVin(bytes)
        assertEquals("VF77BRHZHGJ123456", decoded)
    }

    @Test
    fun testGetVehicleProfiles() {
        val berlingo = VehicleCompatibilityManager.getProfile("citroen_berlingo_2017")
        assertEquals("Citroën Berlingo 2017 1.6 HDi", berlingo.modelName)
        assertEquals("Diesel", berlingo.fuelType)

        val yaris = VehicleCompatibilityManager.getProfile("toyota_yaris_cross_2026")
        assertEquals("Toyota Yaris Cross 2026 Hybrid", yaris.modelName)
        assertEquals("Hybrid Petrol", yaris.fuelType)
    }
}
