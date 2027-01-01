package com.autodiag.pro.utils

object Elm327Parser {

    /**
     * Cleans raw ELM327 response by removing prompts, echoes, whitespace, and line breaks.
     */
    fun cleanRawResponse(raw: String): String {
        return raw.replace("\r", "")
            .replace("\n", " ")
            .replace(">", "")
            .replace("SEARCHING...", "")
            .replace(" ", "")
            .trim()
            .uppercase()
    }

    /**
     * Extracts data bytes following a specific mode response and PID from raw ELM327 output.
     * Handles CAN headers (e.g. 7E8) and ISO-TP PCI bytes automatically.
     */
    fun extractBytes(raw: String, modeRespHex: String, pidHex: String): ByteArray? {
        val cleaned = cleanRawResponse(raw)
        val target = modeRespHex + pidHex
        val idx = cleaned.indexOf(target)
        if (idx == -1) return null

        val dataStartIndex = idx + target.length
        if (dataStartIndex >= cleaned.length) return null

        val hexData = cleaned.substring(dataStartIndex)
        if (hexData.length < 2) return null

        val bytes = mutableListOf<Byte>()
        var i = 0
        while (i + 1 < hexData.length) {
            val byteStr = hexData.substring(i, i + 2)
            try {
                bytes.add(byteStr.toInt(16).toByte())
            } catch (_: Exception) {
                break
            }
            i += 2
        }
        return bytes.toByteArray()
    }

    fun parseCoolantTemp(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "05") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toInt() and 0xFF
        return (a - 40).toDouble()
    }

    fun parseVehicleSpeed(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "0D") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toInt() and 0xFF).toDouble()
    }

    fun parseEngineLoad(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "04") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toInt() and 0xFF
        return (a * 100.0) / 255.0
    }

    fun parseRpm(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "0C") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        return (a * 256.0 + b) / 4.0
    }

    fun parseControlModuleVoltage(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "42") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        return (a * 256.0 + b) / 1000.0
    }

    fun parseIntakeManifoldPressure(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "0B") ?: return null
        if (bytes.isEmpty()) return null
        return (bytes[0].toInt() and 0xFF).toDouble()
    }

    fun parseMaf(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "10") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        return (a * 256.0 + b) / 100.0
    }

    fun parseIntakeTemp(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "0F") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toInt() and 0xFF
        return (a - 40).toDouble()
    }

    fun parseThrottlePosition(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "11") ?: return null
        if (bytes.isEmpty()) return null
        val a = bytes[0].toInt() and 0xFF
        return (a * 100.0) / 255.0
    }

    fun parseFuelRailPressure(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "22") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        return (a * 256.0 + b) * 0.079
    }

    fun parseFuelRate(raw: String): Double? {
        val bytes = extractBytes(raw, "41", "5E") ?: return null
        if (bytes.size < 2) return null
        val a = bytes[0].toInt() and 0xFF
        val b = bytes[1].toInt() and 0xFF
        return (a * 256.0 + b) / 20.0
    }

    fun parseAdapterVoltage(raw: String): Double? {
        val cleaned = raw.replace("\r", "").replace("\n", "").replace(">", "").trim().uppercase()
        val numStr = cleaned.replace("V", "").trim()
        return numStr.toDoubleOrNull()
    }
}
