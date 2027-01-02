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

data class ManifestValidationResult(
    val isValid: Boolean,
    val failureReason: String? = null,
    val releaseInfo: ReleaseInfo? = null
)

object ManifestVerifier {

    // Pinned Production Public Key (DER encoded RSA public key in Base64)
    val PINNED_PUBLIC_KEY_BASE64: String = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAlhE7TzjPOkXpbRz9QAwpxaZjXtOEEN0q7C1o1J/CXP9kkrhgQwsz3dHJhzczmS2HUu7uJHp4qzIcIdXF8vgybj2n29OgZI6ciCkVxFMWmvsqsXMTpc/q2Fb8bw0jW77zraQAQM/Dqx3sEgufGBBZwhkAuSkEXN4yLI2xK35Rj0jMk92GLm9IfqDRcCT1YXca+o/WhYoQmBdk5C7fJZuud5fBlBjxusB2hVd3o6UQrhdxoEh2A5bfjYhy/kQpzFpIQn27LE4La/iLfxhhdDMFpsoppym9L2Avstx5kdAt1o5+5zn7HwgR77C8A+eXySW9+X2uNpJBg6Lom3gQuWt43wIDAQAB"

    fun verify(payload: String, signatureBase64: String): Boolean {
        return verifyWithKey(payload, signatureBase64, PINNED_PUBLIC_KEY_BASE64)
    }

    fun verifyWithKey(payload: String, signatureBase64: String, publicKeyB64: String): Boolean {
        return try {
            val keyBytes = Base64.getDecoder().decode(publicKeyB64)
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

    private fun extractJsonString(json: String, vararg keys: String): String {
        for (key in keys) {
            val pattern = Regex("\"$key\"\\s*:\\s*\"([^\"]*)\"")
            val match = pattern.find(json)
            if (match != null) {
                return match.groupValues[1]
            }
        }
        return ""
    }

    private fun extractJsonInt(json: String, vararg keys: String): Int {
        for (key in keys) {
            val pattern = Regex("\"$key\"\\s*:\\s*([0-9]+)")
            val match = pattern.find(json)
            if (match != null) {
                return match.groupValues[1].toIntOrNull() ?: -1
            }
        }
        return -1
    }

    private fun extractJsonLong(json: String, vararg keys: String): Long {
        for (key in keys) {
            val pattern = Regex("\"$key\"\\s*:\\s*([0-9]+)")
            val match = pattern.find(json)
            if (match != null) {
                return match.groupValues[1].toLongOrNull() ?: -1L
            }
        }
        return -1L
    }

    private fun extractJsonBoolean(json: String, vararg keys: String): Boolean {
        for (key in keys) {
            val pattern = Regex("\"$key\"\\s*:\\s*(true|false)")
            val match = pattern.find(json)
            if (match != null) {
                return match.groupValues[1].toBoolean()
            }
        }
        return false
    }

    fun validateManifest(
        payload: String,
        signatureBase64: String,
        expectedPackageName: String = "com.autodiag.pro",
        channel: UpdateChannel = UpdateChannel.STABLE,
        publicKeyB64: String = PINNED_PUBLIC_KEY_BASE64
    ): ManifestValidationResult {
        if (signatureBase64.isBlank()) {
            return ManifestValidationResult(false, "Invalid signature")
        }

        if (!verifyWithKey(payload, signatureBase64, publicKeyB64)) {
            return ManifestValidationResult(false, "Invalid signature")
        }

        // Basic payload structure check
        if (!payload.contains("{") || !payload.contains("}")) {
            return ManifestValidationResult(false, "Invalid metadata")
        }

        val packageName = extractJsonString(payload, "packageName", "package_name")
        if (packageName != expectedPackageName) {
            return ManifestValidationResult(false, "Invalid metadata: wrong package identity")
        }

        val versionCode = extractJsonInt(payload, "versionCode", "version_code")
        if (versionCode <= 0) {
            return ManifestValidationResult(false, "Invalid metadata: invalid version code")
        }

        val versionName = extractJsonString(payload, "versionName", "version_name")
        if (versionName.isBlank()) {
            return ManifestValidationResult(false, "Invalid metadata: empty version name")
        }

        val apkChecksum = extractJsonString(payload, "checksum", "sha256Checksum", "apkChecksum")
        val checksumRegex = Regex("^[a-fA-F0-9]{64}$")
        if (!checksumRegex.matches(apkChecksum)) {
            return ManifestValidationResult(false, "Invalid metadata: invalid checksum")
        }

        val certFingerprint = extractJsonString(payload, "certFingerprint", "signatureCertFingerprint", "cert_fingerprint")
        if (certFingerprint.isBlank()) {
            return ManifestValidationResult(false, "Invalid metadata: missing certificate fingerprint")
        }

        val apkSize = extractJsonLong(payload, "apkSize", "size")
        if (apkSize <= 0) {
            return ManifestValidationResult(false, "Invalid metadata: invalid APK size")
        }

        val apkUrl = extractJsonString(payload, "apkUrl", "apk_url")
        if (!apkUrl.lowercase().startsWith("https://")) {
            return ManifestValidationResult(false, "Invalid metadata: untrusted download destination")
        }

        val isPrerelease = extractJsonBoolean(payload, "prerelease") || versionName.contains("beta", true) || versionName.contains("rc", true) || versionName.contains("alpha", true)
        if (channel == UpdateChannel.STABLE && isPrerelease) {
            return ManifestValidationResult(false, "Invalid release selection: stable channel cannot accept prereleases")
        }

        val releaseInfo = ReleaseInfo(
            versionName = versionName,
            versionCode = versionCode,
            releaseNotes = extractJsonString(payload, "releaseNotes", "release_notes"),
            apkUrl = apkUrl,
            apkSize = apkSize,
            publishedAt = extractJsonString(payload, "publishedAt", "published_at"),
            sha256Checksum = apkChecksum,
            signatureCertFingerprint = certFingerprint,
            manifestSignature = signatureBase64
        )

        return ManifestValidationResult(true, null, releaseInfo)
    }
}
