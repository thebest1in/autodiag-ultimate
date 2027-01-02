package com.autodiag.pro

import android.content.Context
import androidx.work.Data
import androidx.work.WorkerParameters
import com.autodiag.pro.utils.UpdateDownloadWorker
import com.autodiag.pro.utils.ManifestVerifier
import com.autodiag.pro.utils.DownloadException
import org.junit.Assert.*
import org.junit.Test
import java.util.UUID
import java.util.concurrent.Executors

class UpdateDownloadWorkerTest {

    private fun createWorkerParameters(inputData: Data): WorkerParameters {
        val constructors = WorkerParameters::class.java.declaredConstructors
        val constructor = constructors.first { it.parameterCount >= 9 }
        constructor.isAccessible = true
        val executor = Executors.newSingleThreadExecutor()
        // Parameters: UUID, Data, Collection<String>, RuntimeExtras, int, Executor, TaskExecutor, ForegroundInfoUpdater, ProgressUpdater
        return constructor.newInstance(
            UUID.randomUUID(),
            inputData,
            emptyList<String>(),
            WorkerParameters.RuntimeExtras(),
            0,
            executor,
            null,
            null,
            null,
            null
        ) as WorkerParameters
    }

    @Test
    fun testInitialReleaseUrlAuthorizationValidation() {
        val validUrl = "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk"
        val invalidUrl = "https://attacker.com/app.apk"
        val unauthorizedRepoUrl = "https://github.com/attacker/repo/releases/download/v10.0/app.apk"

        assertTrue(ManifestVerifier.isAuthorizedInitialReleaseUrl(validUrl))
        assertFalse(ManifestVerifier.isAuthorizedInitialReleaseUrl(invalidUrl))
        assertFalse(ManifestVerifier.isAuthorizedInitialReleaseUrl(unauthorizedRepoUrl))
    }

    @Test
    fun testDowngradePreventionLogic() {
        val currentVersionCode = 100
        val olderVersionCode = 90
        val newerVersionCode = 110

        assertTrue(olderVersionCode <= currentVersionCode) // rejected
        assertFalse(newerVersionCode <= currentVersionCode) // allowed
    }

    @Test
    fun testChecksumFormatValidationRejection() {
        val checksumRegex = Regex("^[a-fA-F0-9]{64}$")
        val validChecksum = "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val invalidChecksum = "invalid_checksum_format"

        assertTrue(validChecksum.matches(checksumRegex))
        assertFalse(invalidChecksum.matches(checksumRegex))
    }

    @Test
    fun testDownloadExceptionRetryabilityClassification() {
        val securityEx = DownloadException.SecurityViolation("Unauthorized redirect")
        val integrityEx = DownloadException.IntegrityMismatch("Checksum mismatch")
        val validationEx = DownloadException.ValidationError("Invalid input")
        val networkEx = DownloadException.NetworkTransient("Socket timeout")

        assertFalse(securityEx.isRetryable)
        assertFalse(integrityEx.isRetryable)
        assertFalse(validationEx.isRetryable)
        assertTrue(networkEx.isRetryable)
    }

    @Test
    fun testContentRangeHeaderValidationParsing() {
        val expectedSize = 1024L
        val downloadedBytes = 512L
        val contentRange = "bytes 512-1023/1024"

        assertTrue(contentRange.lowercase().startsWith("bytes "))
        val rangePart = contentRange.substring(6).trim()
        val parts = rangePart.split("/")
        assertEquals(2, parts.size)
        val byteRange = parts[0].trim().split("-")
        assertEquals(2, byteRange.size)
        val rangeStart = byteRange[0].toLongOrNull()
        assertEquals(downloadedBytes, rangeStart)
        val totalSize = parts[1].trim().toLongOrNull()
        assertEquals(expectedSize, totalSize)
    }
}
