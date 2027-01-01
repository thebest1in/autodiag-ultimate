package com.autodiag.pro.utils

data class VehicleProfile(
    val profileId: String,
    val modelName: String,
    val fuelType: String,
    val displacement: String,
    val defaultEcuAddresses: List<String>
)

object VehicleCompatibilityManager {
    fun decodeVin(rawBytes: ByteArray): MeasuredValue<String> {
        val ts = System.currentTimeMillis()
        if (rawBytes.size < 5) {
            return MeasuredValue.unavailable("VIN", "07E0", "0902", ts)
        }

        // Mode 09 PID 02 response verification: Service 49 02
        val asciiChars = rawBytes.filter { it >= 32 && it <= 126 }.map { it.toInt().toChar() }.joinToString("")
        val regex = Regex("[A-HJ-NPR-Z0-9]{17}")
        val match = regex.find(asciiChars)

        return if (match != null) {
            MeasuredValue.success(match.value, "VIN", "07E0", "0902", ts, Provenance.MEASURED)
        } else {
            // Strict enforcement: reject invalid fallback strings or unverified partial reads
            MeasuredValue.unavailable("VIN", "07E0", "0902", ts)
        }
    }

    fun getProfile(profileId: String): VehicleProfile {
        return when (profileId) {
            "citroen_berlingo_2017" -> VehicleProfile(
                profileId = "citroen_berlingo_2017",
                modelName = "Citroën Berlingo 2017 1.6 HDi",
                fuelType = "Diesel",
                displacement = "1.6L",
                defaultEcuAddresses = listOf("07E0")
            )
            "toyota_yaris_cross_2026" -> VehicleProfile(
                profileId = "toyota_yaris_cross_2026",
                modelName = "Toyota Yaris Cross 2026 Hybrid",
                fuelType = "Hybrid Petrol",
                displacement = "1.5L",
                defaultEcuAddresses = listOf("07E0", "07E2")
            )
            else -> VehicleProfile(
                profileId = "generic_eobd",
                modelName = "Generic Universal EOBD / OBD-II",
                fuelType = "Gasoline / Diesel",
                displacement = "Universal",
                defaultEcuAddresses = listOf("07E0")
            )
        }
    }
}
