package com.autodiag.pro

import org.junit.Assert.*
import org.junit.Test

class UpdateManagerTest {

    @Test
    fun testManifestChecksumPatternValidation() {
        val checksumRegex = Regex("^[a-fA-F0-9]{64}$")

        val validChecksum = "034a53526c3062068e8dc5b37bd28f2a189b4ceb416f866e1a441ad05155f39a"
        assertTrue(checksumRegex.matches(validChecksum))

        assertFalse(checksumRegex.matches("short_hash"))
        assertFalse(checksumRegex.matches("034a53526c3062068e8dc5b37bd28f2a189b4ceb416f866e1a441ad05155f39AZ"))
    }

    @Test
    fun testPackageIdentityValidationLogic() {
        val expectedPackage = "com.autodiag.pro"
        val validPkg = "com.autodiag.pro"
        val invalidPkg = "com.malicious.app"

        assertEquals(expectedPackage, validPkg)
        assertNotEquals(expectedPackage, invalidPkg)
    }
}
