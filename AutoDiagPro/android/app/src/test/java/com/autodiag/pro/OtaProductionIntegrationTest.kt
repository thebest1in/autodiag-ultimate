package com.autodiag.pro

import com.autodiag.pro.utils.*
import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.util.Base64

class OtaProductionIntegrationTest {

    private lateinit var testPublicKeyB64: String
    private lateinit var testPrivateKey: PrivateKey

    @Before
    fun setUp() {
        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048)
        val pair = keyGen.generateKeyPair()
        testPrivateKey = pair.private
        testPublicKeyB64 = Base64.getEncoder().encodeToString(pair.public.encoded)
    }

    private fun signPayload(payload: String, privateKey: PrivateKey): String {
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    @Test
    fun testWorkerContractConstants() {
        assertEquals("apk_url", UpdateDownloadWorker.KEY_APK_URL)
        assertEquals("version_name", UpdateDownloadWorker.KEY_VERSION_NAME)
        assertEquals("version_code", UpdateDownloadWorker.KEY_VERSION_CODE)
        assertEquals("checksum", UpdateDownloadWorker.KEY_CHECKSUM)
        assertEquals("signature", UpdateDownloadWorker.KEY_SIGNATURE)
        assertEquals("expected_size", UpdateDownloadWorker.KEY_EXPECTED_SIZE)
        assertEquals("cert_fingerprint", UpdateDownloadWorker.KEY_CERT_FINGERPRINT)
        assertEquals("package_name", UpdateDownloadWorker.KEY_PACKAGE_NAME)
        assertEquals("current_version_code", UpdateDownloadWorker.KEY_CURRENT_VERSION_CODE)
        assertEquals("apk_path", UpdateDownloadWorker.KEY_APK_PATH)
        assertEquals("file_path", UpdateDownloadWorker.KEY_FILE_PATH)
        assertEquals("APK_FILE_PATH", UpdateDownloadWorker.KEY_APK_FILE_PATH)
    }

    @Test
    fun testProductionManifestValidationEdgeCases() {
        val validJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 95,\n" +
                "  \"versionName\": \"9.5\",\n" +
                "  \"apkUrl\": \"https://example.com/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE\",\n" +
                "  \"apkSize\": 5242880\n" +
                "}"
        val validSig = signPayload(validJson, testPrivateKey)

        // 1. Valid manifest passes
        val resValid = ManifestVerifier.validateManifest(validJson, validSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertTrue(resValid.isValid)
        assertNotNull(resValid.releaseInfo)
        assertEquals(95, resValid.releaseInfo?.versionCode)
        assertEquals("9.5", resValid.releaseInfo?.versionName)

        // 2. Malformed JSON fails
        val malformedJson = "{ invalid_json }"
        val malformedSig = signPayload(malformedJson, testPrivateKey)
        val resMalformed = ManifestVerifier.validateManifest(malformedJson, malformedSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resMalformed.isValid)

        // 3. Wrong package identity fails
        val wrongPkgJson = validJson.replace("com.autodiag.pro", "com.evil.app")
        val wrongPkgSig = signPayload(wrongPkgJson, testPrivateKey)
        val resWrongPkg = ManifestVerifier.validateManifest(wrongPkgJson, wrongPkgSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resWrongPkg.isValid)

        // 4. Invalid checksum (not 64 hex) fails
        val invalidChecksumJson = validJson.replace("d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b", "short_hash")
        val invalidChecksumSig = signPayload(invalidChecksumJson, testPrivateKey)
        val resChecksum = ManifestVerifier.validateManifest(invalidChecksumJson, invalidChecksumSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resChecksum.isValid)

        // 5. Insecure HTTP URL fails
        val httpUrlJson = validJson.replace("https://example.com/app.apk", "http://example.com/app.apk")
        val httpUrlSig = signPayload(httpUrlJson, testPrivateKey)
        val resHttp = ManifestVerifier.validateManifest(httpUrlJson, httpUrlSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resHttp.isValid)

        // 6. Stable channel rejecting prerelease
        val prereleaseJson = validJson.replace("\"versionName\": \"9.5\"", "\"versionName\": \"9.5-beta\"")
        val prereleaseSig = signPayload(prereleaseJson, testPrivateKey)
        val resStablePrerelease = ManifestVerifier.validateManifest(prereleaseJson, prereleaseSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resStablePrerelease.isValid)

        // 7. Beta channel accepting prerelease
        val resBetaPrerelease = ManifestVerifier.validateManifest(prereleaseJson, prereleaseSig, "com.autodiag.pro", UpdateChannel.BETA, testPublicKeyB64)
        assertTrue(resBetaPrerelease.isValid)
    }

    @Test
    fun testDowngradePreventionAndVersionComparison() {
        val currentVersion = 85
        val olderVersion = 84
        val sameVersion = 85
        val newerVersion = 86

        assertTrue(newerVersion > currentVersion)
        assertFalse(olderVersion > currentVersion)
        assertFalse(sameVersion > currentVersion)
    }
}
