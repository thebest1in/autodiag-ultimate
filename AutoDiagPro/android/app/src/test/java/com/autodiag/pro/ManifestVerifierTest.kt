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
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val result = ManifestVerifier.verifyWithKey(payload, signature, testPublicKeyB64)
        assertTrue("Valid signed manifest must be accepted", result)
    }

    @Test
    fun testModifiedManifestRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.6&versionCode=86&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verifyWithKey(tamperedPayload, signature, testPublicKeyB64)
        assertFalse("Modified manifest payload must be rejected", result)
    }

    @Test
    fun testIncorrectPublicKeyRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val result = ManifestVerifier.verifyWithKey(payload, signature, otherPublicKeyB64)
        assertFalse("Incorrect public key must be rejected", result)
    }

    @Test
    fun testMissingSignatureRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verifyWithKey(payload, "", testPublicKeyB64)
        assertFalse("Missing signature must be rejected", result)
    }

    @Test
    fun testCertificateFingerprintRejectedAsDigitalSignature() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val certFingerprint = "7E:5F:8A:BC:91:2D:34:E5:6F:70:81:92:A3:B4:C5:D6:E7:F8:09:1A"
        val result = ManifestVerifier.verifyWithKey(payload, certFingerprint, testPublicKeyB64)
        assertFalse("Certificate fingerprint must be rejected as a digital signature", result)
    }

    @Test
    fun testMalformedPublicKeyRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)
        val malformedKey = "NOT_A_VALID_BASE64_KEY!!!"

        val result = ManifestVerifier.verifyWithKey(payload, signature, malformedKey)
        assertFalse("Malformed public key must be rejected", result)
    }

    @Test
    fun testArbitrarySignatureRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val arbitrarySig = Base64.getEncoder().encodeToString(ByteArray(128) { 0x42 })

        val result = ManifestVerifier.verifyWithKey(payload, arbitrarySig, testPublicKeyB64)
        assertFalse("Arbitrary signature must be rejected", result)
    }

    @Test
    fun testModifiedDownloadUrlRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.5&versionCode=85&apkUrl=https://malicious.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verifyWithKey(tamperedPayload, signature, testPublicKeyB64)
        assertFalse("Modified download URL must be rejected", result)
    }

    @Test
    fun testModifiedVersionCodeRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.5&versionCode=99&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verifyWithKey(tamperedPayload, signature, testPublicKeyB64)
        assertFalse("Modified versionCode must be rejected", result)
    }

    @Test
    fun testModifiedApkChecksumRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=0000000000000000000000000000000000000000000000000000000000000000"
        val result = ManifestVerifier.verifyWithKey(tamperedPayload, signature, testPublicKeyB64)
        assertFalse("Modified APK checksum must be rejected", result)
    }

    @Test
    fun testUnauthorizedKeyIncludedInManifestRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.5/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val otherSignature = signPayload(payload, otherPrivateKey)

        // Production verify() uses PINNED_PUBLIC_KEY_BASE64, so manifest signed with unauthorized key must be rejected
        val result = ManifestVerifier.verify(payload, otherSignature)
        assertFalse("Manifest signed with unauthorized key must be rejected against pinned public key", result)
    }

    @Test
    fun testComprehensiveManifestValidationRules() {
        val validJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 90,\n" +
                "  \"versionName\": \"9.0\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.0/app.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 1024000\n" +
                "}"
        val validSig = signPayload(validJson, testPrivateKey)

        // 1. Valid manifest passes validation
        val resValid = ManifestVerifier.validateManifest(validJson, validSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertTrue(resValid.isValid)
        assertNotNull(resValid.releaseInfo)

        // 2. Wrong package identity fails
        val wrongPkgJson = validJson.replace("com.autodiag.pro", "com.malicious.app")
        val wrongPkgSig = signPayload(wrongPkgJson, testPrivateKey)
        val resWrongPkg = ManifestVerifier.validateManifest(wrongPkgJson, wrongPkgSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resWrongPkg.isValid)

        // 3. Insecure/unauthorized URL fails
        val httpUrlJson = validJson.replace("https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.0/app.apk", "http://github.com/app.apk")
        val httpUrlSig = signPayload(httpUrlJson, testPrivateKey)
        val resHttpUrl = ManifestVerifier.validateManifest(httpUrlJson, httpUrlSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resHttpUrl.isValid)

        // 4. Stable channel rejecting prerelease
        val prereleaseJson = validJson.replace("\"versionName\": \"9.0\"", "\"versionName\": \"9.0-beta1\"")
        val prereleaseSig = signPayload(prereleaseJson, testPrivateKey)
        val resStableBeta = ManifestVerifier.validateManifest(prereleaseJson, prereleaseSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        assertFalse(resStableBeta.isValid)

        // 5. Beta channel accepting prerelease
        val resBetaBeta = ManifestVerifier.validateManifest(prereleaseJson, prereleaseSig, "com.autodiag.pro", UpdateChannel.BETA, testPublicKeyB64)
        assertTrue(resBetaBeta.isValid)
    }
}
