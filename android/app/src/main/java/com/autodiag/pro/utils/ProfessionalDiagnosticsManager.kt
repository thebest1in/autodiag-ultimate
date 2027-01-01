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
    val severity: String, // "High", "Medium", "Low", "UNKNOWN"
    val possibleCauses: List<String>,
    val recommendation: String
)

data class FreezeFrameData(
    val ecuAddress: String,
    val pid: String,
    val dtcTriggered: String,
    val rpm: MeasuredValue<Double>,
    val coolantTemp: MeasuredValue<Double>,
    val vehicleSpeed: MeasuredValue<Double>,
    val engineLoad: MeasuredValue<Double>
)

data class ReadinessMonitorStatus(
    val monitorName: String,
    val supported: Boolean,
    val complete: Boolean,
    val provenance: Provenance
)

object ProfessionalDiagnosticsManager {
    fun decodeDtcs(rawBytes: ByteArray, type: DtcType): List<DtcItem> {
        val dtcs = mutableListOf<DtcItem>()
        if (rawBytes.size < 3) return dtcs

        val serviceByte = rawBytes[0].toInt() and 0xFF
        if (serviceByte != 0x43 && serviceByte != 0x47 && serviceByte != 0x4A) {
            return dtcs
        }

        val dataBytes = rawBytes.copyOfRange(1, rawBytes.size)
        val count = dataBytes.size / 2
        for (i in 0 until count) {
            val b1 = dataBytes[i * 2].toInt() and 0xFF
            val b2 = dataBytes[i * 2 + 1].toInt() and 0xFF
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
                system = "Unknown Powertrain System"
                desc = "Unrecognized Diagnostic Trouble Code"
                severity = "UNKNOWN"
                causes = listOf("Requires factory service manual lookup")
                rec = "Consult vehicle manufacturer diagnostic manual."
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

    fun decodeFreezeFrame(ecuAddress: String, rawBytes: ByteArray, dtc: String): FreezeFrameData {
        val ts = System.currentTimeMillis()
        if (rawBytes.size < 4 || (rawBytes[0].toInt() and 0xFF) != 0x42) {
            return FreezeFrameData(
                ecuAddress = ecuAddress,
                pid = "02",
                dtcTriggered = dtc,
                rpm = MeasuredValue.unavailable("RPM", ecuAddress, "020C", ts),
                coolantTemp = MeasuredValue.unavailable("°C", ecuAddress, "0205", ts),
                vehicleSpeed = MeasuredValue.unavailable("km/h", ecuAddress, "020D", ts),
                engineLoad = MeasuredValue.unavailable("%", ecuAddress, "0204", ts)
            )
        }

        val rpm = if (rawBytes.size >= 5) {
            val v = (((rawBytes[3].toInt() and 0xFF) * 256) + (rawBytes[4].toInt() and 0xFF)) / 4.0
            MeasuredValue.success(v, "RPM", ecuAddress, "020C", ts, Provenance.MEASURED)
        } else MeasuredValue.unavailable("RPM", ecuAddress, "020C", ts)

        val coolant = MeasuredValue.unavailable<Double>("°C", ecuAddress, "0205", ts)
        val speed = MeasuredValue.unavailable<Double>("km/h", ecuAddress, "020D", ts)
        val load = MeasuredValue.unavailable<Double>("%", ecuAddress, "0204", ts)

        return FreezeFrameData(
            ecuAddress = ecuAddress,
            pid = String.format("%02X", rawBytes[1].toInt() and 0xFF),
            dtcTriggered = dtc,
            rpm = rpm,
            coolantTemp = coolant,
            vehicleSpeed = speed,
            engineLoad = load
        )
    }

    fun decodeReadinessMonitors(rawBytes: ByteArray): List<ReadinessMonitorStatus> {
        if (rawBytes.size < 6 || (rawBytes[0].toInt() and 0xFF) != 0x41 || (rawBytes[1].toInt() and 0xFF) != 0x01) {
            return emptyList()
        }

        val b2 = rawBytes[3].toInt() and 0xFF
        val ignitionTypeIsCompression = (b2 and 0x08) != 0
        val misfireComplete = (b2 and 0x01) == 0

        val monitors = mutableListOf<ReadinessMonitorStatus>()
        monitors.add(
            ReadinessMonitorStatus(
                monitorName = if (ignitionTypeIsCompression) "Misfire & Compression Monitoring" else "Misfire Monitoring",
                supported = true,
                complete = misfireComplete,
                provenance = Provenance.MEASURED
            )
        )

        return monitors
    }
}
