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

        // Set pinned key to test key for verification tests
        ManifestVerifier.pinnedPublicKeyBase64 = testPublicKeyB64
    }

    private fun signPayload(payload: String, privateKey: PrivateKey): String {
        val sig = Signature.getInstance("SHA256withRSA")
        sig.initSign(privateKey)
        sig.update(payload.toByteArray(Charsets.UTF_8))
        return Base64.getEncoder().encodeToString(sig.sign())
    }

    @Test
    fun testValidSignedManifestAccepted() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val result = ManifestVerifier.verify(payload, signature)
        assertTrue("Valid signed manifest must be accepted", result)
    }

    @Test
    fun testModifiedManifestRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.6&versionCode=86&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verify(tamperedPayload, signature)
        assertFalse("Modified manifest payload must be rejected", result)
    }

    @Test
    fun testIncorrectPublicKeyRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val result = ManifestVerifier.verifyWithKey(payload, signature, otherPublicKeyB64)
        assertFalse("Incorrect public key must be rejected", result)
    }

    @Test
    fun testMissingSignatureRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verify(payload, "")
        assertFalse("Missing signature must be rejected", result)
    }

    @Test
    fun testCertificateFingerprintRejectedAsDigitalSignature() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val certFingerprint = "7E:5F:8A:BC:91:2D:34:E5:6F:70:81:92:A3:B4:C5:D6:E7:F8:09:1A"
        val result = ManifestVerifier.verify(payload, certFingerprint)
        assertFalse("Certificate fingerprint must be rejected as a digital signature", result)
    }

    @Test
    fun testMalformedPublicKeyRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)
        val malformedKey = "NOT_A_VALID_BASE64_KEY!!!"

        val result = ManifestVerifier.verifyWithKey(payload, signature, malformedKey)
        assertFalse("Malformed public key must be rejected", result)
    }

    @Test
    fun testArbitrarySignatureRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val arbitrarySig = Base64.getEncoder().encodeToString(ByteArray(128) { 0x42 })

        val result = ManifestVerifier.verify(payload, arbitrarySig)
        assertFalse("Arbitrary signature must be rejected", result)
    }

    @Test
    fun testModifiedDownloadUrlRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.5&versionCode=85&apkUrl=https://malicious.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verify(tamperedPayload, signature)
        assertFalse("Modified download URL must be rejected", result)
    }

    @Test
    fun testModifiedVersionCodeRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.5&versionCode=99&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val result = ManifestVerifier.verify(tamperedPayload, signature)
        assertFalse("Modified versionCode must be rejected", result)
    }

    @Test
    fun testModifiedApkChecksumRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        val signature = signPayload(payload, testPrivateKey)

        val tamperedPayload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=0000000000000000000000000000000000000000000000000000000000000000"
        val result = ManifestVerifier.verify(tamperedPayload, signature)
        assertFalse("Modified APK checksum must be rejected", result)
    }

    @Test
    fun testUnauthorizedKeyIncludedInManifestRejected() {
        val payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
        // Signed with unauthorized key (otherPrivateKey)
        val signature = signPayload(payload, otherPrivateKey)

        // Pinned public key remains testPublicKeyB64 (authorized key), so verification against pinned key must fail
        ManifestVerifier.pinnedPublicKeyBase64 = testPublicKeyB64
        val result = ManifestVerifier.verify(payload, signature)
        assertFalse("Manifest signed with unauthorized key must be rejected against pinned public key", result)
    }
}
