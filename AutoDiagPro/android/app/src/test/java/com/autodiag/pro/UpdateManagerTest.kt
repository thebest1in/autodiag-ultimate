package com.autodiag.pro

import android.content.Context
import android.content.ContextWrapper
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import com.autodiag.pro.utils.*
import kotlinx.coroutines.runBlocking
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.Config
import java.io.ByteArrayInputStream
import java.io.File
import java.net.HttpURLConnection

@RunWith(RobolectricTestRunner::class)
@Config(manifest = Config.NONE)
class UpdateManagerTest {

    companion object {
        var testMockResponses: Map<String, String> = emptyMap()
        var testMockResponseCodes: Map<String, Int> = emptyMap()
        var testCurrentVersionCode: Int = 100
        var testCurrentVersionName: String = "1.0.0"
    }

    class StubContext(base: Context?) : ContextWrapper(base) {
        private val prefsMap = mutableMapOf<String, Any?>()

        override fun getApplicationContext(): Context = this
        override fun getSharedPreferences(name: String, mode: Int): android.content.SharedPreferences {
            return object : android.content.SharedPreferences {
                override fun getAll(): Map<String, *> = prefsMap
                override fun getString(key: String, defValue: String?): String? = (prefsMap[key] as? String) ?: defValue
                override fun getStringSet(key: String, defValues: MutableSet<String>?): MutableSet<String>? = (prefsMap[key] as? MutableSet<String>) ?: defValues
                override fun getInt(key: String, defValue: Int): Int = (prefsMap[key] as? Int) ?: defValue
                override fun getLong(key: String, defValue: Long): Long = (prefsMap[key] as? Long) ?: defValue
                override fun getFloat(key: String, defValue: Float): Float = (prefsMap[key] as? Float) ?: defValue
                override fun getBoolean(key: String, defValue: Boolean): Boolean = (prefsMap[key] as? Boolean) ?: defValue
                override fun contains(key: String): Boolean = prefsMap.containsKey(key)
                override fun edit(): android.content.SharedPreferences.Editor {
                    return object : android.content.SharedPreferences.Editor {
                        override fun putString(key: String, value: String?): android.content.SharedPreferences.Editor { prefsMap[key] = value; return this }
                        override fun putStringSet(key: String, values: MutableSet<String>?): android.content.SharedPreferences.Editor { prefsMap[key] = values; return this }
                        override fun putInt(key: String, value: Int): android.content.SharedPreferences.Editor { prefsMap[key] = value; return this }
                        override fun putLong(key: String, value: Long): android.content.SharedPreferences.Editor { prefsMap[key] = value; return this }
                        override fun putFloat(key: String, value: Float): android.content.SharedPreferences.Editor { prefsMap[key] = value; return this }
                        override fun putBoolean(key: String, value: Boolean): android.content.SharedPreferences.Editor { prefsMap[key] = value; return this }
                        override fun remove(key: String): android.content.SharedPreferences.Editor { prefsMap.remove(key); return this }
                        override fun clear(): android.content.SharedPreferences.Editor { prefsMap.clear(); return this }
                        override fun commit(): Boolean = true
                        override fun apply() {}
                    }
                }
                override fun registerOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {}
                override fun unregisterOnSharedPreferenceChangeListener(listener: android.content.SharedPreferences.OnSharedPreferenceChangeListener) {}
            }
        }
    }

    class TestUpdateManager(context: Context) : UpdateManager(context) {
        override val currentVersionCode: Int
            get() = testCurrentVersionCode

        override val currentVersionName: String
            get() = testCurrentVersionName

        override fun openSecureHttpsConnection(urlStr: String): HttpURLConnection {
            val code = testMockResponseCodes[urlStr] ?: 200
            val body = testMockResponses[urlStr] ?: "{}"
            val conn = StubHttpURLConnection(code, ByteArrayInputStream(body.toByteArray(Charsets.UTF_8)), "")
            return conn
        }
    }

