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
        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048)
        val pair = keyGen.generateKeyPair()
        testPrivateKey = pair.private
        testPublicKeyBase64 = Base64.getEncoder().encodeToString(pair.public.encoded)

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
    fun testStrictApkPathEndingRejection() {
        val json1 = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk.txt\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig1 = signPayload(json1, testPrivateKey)
        val res1 = ManifestVerifier.validateManifest(json1, sig1, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(res1.isValid)

        val json2 = json1.replace("app.apk.txt", "app.apk.exe")
        val sig2 = signPayload(json2, testPrivateKey)
        val res2 = ManifestVerifier.validateManifest(json2, sig2, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(res2.isValid)
    }

    @Test
    fun testConflictingThirdAliasRejection() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"package_name\": \"com.autodiag.pro\",\n" +
                "  \"pkg_name\": \"com.evil.app\",\n" +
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
        assertTrue(result.failureReason?.contains("Conflicting aliases detected") == true)
    }

    @Test
    fun testEscapedDuplicateKeyRejection() {
        val json = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"" + "packag" + "\\u0065Name\": \"com.autodiag.pro\",\n" +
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
        assertTrue(result.failureReason?.contains("Duplicate field detected") == true)
    }

    @Test
    fun testRepositoryAuthorizationRejection() {
        // Unauthorized repository
        val json1 = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/attacker/repo/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sig1 = signPayload(json1, testPrivateKey)
        val res1 = ManifestVerifier.validateManifest(json1, sig1, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(res1.isValid)

        // Unexpected port
        val json2 = json1.replace("https://github.com/", "https://github.com:8080/")
        val sig2 = signPayload(json2, testPrivateKey)
        val res2 = ManifestVerifier.validateManifest(json2, sig2, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(res2.isValid)

        // Embedded URL credentials
        val json3 = json1.replace("https://github.com/", "https://user:pass@github.com/")
        val sig3 = signPayload(json3, testPrivateKey)
        val res3 = ManifestVerifier.validateManifest(json3, sig3, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyBase64)
        assertFalse(res3.isValid)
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
