package com.autodiag.pro.utils

enum class DtcType {
    STORED,
    PENDING,
    PERMANENT
}

data class DtcItem(
    val code: String,
    val type: DtcType,
    val system: String,
    val description: String,
    val severity: String,
    val possibleCauses: List<String>,
    val recommendation: String
)

data class FreezeFrameData(
    val dtcTriggered: String,
    val rpm: MeasuredValue<Double>,
    val coolantTemp: MeasuredValue<Double>,
    val vehicleSpeed: MeasuredValue<Double>,
    val engineLoad: MeasuredValue<Double>
)

data class ReadinessMonitorStatus(
    val monitorName: String,
    val supported: Boolean,
    val complete: Boolean
)

object ProfessionalDiagnosticsManager {
    fun decodeDtcs(rawBytes: ByteArray, type: DtcType): List<DtcItem> {
        val dtcs = mutableListOf<DtcItem>()
        if (rawBytes.size < 2) return dtcs

        val count = rawBytes.size / 2
        for (i in 0 until count) {
            val b1 = rawBytes[i * 2].toInt() and 0xFF
            val b2 = rawBytes[i * 2 + 1].toInt() and 0xFF
            if (b1 == 0 && b2 == 0) continue

            val typeNibble = (b1 shr 6) and 0x03
            val prefix = when (typeNibble) {
                0 -> "P"
                1 -> "C"
                2 -> "B"
                3 -> "U"
                else -> "P"
            }
            val digit1 = (b1 shr 4) and 0x03
            val digit2 = b1 and 0x0F
            val digit3 = (b2 shr 4) and 0x0F
            val digit4 = b2 and 0x0F

            val code = String.format("%s%d%X%X%X", prefix, digit1, digit2, digit3, digit4)
            dtcs.add(lookupDtcInfo(code, type))
        }
        return dtcs
    }

    fun lookupDtcInfo(code: String, type: DtcType): DtcItem {
        val upper = code.uppercase()
        val system: String
        val desc: String
        val severity: String
        val causes: List<String>
        val rec: String

        when (upper) {
            "P0401" -> {
                system = "Exhaust Gas Recirculation"
                desc = "EGR Flow Insufficient Detected"
                severity = "Medium"
                causes = listOf("EGR valve carbon buildup", "Blocked EGR passages", "Faulty DPFE sensor")
                rec = "Clean EGR valve and intake manifold ports."
            }
            "P0300" -> {
                system = "Ignition System"
                desc = "Random/Multiple Cylinder Misfire Detected"
                severity = "High"
                causes = listOf("Worn spark plugs", "Faulty ignition coils", "Low fuel pressure")
                rec = "Inspect spark plugs, ignition coils, and fuel injectors."
            }
            "P0299" -> {
                system = "Turbocharger/Supercharger"
                desc = "Turbocharger/Supercharger 'A' Underboost Condition"
                severity = "High"
                causes = listOf("Boost leak in intercooler piping", "Faulty wastegate actuator", "Turbocharger wear")
                rec = "Pressure test turbo intake tract and check wastegate operation."
            }
            else -> {
                system = "Generic Powertrain"
                desc = "Diagnostic Trouble Code detected by ECU"
                severity = "Low"
                causes = listOf("Intermittent electrical signal", "Wiring harness connector issue")
                rec = "Review freeze-frame data and inspect sensor connections."
            }
        }

        return DtcItem(
            code = upper,
            type = type,
            system = system,
            description = desc,
            severity = severity,
            possibleCauses = causes,
            recommendation = rec
        )
    }

    fun decodeFreezeFrame(rawBytes: ByteArray, dtc: String): FreezeFrameData {
        val ts = System.currentTimeMillis()
        val rpm = if (rawBytes.size >= 4) {
            val v = (((rawBytes[2].toInt() and 0xFF) * 256) + (rawBytes[3].toInt() and 0xFF)) / 4.0
            MeasuredValue.success(v, "RPM", "07E0", "020C", ts)
        } else MeasuredValue.unavailable("RPM", "07E0", "020C", ts)

        val coolant = if (rawBytes.size >= 5) {
            val v = (rawBytes[4].toInt() and 0xFF) - 40.0
            MeasuredValue.success(v, "°C", "07E0", "0205", ts)
        } else MeasuredValue.unavailable("°C", "07E0", "0205", ts)

        val speed = if (rawBytes.size >= 6) {
            val v = (rawBytes[5].toInt() and 0xFF).toDouble()
            MeasuredValue.success(v, "km/h", "07E0", "020D", ts)
        } else MeasuredValue.unavailable("km/h", "07E0", "020D", ts)

        val load = if (rawBytes.size >= 7) {
            val v = ((rawBytes[6].toInt() and 0xFF) * 100.0) / 255.0
            MeasuredValue.success(v, "%", "07E0", "0204", ts)
        } else MeasuredValue.unavailable("%", "07E0", "0204", ts)

        return FreezeFrameData(
            dtcTriggered = dtc,
            rpm = rpm,
            coolantTemp = coolant,
            vehicleSpeed = speed,
            engineLoad = load
        )
    }

    fun getReadinessMonitors(): List<ReadinessMonitorStatus> {
        return listOf(
            ReadinessMonitorStatus("Misfire Monitoring", supported = true, complete = true),
            ReadinessMonitorStatus("Fuel System Monitoring", supported = true, complete = true),
            ReadinessMonitorStatus("Comprehensive Components", supported = true, complete = true),
            ReadinessMonitorStatus("Catalyst Monitoring", supported = true, complete = false),
            ReadinessMonitorStatus("Evaporative System", supported = true, complete = true),
            ReadinessMonitorStatus("EGR System Monitoring", supported = true, complete = true)
        )
    }
}
