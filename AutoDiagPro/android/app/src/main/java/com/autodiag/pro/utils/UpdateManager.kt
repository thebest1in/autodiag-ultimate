package com.autodiag.pro.utils

import android.content.Context
import android.content.Intent
import android.content.pm.PackageInfo
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL
import com.autodiag.pro.BuildConfig

enum class UpdateChannel {
    STABLE,
    BETA
}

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
    data class Downloading(val progress: Float, val speedKbps: Double, val etaSeconds: Long) : UpdateState()
    data class ReadyToInstall(val apkFile: File) : UpdateState()
    data class Failed(val reason: String) : UpdateState()
}

class UpdateManager(private val context: Context) {
    private val _updateState = MutableStateFlow<UpdateState>(UpdateState.Idle)
    val updateState: StateFlow<UpdateState> = _updateState

    var updateChannel: UpdateChannel
        get() {
            val prefs = context.getSharedPreferences("autodiag_prefs", Context.MODE_PRIVATE)
            val saved = prefs.getString("update_channel", null)
            if (saved != null) {
                return try { UpdateChannel.valueOf(saved) } catch (_: Exception) { UpdateChannel.BETA }
            }
            return if (currentVersionName.contains("beta", true)) {
                UpdateChannel.BETA
            } else {
                UpdateChannel.STABLE
            }
        }
        set(channel) {
            val prefs = context.getSharedPreferences("autodiag_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("update_channel", channel.name).apply()
        }

    val currentVersionCode: Int
        get() {
            return try {
                BuildConfig.VERSION_CODE
            } catch (e: Exception) {
                try {
                    val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                        pInfo.longVersionCode.toInt()
                    } else {
                        @Suppress("DEPRECATION")
                        pInfo.versionCode
                    }
                } catch (_: Exception) {
                    0
                }
            }
        }

    val currentVersionName: String
        get() {
            return try {
                BuildConfig.VERSION_NAME
            } catch (e: Exception) {
                try {
                    val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                    pInfo.versionName ?: "Unknown"
                } catch (_: Exception) {
                    "Unknown"
                }
            }
        }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        if (_updateState.value is UpdateState.Downloading || _updateState.value is UpdateState.Verifying) {
            return@withContext
        }

        if (currentVersionCode <= 0) {
            _updateState.value = UpdateState.Failed("Metadata error: Unable to determine current package version code.")
            return@withContext
        }

        _updateState.value = UpdateState.Checking

        try {
            val apiUrl = "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases"
            val url = URL(apiUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
            connection.connectTimeout = 8000
            connection.readTimeout = 8000

            val responseCode = connection.responseCode
            if (responseCode != 200) {
                _updateState.value = UpdateState.Failed("Network error: HTTP $responseCode")
                return@withContext
            }

            val responseJson = connection.inputStream.bufferedReader().use { it.readText() }
            val releasesArray = JSONArray(responseJson)

            if (releasesArray.length() == 0) {
                _updateState.value = UpdateState.UpToDate(currentVersionName)
                return@withContext
            }

            val channel = updateChannel
            var latestEligibleRelease: ReleaseInfo? = null
            var verifiedReleaseCount = 0
            var totalReleasesEvaluated = 0

            val checksumRegex = Regex("^[a-fA-F0-9]{64}$")

            for (rIdx in 0 until releasesArray.length()) {
                val releaseObj = releasesArray.getJSONObject(rIdx)
                val isPrerelease = releaseObj.optBoolean("prerelease", false)

                if (channel == UpdateChannel.STABLE && isPrerelease) {
                    continue
                }

                totalReleasesEvaluated++
                val assets = releaseObj.optJSONArray("assets") ?: continue
                var apkUrl = ""
                var manifestUrl = ""
                var signatureUrl = ""
                var apkSize = 0L

                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "").trim()
                    when (name) {
                        "app-release.apk" -> {
                            apkUrl = asset.optString("browser_download_url", "")
                            apkSize = asset.optLong("size", 0L)
                        }
                        "update_manifest.json" -> {
                            manifestUrl = asset.optString("browser_download_url", "")
                        }
                        "update_manifest.sig" -> {
                            signatureUrl = asset.optString("browser_download_url", "")
                        }
                    }
                }

                if (apkUrl.isEmpty() || manifestUrl.isEmpty() || signatureUrl.isEmpty()) {
                    continue
                }

                try {
                    val manifestConn = URL(manifestUrl).openConnection() as HttpURLConnection
                    manifestConn.connectTimeout = 5000
                    manifestConn.readTimeout = 5000
                    val manifestPayload = manifestConn.inputStream.bufferedReader().use { it.readText() }

                    val sigConn = URL(signatureUrl).openConnection() as HttpURLConnection
                    sigConn.connectTimeout = 5000
                    sigConn.readTimeout = 5000
                    val manifestSignature = sigConn.inputStream.bufferedReader().use { it.readText().trim() }

                    if (manifestSignature.isEmpty()) continue

                    // 1. Verify cryptographic signature first
                    val isVerified = ManifestVerifier.verify(manifestPayload, manifestSignature)
                    if (!isVerified) continue

                    // 2. Only after cryptographic verification succeeds, parse and validate metadata
                    val mJson = JSONObject(manifestPayload)
                    
                    // Require exact package identity
                    val packageName = mJson.optString("packageName", "")
                    if (packageName != "com.autodiag.pro") {
                        continue
                    }

                    // Validate SHA-256 using full 64-character hexadecimal pattern
                    val checksum = mJson.optString("sha256Checksum", "")
                    if (!checksumRegex.matches(checksum)) {
                        continue
                    }

                    val parsedVersionCode = mJson.optInt("versionCode", -1)
                    val parsedVersionName = mJson.optString("versionName", "")
                    if (parsedVersionCode <= 0 || parsedVersionName.isEmpty()) {
                        continue
                    }

                    verifiedReleaseCount++

                    val manifestApkUrl = mJson.optString("apkUrl", "")
                    val manifestApkSize = mJson.optLong("apkSize", 0L)
                    val certFingerprint = mJson.optString("certFingerprint", "")
                    val releaseNotes = mJson.optString("releaseNotes", releaseObj.optString("body", ""))
                    val publishedAt = releaseObj.optString("published_at", "")

                    if (parsedVersionCode > currentVersionCode) {
                        val candidate = ReleaseInfo(
                            versionName = parsedVersionName,
                            versionCode = parsedVersionCode,
                            releaseNotes = releaseNotes,
                            apkUrl = if (manifestApkUrl.isNotEmpty()) manifestApkUrl else apkUrl,
                            apkSize = if (manifestApkSize > 0) manifestApkSize else apkSize,
                            publishedAt = publishedAt,
                            sha256Checksum = checksum,
                            signatureCertFingerprint = certFingerprint,
                            manifestSignature = manifestSignature
                        )
                        if (latestEligibleRelease == null || parsedVersionCode > latestEligibleRelease.versionCode) {
                            latestEligibleRelease = candidate
                        }
                    }
                } catch (_: Exception) {
                    continue
                }
            }

