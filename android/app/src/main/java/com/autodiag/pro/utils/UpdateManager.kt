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
                88
            }
        }

    val currentVersionName: String
        get() {
            return try {
                val pInfo: PackageInfo = context.packageManager.getPackageInfo(context.packageName, 0)
                pInfo.versionName ?: "8.5.3"
            } catch (e: Exception) {
                "8.5.3"
            }
        }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        if (_updateState.value is UpdateState.Downloading || _updateState.value is UpdateState.Verifying) {
            return@withContext
        }

        _updateState.value = UpdateState.Checking

        try {
            // Requirement 1: Release discovery using /releases with beta/pre-release support
            val apiUrl = "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases"
            val url = URL(apiUrl)
            val connection = url.openConnection() as HttpURLConnection
            connection.requestMethod = "GET"
            connection.setRequestProperty("Accept", "application/vnd.github.v3+json")
            connection.connectTimeout = 10000
            connection.readTimeout = 10000

            val responseCode = connection.responseCode
            if (responseCode == 200) {
                val responseJson = connection.inputStream.bufferedReader().use { it.readText() }
                val releasesArray = JSONArray(responseJson)

                if (releasesArray.length() == 0) {
                    _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_not_found))
                    return@withContext
                }

                var bestReleaseInfo: ReleaseInfo? = null
                var highestVersionCode = currentVersionCode
                var verifiedReleaseCount = 0

                // Iterate through releases (stable & pre-releases / beta channel)
                for (rIdx in 0 until releasesArray.length()) {
                    val releaseObj = releasesArray.getJSONObject(rIdx)
                    val body = releaseObj.optString("body", "")
                    val publishedAt = releaseObj.optString("published_at", "")
                    val assets = releaseObj.optJSONArray("assets") ?: JSONArray()

                    var apkUrl = ""
                    var apkSize = 0L
                    var manifestUrl = ""
                    var signatureUrl = ""

                    // Requirement 2: Exact asset matching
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

                    _updateState.value = UpdateState.Verifying
                    try {
                        // Requirement 3: Download raw manifest bytes and detached signature separately
                        val manifestPayload = URL(manifestUrl).readText()
                        val manifestSignature = URL(signatureUrl).readText().trim()

                        if (manifestSignature.isEmpty()) {
                            continue
                        }

                        // Verify detached RSA SHA-256 signature using existing pinned public key BEFORE trusting any manifest fields
                        val isVerified = ManifestVerifier.verify(manifestPayload, manifestSignature)
                        if (!isVerified) {
                            continue // Reject unverified / tampered manifests
                        }

                        verifiedReleaseCount++

                        val mJson = JSONObject(manifestPayload)
                        val parsedVersionCode = mJson.optInt("versionCode", 0)
                        val parsedVersionName = mJson.optString("versionName", "8.5.3")
                        val checksum = mJson.optString("sha256Checksum", "")
                        val certFingerprint = mJson.optString("certFingerprint", "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03")
                        val manifestApkUrl = mJson.optString("apkUrl", apkUrl)
                        val manifestApkSize = mJson.optLong("apkSize", apkSize)

                        if (parsedVersionCode > highestVersionCode) {
                            highestVersionCode = parsedVersionCode
                            bestReleaseInfo = ReleaseInfo(
                                versionName = parsedVersionName,
                                versionCode = parsedVersionCode,
                                releaseNotes = body,
                                apkUrl = if (manifestApkUrl.isNotEmpty()) manifestApkUrl else apkUrl,
                                apkSize = if (manifestApkSize > 0) manifestApkSize else apkSize,
                                publishedAt = publishedAt,
                                sha256Checksum = checksum,
                                signatureCertFingerprint = certFingerprint,
                                manifestSignature = manifestSignature
                            )
                        }
                    } catch (_: Exception) {
                        continue
                    }
                }

                if (bestReleaseInfo != null && bestReleaseInfo.versionCode > currentVersionCode) {
                    _updateState.value = UpdateState.UpdateAvailable(bestReleaseInfo)
                } else if (verifiedReleaseCount > 0) {
                    // Requirement 1: Only report UpToDate if at least one authenticated manifest has been successfully verified
                    _updateState.value = UpdateState.UpToDate(currentVersionName)
                } else {
                    // Prevent false UpToDate when no authenticated manifest has been successfully verified
                    _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_unsigned))
                }
            } else {
                _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_not_found))
            }
        } catch (e: Exception) {
            _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_network, e.localizedMessage ?: ""))
        }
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
                    UpdateDownloadWorker.KEY_SIGNATURE to release.manifestSignature,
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
                    val progress = workInfo.progress
                    val progressFloat = progress.getFloat(UpdateDownloadWorker.PROGRESS, 0f)
                    val totalBytes = release.apkSize
                    val bytesRead = (progressFloat * totalBytes).toLong()

                    when (workInfo.state) {
                        WorkInfo.State.RUNNING -> {
                            val elapsedSec = maxOf(1L, (System.currentTimeMillis() - startTime) / 1000L)
                            val speedBps = bytesRead / elapsedSec
                            val speedKbps = speedBps / 1024.0
                            val remainingBytes = totalBytes - bytesRead
                            val eta = if (speedBps > 0) remainingBytes / speedBps else 0L
                            _updateState.value = UpdateState.Downloading(progressFloat, speedKbps, eta)
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            val filePath = workInfo.outputData.getString(UpdateDownloadWorker.KEY_FILE_PATH)
                            if (filePath != null) {
                                val file = File(filePath)
                                if (file.exists()) {
                                    _updateState.value = UpdateState.ReadyToInstall(file)
                                } else {
                                    _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_apk_verify))
                                }
                            } else {
                                _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_apk_verify))
                            }
                        }
                        WorkInfo.State.FAILED -> {
                            _updateState.value = UpdateState.Failed(context.getString(R.string.update_error_download))
                        }
                        else -> {}
                    }
                }
            }
        }
    }

    fun installUpdate(context: Context, apkFile: File) {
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
