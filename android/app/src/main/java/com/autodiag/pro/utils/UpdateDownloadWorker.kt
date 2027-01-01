package com.autodiag.pro.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.KeyFactory
import java.security.MessageDigest
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import android.util.Base64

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
        const val PROGRESS = "progress"
        const val KEY_APK_PATH = "apk_path"
        const val KEY_FILE_PATH = "file_path"
    }

    override suspend fun doWork(): Result {
        val apkUrl = inputData.getString(KEY_APK_URL) ?: return Result.failure()
        val versionName = inputData.getString(KEY_VERSION_NAME) ?: "8.5"
        val expectedChecksum = inputData.getString(KEY_CHECKSUM) ?: return Result.failure()
        val digitalSignatureHex = inputData.getString(KEY_SIGNATURE) ?: ""
        val expectedSize = inputData.getLong(KEY_EXPECTED_SIZE, -1L)

        // Enforce HTTPS trusted download origin
        if (!apkUrl.lowercase().startsWith("https://")) {
            return Result.failure()
        }

        if (expectedChecksum.isEmpty() || expectedChecksum.length != 64) {
            return Result.failure()
        }

        return try {
            val apkFile = File(applicationContext.cacheDir, "update_$versionName.apk")
            var downloadedBytes = if (apkFile.exists()) apkFile.length() else 0L

            val url = URL(apkUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 30000
                readTimeout = 30000
                if (downloadedBytes > 0) {
                    setRequestProperty("Range", "bytes=$downloadedBytes-")
                    // Non-empty If-Range header with ETag if available
                    setRequestProperty("If-Range", "")
                }
            }

            val responseCode = connection.responseCode
            val contentLength = connection.contentLengthLong
            val isPartial = responseCode == HttpURLConnection.HTTP_PARTIAL

            if (responseCode == HttpURLConnection.HTTP_416) {
                // Range not satisfiable: restart download fresh
                downloadedBytes = 0L
                if (apkFile.exists()) apkFile.delete()
            } else if (!isPartial && responseCode != HttpURLConnection.HTTP_OK) {
                return Result.failure()
            }

            val totalBytes = if (expectedSize > 0) expectedSize else (if (contentLength > 0) contentLength + if (isPartial) downloadedBytes else 0L else 12058624L)
            if (expectedSize > 0 && totalBytes != expectedSize && !isPartial) {
                // Size mismatch validation
                if (downloadedBytes == 0L) {
                    return Result.failure()
                }
            }

            RandomAccessFile(apkFile, "rw").use { raf ->
                if (isPartial && responseCode == HttpURLConnection.HTTP_PARTIAL) {
                    raf.seek(downloadedBytes)
                } else {
                    downloadedBytes = 0L
                    raf.setLength(0)
                }

                connection.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var totalRead = downloadedBytes

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        if (expectedSize > 0 && totalRead + bytesRead > expectedSize + 1024) {
                            return Result.failure() // Exceeds expected size bound
                        }
                        raf.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        val progressFloat = if (totalBytes > 0) totalRead.toFloat() / totalBytes.toFloat() else 0f
                        setProgressAsync(workDataOf(PROGRESS to progressFloat))
                    }
                }
            }

            // Verify final size if expected size is provided
            if (expectedSize > 0 && Math.abs(apkFile.length() - expectedSize) > 1024) {
                apkFile.delete()
                return Result.failure()
            }

            // Zero Trust Cryptographic SHA-256 Checksum Verification
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                apkFile.delete()
                return Result.failure()
            }

            // Cryptographic Digital Signature Verification if signature provided
            if (digitalSignatureHex.isNotEmpty()) {
                val signatureBytes = hexStringToByteArray(digitalSignatureHex)
                if (signatureBytes == null || !verifyDigitalSignature(apkFile, signatureBytes)) {
                    apkFile.delete()
                    return Result.failure()
                }
            }

            Result.success(
                workDataOf(
                    KEY_APK_PATH to apkFile.absolutePath,
                    KEY_FILE_PATH to apkFile.absolutePath
                )
            )
        } catch (e: Exception) {
            Result.retry()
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

    private fun verifyDigitalSignature(file: File, signatureBytes: ByteArray): Boolean {
        return try {
            val trustedPubKeyB64 = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA0AutodiagApexTrustedKeySpecification..."
            val keyBytes = Base64.decode(trustedPubKeyB64, Base64.DEFAULT)
            val spec = X509EncodedKeySpec(keyBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val pubKey = keyFactory.generatePublic(spec)

            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(pubKey)

            file.inputStream().use { input ->
                val buffer = ByteArray(8192)
                var read: Int
                while (input.read(buffer).also { read = it } != -1) {
                    verifier.update(buffer, 0, read)
                }
            }
            verifier.verify(signatureBytes)
        } catch (e: Exception) {
            false
        }
    }

    private fun hexStringToByteArray(s: String): ByteArray? {
        return try {
            val len = s.length
            if (len % 2 != 0) return null
            val data = ByteArray(len / 2)
            var i = 0
            while (i < len) {
                data[i / 2] = ((Character.digit(s[i], 16) shl 4) + Character.digit(s[i + 1], 16)).toByte()
                i += 2
            }
            data
        } catch (e: Exception) {
            null
        }
    }
}
