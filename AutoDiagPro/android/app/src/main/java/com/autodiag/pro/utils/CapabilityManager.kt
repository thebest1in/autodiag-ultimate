package com.autodiag.pro.utils

class CapabilityManager {
    private val ecuCapabilities = mutableMapOf<String, MutableSet<String>>()

    fun decodeBitmask(ecuAddress: String, responseBytes: ByteArray, basePid: Int): Set<String> {
        val supported = ecuCapabilities.getOrPut(ecuAddress) { mutableSetOf() }
        if (responseBytes.size < 6) {
            return supported
        }
        for (i in 0 until 32) {
            val byteOffset = 2 + (i / 8)
            val bitOffset = 7 - (i % 8)
            if (byteOffset < responseBytes.size) {
                val byteVal = responseBytes[byteOffset].toInt() and 0xFF
                if ((byteVal and (1 shl bitOffset)) != 0) {
                    val pidNum = basePid + i + 1
                    val pidCode = String.format("01%02X", pidNum).uppercase()
                    supported.add(pidCode)
                }
            }
        }
        return supported
    }

    fun isSupported(ecuAddress: String, pidCode: String): Boolean {
        return ecuCapabilities[ecuAddress]?.contains(pidCode) == true
    }

    fun isPidSupported(pidCode: String): Boolean {
        return ecuCapabilities.values.any { it.contains(pidCode) }
    }

    fun getCapabilities(ecuAddress: String): Set<String> {
        return ecuCapabilities[ecuAddress] ?: emptySet()
    }

    fun clear() {
        ecuCapabilities.clear()
    }
}
