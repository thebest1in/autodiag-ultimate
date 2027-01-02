package com.autodiag.pro.utils

import android.content.Context
import android.content.pm.PackageManager
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

class UpdateDownloadWorker(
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
        const val KEY_PROGRESS = "progress" // fraction between 0 and 1
        const val KEY_DOWNLOADED_BYTES = "downloaded_bytes"
        const val KEY_SPEED_KBPS = "speed_kbps"
        const val KEY_ETA_SECONDS = "eta_seconds"
        const val KEY_APK_PATH = "apk_path"
        const val KEY_FILE_PATH = "file_path"
        const val KEY_APK_FILE_PATH = "APK_FILE_PATH"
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

        // Enforce strict required parameters
        if (apkUrl.isBlank() || versionName.isBlank() || versionCode <= 0 || expectedChecksum.length != 64 || expectedSize <= 0 || expectedCertFingerprint.isBlank()) {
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

        // Use safe temporary filenames independent of untrusted version names
        val safeKey = if (expectedChecksum.length >= 16) expectedChecksum.take(16) else java.util.UUID.randomUUID().toString()
        val apkFile = File(applicationContext.cacheDir, "update_$safeKey.apk")
        val etagFile = File(applicationContext.cacheDir, "update_$safeKey.etag")

        if (isStopped) {
            try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
            return Result.failure()
        }

        val startTimeNano = System.nanoTime()

        return try {
            var downloadedBytes = if (apkFile.exists()) apkFile.length() else 0L
            val existingEtag = if (etagFile.exists()) etagFile.readText().trim() else ""

            var currentUrl = apkUrl
            var redirectCount = 0
            val maxRedirects = 5
            var connection: HttpURLConnection? = null

            while (redirectCount <= maxRedirects) {
                if (!currentUrl.lowercase().startsWith("https://") || !ManifestVerifier.isAuthorizedHost(currentUrl)) {
                    throw SecurityException("Unauthorized or insecure redirect/download URL: $currentUrl")
                }
                if (redirectCount == 0 && !ManifestVerifier.isAuthorizedInitialReleaseUrl(currentUrl)) {
                    throw SecurityException("Unauthorized initial release URL: $currentUrl")
                }
                if (redirectCount > 0 && !ManifestVerifier.isAuthorizedHost(currentUrl)) {
                    throw SecurityException("Unauthorized redirect host: $currentUrl")
                }

                val url = URL(currentUrl)
                connection = (url.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    connectTimeout = 15000
                    readTimeout = 15000
                    instanceFollowRedirects = false
                }

                if (downloadedBytes > 0 && downloadedBytes < expectedSize) {
                    connection.setRequestProperty("Range", "bytes=$downloadedBytes-")
                    if (existingEtag.isNotEmpty()) {
                        connection.setRequestProperty("If-Range", existingEtag)
                    }
                } else if (existingEtag.isNotEmpty()) {
                    connection.setRequestProperty("If-None-Match", existingEtag)
                }

                connection.connect()
                val responseCode = connection.responseCode

                if (responseCode == HttpURLConnection.HTTP_MOVED_PERM ||
                    responseCode == HttpURLConnection.HTTP_MOVED_TEMP ||
                    responseCode == HttpURLConnection.HTTP_SEE_OTHER ||
                    responseCode == 307 || responseCode == 308) {
                    val location = connection.getHeaderField("Location") ?: throw java.io.IOException("Redirect missing Location header")
                    currentUrl = if (location.startsWith("http://") || location.startsWith("https://")) {
                        location
                    } else {
                        URL(URL(currentUrl), location).toString()
                    }
                    redirectCount++
                    connection.disconnect()
                    downloadedBytes = 0L
                    try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                    continue
                }
                break
            }

            if (redirectCount > maxRedirects) {
                throw java.io.IOException("Too many redirects ($redirectCount)")
            }

            val conn = connection ?: throw java.io.IOException("Failed to open HTTP connection")
            val responseCode = conn.responseCode

            if (responseCode == HttpURLConnection.HTTP_NOT_MODIFIED && apkFile.exists() && apkFile.length() == expectedSize) {
                // Fully downloaded
            } else if (responseCode == HttpURLConnection.HTTP_PARTIAL || responseCode == HttpURLConnection.HTTP_OK) {
                // Validate Content-Range for partial requests
                if (responseCode == HttpURLConnection.HTTP_PARTIAL && downloadedBytes > 0) {
                    val contentRange = conn.getHeaderField("Content-Range") ?: ""
                    if (!contentRange.startsWith("bytes $downloadedBytes-")) {
                        try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                        throw SecurityException("Invalid Content-Range response for resume request: $contentRange")
                    }
                } else if (responseCode == HttpURLConnection.HTTP_OK) {
                    downloadedBytes = 0L
                    try { apkFile.delete() } catch (_: Exception) {}
                }

                val newEtag = conn.getHeaderField("ETag") ?: ""
                if (newEtag.isNotEmpty()) {
                    etagFile.writeText(newEtag)
                }

                val inputStream = conn.inputStream
                val randomAccessFile = RandomAccessFile(apkFile, "rw")
                randomAccessFile.seek(downloadedBytes)

                val buffer = ByteArray(8192)
                var bytesRead: Int
                var totalBytesRead = downloadedBytes

                while (inputStream.read(buffer).also { bytesRead = it } != -1) {
                    if (isStopped) {
                        inputStream.close()
                        randomAccessFile.close()
                        try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                        return Result.failure()
                    }

                    totalBytesRead += bytesRead
                    if (totalBytesRead > expectedSize) {
                        inputStream.close()
                        randomAccessFile.close()
                        try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                        throw SecurityException("Downloaded size exceeded expected size ($totalBytesRead > $expectedSize)")
                    }

                    randomAccessFile.write(buffer, 0, bytesRead)

                    val progressFraction = (totalBytesRead.toFloat() / expectedSize.toFloat()).coerceIn(0f, 1f)
                    val elapsedSec = (System.nanoTime() - startTimeNano) / 1_000_000_000.0
                    val speedKbps = if (elapsedSec > 0.1 && totalBytesRead > 0) (totalBytesRead / 1024.0) / elapsedSec else 0.0
                    val remainingBytes = expectedSize - totalBytesRead
                    val etaSec = if (speedKbps > 0.0) (remainingBytes / 1024.0 / speedKbps).toLong() else 0L

                    setProgressAsync(
                        workDataOf(
                            KEY_PROGRESS to progressFraction,
                            KEY_DOWNLOADED_BYTES to totalBytesRead,
                            KEY_EXPECTED_SIZE to expectedSize,
                            KEY_SPEED_KBPS to speedKbps,
                            KEY_ETA_SECONDS to etaSec
                        )
                    ).get()
                }

                inputStream.close()
                randomAccessFile.close()
            } else {
                try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                return Result.failure()
            }

            // Verify size
            if (!apkFile.exists() || apkFile.length() != expectedSize) {
                try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                throw SecurityException("File size mismatch after download: expected $expectedSize, got ${if (apkFile.exists()) apkFile.length() else 0}")
            }

            // Verify checksum
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                throw SecurityException("Checksum mismatch: expected $expectedChecksum, got $actualChecksum")
            }

            // APK identity and signing verification
            val pm = applicationContext.packageManager
            val packageInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNING_CERTIFICATES or PackageManager.GET_SIGNATURES)
                ?: throw SecurityException("Package archive inspection returned null PackageInfo")

            val pkgName = packageInfo.packageName
                ?: throw SecurityException("Package archive missing package name")
            if (pkgName != expectedPackageName) {
                throw SecurityException("Package name mismatch: expected $expectedPackageName, got $pkgName")
            }

            val pkgVersionCode = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                packageInfo.versionCode
            }
            if (pkgVersionCode != versionCode) {
                throw SecurityException("Package version code mismatch: expected $versionCode, got $pkgVersionCode")
            }

            @Suppress("DEPRECATION")
            val signatures = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.signingInfo?.apkContentsSigners ?: packageInfo.signatures
            } else {
                packageInfo.signatures
            }
            if (signatures == null || signatures.isEmpty()) {
                throw SecurityException("Package has no signing certificates/signatures")
            }

            val certBytes = signatures[0].toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digestBytes = md.digest(certBytes)
            val actualFingerprint = digestBytes.joinToString(":") { "%02X".format(it) }

            val cleanExpected = expectedCertFingerprint.replace(":", "").uppercase()
            val cleanActual = actualFingerprint.replace(":", "").uppercase()
            if (cleanExpected != cleanActual) {
                throw SecurityException("Certificate fingerprint mismatch: expected $expectedCertFingerprint, got $actualFingerprint")
            }

            Result.success(
                workDataOf(
                    KEY_APK_FILE_PATH to apkFile.absolutePath,
                    KEY_APK_PATH to apkFile.absolutePath,
                    KEY_FILE_PATH to apkFile.absolutePath
                )
            )
        } catch (e: Exception) {
            try {
                apkFile.delete()
                etagFile.delete()
            } catch (_: Exception) {}

            // Distinguish retryable network errors from permanent integrity / security failures
            val isPermanentFailure = e is SecurityException ||
                    e is IllegalArgumentException ||
                    e is IllegalStateException ||
                    e.message?.contains("mismatch") == true ||
                    e.message?.contains("unauthorized") == true ||
                    e.message?.contains("size") == true ||
                    e.message?.contains("checksum") == true ||
                    e.message?.contains("signature") == true ||
                    e.message?.contains("Content-Range") == true ||
                    e.message?.contains("redirect") == true

            if (!isPermanentFailure && runAttemptCount < 3 && (e is java.io.IOException || e is java.net.SocketTimeoutException)) {
                Result.retry()
            } else {
                Result.failure()
            }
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
