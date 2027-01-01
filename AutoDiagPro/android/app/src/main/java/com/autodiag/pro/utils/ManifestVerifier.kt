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
    val PINNED_PUBLIC_KEY_BASE64: String = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAlhE7TzjPOkXpbRz9QAwpxaZjXtOEEN0q7C1o1J/CXP9kkrhgQwsz3dHJhzczmS2HUu7uJHp4qzIcIdXF8vgybj2n29OgZI6ciCkVxFMWmvsqsXMTpc/q2Fb8bw0jW77zraQAQM/Dqx3sEgufGBBZwhkAuSkEXN4yLI2xK35Rj0jMk92GLm9IfqDRcCT1YXca+o/WhYoQmBdk5C7fJZuud5fBlBjxusB2hVd3o6UQrhdxoEh2A5bfjYhy/kQpzFpIQn27LE4La/iLfxhhdDMFpsoppym9L2Avstx5kdAt1o5+5zn7HwgR77C8A+eXySW9+X2uNpJBg6Lom3gQuWt43wIDAQAB"

    fun verify(payload: String, signatureBase64: String): Boolean {
        return verifyWithKey(payload, signatureBase64, PINNED_PUBLIC_KEY_BASE64)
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
