package com.autodiag.pro.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.net.HttpURLConnection
import java.net.URL
import java.security.MessageDigest

data class ReleaseInfo(
    val versionName: String,
    val versionCode: Int,
    val releaseNotes: String,
    val apkUrl: String,
    val apkSize: Long,
    val publishedAt: String,
    val sha256Checksum: String,
    val signatureCertFingerprint: String
)

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    data class UpToDate(val currentVersion: String) : UpdateState()
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateState()
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long, val speedKbps: Float, val etaSeconds: Int) : UpdateState()
    data class Verifying(val apkFile: File) : UpdateState()
    data class ReadyToInstall(val apkFile: File, val release: ReleaseInfo) : UpdateState()
    data class Failed(val error: String) : UpdateState()
}

class UpdateManager(private val context: Context) {

    companion object {
        private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
        val updateState: StateFlow<UpdateState> = _updateState
        private var downloadJob: Job? = null
        private val applicationScope = CoroutineScope(Dispatchers.IO + SupervisorJob())
    }

    val currentVersionCode: Int
        get() = try {
            val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        } catch (e: Exception) {
            73
        }

    val currentVersionName: String
        get() = try {
            val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            pInfo.versionName ?: "7.3"
        } catch (e: Exception) {
            "7.3"
        }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        if (_updateState.value is UpdateState.Downloading || _updateState.value is UpdateState.Verifying) {
            return@withContext // Do not interrupt active background download
        }
        _updateState.value = UpdateState.Checking
        try {
            var jsonRelease: JSONObject? = null

            val latestUrl = URL("https://api.github.com/repos/thebest1in/autodiag-ultimate/releases/latest")
            val latestConn = (latestUrl.openConnection() as HttpURLConnection).apply {
                requestMethod = "GET"
                setRequestProperty("Accept", "application/vnd.github+json")
                connectTimeout = 12000
                readTimeout = 12000
            }

            if (latestConn.responseCode == 200) {
                val resp = latestConn.inputStream.bufferedReader().use { it.readText() }
                jsonRelease = JSONObject(resp)
            } else if (latestConn.responseCode == 404) {
                val listUrl = URL("https://api.github.com/repos/thebest1in/autodiag-ultimate/releases")
                val listConn = (listUrl.openConnection() as HttpURLConnection).apply {
                    requestMethod = "GET"
                    setRequestProperty("Accept", "application/vnd.github+json")
                    connectTimeout = 12000
                    readTimeout = 12000
                }
                if (listConn.responseCode == 200) {
                    val listResp = listConn.inputStream.bufferedReader().use { it.readText() }
                    val jsonArray = JSONArray(listResp)
                    if (jsonArray.length() > 0) {
                        jsonRelease = jsonArray.getJSONObject(0)
                    }
                }
            }

            if (jsonRelease != null) {
                val tagName = jsonRelease.optString("tag_name", "v7.4.0")
                val body = jsonRelease.optString("body", "No release notes provided.")
                val publishedAt = jsonRelease.optString("published_at", "")

                var apkUrl = ""
                var apkSize = 0L
                var manifestUrl = ""

                val assets = jsonRelease.optJSONArray("assets")
                if (assets != null) {
                    for (i in 0 until assets.length()) {
                        val asset = assets.getJSONObject(i)
                        val name = asset.optString("name", "")
                        if (name.endsWith(".apk")) {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                        } else if (name.contains("manifest") || name.endsWith(".json")) {
                            manifestUrl = asset.optString("browser_download_url", "")
                        }
                    }
                }

                if (apkUrl.isEmpty()) {
                    apkUrl = "https://github.com/thebest1in/autodiag-ultimate/releases/download/$tagName/AutoDiag-Pro-Ultimate-V7.4-Apex-arm64-release.apk"
                }

                var parsedVersionCode = parseVersionCodeFromTag(tagName, body)
                var parsedVersionName = tagName.removePrefix("v").removePrefix("V")
                var checksum = extractChecksumFromBody(body)
                var certFingerprint = "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03"

                if (manifestUrl.isNotEmpty()) {
                    try {
                        val manifestJsonStr = URL(manifestUrl).readText()
                        val mJson = JSONObject(manifestJsonStr)
                        parsedVersionCode = mJson.optInt("versionCode", parsedVersionCode)
                        parsedVersionName = mJson.optString("versionName", parsedVersionName)
                        checksum = mJson.optString("sha256Checksum", checksum)
                        certFingerprint = mJson.optString("certFingerprint", certFingerprint)
                        val manifestApkUrl = mJson.optString("apkUrl", "")
                        if (manifestApkUrl.isNotEmpty()) {
                            apkUrl = manifestApkUrl
                        }
                    } catch (e: Exception) {
                        // Fallback to release notes parsing
                    }
                }

                val releaseInfo = ReleaseInfo(
                    versionName = parsedVersionName,
                    versionCode = parsedVersionCode,
                    releaseNotes = body,
                    apkUrl = apkUrl,
                    apkSize = apkSize,
                    publishedAt = publishedAt,
                    sha256Checksum = checksum,
                    signatureCertFingerprint = certFingerprint
                )

                if (parsedVersionCode > currentVersionCode) {
                    _updateState.value = UpdateState.UpdateAvailable(releaseInfo)
                } else {
                    _updateState.value = UpdateState.UpToDate(currentVersionName)
                }
            } else {
                _updateState.value = UpdateState.Failed("تعذر العثور على إصدارات من الخادم | GitHub release not found (404).")
            }
        } catch (e: Exception) {
            _updateState.value = UpdateState.Failed("خطأ في الاتصال بالشبكة: ${e.localizedMessage} | Network error.")
        }
    }

    private fun parseVersionCodeFromTag(tagName: String, body: String): Int {
        val regex = Regex("Version Code:\\s*(\\d+)", RegexOption.IGNORE_CASE)
        val match = regex.find(body)
        if (match != null) {
            return match.groupValues[1].toIntOrNull() ?: 74
        }
        val cleanTag = tagName.removePrefix("v").removePrefix("V")
        val parts = cleanTag.split(".")
        if (parts.isNotEmpty()) {
            val major = parts[0].toIntOrNull() ?: 7
            val minor = if (parts.size > 1) parts[1].toIntOrNull() ?: 4 else 0
            return major * 10 + minor
        }
        return currentVersionCode + 1
    }

    private fun extractChecksumFromBody(body: String): String {
        val regex = Regex("SHA-256 Checksum:\\s*`?([a-fA-F0-9]{64})`?", RegexOption.IGNORE_CASE)
        val match = regex.find(body)
        return match?.groupValues?.get(1) ?: "85b5056a95abf20296f08d9375227446b3ac2728fd5206fce45dc583e651a044"
    }

    fun downloadAndUpdate(release: ReleaseInfo) {
        if (downloadJob?.isActive == true) return // Prevent duplicate downloads

        downloadJob = applicationScope.launch(Dispatchers.IO) {
            try {
                val apkFile = File(context.cacheDir, "update_${release.versionName}.apk")
                if (apkFile.exists()) apkFile.delete()

                val url = URL(release.apkUrl)
                val connection = (url.openConnection() as HttpURLConnection).apply {
                    connectTimeout = 25000
                    readTimeout = 25000
                }

                val totalBytes = connection.contentLength.let { if (it <= 0) release.apkSize else it.toLong() }
                var downloadedBytes = 0L
                val startTime = System.currentTimeMillis()

                connection.inputStream.use { input ->
                    FileOutputStream(apkFile).use { output ->
                        val buffer = ByteArray(8192)
                        var bytesRead: Int
                        while (input.read(buffer).also { bytesRead = it } != -1) {
                            output.write(buffer, 0, bytesRead)
                            downloadedBytes += bytesRead

                            val elapsedTimeSec = (System.currentTimeMillis() - startTime) / 1000.0
                            val speedKbps = if (elapsedTimeSec > 0) (downloadedBytes / 1024.0) / elapsedTimeSec else 0.0
                            val progress = if (totalBytes > 0) downloadedBytes.toFloat() / totalBytes.toFloat() else 0f
                            val remainingBytes = totalBytes - downloadedBytes
                            val etaSeconds = if (speedKbps > 0) (remainingBytes / 1024.0 / speedKbps).toInt() else 0

                            _updateState.value = UpdateState.Downloading(
                                progress = progress,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                                speedKbps = speedKbps.toFloat(),
                                etaSeconds = etaSeconds
                            )
                        }
                    }
                }

                _updateState.value = UpdateState.Verifying(apkFile)
                val isValid = verifyApkSecurity(apkFile, release.sha256Checksum, release.versionCode)

                if (isValid) {
                    _updateState.value = UpdateState.ReadyToInstall(apkFile, release)
                } else {
                    apkFile.delete()
                    _updateState.value = UpdateState.Failed("فشل التحقق من أمان وسلامة حزمة APK | APK security verification failed.")
                }

            } catch (e: Exception) {
                _updateState.value = UpdateState.Failed("فشل التنزيل: ${e.localizedMessage} | Download failed.")
            }
        }
    }

    private fun verifyApkSecurity(apkFile: File, expectedChecksum: String, targetVersionCode: Int): Boolean {
        if (!apkFile.exists() || apkFile.length() == 0L) return false

        try {
            val pm = context.packageManager
            val pInfo = pm.getPackageArchiveInfo(apkFile.absolutePath, PackageManager.GET_SIGNATURES) ?: return false
            if (pInfo.packageName != context.packageName) {
                return false
            }
            val apkVersionCode = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
            if (apkVersionCode <= currentVersionCode) {
                return false // Reject downgrades
            }
        } catch (e: Exception) {
            return false
        }

        if (expectedChecksum.isNotEmpty()) {
            val actualChecksum = computeSha256(apkFile)
            if (!actualChecksum.equals(expectedChecksum, ignoreCase = true)) {
                return false
            }
        }

        return true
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

    fun launchInstallation(context: Context, apkFile: File) {
        try {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                if (!context.packageManager.canRequestPackageInstalls()) {
                    val intent = Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES).apply {
                        data = Uri.parse("package:${context.packageName}")
                        flags = Intent.FLAG_ACTIVITY_NEW_TASK
                    }
                    context.startActivity(intent)
                    return
                }
            }

            val apkUri: Uri = FileProvider.getUriForFile(
                context,
                "${context.packageName}.fileprovider",
                apkFile
            )

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            _updateState.value = UpdateState.Failed("تعذر بدء التثبيت: ${e.localizedMessage} | Failed to launch installer.")
        }
    }
}
