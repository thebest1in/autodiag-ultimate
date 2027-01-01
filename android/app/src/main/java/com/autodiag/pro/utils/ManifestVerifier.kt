package com.autodiag.pro.utils

import android.util.Base64
import java.security.KeyFactory
import java.security.Signature
import java.security.spec.X509EncodedKeySpec

data class VerifiedManifest(
    val versionName: String,
    val versionCode: Int,
    val apkUrl: String,
    val apkChecksum: String,
    val signatureCertFingerprint: String
)

object ManifestVerifier {

    fun verify(payload: String, signatureBase64: String, publicKeyBase64: String): Boolean {
        if (payload.isEmpty() || signatureBase64.isEmpty() || publicKeyBase64.isEmpty()) {
            return false
        }
        return try {
            val keyBytes = Base64.decode(publicKeyBase64, Base64.DEFAULT)
            val keySpec = X509EncodedKeySpec(keyBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val publicKey = keyFactory.generatePublic(keySpec)

            val sigBytes = Base64.decode(signatureBase64, Base64.DEFAULT)
            val verifier = Signature.getInstance("SHA256withRSA")
            verifier.initVerify(publicKey)
            verifier.update(payload.toByteArray(Charsets.UTF_8))
            verifier.verify(sigBytes)
        } catch (e: Exception) {
            false
        }
    }
}