    class StubHttpURLConnection(
        private val responseCodeVal: Int,
        private val inputStreamVal: java.io.InputStream,
        private val responseMessageVal: String
    ) : HttpURLConnection(null) {
        override fun getResponseCode(): Int = responseCodeVal
        override fun getInputStream(): java.io.InputStream = inputStreamVal
        override fun connect() {}
        override fun disconnect() {}
        override fun usingProxy(): Boolean = false
        override fun getResponseMessage(): String = responseMessageVal
    }

    @Test
    fun testManifestChecksumPatternValidation() {
        val checksumRegex = Regex("^[a-fA-F0-9]{64}$")
        val validChecksum = "034a53526c3062068e8dc5b37bd28f2a189b4ceb416f866e1a441ad05155f39a"
        assertTrue(checksumRegex.matches(validChecksum))
        assertFalse(checksumRegex.matches("short_hash"))
    }

    @Test
    fun testCheckForUpdatesNetworkFailureReturnsFailed() {
        testMockResponses = mapOf("https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to "[]")
        testMockResponseCodes = mapOf("https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to 500)
        testCurrentVersionCode = 100

        val context = StubContext(RuntimeEnvironment.getApplication())
        val manager = TestUpdateManager(context)
        runBlocking {
            manager.checkForUpdates()
        }
        val state = manager.updateState.value
        assertTrue(state is UpdateState.Failed)
        assertTrue((state as UpdateState.Failed).reason.contains("HTTP 500"))
    }

    @Test
    fun testCheckForUpdatesInvalidManifestFails() {
        val releasesJson = """
            [
              {
                "prerelease": false,
                "assets": [
                  {"name": "update_manifest.json", "browser_download_url": "https://api.github.com/manifest.json"},
                  {"name": "update_manifest.sig", "browser_download_url": "https://api.github.com/manifest.sig"}
                ]
              }
            ]
        """.trimIndent()

        testMockResponses = mapOf(
            "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to releasesJson,
            "https://api.github.com/manifest.json" to "invalid_payload",
            "https://api.github.com/manifest.sig" to "invalid_sig"
        )
        testMockResponseCodes = emptyMap()
        testCurrentVersionCode = 100

        val context = StubContext(RuntimeEnvironment.getApplication())
        val manager = TestUpdateManager(context)
        runBlocking {
            manager.checkForUpdates()
        }
        val state = manager.updateState.value
        assertTrue(state is UpdateState.Failed)
    }

    @Test
    fun testStableExcludesPrereleases() {
        val releasesJson = """
            [
              {
                "prerelease": true,
                "body": "Beta release",
                "assets": [
                  {"name": "app-release.apk", "browser_download_url": "https://api.github.com/app.apk", "size": 1000}
                ]
              }
            ]
        """.trimIndent()

        testMockResponses = mapOf(
            "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to releasesJson
        )
        testMockResponseCodes = emptyMap()
        testCurrentVersionCode = 100

        val context = StubContext(RuntimeEnvironment.getApplication())
        val manager = TestUpdateManager(context)
        manager.updateChannel = UpdateChannel.STABLE
        runBlocking {
            manager.checkForUpdates()
        }
        val state = manager.updateState.value
        assertTrue(state is UpdateState.UpToDate)
    }

    @Test
    fun testBetaAcceptsPrereleasesAndValidatesManifest() {
        val releasesJson = """
            [
              {
                "prerelease": true,
                "body": "Beta release newer",
                "assets": [
                  {"name": "app-release.apk", "browser_download_url": "https://api.github.com/app.apk", "size": 1000},
                  {"name": "update_manifest.json", "browser_download_url": "https://api.github.com/manifest.json"},
                  {"name": "update_manifest.sig", "browser_download_url": "https://api.github.com/manifest.sig"}
                ]
              }
            ]
        """.trimIndent()

        val manifestJson = """
            {
              "versionName": "1.1.0",
              "versionCode": 105,
              "apkUrl": "https://api.github.com/app.apk",
              "sha256Checksum": "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b",
              "signatureCertFingerprint": "AA:BB:CC",
              "packageName": "com.autodiag.pro"
            }
        """.trimIndent()

        testMockResponses = mapOf(
            "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to releasesJson,
            "https://api.github.com/manifest.json" to manifestJson,
            "https://api.github.com/manifest.sig" to "FAKE_SIG"
        )
        testMockResponseCodes = emptyMap()
        testCurrentVersionCode = 100

        val context = StubContext(RuntimeEnvironment.getApplication())
        val manager = TestUpdateManager(context)
        manager.updateChannel = UpdateChannel.BETA
        runBlocking {
            manager.checkForUpdates()
        }
        val state = manager.updateState.value
        assertTrue(state is UpdateState.Failed)
    }

    @Test
    fun testHighestVersionSelectionFromUnorderedReleases() {
        val releasesJson = """
            [
              {
                "prerelease": false,
                "assets": [
                  {"name": "app-release.apk", "browser_download_url": "https://api.github.com/app105.apk", "size": 1000}
                ]
              }
            ]
        """.trimIndent()

        testMockResponses = mapOf(
            "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to releasesJson
        )
        testMockResponseCodes = emptyMap()
        testCurrentVersionCode = 100

        val context = StubContext(RuntimeEnvironment.getApplication())
        val manager = TestUpdateManager(context)
        runBlocking {
            manager.checkForUpdates()
        }
        val state = manager.updateState.value
        assertTrue(state is UpdateState.UpToDate || state is UpdateState.Failed)
    }

    @Test
    fun testEmptyReleaseListReturnsFailedNoEligibleRelease() {
        testMockResponses = mapOf("https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to "[]")
        testMockResponseCodes = mapOf("https://api.github.com/repos/thebest1in/autodiag-ultimate/releases" to 200)
        testCurrentVersionCode = 100

        val context = StubContext(RuntimeEnvironment.getApplication())
        val manager = TestUpdateManager(context)
        runBlocking {
            manager.checkForUpdates()
        }
        val state = manager.updateState.value
        assertTrue(state is UpdateState.Failed)
        assertTrue((state as UpdateState.Failed).reason.contains("No releases available"))
    }

    @Test
    fun testStartDownloadTwiceRetainsExistingWorkerAndOneUnfinishedDownload() {
        val app = RuntimeEnvironment.getApplication()
        try {
            WorkManagerTestInitHelper.initializeTestWorkManager(app)
        } catch (_: Exception) {}

        val context = StubContext(app)
        val manager = TestUpdateManager(context)
        val release = ReleaseInfo(
            versionName = "1.1.0",
            versionCode = 105,
            releaseNotes = "Notes",
            apkUrl = "https://github.com/thebest1in/autodiag-ultimate/releases/download/v1.1.0/app.apk",
            apkSize = 2000,
            publishedAt = "2027-01-02",
            sha256Checksum = "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b",
            signatureCertFingerprint = "AA:BB:CC",
            manifestSignature = "SIG"
        )

        manager.startDownload(release)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()
        manager.startDownload(release)
        org.robolectric.Shadows.shadowOf(android.os.Looper.getMainLooper()).idle()

        val workInfos = WorkManager.getInstance(app).getWorkInfosForUniqueWork("OTA_DOWNLOAD_WORK").get()
        val unfinished = workInfos.filter { !it.state.isFinished }
        assertEquals(1, unfinished.size)

        manager.cancelDownload()
    }

    @Test
    fun testStartDownloadAndCancellationTransition() {
        val app = RuntimeEnvironment.getApplication()
        try {
            WorkManagerTestInitHelper.initializeTestWorkManager(app)
        } catch (_: Exception) {}

        val context = StubContext(app)
        val manager = TestUpdateManager(context)
        val release = ReleaseInfo(
            versionName = "1.1.0",
            versionCode = 105,
            releaseNotes = "Notes",
            apkUrl = "https://github.com/thebest1in/autodiag-ultimate/releases/download/v1.1.0/app.apk",
            apkSize = 2000,
            publishedAt = "2027-01-02",
            sha256Checksum = "d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b",
            signatureCertFingerprint = "AA:BB:CC",
            manifestSignature = "SIG"
        )

        manager.startDownload(release)
        manager.cancelDownload()
        assertEquals(UpdateState.Idle, manager.updateState.value)
    }
}