            if (latestEligibleRelease != null) {
                _updateState.value = UpdateState.UpdateAvailable(latestEligibleRelease)
            } else if (totalReleasesEvaluated > 0 && verifiedReleaseCount == 0) {
                _updateState.value = UpdateState.Failed("Security error: 0 of $totalReleasesEvaluated release manifests passed cryptographic signature verification.")
            } else {
                _updateState.value = UpdateState.UpToDate(currentVersionName)
            }
        } catch (e: Exception) {
            _updateState.value = UpdateState.Failed("Update error: ${e.localizedMessage ?: "Unknown network exception"}")
        }
    }

    fun startDownload(release: ReleaseInfo) {
        val constraints = Constraints.Builder()
            .setRequiredNetworkType(NetworkType.CONNECTED)
            .build()

        val data = Data.Builder()
            .putString("APK_URL", release.apkUrl)
            .putString("SHA256", release.sha256Checksum)
            .putString("CERT_FINGERPRINT", release.signatureCertFingerprint)
            .build()

        val downloadRequest = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
            .setConstraints(constraints)
            .setInputData(data)
            .addTag("OTA_DOWNLOAD")
            .build()

        val workId = downloadRequest.id
        WorkManager.getInstance(context).enqueueUniqueWork(
            "OTA_DOWNLOAD_WORK",
            ExistingWorkPolicy.REPLACE,
            downloadRequest
        )

        // Use monotonic timing for download speed and ETA calculations
        val startTimeNano = System.nanoTime()
        CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                val workInfo = withContext(Dispatchers.IO) {
                    WorkManager.getInstance(context).getWorkInfoById(workId).get()
                }
                if (workInfo != null) {
                    val progress = workInfo.progress
                    val progressFloat = progress.getFloat(UpdateDownloadWorker.PROGRESS, 0f)
                    val totalBytes = release.apkSize
                    val bytesRead = (progressFloat * totalBytes).toLong()

                    val elapsedSec = (System.nanoTime() - startTimeNano) / 1_000_000_000.0
                    val speedKbps = if (elapsedSec > 0.5 && bytesRead > 0) (bytesRead / 1024.0) / elapsedSec else 0.0
                    val remainingBytes = totalBytes - bytesRead
                    val etaSeconds = if (speedKbps > 0.0) (remainingBytes / 1024.0 / speedKbps).toLong() else 0L

                    when (workInfo.state) {
                        WorkInfo.State.RUNNING -> {
                            _updateState.value = UpdateState.Downloading(
                                progress = progressFloat,
                                speedKbps = speedKbps,
                                etaSeconds = etaSeconds
                            )
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            val apkPath = workInfo.outputData.getString("APK_FILE_PATH")
                            if (apkPath != null) {
                                val file = File(apkPath)
                                if (file.exists()) {
                                    _updateState.value = UpdateState.ReadyToInstall(file)
                                } else {
                                    _updateState.value = UpdateState.Failed("APK file not found after download.")
                                }
                            } else {
                                _updateState.value = UpdateState.Failed("Output APK path missing.")
                            }
                            break
                        }
                        WorkInfo.State.FAILED -> {
                            _updateState.value = UpdateState.Failed("Download task failed.")
                            break
                        }
                        WorkInfo.State.CANCELLED -> {
                            _updateState.value = UpdateState.Idle
                            break
                        }
                        else -> {}
                    }
                }
                delay(500)
            }
        }
    }

    fun installApk(context: Context, apkFile: File) {
        try {
            val apkUri = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.N) {
                FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", apkFile)
            } else {
                Uri.fromFile(apkFile)
            }

            val intent = Intent(Intent.ACTION_VIEW).apply {
                setDataAndType(apkUri, "application/vnd.android.package-archive")
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_GRANT_READ_URI_PERMISSION
            }
            context.startActivity(intent)
        } catch (e: Exception) {
            _updateState.value = UpdateState.Failed("Installer error: ${e.localizedMessage ?: "Unknown"}")
        }
    }
}
