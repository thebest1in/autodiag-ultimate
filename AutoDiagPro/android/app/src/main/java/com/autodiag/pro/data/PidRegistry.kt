package com.autodiag.pro.data

data class PidDefinition(
    val code: String,
    val name: String,
    val mode: Int,
    val pid: Int,
    val ecuAddress: String,
    val unit: String,
    val expectedBytes: Int,
    val verifiedSource: String,
    val isVerified: Boolean
)

object PidRegistry {
    private val standardObdPids = mapOf(
        "0104" to PidDefinition("0104", "Engine Load", 1, 0x04, "07E0", "%", 1, "SAE J1979", true),
        "0105" to PidDefinition("0105", "Coolant Temperature", 1, 0x05, "07E0", "°C", 1, "SAE J1979", true),
        "010C" to PidDefinition("010C", "Engine RPM", 1, 0x0C, "07E0", "rpm", 2, "SAE J1979", true),
        "010F" to PidDefinition("010F", "Intake Air Temperature", 1, 0x0F, "07E0", "°C", 1, "SAE J1979", true),
        "0110" to PidDefinition("0110", "Mass Air Flow (MAF)", 1, 0x10, "07E0", "g/s", 2, "SAE J1979", true),
        "0111" to PidDefinition("0111", "Throttle Position", 1, 0x11, "07E0", "%", 1, "SAE J1979", true),
        "0142" to PidDefinition("0142", "Control Module Voltage", 1, 0x42, "07E0", "V", 2, "SAE J1979", true)
    )

    fun getPid(code: String): PidDefinition? = standardObdPids[code]
    fun getAllSupportedPids(): List<PidDefinition> = standardObdPids.values.toList()
}
