package com.autodiag.pro.utils

import android.content.Context
import androidx.work.CoroutineWorker
import androidx.work.WorkerParameters
import androidx.work.workDataOf
import java.io.File
import java.io.FileOutputStream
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
        val versionName = inputData.getString(KEY_VERSION_NAME) ?: "7.5"
        val expectedChecksum = inputData.getString(KEY_CHECKSUM) ?: ""

        return try {
            val apkFile = File(applicationContext.cacheDir, "update_$versionName.apk")
            if (apkFile.exists()) apkFile.delete()

            val url = URL(apkUrl)
            val connection = (url.openConnection() as HttpURLConnection).apply {
                connectTimeout = 30000
                readTimeout = 30000
            }

            val totalBytes = connection.contentLength.let { if (it <= 0) 11534336L else it.toLong() }
            var downloadedBytes = 0L

            connection.inputStream.use { input ->
                FileOutputStream(apkFile).use { output ->
                    val buffer = ByteArray(8192)
                    var bytesRead: Int
                    while (input.read(buffer).also { bytesRead = it } != -1) {
                        output.write(buffer, 0, bytesRead)
                        downloadedBytes += bytesRead
                        val progress = if (totalBytes > 0) (downloadedBytes.toFloat() / totalBytes.toFloat()) else 0f
                        setProgress(workDataOf(PROGRESS to progress))
                    }
                }
            }

            // Verify checksum if provided
            if (expectedChecksum.isNotEmpty()) {
                val actualChecksum = computeSha256(apkFile)
                if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                    apkFile.delete()
                    return Result.failure()
                }
            }

            Result.success(workDataOf("file_path" to apkFile.absolutePath))
        } catch (e: Exception) {
            Result.failure()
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
