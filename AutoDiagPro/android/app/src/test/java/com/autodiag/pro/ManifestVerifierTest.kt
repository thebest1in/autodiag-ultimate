package com.autodiag.pro.utils

import org.junit.Assert.*
import org.junit.Before
import org.junit.Test
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.Signature
import java.util.Base64

class ManifestVerifierTest {

    private lateinit var testPublicKeyB64: String
    private lateinit var testPrivateKey: PrivateKey
    private lateinit var otherPublicKeyB64: String
    private lateinit var otherPrivateKey: PrivateKey

    @Before
    fun setUp() {
        val keyGen = KeyPairGenerator.getInstance("RSA")
        keyGen.initialize(2048)
        val pair = keyGen.generateKeyPair()
        testPrivateKey = pair.private
        testPublicKeyB64 = Base64.getEncoder().encodeToString(pair.public.encoded)

        val otherPair = keyGen.generateKeyPair()
        otherPrivateKey = otherPair.private
        otherPublicKeyB64 = Base64.getEncoder().encodeToString(otherPair.public.encoded)
    }

    private fun signPayload(payload: String, privateKey: PrivateKey): String {
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    @Test
    fun testValidSignedManifestAccepted() {
        val payload = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 85,\n" +
                "  \"versionName\": \"8.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(payload, testPrivateKey)

        val result = ManifestVerifier.validateManifest(payload, signature, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertTrue("Valid signed manifest must be accepted", result.isValid)
        assertNotNull(result.releaseInfo)
    }

    @Test
    fun testMalformedJsonRejection() {
        val malformedJson = "{ \"packageName\": \"com.autodiag.pro\", \"versionCode\": 85, malformed }"
        val signature = signPayload(malformedJson, testPrivateKey)

        val result = ManifestVerifier.validateManifest(malformedJson, signature, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse("Malformed JSON must be rejected", result.isValid)
        assertTrue(result.failureReason?.contains("Malformed JSON") == true)
    }

    @Test
    fun testInvalidChecksumRejection() {
        val invalidChecksumJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 85,\n" +
                "  \"versionName\": \"8.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk\",\n" +
                "  \"checksum\": \"invalid_short_checksum\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(invalidChecksumJson, testPrivateKey)

        val result = ManifestVerifier.validateManifest(invalidChecksumJson, signature, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse("Invalid checksum format must be rejected", result.isValid)
        assertTrue(result.failureReason?.contains("Invalid SHA-256 checksum format") == true)
    }

    @Test
    fun testZeroAndNegativeVersionCodeRejection() {
        val zeroVersionJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 0,\n" +
                "  \"versionName\": \"8.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val sigZero = signPayload(zeroVersionJson, testPrivateKey)
        val resZero = ManifestVerifier.validateManifest(zeroVersionJson, sigZero, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse("Zero versionCode must be rejected", resZero.isValid)

        val negVersionJson = zeroVersionJson.replace("\"versionCode\": 0", "\"versionCode\": -1")
        val sigNeg = signPayload(negVersionJson, testPrivateKey)
        val resNeg = ManifestVerifier.validateManifest(negVersionJson, sigNeg, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse("Negative versionCode must be rejected", resNeg.isValid)
    }

    @Test
    fun testIncorrectPackageIdentityRejection() {
        val json = "{\n" +
                "  \"packageName\": \"com.malicious.app\",\n" +
                "  \"versionCode\": 85,\n" +
                "  \"versionName\": \"8.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(json, testPrivateKey)
        val result = ManifestVerifier.validateManifest(json, signature, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse("Incorrect package identity must be rejected", result.isValid)
        assertTrue(result.failureReason?.contains("Package name mismatch") == true)
    }

    @Test
    fun testStableAndBetaChannelBehavior() {
        val stableJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 90,\n" +
                "  \"versionName\": \"9.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val stableSig = signPayload(stableJson, testPrivateKey)

        // Stable channel accepts stable release
        val resStableStable = ManifestVerifier.validateManifest(stableJson, stableSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertTrue(resStableStable.isValid)

        // Beta channel accepts stable release
        val resBetaStable = ManifestVerifier.validateManifest(stableJson, stableSig, "com.autodiag.pro", UpdateChannel.BETA, testPublicKeyB64)
        assertTrue(resBetaStable.isValid)

        val betaJson = stableJson.replace("\"versionName\": \"9.0\"", "\"versionName\": \"9.0-beta1\"")
        val betaSig = signPayload(betaJson, testPrivateKey)

        // Stable channel rejects prerelease
        val resStableBeta = ManifestVerifier.validateManifest(betaJson, betaSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resStableBeta.isValid)

        // Beta channel accepts prerelease
        val resBetaBeta = ManifestVerifier.validateManifest(betaJson, betaSig, "com.autodiag.pro", UpdateChannel.BETA, testPublicKeyB64)
        assertTrue(resBetaBeta.isValid)
    }

    @Test
    fun testIncorrectPublicKeyRejected() {
        val payload = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 85,\n" +
                "  \"versionName\": \"8.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val signature = signPayload(payload, testPrivateKey)
        val result = ManifestVerifier.verifyWithKey(payload, signature, otherPublicKeyB64)
        assertFalse("Incorrect public key must be rejected", result)
    }

    @Test
    fun testMissingSignatureRejected() {
        val payload = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 85,\n" +
                "  \"versionName\": \"8.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val result = ManifestVerifier.verifyWithKey(payload, "", testPublicKeyB64)
        assertFalse("Missing signature must be rejected", result)
    }
}
