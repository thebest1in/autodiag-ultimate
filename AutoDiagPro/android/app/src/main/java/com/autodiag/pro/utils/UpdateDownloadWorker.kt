package com.autodiag.pro.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.io.RandomAccessFile
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest
import java.util.Base64

class UpdateDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_APK_URL = "apk_url"
        const val KEY_VERSION_NAME = "version_name"
        const val KEY_VERSION_CODE = "version_code"
        const val KEY_CHECKSUM = "checksum"
        const val KEY_SIGNATURE = "signature" // Manifest detached signature
        const val KEY_EXPECTED_SIZE = "expected_size"
        const val PROGRESS = "progress"
        const val KEY_APK_PATH = "apk_path"
        const val KEY_FILE_PATH = "file_path"
    }

    override suspend fun doWork(): Result {
        val apkUrl = inputData.getString(KEY_APK_URL) ?: return Result.failure()
        val versionName = inputData.getString(KEY_VERSION_NAME) ?: "8.5"
        val expectedChecksum = inputData.getString(KEY_CHECKSUM) ?: return Result.failure()
        val expectedSize = inputData.getLong(KEY_EXPECTED_SIZE, -1L)

        // Enforce HTTPS trusted download origin
        if (!apkUrl.lowercase().startsWith("https://")) {
            return Result.failure()
        }

        if (expectedChecksum.isEmpty() || expectedChecksum.length != 64) {
            return Result.failure()
        }

        val apkFile = File(applicationContext.cacheDir, "update_$versionName.apk")
        val etagFile = File(applicationContext.cacheDir, "update_$versionName.etag")

        return try {
            var downloadedBytes = if (apkFile.exists()) apkFile.length() else 0L
            val existingEtag = if (etagFile.exists()) etagFile.readText().trim() else ""

            val url = URL(apkUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 30000
                readTimeout = 30000
                if (downloadedBytes > 0 && existingEtag.isNotEmpty()) {
                    setRequestProperty("Range", "bytes=$downloadedBytes-")
                    setRequestProperty("If-Range", existingEtag)
                } else if (downloadedBytes > 0) {
                    setRequestProperty("Range", "bytes=$downloadedBytes-")
                }
            }

            val responseCode = connection.responseCode
            val contentLength = connection.contentLengthLong
            val responseEtag = connection.getHeaderField("ETag") ?: ""
            val contentRange = connection.getHeaderField("Content-Range") ?: ""

            val isPartial = responseCode == HttpURLConnection.HTTP_PARTIAL

            if (responseCode == 416) {
                // HTTP 416 Range Not Satisfiable: restart download fresh and clean ETag cache
                downloadedBytes = 0L
                if (apkFile.exists()) apkFile.delete()
                if (etagFile.exists()) etagFile.delete()
                return Result.retry()
            } else if (!isPartial && responseCode != HttpURLConnection.HTTP_OK) {
                if (runAttemptCount >= 3) return Result.failure()
                return Result.retry()
            }

            // Strict Content-Range validation on partial responses
            if (isPartial && contentRange.isNotEmpty()) {
                if (!contentRange.contains("bytes $downloadedBytes-", ignoreCase = true)) {
                    downloadedBytes = 0L
                    if (apkFile.exists()) apkFile.delete()
                    if (etagFile.exists()) etagFile.delete()
                }
            }

            // Save ETag if returned and new
            if (responseEtag.isNotEmpty()) {
                etagFile.writeText(responseEtag)
            }

            val totalBytes = if (expectedSize > 0) {
                expectedSize
            } else {
                if (contentLength > 0) contentLength + if (isPartial) downloadedBytes else 0L else 12058624L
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
                        if (expectedSize > 0 && totalRead + bytesRead > expectedSize) {
                            return Result.failure() // Exceeds expected size bound
                        }
                        raf.write(buffer, 0, bytesRead)
                        totalRead += bytesRead
                        val progressFloat = if (totalBytes > 0) totalRead.toFloat() / totalBytes.toFloat() else 0f
                        setProgressAsync(workDataOf(PROGRESS to progressFloat))
                    }
                }
            }

            // Exact size validation (no tolerance)
            if (expectedSize > 0 && apkFile.length() != expectedSize) {
                apkFile.delete()
                etagFile.delete()
                return Result.failure()
            }

            // Zero Trust Cryptographic SHA-256 Checksum Verification
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                apkFile.delete()
                etagFile.delete()
                return Result.failure()
            }

            Result.success(
                workDataOf(
                    KEY_APK_PATH to apkFile.absolutePath,
                    KEY_FILE_PATH to apkFile.absolutePath
                )
            )
        } catch (e: Exception) {
            if (runAttemptCount >= 3) {
                Result.failure()
            } else {
                Result.retry()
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
