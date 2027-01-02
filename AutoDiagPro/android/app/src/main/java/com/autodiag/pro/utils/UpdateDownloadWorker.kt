package com.autodiag.pro.utils

import android.content.Context
import android.content.pm.PackageManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import kotlinx.coroutines.ensureActive
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import kotlin.coroutines.coroutineContext

sealed class DownloadException(message: String, val isRetryable: Boolean) : Exception(message) {
    class SecurityViolation(msg: String) : DownloadException(msg, false)
    class IntegrityMismatch(msg: String) : DownloadException(msg, false)
    class ValidationError(msg: String) : DownloadException(msg, false)
    class NetworkTransient(msg: String, cause: Throwable? = null) : DownloadException(msg, true) {
        init { if (cause != null) initCause(cause) }
    }
}

open class UpdateDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_APK_URL = "apk_url"
        const val KEY_VERSION_NAME = "version_name"
        const val KEY_VERSION_CODE = "version_code"
        const val KEY_CHECKSUM = "checksum"
        const val KEY_SIGNATURE = "signature"
        const val KEY_EXPECTED_SIZE = "expected_size"
        const val KEY_CERT_FINGERPRINT = "cert_fingerprint"
        const val KEY_PACKAGE_NAME = "package_name"
        const val KEY_CURRENT_VERSION_CODE = "current_version_code"
        const val KEY_PROGRESS = "progress"
        const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
        const val KEY_SPEED_KBPS = "speed_kbps"
        const val KEY_ETA_SECONDS = "eta_seconds"
        const val KEY_APK_PATH = "apk_path"
        const val KEY_FILE_PATH = "file_path"
        const val KEY_APK_FILE_PATH = "APK_FILE_PATH"
    }

    open fun getCacheDirectory(): File = applicationContext.cacheDir

    open fun openHttpConnection(urlStr: String): HttpURLConnection {
        val url = URL(urlStr)
        return (url.openConnection() as HttpURLConnection).apply {
            connectTimeout = 15000
            readTimeout = 15000
            instanceFollowRedirects = false
        }
    }

    open fun getPackageArchiveInfo(filePath: String, flags: Int): android.content.pm.PackageInfo? {
        return applicationContext.packageManager.getPackageArchiveInfo(filePath, flags)
    }

    open fun getInstalledAppSignatures(packageName: String): Array<android.content.pm.Signature>? {
        return try {
            val pm = applicationContext.packageManager
            val flags = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                PackageManager.GET_SIGNING_CERTIFICATES
            } else {
                @Suppress("DEPRECATION")
                PackageManager.GET_SIGNATURES
            }
            val info = pm.getPackageInfo(packageName, flags)
            if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                info.signingInfo?.apkContentsSigners ?: info.signatures
            } else {
                @Suppress("DEPRECATION")
                info.signatures
            }
        } catch (_: Exception) {
            null
        }
    }

    open fun getSignatureBytes(
        signature: android.content.pm.Signature
    ): ByteArray {
        val bytes = try {
            signature.toByteArray()
        } catch (e: Exception) {
            throw DownloadException.SecurityViolation(
                "Certificate extraction failed"
            )
        }

        if (bytes.isEmpty()) {
            throw DownloadException.SecurityViolation(
                "Empty certificate bytes"
            )
        }

        return bytes
    }

    override suspend fun doWork(): Result {
        val apkUrl = inputData.getString(KEY_APK_URL) ?: return Result.failure()
        val versionName = inputData.getString(KEY_VERSION_NAME) ?: return Result.failure()
        val versionCode = inputData.getInt(KEY_VERSION_CODE, -1)
        val expectedChecksum = inputData.getString(KEY_CHECKSUM) ?: return Result.failure()
        val expectedSize = inputData.getLong(KEY_EXPECTED_SIZE, -1L)
        val expectedCertFingerprint = inputData.getString(KEY_CERT_FINGERPRINT) ?: return Result.failure()
        val expectedPackageName = inputData.getString(KEY_PACKAGE_NAME) ?: "com.autodiag.pro"
        val currentVersionCode = inputData.getInt(KEY_CURRENT_VERSION_CODE, -1)

        // Validate checksum format (64-character hex) before deriving filenames
        val checksumRegex = Regex("^[a-fA-F0-9]{64}$")
        if (!expectedChecksum.matches(checksumRegex)) {
            return Result.failure()
        }

        if (apkUrl.isBlank() || versionName.isBlank() || versionCode <= 0 || expectedSize <= 0 || expectedCertFingerprint.isBlank()) {
            return Result.failure()
        }

        // Downgrade prevention check
        if (currentVersionCode > 0 && versionCode <= currentVersionCode) {
            return Result.failure()
        }

        // Enforce initial release URL authorization using ManifestVerifier
        if (!ManifestVerifier.isAuthorizedInitialReleaseUrl(apkUrl)) {
            return Result.failure()
        }

        // Prevent concurrent downloads from writing to the same temporary file by including worker ID hash
        val workerInstanceKey = id.toString().take(8)
        val apkFile = File(getCacheDirectory(), "update_${expectedChecksum.take(16)}_$workerInstanceKey.apk")
        val etagFile = File(getCacheDirectory(), "update_${expectedChecksum.take(16)}_$workerInstanceKey.etag")

        if (isStopped) {
            try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
            return Result.failure()
        }

        val startTimeNano = System.nanoTime()
        var lastProgressTimeNano = startTimeNano
        var lastProgressBytes = 0L
        var connection: HttpURLConnection? = null

        return try {
            var downloadedBytes = if (apkFile.exists()) apkFile.length() else 0L
            val existingEtag = if (etagFile.exists()) etagFile.readText().trim() else ""

            var currentUrl = apkUrl
            var redirectCount = 0
            val maxRedirects = 5

            while (redirectCount <= maxRedirects) {
                coroutineContext.ensureActive()
                if (isStopped) throw DownloadException.ValidationError("Worker cancelled")

                if (!currentUrl.lowercase().startsWith("https://") || !ManifestVerifier.isAuthorizedHost(currentUrl)) {
                    throw DownloadException.SecurityViolation("Unauthorized or insecure redirect/download URL: $currentUrl")
                }
                if (redirectCount == 0 && !ManifestVerifier.isAuthorizedInitialReleaseUrl(currentUrl)) {
                    throw DownloadException.SecurityViolation("Unauthorized initial release URL: $currentUrl")
                }
                if (redirectCount > 0 && !ManifestVerifier.isAuthorizedHost(currentUrl)) {
                    throw DownloadException.SecurityViolation("Unauthorized redirect host: $currentUrl")
                }

                connection?.disconnect()
                connection = openHttpConnection(currentUrl)
                val conn = connection!!

                if (downloadedBytes > 0 && downloadedBytes < expectedSize) {
                    conn.setRequestProperty("Range", "bytes=$downloadedBytes-")
                    if (existingEtag.isNotEmpty()) {
                        conn.setRequestProperty("If-Range", existingEtag)
                    }
                } else if (existingEtag.isNotEmpty()) {
                    conn.setRequestProperty("If-None-Match", existingEtag)
                }

                conn.connect()
                val responseCode = conn.responseCode

                if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                    responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                    responseCode == HttpURLConnection.HTTP_SEE_OTHER ||
                    responseCode == 307 || responseCode == 308) {
                    val location = conn.getHeaderField("Location") ?: throw DownloadException.NetworkTransient("Redirect missing Location header")
                    currentUrl = if (location.startsWith("http://") || location.startsWith("https://")) {
                        location
                    } else {
                        URL(URL(currentUrl), location).toString()
                    }
                    redirectCount++
                    // Preserve partial download across authorized redirects if ETag/server supports range, otherwise reset
                    val newEtag = conn.getHeaderField("ETag") ?: ""
                    if (newEtag.isNotEmpty() && newEtag == existingEtag) {
                        // Keep downloadedBytes and apkFile
                    } else {
                        downloadedBytes = 0L
                        try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                    }
                    continue
                }
                break
            }

            if (redirectCount > maxRedirects) {
                throw DownloadException.SecurityViolation("Too many redirects ($redirectCount)")
            }

            val conn = connection ?: throw DownloadException.NetworkTransient("Failed to open HTTP connection")
            val responseCode = conn.responseCode

            if (responseCode == HttpURLConnection.HTTP_OK && downloadedBytes > 0L) {
                downloadedBytes = 0L
                try { apkFile.delete() } catch (_: Exception) {}
            }

            if (responseCode == HttpURLConnection.HTTP_NOT_MODIFIED && apkFile.exists() && apkFile.length() == expectedSize) {
                // Fully downloaded
            } else if (responseCode == HttpURLConnection.HTTP_PARTIAL || responseCode == HttpURLConnection.HTTP_OK) {
                // Validate complete Content-Range start, end, total size, and reject unknown/wildcard totals or unexpected partial responses
                if (responseCode == HttpURLConnection.HTTP_PARTIAL) {
                    val contentRange = conn.getHeaderField("Content-Range") ?: ""
                    if (!contentRange.lowercase().startsWith("bytes ")) {
                        throw DownloadException.SecurityViolation("Invalid Content-Range header format: $contentRange")
                    }
                    val rangePart = contentRange.substring(6).trim()
                    val parts = rangePart.split("/")
                    if (parts.size != 2) {
                        throw DownloadException.SecurityViolation("Invalid Content-Range syntax: $contentRange")
                    }
                    val byteRange = parts[0].trim().split("-")
                    if (byteRange.size != 2) {
                        throw DownloadException.SecurityViolation("Invalid Content-Range byte range: $contentRange")
                    }
                    val rangeStart = byteRange[0].toLongOrNull() ?: throw DownloadException.SecurityViolation("Invalid Content-Range start")
                    val rangeEnd = byteRange[1].toLongOrNull() ?: throw DownloadException.SecurityViolation("Invalid Content-Range end")
                    if (rangeStart > rangeEnd) {
                        throw DownloadException.SecurityViolation("Content-Range reversed boundaries: $rangeStart > $rangeEnd")
                    }
                    if (rangeStart != downloadedBytes) {
                        throw DownloadException.SecurityViolation("Content-Range start mismatch: expected $downloadedBytes, got $rangeStart")
                    }
                    val totalStr = parts[1].trim()
                    if (totalStr == "*") {
                        throw DownloadException.SecurityViolation("Rejecting partial download with unknown total size (*)")
                    }
                    val totalSize = totalStr.toLongOrNull() ?: throw DownloadException.SecurityViolation("Invalid Content-Range total")
                    if (totalSize != expectedSize) {
                        throw DownloadException.SecurityViolation("Content-Range total size mismatch: expected $expectedSize, got $totalSize")
                    }
                    if (rangeEnd >= expectedSize) {
                        throw DownloadException.SecurityViolation("Content-Range end out of bounds: $rangeEnd >= $expectedSize")
                    }
                    val declaredRangeLength = rangeEnd - rangeStart + 1L
                    val expectedBodyLength = expectedSize - downloadedBytes
                    if (declaredRangeLength != expectedBodyLength) {
                        throw DownloadException.SecurityViolation("Content-Range declared length mismatch: expected $expectedBodyLength, got $declaredRangeLength")
                    }
                } else if (responseCode == HttpURLConnection.HTTP_OK) {
                    downloadedBytes = 0L
                    try { apkFile.delete() } catch (_: Exception) {}
                }

                val newEtag = conn.getHeaderField("ETag") ?: ""
                if (newEtag.isNotEmpty()) {
                    etagFile.writeText(newEtag)
                }

                conn.inputStream.use { inputStream ->
                    RandomAccessFile(apkFile, "rw").use { randomAccessFile ->
                        randomAccessFile.seek(downloadedBytes)

                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        var totalBytesRead = downloadedBytes

                        while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                            coroutineContext.ensureActive()
                            if (isStopped) {
                                throw DownloadException.ValidationError("Worker cancelled")
                            }

                            totalBytesRead += bytesRead
                            if (totalBytesRead > expectedSize) {
                                throw DownloadException.SecurityViolation("Downloaded size exceeded expected size ($totalBytesRead > $expectedSize)")
                            }

                            randomAccessFile.write(buffer, 0, bytesRead)

                            val progressFraction = (totalBytesRead.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f)
                            
                            // Calculate download speed using newly transferred bytes (delta bytes), excluding previously downloaded bytes
                            val nowNano = System.nanoTime()
                            val intervalSec = (nowNano - lastProgressTimeNano) / 1_000_000_000.0
                            val bytesDelta = totalBytesRead - lastProgressBytes
                            val speedKbps = if (intervalSec > 0.05 && bytesDelta >= 0) {
                                (bytesDelta / 1024.0) / intervalSec
                            } else {
                                val elapsedTotalSec = (nowNano - startTimeNano) / 1_000_000_000.0
                                if (elapsedTotalSec > 0.1) (totalBytesRead / 1024.0) / elapsedTotalSec else 0.0
                            }
                            if (intervalSec > 0.5) {
                                lastProgressTimeNano = nowNano
                                lastProgressBytes = totalBytesRead
                            }

                            val remainingBytes = expectedSize - totalBytesRead
                            val etaSec = if (speedKbps > 0.0) (remainingBytes / 1024.0 / speedKbps).toLong() else 0L

                            try {
                                setProgressAsync(
                                    workDataOf(
                                        KEY_PROGRESS to progressFraction,
                                        KEY_DOWNLOADED_BYTES to totalBytesRead,
                                        KEY_EXPECTED_SIZE to expectedSize,
                                        KEY_SPEED_KBPS to speedKbps,
                                        KEY_ETA_SECONDS to etaSec
                                    )
                                ).get()
                            } catch (e: Exception) {
                                if (e is kotlinx.coroutines.CancellationException || e is java.util.concurrent.CancellationException) {
                                    throw e
                                }
                            }
                        }

                        // Validate actual response body length matches expected chunk / size
                        val expectedBodyLength = expectedSize - downloadedBytes
                        val actualBodyLength = totalBytesRead - downloadedBytes
                        if (actualBodyLength != expectedBodyLength) {
                            throw DownloadException.IntegrityMismatch("Body length mismatch: expected $expectedBodyLength bytes, got $actualBodyLength bytes")
                        }
                    }
                }
            } else {
                throw DownloadException.NetworkTransient("Unexpected HTTP response code: $responseCode")
            }

            // Verify size
            if (!apkFile.exists() || apkFile.length() != expectedSize) {
                throw DownloadException.IntegrityMismatch("File size mismatch after download: expected $expectedSize, got ${if (apkFile.exists()) apkFile.length() else 0}")
            }

            // Verify checksum
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                throw DownloadException.IntegrityMismatch("Checksum mismatch: expected $expectedChecksum, got $actualChecksum")
            }

            // APK identity and signing verification
            val packageInfo = getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES)
                ?: throw DownloadException.IntegrityMismatch("Package archive inspection returned null PackageInfo")

            val pkgName = packageInfo.packageName
                ?: throw DownloadException.IntegrityMismatch("Package archive missing package name")
            if (pkgName != expectedPackageName) {
                throw DownloadException.SecurityViolation("Package name mismatch: expected $expectedPackageName, got $pkgName")
            }

            val pkgVersionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode
            }
            if (pkgVersionCode != versionCode) {
                throw DownloadException.SecurityViolation("Package version code mismatch: expected $versionCode, got $pkgVersionCode")
            }

            @Suppress("DEPRECATION")
            val signatures = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.signingInfo?.apkContentsSigners ?: packageInfo.signatures
            } else {
                packageInfo.signatures
            }
            if (signatures == null || signatures.isEmpty()) {
                throw DownloadException.SecurityViolation("Package has no signing certificates/signatures")
            }

            val certBytes = getSignatureBytes(signatures[0])
            val md = MessageDigest.getInstance("SHA-256")
            val digestBytes = md.digest(certBytes)
            val actualFingerprint = digestBytes.joinToString(":") { "%02X".format(it) }

            // 1. Verify against signed manifest expectedCertFingerprint
            val cleanExpected = expectedCertFingerprint.replace(":", "").uppercase()
            val cleanActual = actualFingerprint.replace(":", "").uppercase()
            if (cleanExpected != cleanActual) {
                throw DownloadException.IntegrityMismatch("Certificate fingerprint mismatch with manifest: expected $expectedCertFingerprint, got $actualFingerprint")
            }

            // 2. Verify against installed application's signing identity (Require non-null, non-empty installed signatures unconditionally)
            val installedSignatures = getInstalledAppSignatures(expectedPackageName)
            if (installedSignatures == null || installedSignatures.isEmpty()) {
                throw DownloadException.SecurityViolation("Installed application has no signatures or is missing for verification")
            }
            val installedCertBytes = getSignatureBytes(installedSignatures[0])
            val installedDigestBytes = MessageDigest.getInstance("SHA-256").digest(installedCertBytes)
            val installedFingerprint = installedDigestBytes.joinToString(":") { "%02X".format(it) }
            val cleanInstalled = installedFingerprint.replace(":", "").uppercase()
            if (cleanActual != cleanInstalled) {
                throw DownloadException.SecurityViolation("APK signature does not match installed application signature! Installed: $installedFingerprint, APK: $actualFingerprint")
            }

            Result.success(
                workDataOf(
                    KEY_APK_FILE_PATH to apkFile.absolutePath,
                    KEY_APK_PATH to apkFile.absolutePath,
                    KEY_FILE_PATH to apkFile.absolutePath
                )
            )
        } catch (e: Exception) {
            e.printStackTrace()
            try {
                apkFile.delete()
                etagFile.delete()
            } catch (_: Exception) {}

            val isRetryable = (e as? DownloadException)?.isRetryable == true ||
                    ((e is java.io.IOException || e is java.net.SocketTimeoutException) && runAttemptCount < 3)

            if (isRetryable && runAttemptCount < 3) {
                Result.retry()
            } else {
                Result.failure()
            }
        } finally {
            try {
                connection?.disconnect()
            } catch (_: Exception) {}
        }
    }

    private fun computeSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        file.inputStream().use { input ->
            val buffer = ByteArray(8192)
            var read: Int
            while (input.read(buffer).also { read = it } != -1) {
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().joinToString("") { "%02x".format(it) }
    }
}
