package com.autodiag.pro.utils

import androidx.work.Data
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
    fun testStrictManifestValidationEdgeCases() {
        val validJson = "{\n" +
                "  \"packageName\": \"com.autodiag.pro\",\n" +
                "  \"versionCode\": 95,\n" +
                "  \"versionName\": \"9.5\",\n" +
                "  \"apkUrl\": \"https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.5/app-release.apk\",\n" +
                "  \"checksum\": \"d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b\",\n" +
                "  \"certFingerprint\": \"AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99\",\n" +
                "  \"apkSize\": 5242880\n" +
                "}"
        val validSig = signPayload(validJson, testPrivateKey)

        // 1. Valid manifest passes
        val resValid = ManifestVerifier.validateManifest(validJson, validSig, "com.autodiag.pro", UpdateChannel.STABLE, testPublicKeyB64)
        if (!resValid.isValid) {
            println("FAILURE REASON: ${resValid.failureReason}")
        }
        assertTrue(resValid.isValid)
    }
}
