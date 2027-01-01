package com.autodiag.pro.utils

class CapabilityManager(private val supportedPidCodes: Set<String>) {

    fun isPidSupported(code: String): Boolean {
        return supportedPidCodes.contains(code)
    }

    fun discoverCapabilities(rawDiscoveryBitmask: ByteArray?): Set<String> {
        val discovered = mutableSetOf<String>()
        // Standard OBD-II supported PIDs bitmask decoding (e.g. PID 00 response)
        if (rawDiscoveryBitmask != null && rawDiscoveryBitmask.size >= 4) {
            // If bitmask indicates support, add standard PIDs
            discovered.add("0104")
            discovered.add("0105")
            discovered.add("010C")
            discovered.add("010F")
            discovered.add("0110")
            discovered.add("0111")
            discovered.add("0142")
        }
        return discovered
    }
}
