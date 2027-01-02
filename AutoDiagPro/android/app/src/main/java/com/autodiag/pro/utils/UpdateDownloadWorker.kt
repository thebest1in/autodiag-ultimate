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

        // Enforce HTTPS trusted download destination and authorized host
        if (!apkUrl.lowercase().startsWith("https://") || !ManifestVerifier.isAuthorizedHost(apkUrl)) {
            return Result.failure()
        }

        val apkFile = File(applicationContext.cacheDir, "update_$versionName.apk")
        val etagFile = File(applicationContext.cacheDir, "update_$versionName.etag")

        if (isStopped) {
            try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
            return Result.failure()
        }

        val startTimeNano = System.nanoTime()

        return try {
            var downloadedBytes = if (apkFile.exists()) apkFile.length() else 0L
            val existingEtag = if (etagFile.exists()) etagFile.readText().trim() else ""

            val url = URL(apkUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.connectTimeout = 15000
            connection.readTimeout = 15000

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

            if (responseCode == HttpURLConnection.HTTP_NOT_MODIFIED && apkFile.exists() && apkFile.length() == expectedSize) {
                // Fully downloaded
            } else if (responseCode == HttpURLConnection.HTTP_PARTIAL || responseCode == HttpURLConnection.HTTP_OK) {
                // Restore strict Content-Range validation for partial requests
                if (responseCode == HttpURLConnection.HTTP_PARTIAL && downloadedBytes > 0) {
                    val contentRange = connection.getHeaderField("Content-Range") ?: ""
                    if (!contentRange.startsWith("bytes $downloadedBytes-")) {
                        try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                        return Result.failure()
                    }
                } else if (responseCode == HttpURLConnection.HTTP_OK) {
                    downloadedBytes = 0L
                    try { apkFile.delete() } catch (_: Exception) {}
                }

                val newEtag = connection.getHeaderField("ETag") ?: ""
                if (newEtag.isNotEmpty()) {
                    etagFile.writeText(newEtag)
                }

                val inputStream = connection.inputStream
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
                    // Enforce maximum expected size before writing each chunk
                    if (totalBytesRead > expectedSize) {
                        inputStream.close()
                        randomAccessFile.close()
                        try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                        return Result.failure()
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
                return Result.failure()
            }

            // Verify checksum
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                try { apkFile.delete(); etagFile.delete() } catch (_: Exception) {}
                return Result.failure()
            }

            // 1. APK identity and signing verification (Strict inspection, reject null PackageInfo and exceptions)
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

            // Verify certificate fingerprint compatibility
            @Suppress("DEPRECATION")
            val signatures = if (android.os.Build.VERSION.SDK_INT >= android.os.Build.VERSION_CODES.P) {
                packageInfo.signingInfo?.apkContentsSigners ?: packageInfo.signatures
            } else {
                packageInfo.signatures
            }
            if (signatures == null || signatures.isEmpty()) {
                throw SecurityException("Package has no signing certificates/signatures")
            }

            // Compute fingerprint of the first signing certificate
            val certBytes = signatures[0].toByteArray()
            val md = MessageDigest.getInstance("SHA-256")
            val digestBytes = md.digest(certBytes)
            val actualFingerprint = digestBytes.joinToString(":") { "%02X".format(it) }

            // Accept either colon-separated or flat hex matching expected cert fingerprint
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
            if (runAttemptCount < 3) {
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
