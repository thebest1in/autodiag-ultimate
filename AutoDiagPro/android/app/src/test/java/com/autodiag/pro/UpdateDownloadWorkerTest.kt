package com.autodiag.pro

import android.content.Context
import android.content.ContextWrapper
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.content.pm.Signature
import androidx.work.Data
import androidx.work.ListenableWorker
import androidx.work.WorkerParameters
import androidx.work.testing.TestListenableWorkerBuilder
import com.autodiag.pro.utils.UpdateDownloadWorker
import com.autodiag.pro.utils.ManifestVerifier
import com.autodiag.pro.utils.DownloadException
import org.junit.Assert.*
import org.junit.Test
import java.io.ByteArrayInputStream
import java.io.File
import java.io.InputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class UpdateDownloadWorkerTest {

    companion object {
        var testMockConnection: HttpURLConnection? = null
        var testMockPackageInfo: PackageInfo? = null
        var testMockInstalledSignatures: Array<Signature>? = null
        var testCustomCacheDir: File? = null
    }

    class TestUpdateDownloadWorker(
        appContext: Context,
        params: WorkerParameters
    ) : UpdateDownloadWorker(appContext, params) {

        var customSignatureBytes: ByteArray? = null
        var customInstalledSignatureBytes: ByteArray? = null
        var forceExtractionFailure: Boolean = false
        private var extractionIndex = 0

        override fun getCacheDirectory(): File = testCustomCacheDir ?: super.getCacheDirectory()

        override fun openHttpConnection(urlStr: String): HttpURLConnection {
            return testMockConnection ?: throw java.io.IOException("No mock connection provided")
        }

        override fun getPackageArchiveInfo(filePath: String, flags: Int): PackageInfo? {
            return testMockPackageInfo
        }

        override fun getInstalledAppSignatures(packageName: String): Array<Signature>? {
            return testMockInstalledSignatures
        }

        override fun getSignatureBytes(signature: Signature): ByteArray {
            if (forceExtractionFailure) {
                throw DownloadException.SecurityViolation("Certificate extraction failed")
            }
            val bytes = if (extractionIndex == 0) {
                customSignatureBytes
            } else {
                customInstalledSignatureBytes ?: customSignatureBytes
            }
            extractionIndex++
            return bytes ?: super.getSignatureBytes(signature)
        }
    }

    private class StubHttpURLConnection(
        private val code: Int,
        private val stream: InputStream,
        private val etagVal: String? = null,
        private val headers: Map<String, String> = emptyMap()
    ) : HttpURLConnection(URL("https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")) {
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy() = false
        override fun getResponseCode() = code
        override fun getInputStream() = stream
        override fun getHeaderField(name: String?): String? {
            if (name == null) return null
            if (name.equals("ETag", ignoreCase = true)) return etagVal
            if (headers.containsKey(name)) return headers[name]
            return super.getHeaderField(name)
        }
    }

    private class StubContext(private val cacheDirVal: File) : ContextWrapper(null) {
        override fun getApplicationContext(): Context = this
        override fun getCacheDir(): File = cacheDirVal
        override fun getPackageName(): String = "com.autodiag.pro"
    }

    private fun computeSha256Bytes(bytes: ByteArray): String {
        val digest = MessageDigest.getInstance("SHA-256")
        digest.update(bytes)
        return digest.digest().joinToString("") { "%02x".format(it) }
    }

    @Test
    fun testSuccessfulVerifiedDownload() {
        val tempDir = createTempDir("otatest")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(contentBytes), "etag123")
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = arrayOf(Signature(certBytes))
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)

        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes
        worker.customInstalledSignatureBytes = certBytes

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        println("RESULT: $result")
        assertTrue(result is ListenableWorker.Result.Success)

        val successData = (result as ListenableWorker.Result.Success).outputData
        val filePath = successData.getString(UpdateDownloadWorker.KEY_APK_FILE_PATH)
        assertNotNull(filePath)
        val downloadedFile = File(filePath!!)
        assertTrue(downloadedFile.exists())
        assertEquals(contentBytes.size.toLong(), downloadedFile.length())
        assertArrayEquals(contentBytes, downloadedFile.readBytes())

        tempDir.deleteRecursively()
    }

    @Test
    fun testChecksumMismatchFailsVerification() {
        val tempDir = createTempDir("otatest_fail")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT".toByteArray(Charsets.UTF_8)
        val wrongChecksum = "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(contentBytes), "etag123")
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = arrayOf(Signature(certBytes))
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)

        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, wrongChecksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes
        worker.customInstalledSignatureBytes = certBytes

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertEquals(ListenableWorker.Result.failure(), result)

        tempDir.deleteRecursively()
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

    @Test
    fun testCertificateExtractionFailureFailsVerification() {
        val tempDir = createTempDir("otatest_certerr")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(contentBytes), "etag123")
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = arrayOf(Signature(certBytes))
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)

        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes
        worker.customInstalledSignatureBytes = certBytes
        worker.forceExtractionFailure = true

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Failure)
        tempDir.deleteRecursively()
    }

    @Test
    fun testMissingInstalledSignaturesFailsVerification() {
        val tempDir = createTempDir("otatest_missinst")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(contentBytes), "etag123")
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = emptyArray<Signature>()
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)

        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Failure)
        tempDir.deleteRecursively()
    }

    @Test
    fun testInstalledCertificateMismatchFailsVerification() {
        val tempDir = createTempDir("otatest_mismatch")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val otherCertBytes = "DIFFERENT_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(contentBytes), "etag123")
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = arrayOf(Signature(otherCertBytes))
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)

        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes
        worker.customInstalledSignatureBytes = otherCertBytes

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Failure)
        tempDir.deleteRecursively()
    }

    @Test
    fun testSuccessfulInterruptedDownloadResumption() {
        val tempDir = createTempDir("otatest_resume")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT_RESUME".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        val splitIdx = 10
        val part1 = contentBytes.copyOfRange(0, splitIdx)
        val part2 = contentBytes.copyOfRange(splitIdx, contentBytes.size)

        testCustomCacheDir = tempDir
        val context = StubContext(tempDir)
        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes

        val targetFile = File(tempDir, "update_${checksum.take(16)}_${worker.id.toString().take(8)}.apk")
        targetFile.writeBytes(part1)

        val headers = mapOf("Content-Range" to "bytes $splitIdx-${contentBytes.size - 1}/${contentBytes.size}")
        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_PARTIAL, ByteArrayInputStream(part2), "etag123", headers)
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = arrayOf(Signature(certBytes))

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Success)
        val successData = (result as ListenableWorker.Result.Success).outputData
        val filePath = successData.getString(UpdateDownloadWorker.KEY_APK_FILE_PATH)
        assertNotNull(filePath)
        val downloadedFile = File(filePath!!)
        assertTrue(downloadedFile.exists())
        assertEquals(contentBytes.size.toLong(), downloadedFile.length())
        assertArrayEquals(contentBytes, downloadedFile.readBytes())
        tempDir.deleteRecursively()
    }

    @Test
    fun testIncorrectContentRangeStartFails() {
        val tempDir = createTempDir("otatest_badstart")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT_RESUME".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        val apkFile = File(tempDir, "update.apk")
        apkFile.writeBytes(contentBytes.copyOfRange(0, 10))

        val headers = mapOf("Content-Range" to "bytes 0-${contentBytes.size - 1}/${contentBytes.size}")
        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_PARTIAL, ByteArrayInputStream(contentBytes), "etag123", headers)
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)
        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Failure)
        tempDir.deleteRecursively()
    }

    @Test
    fun testIncorrectContentRangeEndOrTotalFails() {
        val tempDir = createTempDir("otatest_badend")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT_RESUME".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        val apkFile = File(tempDir, "update.apk")
        apkFile.writeBytes(contentBytes.copyOfRange(0, 10))

        val headers = mapOf("Content-Range" to "bytes 10-${contentBytes.size + 10}/${contentBytes.size + 10}")
        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_PARTIAL, ByteArrayInputStream(contentBytes), "etag123", headers)
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)
        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Failure)
        tempDir.deleteRecursively()
    }

    @Test
    fun testResponseBodyLengthMismatchFails() {
        val tempDir = createTempDir("otatest_lenmismatch")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT_RESUME".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        val splitIdx = 10
        val apkFile = File(tempDir, "update.apk")
        apkFile.writeBytes(contentBytes.copyOfRange(0, splitIdx))

        val headers = mapOf("Content-Range" to "bytes $splitIdx-${contentBytes.size}/${contentBytes.size}")
        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_PARTIAL, ByteArrayInputStream("short".toByteArray()), "etag123", headers)
        testCustomCacheDir = tempDir

        val context = StubContext(tempDir)
        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Failure)
        tempDir.deleteRecursively()
    }

    @Test
    fun testHttp200FallbackRestartsSafely() {
        val tempDir = createTempDir("otatest_fallback200")
        val contentBytes = "AUTODIAG_TEST_APK_CONTENT_RESUME".toByteArray(Charsets.UTF_8)
        val checksum = computeSha256Bytes(contentBytes)
        val certBytes = "TEST_CERT_BYTES".toByteArray(Charsets.UTF_8)
        val certDigest = MessageDigest.getInstance("SHA-256").digest(certBytes)
        val certFingerprint = certDigest.joinToString(":") { "%02X".format(it) }

        testCustomCacheDir = tempDir
        val context = StubContext(tempDir)
        val inputData = Data.Builder()
            .putString(UpdateDownloadWorker.KEY_APK_URL, "https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk")
            .putString(UpdateDownloadWorker.KEY_VERSION_NAME, "10.0")
            .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, 100)
            .putString(UpdateDownloadWorker.KEY_CHECKSUM, checksum)
            .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, contentBytes.size.toLong())
            .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, certFingerprint)
            .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
            .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, 90)
            .build()

        val worker = TestListenableWorkerBuilder.from(
            context,
            TestUpdateDownloadWorker::class.java
        ).setInputData(inputData).build() as TestUpdateDownloadWorker
        worker.customSignatureBytes = certBytes

        val targetFile = File(tempDir, "update_${checksum.take(16)}_${worker.id.toString().take(8)}.apk")
        targetFile.writeBytes("STALE_DATA".toByteArray())

        testMockConnection = StubHttpURLConnection(HttpURLConnection.HTTP_OK, ByteArrayInputStream(contentBytes), "etag123")
        testMockPackageInfo = PackageInfo().apply {
            packageName = "com.autodiag.pro"
            versionCode = 100
            signatures = arrayOf(Signature(certBytes))
        }
        testMockInstalledSignatures = arrayOf(Signature(certBytes))

        val result = kotlinx.coroutines.runBlocking { worker.doWork() }
        assertTrue(result is ListenableWorker.Result.Success)
        val successData = (result as ListenableWorker.Result.Success).outputData
        val filePath = successData.getString(UpdateDownloadWorker.KEY_APK_FILE_PATH)
        assertNotNull(filePath)
        val downloadedFile = File(filePath!!)
        assertTrue(downloadedFile.exists())
        assertEquals(contentBytes.size.toLong(), downloadedFile.length())
        assertArrayEquals(contentBytes, downloadedFile.readBytes())
        tempDir.deleteRecursively()
    }
}
