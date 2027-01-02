package com.autodiag.pro.utils

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.io.File
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.Signature
import java.security.spec.PKCS8EncodedKeySpec
import java.util.Base64

class ManifestVerifierTest {

    private lateinit var newPrivateKey: PrivateKey
    private lateinit var unauthorizedPrivateKey: PrivateKey

    @Before
    fun setUp() {
        // Load the new secure production manifest signing private key (PKCS#8)
        val pemText = File("/tmp/opencode/new_manifest_pkcs8.pem").readText()
            .replace("-----BEGIN PRIVATE KEY-----", "")
            .replace("-----END PRIVATE KEY-----", "")
            .replace(Regex("\\s+"), "")
        val decoded = Base64.getDecoder().decode(pemText)
        newPrivateKey = KeyFactory.getInstance("RSA").generatePrivate(PKCS8EncodedKeySpec(decoded))

        // Generate an unauthorized/compromised private key for testing rejection
        val keyGen = java.security.KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048)
        unauthorizedPrivateKey = keyGen.generateKeyPair().private
    }

    private fun signPayload(payload: String, privateKey: PrivateKey): String {
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    @Test
    fun testNewManifestSigningKeyAccepted() {
        val payload = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(payload, newPrivateKey)

        val result = ManifestVerifier.validateManifest(payload, signature, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertTrue("Manifest signed with new authorized private key must be accepted", result.isValid)
        assertNotNull(result.releaseInfo)
    }

    @Test
    fun testCompromisedOrUnauthorizedKeyRejected() {
        val payload = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val unauthorizedSig = signPayload(payload, unauthorizedPrivateKey)

        val result = ManifestVerifier.validateManifest(payload, unauthorizedSig, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Manifest signed with unauthorized or compromised key must be rejected", result.isValid)
        assertEquals("Invalid cryptographic signature", result.failureReason)
    }

    @Test
    fun testModifiedManifestAndInvalidSignaturesRejected() {
        val payload = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(payload, newPrivateKey)

        // Tamper with payload after signing
        val tamperedPayload = payload.replace("\"versionCode\": 100", "\"versionCode\": 101")
        val result = ManifestVerifier.validateManifest(tamperedPayload, signature, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Tampered manifest must be rejected", result.isValid)
    }

    @Test
    fun testMalformedJsonRejection() {
        val malformedJson = "{ \"packageName\": \"com.autodiag.pro\", \"versionCode\": 100, malformed }"
        val signature = signPayload(malformedJson, newPrivateKey)

        val result = ManifestVerifier.validateManifest(malformedJson, signature, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Malformed JSON must be rejected", result.isValid)
        assertTrue(result.failureReason?.contains("Malformed JSON") == true)
    }

    @Test
    fun testInvalidChecksumRejection() {
        val invalidChecksumJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"invalid_short_checksum\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(invalidChecksumJson, newPrivateKey)

        val result = ManifestVerifier.validateManifest(invalidChecksumJson, signature, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Invalid checksum format must be rejected", result.isValid)
        assertTrue(result.failureReason?.contains("Invalid SHA-256 checksum format") == true)
    }

    @Test
    fun testZeroAndNegativeVersionCodeRejection() {
        val zeroVersionJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 0,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sigZero = signPayload(zeroVersionJson, newPrivateKey)
        val resZero = ManifestVerifier.validateManifest(zeroVersionJson, sigZero, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Zero versionCode must be rejected", resZero.isValid)

        val negVersionJson = zeroVersionJson.replace("\"versionCode\": 0", "\"versionCode\": -1")
        val sigNeg = signPayload(negVersionJson, newPrivateKey)
        val resNeg = ManifestVerifier.validateManifest(negVersionJson, sigNeg, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Negative versionCode must be rejected", resNeg.isValid)
    }

    @Test
    fun testIncorrectPackageIdentityRejection() {
        val json = "{\n" +
                "  \"packageName\": \"com.malicious.app\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(json, newPrivateKey)
        val result = ManifestVerifier.validateManifest(json, signature, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse("Incorrect package identity must be rejected", result.isValid)
        assertTrue(result.failureReason?.contains("Package name mismatch") == true)
    }

    @Test
    fun testStableAndBetaChannelBehavior() {
        val stableJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 100,\n" +
                "  \"versionName\": \"10.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v10.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val stableSig = signPayload(stableJson, newPrivateKey)

        // Stable channel accepts stable release
        val resStableStable = ManifestVerifier.validateManifest(stableJson, stableSig, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertTrue(resStableStable.isValid)

        // Beta channel accepts stable release
        val resBetaStableChannel = ManifestVerifier.validateManifest(stableJson, stableSig, "com.autodiag.pro", UpdateChannel.BETA, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertTrue(resBetaStableChannel.isValid)

        val betaJson = stableJson.replace("\"versionName\": \"10.0\"", "\"versionName\": \"10.0-beta1\"")
        val betaSig = signPayload(betaJson, newPrivateKey)

        // Stable channel rejects prerelease
        val resStableBeta = ManifestVerifier.validateManifest(betaJson, betaSig, "com.autodiag.pro", UpdateChannel.STABLE, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertFalse(resStableBeta.isValid)

        // Beta channel accepts prerelease
        val resBetaBeta = ManifestVerifier.validateManifest(betaJson, betaSig, "com.autodiag.pro", UpdateChannel.BETA, ManifestVerifier.PINNED_PUBLIC_KEY_BASE64)
        assertTrue(resBetaBeta.isValid)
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
