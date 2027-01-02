package com.autodiag.pro.utils

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.util.Base64

class ManifestVerifierTest {

    private lateinit var testPrivateKey: PrivateKey
    private lateinit var testPublicKeyBase64: String
    private lateinit var unauthorizedPrivateKey: PrivateKey

    @Before
    fun setUp() {
        // Generate an independent test keypair for routine unit testing (no production private key dependency)
        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048)
        val pair = keyGen.generateKeyPair()
        testPrivateKey = pair.private
        testPublicKeyBase64 = Base64.getEncoder().encodeToString(pair.public.encoded)

        // Generate an unauthorized keypair for rejection tests
        val unauthorizedPair = keyGen.generateKeyPair()
        unauthorizedPrivateKey = unauthorizedPair.private
    }

    private fun signPayload(payload: String, privateKey: PrivateKey): String {
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    @Test
    fun testValidManifestAccepted() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, testPrivateKey)
        val result = ManifestVerifier.validateManifest(json, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertTrue(result.isValid)
        assertNotNull(result.releaseInfo)
    }

    @Test
    fun testUnauthorizedKeyRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, unauthorizedPrivateKey)
        val result = ManifestVerifier.validateManifest(json, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(result.isValid)
    }

    @Test
    fun testMissingSignatureRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val result = ManifestVerifier.validateManifest(json, "", "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse("Missing signature must be rejected", result.isValid)
    }

    @Test
    fun testModifiedManifestRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, testPrivateKey)
        val tamperedJson = json.replace("1024000", "2048000")
        val result = ManifestVerifier.validateManifest(tamperedJson, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(result.isValid)
    }

    @Test
    fun testDuplicateFieldsRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionCode\": 101,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, testPrivateKey)
        val result = ManifestVerifier.validateManifest(json, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(result.isValid)
    }

    @Test
    fun testPackageNameMismatchRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.malicious.app\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, testPrivateKey)
        val result = ManifestVerifier.validateManifest(json, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(result.isValid)
    }

    @Test
    fun testInvalidChecksumRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"invalidchecksum\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, testPrivateKey)
        val result = ManifestVerifier.validateManifest(json, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(result.isValid)
    }

    @Test
    fun testInvalidVersionCodeRejected() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 0,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig = signPayload(json, testPrivateKey)
        val result = ManifestVerifier.validateManifest(json, sig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(result.isValid)
    }

    @Test
    fun testUpdateChannels() {
        val stableJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val stableSig = signPayload(stableJson, testPrivateKey)

        // Stable channel accepts stable release
        val resStableStable = ManifestVerifier.validateManifest(stableJson, stableSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertTrue(resStableStable.isValid)

        // Beta channel accepts stable release
        val resBetaStable = ManifestVerifier.validateManifest(stableJson, stableSig, "com.autodiag.pro", UpdateChannel.BETA, testPublicKeyBase64)
        assertTrue(resBetaStable.isValid)
    }

    @Test
    fun testPrivateKeysIgnoredByGitignore() {
        val gitignoreFile = listOf(
            File("../.gitignore"),
            File(".gitignore"),
            File("AutoDiagPro/.gitignore"),
            File("../../.gitignore")
        ).firstOrNull { it.exists() }
        assertNotNull("Gitignore file should exist", gitignoreFile)
        val content = gitignoreFile!!.readText()
        assertTrue("Gitignore must ignore .pem files", content.contains("*.pem"))
        assertTrue("Gitignore must ignore .key files", content.contains("*.key"))
    }
}
