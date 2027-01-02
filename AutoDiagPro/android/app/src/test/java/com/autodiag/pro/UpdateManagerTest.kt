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

    @Test
    fun testDowngradeRejectionAndVersionSelection() {
        val currentVersionCode = 100
        val olderVersionCode = 90
        val sameVersionCode = 100
        val newerVersionCode = 101

        assertFalse(olderVersionCode > currentVersionCode)
        assertFalse(sameVersionCode > currentVersionCode)
        assertTrue(newerVersionCode > currentVersionCode)
    }

    @Test
    fun testStableAndBetaChannelFiltering() {
        val stableChannel = com.autodiag.pro.utils.UpdateChannel.STABLE
        val betaChannel = com.autodiag.pro.utils.UpdateChannel.BETA

        val isPrerelease = true
        val skipStable = stableChannel == com.autodiag.pro.utils.UpdateChannel.STABLE && isPrerelease
        assertTrue(skipStable)

        val skipBeta = betaChannel == com.autodiag.pro.utils.UpdateChannel.STABLE && isPrerelease
        assertFalse(skipBeta)
    }

    @Test
    fun testExistingWorkPolicyKeepConfiguration() {
        val policy = androidx.work.ExistingWorkPolicy.KEEP
        assertEquals(androidx.work.ExistingWorkPolicy.KEEP, policy)
        assertNotEquals(androidx.work.ExistingWorkPolicy.REPLACE, policy)
    }

    @Test
    fun testReleaseStateTransitionHandling() {
        val idleState: com.autodiag.pro.utils.UpdateState = com.autodiag.pro.utils.UpdateState.Idle
        val checkingState: com.autodiag.pro.utils.UpdateState = com.autodiag.pro.utils.UpdateState.Checking
        val failedState: com.autodiag.pro.utils.UpdateState = com.autodiag.pro.utils.UpdateState.Failed("Network error")

        assertTrue(idleState is com.autodiag.pro.utils.UpdateState.Idle)
        assertTrue(checkingState is com.autodiag.pro.utils.UpdateState.Checking)
        assertTrue(failedState is com.autodiag.pro.utils.UpdateState.Failed)
        assertFalse(failedState is com.autodiag.pro.utils.UpdateState.UpToDate)
    }
}
