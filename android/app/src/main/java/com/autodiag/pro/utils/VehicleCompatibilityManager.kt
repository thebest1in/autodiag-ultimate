package com.autodiag.pro.utils

data class VehicleProfile(
    val profileId: String,
    val modelName: String,
    val fuelType: String,
    val displacement: String,
    val ecuAddresses: List<String>,
    val supportedSpecialPids: List<String>
)

object VehicleCompatibilityManager {
    fun decodeVin(rawBytes: ByteArray): String {
        // Mode 09 PID 02 returns message header info + ASCII characters of VIN
        val filtered = rawBytes.filter { it >= 32 && it <= 126 }.map { it.toInt().toChar() }.joinToString("")
        return if (filtered.length >= 17) {
            // Find 17 char alphanumeric sequence matching ISO 3779
            val regex = Regex("[A-HJ-NPR-Z0-9]{17}")
            val match = regex.find(filtered)
            match?.value ?: filtered.takeLast(17)
        } else {
            "UNKNOWN_VIN"
        }
    }

    fun getProfile(profileId: String): VehicleProfile {
        return when (profileId) {
            "citroen_berlingo_2017" -> VehicleProfile(
                profileId = "citroen_berlingo_2017",
                modelName = "Citroën Berlingo 2017 1.6 HDi",
                fuelType = "Diesel",
                displacement = "1.6L",
                ecuAddresses = listOf("07E0", "07E1"),
                supportedSpecialPids = listOf("221101", "221102", "221103", "0105", "0104")
            )
            "toyota_yaris_cross_2026" -> VehicleProfile(
                profileId = "toyota_yaris_cross_2026",
                modelName = "Toyota Yaris Cross 2026 Hybrid",
                fuelType = "Hybrid Petrol",
                displacement = "1.5L",
                ecuAddresses = listOf("07E0", "07E2"),
                supportedSpecialPids = listOf("223B01", "223B02", "0142", "0105")
            )
            else -> VehicleProfile(
                profileId = "generic_eobd",
                modelName = "Generic Universal EOBD / OBD-II",
                fuelType = "Gasoline / Diesel",
                displacement = "Universal",
                ecuAddresses = listOf("07E0"),
                supportedSpecialPids = listOf("0104", "0105", "010C", "010D")
            )
        }
    }
}
