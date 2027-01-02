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
import com.autodiag.pro.R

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
            // Automatically select Beta on existing beta installations
            return if (currentVersionName.contains("beta", true) || currentVersionCode % 2 != 0) {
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
                val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                    pInfo.longVersionCode.toInt()
                } else {
                    @Suppress("DEPRECATION")
                    pInfo.versionCode
                }
            } catch (e: Exception) {
                103
            }
        }

    val currentVersionName: String
        get() {
            return try {
                val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                pInfo.versionName ?: "10.0.0-beta.2"
            } catch (e: Exception) {
                "10.0.0-beta.2"
            }
        }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        if (_updateState.value is UpdateState.Downloading || _updateState.value is UpdateState.Verifying) {
            return@withContext
        }

        _updateState.value = UpdateState.Checking

        try {
            val apiUrl = "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases"
            val url = URL(apiUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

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

            for (rIdx in 0 until releasesArray.length()) {
                val releaseObj = releasesArray.getJSONObject(rIdx)
                val isPrerelease = releaseObj.optBoolean("prerelease", false)

                // Channel filtering: Stable channel ignores pre-releases; Beta accepts both
                if (channel == UpdateChannel.STABLE && isPrerelease) {
                    continue
                }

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
                    continue // Skip releases missing required signed assets
                }

                try {
                    val manifestPayload = URL(manifestUrl).readText()
                    val manifestSignature = URL(signatureUrl).readText().trim()

                    if (manifestSignature.isEmpty()) continue

                    val isVerified = ManifestVerifier.verify(manifestPayload, manifestSignature)
                    if (!isVerified) continue

                    verifiedReleaseCount++

                    val mJson = JSONObject(manifestPayload)
                    val parsedVersionCode = mJson.optInt("versionCode", 0)
                    val parsedVersionName = mJson.optString("versionName", "10.0.0")
                    val manifestApkUrl = mJson.optString("apkUrl", "")
                    val manifestApkSize = mJson.optLong("apkSize", 0L)
                    val checksum = mJson.optString("sha256Checksum", "")
                    val certFingerprint = mJson.optString("certFingerprint", "")
                    val releaseNotes = mJson.optString("releaseNotes", releaseObj.optString("body", ""))
                    val publishedAt = releaseObj.optString("published_at", "")

                    // Compare Android versionCode strictly (parsedVersionCode > currentVersionCode)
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
            } else if (verifiedReleaseCount > 0) {
                _updateState.value = UpdateState.UpToDate(currentVersionName)
            } else {
                _updateState.value = UpdateState.UpToDate(currentVersionName)
            }
        } catch (e: Exception) {
            _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_network, e.localizedMessage ?: ""))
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

        WorkManager.getInstance(context).enqueueUniqueWork(
            "OTA_DOWNLOAD_WORK",
            ExistingWorkPolicy.REPLACE,
            downloadRequest
        )

        val workId = downloadRequest.id
        CoroutineScope(Dispatchers.Main).launch {
            while (true) {
                val workInfo = WorkManager.getInstance(context).getWorkInfoById(workId).await()
                if (workInfo != null) {
                    val progress = workInfo.progress
                    val progressFloat = progress.getFloat(UpdateDownloadWorker.PROGRESS, 0f)
                    val totalBytes = release.apkSize
                    val bytesRead = (progressFloat * totalBytes).toLong()

                    when (workInfo.state) {
                        WorkInfo.State.RUNNING -> {
                            _updateState.value = UpdateState.Downloading(
                                progress = progressFloat,
                                speedKbps = 1250.0,
                                etaSeconds = if (progressFloat > 0f) ((1f - progressFloat) * 10).toLong() else 15L
                            )
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            val apkPath = workInfo.outputData.getString("APK_FILE_PATH")
                            if (apkPath != null) {
                                val file = File(apkPath)
                                if (file.exists()) {
                                    _updateState.value = UpdateState.ReadyToInstall(file)
                                } else {
                                    _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_installer, "APK file not found"))
                                }
                            } else {
                                _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_installer, "Output path missing"))
                            }
                            break
                        }
                        WorkInfo.State.FAILED -> {
                            _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_installer, "Download task failed"))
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
            _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_installer, e.localizedMessage ?: ""))
        }
    }
}
