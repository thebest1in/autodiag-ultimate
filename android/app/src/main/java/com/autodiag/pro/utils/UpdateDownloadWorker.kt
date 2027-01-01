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

class UpdateDownloadWorker(
    appContext: Context,
    params: WorkerParameters
) : CoroutineWorker(appContext, params) {

    companion object {
        const val KEY_APK_URL = "apk_url"
        const val KEY_VERSION_NAME = "version_name"
        const val KEY_VERSION_CODE = "version_code"
        const val KEY_CHECKSUM = "checksum"
        const val PROGRESS = "progress"
    }

    override suspend fun doWork(): Result {
        val apkUrl = inputData.getString(KEY_APK_URL) ?: return Result.failure()
        val versionName = inputData.getString(KEY_VERSION_NAME) ?: "7.7"
        val expectedChecksum = inputData.getString(KEY_CHECKSUM) ?: return Result.failure() // Zero Trust: Reject missing checksum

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
                }
            }

            val responseCode = connection.responseCode
            val isPartial = responseCode == HttpURLConnection.HTTP_PARTIAL
            val totalBytes = connection.contentLength.let { 
                if (it <= 0) 12058624L else it.toLong() + if (isPartial) downloadedBytes else 0L 
            }

            if (!isPartial && responseCode == HttpURLConnection.HTTP_OK) {
                downloadedBytes = 0L
                if (apkFile.exists()) apkFile.delete()
            } else if (!isPartial && responseCode != HttpURLConnection.HTTP_PARTIAL) {
                return Result.failure()
            }

            RandomAccessFile(apkFile, "rw").use { raf ->
                if (isPartial) {
                    raf.seek(downloadedBytes)
                } else {
                    raf.setLength(0)
                }

                connection.inputStream.use { input ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    var lastEmittedProgress = -1f

                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        if (isStopped) {
                            return Result.retry() // Support pause/resume/cancellation
                        }
                        raf.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead

                        val progress = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()) else 0f
                        // Throttle progress emissions to ~4 updates per second
                        if (progress - lastEmittedProgress >= 0.02f || progress >= 1f) {
                            lastEmittedProgress = progress
                            setProgress(workDataOf(PROGRESS to progress))
                        }
                    }
                }
            }

            // Zero Trust Cryptographic Verification
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                apkFile.delete()
                return Result.failure()
            }

            Result.success(workDataOf("file_path" to apkFile.absolutePath))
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
}
