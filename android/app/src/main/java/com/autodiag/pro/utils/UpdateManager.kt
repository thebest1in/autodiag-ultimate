package com.autodiag.pro.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.Settings
import androidx.core.content.FileProvider
import androidx.work.*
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
    val signatureCertFingerprint: String,
    val manifestSignature: String
)

sealed class UpdateState {
    object Idle : UpdateState()
    object Checking : UpdateState()
    object Verifying : UpdateState()
    data class UpToDate(val currentVersion: String) : UpdateState()
    data class UpdateAvailable(val release: ReleaseInfo) : UpdateState()
    data class Downloading(val progress: Float, val downloadedBytes: Long, val totalBytes: Long, val speedKbps: Float, val etaSeconds: Int) : UpdateState()
    data class ReadyToInstall(val apkFile: File, val release: ReleaseInfo) : UpdateState()
    data class Failed(val error: String) : UpdateState() {
        val reason: String get() = error
    }
}

class UpdateManager(private val context: Context) {

    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState

    val currentVersionCode: Int
        get() {
            return try {
                val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pInfo.versionCode
                }
            } catch (e: Exception) {
                82
            }
        }

    val currentVersionName: String
        get() {
            return try {
                val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                pInfo.versionName ?: "8.2"
            } catch (e: Exception) {
                "8.2"
            }
        }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        if (_updateState.value is UpdateState.Downloading || _updateState.value is UpdateState.Verifying) {
            return@withContext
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
                val tagName = jsonRelease.optString("tag_name", "v8.5.0")
                val body = jsonRelease.optString("body", "No release notes provided.")
                val publishedAt = jsonRelease.optString("published_at", "")

                var apkUrl = ""
                var apkSize = 0L
                var manifestUrl = ""
                var signatureUrl = ""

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
                        } else if (name.endsWith(".sig") || name.contains("signature")) {
                            signatureUrl = asset.optString("browser_download_url", "")
                        }
                    }
                }

                if (apkUrl.isEmpty()) {
                    _updateState.value = UpdateState.Failed("رابط تحميل الحزمة غير متوفر | APK download URL missing.")
                    return@withContext
                }

                var parsedVersionCode = parseVersionCodeFromTag(tagName, body)
                var parsedVersionName = tagName.removePrefix("v").removePrefix("V")
                var checksum = extractChecksumFromBody(body)
                var certFingerprint = "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03"
                var manifestSignature = ""

                // Zero Trust Authenticated Manifest Verification via ManifestVerifier with public key pinning
                if (manifestUrl.isNotEmpty()) {
                    _updateState.value = UpdateState.Verifying
                    try {
                        val manifestPayload = URL(manifestUrl).readText()
                        val mJson = JSONObject(manifestPayload)
                        manifestSignature = mJson.optString("signature", "")

                        if (manifestSignature.isEmpty()) {
                            _updateState.value = UpdateState.Failed("فشل التحقق: التوقيع الرقمي للملف غير موجود | Unsigned manifest rejected.")
                            return@withContext
                        }

                        val isVerified = ManifestVerifier.verify(manifestPayload, manifestSignature)
                        if (!isVerified) {
                            _updateState.value = UpdateState.Failed("فشل التحقق التشفيري للملف | Cryptographic manifest verification failed.")
                            return@withContext
                        }

                        parsedVersionCode = mJson.optInt("versionCode", parsedVersionCode)
                        parsedVersionName = mJson.optString("versionName", parsedVersionName)
                        checksum = mJson.optString("sha256Checksum", checksum)
                        certFingerprint = mJson.optString("certFingerprint", certFingerprint)
                        val manifestApkUrl = mJson.optString("apkUrl", "")
                        if (manifestApkUrl.isNotEmpty()) {
                            apkUrl = manifestApkUrl
                        }
                    } catch (e: Exception) {
                        _updateState.value = UpdateState.Failed("خطأ في معالجة الملف الموثوق: ${e.localizedMessage} | Manifest error.")
                        return@withContext
                    }
                } else {
                    // Strict Zero Trust: Reject unmanifested releases
                    _updateState.value = UpdateState.Failed("ملف البيان الموثوق مفقود | Trusted update manifest missing.")
                    return@withContext
                }

                val releaseInfo = ReleaseInfo(
                    versionName = parsedVersionName,
                    versionCode = parsedVersionCode,
                    releaseNotes = body,
                    apkUrl = apkUrl,
                    apkSize = apkSize,
                    publishedAt = publishedAt,
                    sha256Checksum = checksum,
                    signatureCertFingerprint = certFingerprint,
                    manifestSignature = manifestSignature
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
        val cleanTag = tagName.removePrefix("v").removePrefix("V")
        val parts = cleanTag.split(".")
        if (parts.isNotEmpty()) {
            val major = parts[0].toIntOrNull() ?: 8
            val minor = if (parts.size > 1) parts[1].toIntOrNull() ?: 5 else 0
            return major * 10 + minor
        }
        return currentVersionCode + 1
    }

    private fun extractChecksumFromBody(body: String): String {
        val regex = Regex("SHA-256 Checksum:\\s*`?([a-fA-F0-9]{64})`?", RegexOption.IGNORE_CASE)
        val match = regex.find(body)
        return match?.groupValues?.get(1) ?: ""
    }

    fun downloadAndUpdate(release: ReleaseInfo) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val workRequest = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(
                workDataOf(
                    UpdateDownloadWorker.KEY_APK_URL to release.apkUrl,
                    UpdateDownloadWorker.KEY_VERSION_NAME to release.versionName,
                    UpdateDownloadWorker.KEY_VERSION_CODE to release.versionCode,
                    UpdateDownloadWorker.KEY_CHECKSUM to release.sha256Checksum,
                    UpdateDownloadWorker.KEY_SIGNATURE to release.manifestSignature, // Separated detached signature
                    UpdateDownloadWorker.KEY_EXPECTED_SIZE to release.apkSize
                )
            )
            .build()

        workManager.enqueueUniqueWork(
            "update_download_work",
            ExistingWorkPolicy.KEEP,
            workRequest
        )

        val startTime = System.currentTimeMillis()
        CoroutineScope(Dispatchers.Main).launch {
            workManager.getWorkInfoByIdLiveData(workRequest.id).observeForever { workInfo ->
                if (workInfo != null) {
                    when (workInfo.state) {
                        WorkInfo.State.RUNNING -> {
                            val progress = workInfo.progress.getFloat(UpdateDownloadWorker.PROGRESS, 0f)
                            val totalBytes = release.apkSize.let { if (it <= 0) 11534336L else it }
                            val downloadedBytes = (progress * totalBytes).toLong()

                            val elapsedSec = maxOf(1L, (System.currentTimeMillis() - startTime) / 1000L)
                            val speedBytesPerSec = downloadedBytes / elapsedSec
                            val speedKbps = speedBytesPerSec / 1024f
                            val remainingBytes = totalBytes - downloadedBytes
                            val etaSeconds = if (speedBytesPerSec > 0) (remainingBytes / speedBytesPerSec).toInt() else 0

                            _updateState.value = UpdateState.Downloading(
                                progress = progress,
                                downloadedBytes = downloadedBytes,
                                totalBytes = totalBytes,
                                speedKbps = speedKbps,
                                etaSeconds = etaSeconds
                            )
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            val filePath = workInfo.outputData.getString(UpdateDownloadWorker.KEY_FILE_PATH)
                                ?: workInfo.outputData.getString(UpdateDownloadWorker.KEY_APK_PATH)
                            if (filePath != null) {
                                val apkFile = File(filePath)
                                if (verifyApkSecurity(apkFile, release.sha256Checksum, release.versionCode)) {
                                    _updateState.value = UpdateState.ReadyToInstall(apkFile, release)
                                } else {
                                    _updateState.value = UpdateState.Failed("فشل التحقق من أمان وسلامة حزمة APK | APK verification failed.")
                                }
                            }
                        }
                        WorkInfo.State.FAILED, WorkInfo.State.CANCELLED -> {
                            _updateState.value = UpdateState.Failed("فشل التنزيل في الخلفية | Background download failed.")
                        }
                        else -> {}
                    }
                }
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
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                if (pInfo.longVersionCode.toInt() < targetVersionCode) {
                    return false
                }
            }
            return true
        } catch (e: Exception) {
            return false
        }
    }

    fun launchInstallation(context: Context, apkFile: File) {
        installUpdate(context, apkFile)
    }

    fun installUpdate(context: Context, apkFile: File) {
        try {
            val apkUri: Uri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                FileProvider.getUriForFile(
                    context,
                    "${context.packageName}.fileprovider",
                    apkFile
                )
            } else {
                Uri.fromFile(apkFile)
            }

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
