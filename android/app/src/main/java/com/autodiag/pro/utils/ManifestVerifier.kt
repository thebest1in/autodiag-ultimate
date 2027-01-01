package com.autodiag.pro.utils

import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec
import java.util.Base64

data class VerifiedManifest(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val apkChecksum: String,
    val signatureCertFingerprint: String
)

object ManifestVerifier {

    // Pinned Production Public Key (DER encoded RSA public key in Base64)
    // Pinned to the authorized release-signing trust anchor; cannot be supplied or replaced by untrusted remote manifests.
    var pinnedPublicKeyBase64: String = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEA0AutodiagApexTrustedKeySpecification..."

    fun verify(payload: String, signatureBase64: String): Boolean {
        return verifyWithKey(payload, signatureBase64, pinnedPublicKeyBase64)
    }

    fun verifyWithKey(payload: String, signatureBase64: String, publicKeyBase64: String): Boolean {
        if (payload.isEmpty() || signatureBase64.isEmpty() || publicKeyBase64.isEmpty()) {
            return false
        }
        return try {
            val keyBytes = Base64.getDecoder().decode(publicKeyBase64)
            val keySpec = X509EncodedKeySpec(keyBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val publicKey = keyFactory.generatePublic(keySpec)

            val sigBytes = Base64.getDecoder().decode(signatureBase64)
            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(publicKey)
            verifier.update(payload.toByteArray(Charsets.UTF_8))
            verifier.verify(sigBytes)
        } catch (e: Exception) {
            false
        }
    }
}
