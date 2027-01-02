package com.autodiag.pro.utils

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build
import androidx.core.content.FileProvider
import androidx.work.*
import kotlinx.coroutines.*
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.json.JSONArray
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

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

open class UpdateManager(private val context: Context) {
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
        set(value) {
            val prefs = context.getSharedPreferences("autodiag_prefs", Context.MODE_PRIVATE)
            prefs.edit().putString("update_channel", value.name).apply()
        }

    open val currentVersionName: String
        get() {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            return pInfo.versionName ?: throw IllegalStateException("Package version name is null")
        }

    open val currentVersionCode: Int
        get() {
            val pInfo = context.packageManager.getPackageInfo(context.packageName, 0)
            return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                pInfo.longVersionCode.toInt()
            } else {
                @Suppress("DEPRECATION")
                pInfo.versionCode
            }
        }

    open fun openSecureHttpsConnection(urlStr: String): HttpURLConnection {
        var currentUrl = urlStr
        var redirects = 0
        while (true) {
            if (!currentUrl.lowercase().startsWith("https://") || !ManifestVerifier.isAuthorizedHost(currentUrl)) {
                throw SecurityException("Insecure or unauthorized URL destination: $currentUrl")
            }
            val url = URL(currentUrl)
            val conn = url.openConnection() as HttpURLConnection
            conn.instanceFollowRedirects = false
            conn.connectTimeout = 8000
            conn.readTimeout = 8000
            val status = conn.responseCode
            if (status == HttpURLConnection.HTTP_MOVED_TEMP || status == HttpURLConnection.HTTP_MOVED_PERM || status == HttpURLConnection.HTTP_SEE_OTHER) {
                val redirectUrl = conn.getHeaderField("Location")
                if (redirectUrl != null) {
                    redirects++
                    if (redirects > 5) throw SecurityException("Too many redirects")
                    if (!redirectUrl.lowercase().startsWith("https://") || !ManifestVerifier.isAuthorizedHost(redirectUrl)) {
                        throw SecurityException("Insecure or unauthorized redirect destination: $redirectUrl")
                    }
                    currentUrl = redirectUrl
                    conn.disconnect()
                    continue
                }
            }
            return conn
        }
    }

    suspend fun checkForUpdates() = withContext(Dispatchers.IO) {
        if (_updateState.value is UpdateState.Downloading || _updateState.value is UpdateState.Verifying) {
            return@withContext
        }

        val curCode = try { currentVersionCode } catch (e: Exception) {
            _updateState.value = UpdateState.Failed("Metadata error: ${e.localizedMessage}")
            return@withContext
        }

        if (curCode <= 0) {
            _updateState.value = UpdateState.Failed("Metadata error: Invalid current package version code.")
            return@withContext
        }

        _updateState.value = UpdateState.Checking

        try {
            val apiUrl = "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases"
            val connection = openSecureHttpsConnection(apiUrl)
            val responseCode = connection.responseCode
            if (responseCode != 200) {
                _updateState.value = UpdateState.Failed("Network error: HTTP $responseCode")
                return@withContext
            }

            val responseJson = connection.inputStream.bufferedReader().use { it.readText() }
            val releasesArray = JSONArray(responseJson)

            if (releasesArray.length() == 0) {
                _updateState.value = UpdateState.Failed("No releases available")
                return@withContext
            }

            val channel = updateChannel
            val candidateReleases = mutableListOf<ReleaseInfo>()
            var verifiedReleaseCount = 0
            var totalReleasesEvaluated = 0

            for (rIdx in 0 until releasesArray.length()) {
                val releaseObj = releasesArray.getJSONObject(rIdx)
                val isPrerelease = releaseObj.optBoolean("prerelease", false)

                if (channel == UpdateChannel.STABLE && isPrerelease) {
                    continue
                }

                totalReleasesEvaluated++
                val assets = releaseObj.optJSONArray("assets") ?: continue
                var fallbackApkUrl = ""
                var manifestUrl = ""
                var signatureUrl = ""
                var fallbackApkSize = 0L

                for (i in 0 until assets.length()) {
                    val asset = assets.getJSONObject(i)
                    val name = asset.optString("name", "").trim()
                    when (name) {
                        "app-release.apk" -> {
                            fallbackApkUrl = asset.optString("browser_download_url", "")
                            fallbackApkSize = asset.optLong("size", 0L)
                        }
                        "update_manifest.json" -> {
                            manifestUrl = asset.optString("browser_download_url", "")
                        }
                        "update_manifest.sig" -> {
                            signatureUrl = asset.optString("browser_download_url", "")
                        }
                    }
                }

                if (manifestUrl.isEmpty() || signatureUrl.isEmpty()) {
                    continue
                }

                try {
                    val manifestConn = openSecureHttpsConnection(manifestUrl)
                    val manifestPayload = manifestConn.inputStream.bufferedReader().use { it.readText() }

                    val sigConn = openSecureHttpsConnection(signatureUrl)
                    val manifestSignature = sigConn.inputStream.bufferedReader().use { it.readText().trim() }

                    if (manifestSignature.isEmpty()) continue

                    val validation = ManifestVerifier.validateManifest(
                        payload = manifestPayload,
                        signatureBase64 = manifestSignature,
                        expectedPackageName = "com.autodiag.pro",
                        channel = channel
                    )

                    if (!validation.isValid || validation.releaseInfo == null) {
                        continue
                    }

                    verifiedReleaseCount++
                    val releaseInfo = validation.releaseInfo

                    val resolvedApkUrl = if (releaseInfo.apkUrl.isNotEmpty()) releaseInfo.apkUrl else fallbackApkUrl
                    val resolvedApkSize = if (releaseInfo.apkSize > 0) releaseInfo.apkSize else fallbackApkSize

                    if (releaseInfo.versionCode > curCode) {
                        val candidate = releaseInfo.copy(
                            apkUrl = resolvedApkUrl,
                            apkSize = resolvedApkSize,
                            releaseNotes = releaseInfo.releaseNotes.ifEmpty { releaseObj.optString("body", "") },
                            publishedAt = releaseObj.optString("published_at", "")
                        )
                        candidateReleases.add(candidate)
                    }
                } catch (_: Exception) {
                    continue
                }
            }

            val latestEligibleRelease = candidateReleases.maxByOrNull { it.versionCode }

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

    private var downloadJob: Job? = null

    fun startDownload(release: ReleaseInfo) {
        downloadJob?.cancel()
        val startTimeNano = System.nanoTime()
        downloadJob = CoroutineScope(Dispatchers.Main).launch {
            val workManager = WorkManager.getInstance(context)
            val constraints = Constraints.Builder()
                .setRequiredNetworkType(NetworkType.CONNECTED)
                .build()

            val data = Data.Builder()
                .putString(UpdateDownloadWorker.KEY_APK_URL, release.apkUrl)
                .putString(UpdateDownloadWorker.KEY_VERSION_NAME, release.versionName)
                .putInt(UpdateDownloadWorker.KEY_VERSION_CODE, release.versionCode)
                .putString(UpdateDownloadWorker.KEY_CHECKSUM, release.sha256Checksum)
                .putString(UpdateDownloadWorker.KEY_SIGNATURE, release.manifestSignature)
                .putLong(UpdateDownloadWorker.KEY_EXPECTED_SIZE, release.apkSize)
                .putString(UpdateDownloadWorker.KEY_CERT_FINGERPRINT, release.signatureCertFingerprint)
                .putString(UpdateDownloadWorker.KEY_PACKAGE_NAME, "com.autodiag.pro")
                .putInt(UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE, currentVersionCode)
                .build()

            val downloadRequest = OneTimeWorkRequestBuilder<UpdateDownloadWorker>()
                .setConstraints(constraints)
                .setInputData(data)
                .addTag("OTA_DOWNLOAD")
                .build()

            val workId = withContext(Dispatchers.IO) {
                try {
                    val operation = workManager.enqueueUniqueWork(
                        "OTA_DOWNLOAD_WORK",
                        ExistingWorkPolicy.KEEP,
                        downloadRequest
                    )
                    operation.result.get()

                    val workInfos = workManager.getWorkInfosForUniqueWork("OTA_DOWNLOAD_WORK").get()
                    val activeWorkInfo = workInfos.firstOrNull {
                        it.state == WorkInfo.State.ENQUEUED || it.state == WorkInfo.State.RUNNING || it.state == WorkInfo.State.BLOCKED
                    }
                    activeWorkInfo?.id ?: downloadRequest.id
                } catch (_: Exception) {
                    downloadRequest.id
                }
            }

            while (isActive) {
                val workInfo = withContext(Dispatchers.IO) {
                    try {
                        workManager.getWorkInfoById(workId).get()
                    } catch (_: Exception) { null }
                }
                if (workInfo != null) {
                    val progress = workInfo.progress
                    val progressFloat = progress.getFloat(UpdateDownloadWorker.KEY_PROGRESS, 0f).coerceIn(0f, 1f)
                    val totalBytes = release.apkSize
                    val downloadedBytes = progress.getLong(UpdateDownloadWorker.KEY_DOWNLOADED_BYTES, -1L)
                    val workerSpeed = progress.getDouble(UpdateDownloadWorker.KEY_SPEED_KBPS, -1.0)
                    val workerEta = progress.getLong(UpdateDownloadWorker.KEY_ETA_SECONDS, -1L)

                    val bytesRead = if (downloadedBytes >= 0) downloadedBytes else (progressFloat * totalBytes).toLong()
                    val speedKbps = if (workerSpeed >= 0.0) workerSpeed else {
                        val elapsedSec = (System.nanoTime() - startTimeNano) / 1_000_000_000.0
                        if (elapsedSec > 0.5 && bytesRead > 0) (bytesRead / 1024.0) / elapsedSec else 0.0
                    }
                    val remainingBytes = totalBytes - bytesRead
                    val etaSeconds = if (workerEta >= 0L) workerEta else {
                        if (speedKbps > 0.0) (remainingBytes / 1024.0 / speedKbps).toLong() else 0L
                    }

                    when (workInfo.state) {
                        WorkInfo.State.RUNNING, WorkInfo.State.ENQUEUED -> {
                            _updateState.value = UpdateState.Downloading(
                                progress = progressFloat,
                                speedKbps = speedKbps,
                                etaSeconds = etaSeconds
                            )
                        }
                        WorkInfo.State.SUCCEEDED -> {
                            val apkPath = workInfo.outputData.getString(UpdateDownloadWorker.KEY_APK_FILE_PATH)
                                ?: workInfo.outputData.getString(UpdateDownloadWorker.KEY_APK_PATH)
                                ?: workInfo.outputData.getString(UpdateDownloadWorker.KEY_FILE_PATH)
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

    fun cancelDownload() {
        downloadJob?.cancel()
        WorkManager.getInstance(context).cancelUniqueWork("OTA_DOWNLOAD_WORK")
        _updateState.value = UpdateState.Idle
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
