package com.autodiag.pro.utils

import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.intOrNull
import kotlinx.serialization.json.longOrNull
import kotlinx.serialization.json.booleanOrNull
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
    val PINNED_PUBLIC_KEY_BASE64: String = "MIIBojANBgkqhkiG9w0BAQEFAAOCAY8AMIIBigKCAYEAmB1NwUrcfGYDZrUkjzORzHqUS47d2anrH1PNlBesg8Ry5XrE8mPevh/Jr/z+eBIBrNcfXIpsS0LGqAVrKWG+R01/cUXs9fy2Qh0KJ5HYoEY0haWumUNfxhzLNXSlj88WyWpG0W8gGLjhExXcnWDNUrlMSEXBZ1SkWlpVui/+VBbXFPmwdIXeLGjzQvBiRGl6Uf/axOta5dNvsZzUMkZ9dZgWoQDvPLNBzh+l3VbPu0Wo6Yw1CLP2CU8tdwGXuQyL+Ls0ZhAR90fkAjdvNxOENM3RazUx6Svuwyd2x8O9v/sxHg1wdFGeN0UTzRhoiuhSL8VY3FkVLfCQExYr4enFuBvMfbqFAT/azhqgFDF3df8M/wSw5BGG+kO1CkurYk9ZGknVjGcl6JG9BUs9Fom4cPuySbN3RXyDbezm1sRqInPrWhffN6a1u8Ddb02SdOXkyG8ABj+nquf+SYnNIQYvvRbwfmGCH987R0jb+1qYEygMkzMhFShBHY8R2YV4EnMpAgMBAAE="

    private val AUTHORIZED_HOSTS = listOf(
        "github.com",
        "api.github.com",
        "objects.githubusercontent.com",
        "github-releases.githubusercontent.com",
        "raw.githubusercontent.com"
    )

    fun isAuthorizedHost(urlStr: String): Boolean {
        return try {
            val uri = java.net.URI(urlStr)
            if (uri.scheme?.lowercase() != "https") return false
            val host = uri.host?.lowercase() ?: return false
            AUTHORIZED_HOSTS.any { host == it || host.endsWith(".$it") }
        } catch (_: Exception) {
            false
        }
    }

    fun verify(payload: String, signatureBase64: String, publicKeyB64: String = PINNED_PUBLIC_KEY_BASE64): Boolean {
        return try {
            val keyBytes = Base64.getDecoder().decode(publicKeyB64)
            val keySpec = X509EncodedKeySpec(keyBytes)
            val keyFactory = KeyFactory.getInstance("RSA")
            val publicKey = keyFactory.generatePublic(keySpec)

            val sig = Signature.getInstance("SHA256withRSA")
            sig.initVerify(publicKey)
            sig.update(payload.toByteArray(Charsets.UTF_8))
            val sigBytes = Base64.getDecoder().decode(signatureBase64.trim())
            sig.verify(sigBytes)
        } catch (_: Exception) {
            false
        }
    }

    fun verifyWithKey(payload: String, signatureBase64: String, publicKeyB64: String = PINNED_PUBLIC_KEY_BASE64): Boolean {
        return verify(payload, signatureBase64, publicKeyB64)
    }

    fun validateManifest(
        payload: String,
        signatureBase64: String,
        expectedPackageName: String = "com.autodiag.pro",
        channel: UpdateChannel = UpdateChannel.STABLE,
        publicKeyB64: String = PINNED_PUBLIC_KEY_BASE64
    ): ManifestValidationResult {
        return try {
            // 1. Signature verification
            if (!verify(payload, signatureBase64, publicKeyB64)) {
                return ManifestValidationResult(false, "Invalid cryptographic signature")
            }

            // 2. Strict JSON parsing and duplicate field check
            val keysToCheck = listOf("packageName", "package_name", "versionCode", "version_code", "versionName", "version_name", "apkUrl", "apk_url", "checksum", "sha256Checksum", "apkChecksum", "certFingerprint", "signatureCertFingerprint", "cert_fingerprint", "apkSize", "size")
            for (key in keysToCheck) {
                val pattern = "\"$key\"\\s*:"
                val count = Regex(pattern).findAll(payload).count()
                if (count > 1) {
                    return ManifestValidationResult(false, "Duplicate field detected: $key")
                }
            }

            val jsonObj: JsonObject = try {
                Json.parseToJsonElement(payload) as? JsonObject
                    ?: return ManifestValidationResult(false, "Malformed JSON: not an object")
            } catch (e: Exception) {
                return ManifestValidationResult(false, "Malformed JSON: ${e.localizedMessage}")
            }

            // 2b. Conflicting aliases check
            val aliasPairs = listOf(
                listOf("packageName", "package_name"),
                listOf("versionCode", "version_code"),
                listOf("versionName", "version_name"),
                listOf("apkUrl", "apk_url"),
                listOf("checksum", "sha256Checksum", "apkChecksum"),
                listOf("certFingerprint", "signatureCertFingerprint", "cert_fingerprint"),
                listOf("apkSize", "size")
            )
            for (pair in aliasPairs) {
                val presentKeys = pair.filter { jsonObj.containsKey(it) }
                if (presentKeys.size > 1) {
                    val firstVal = jsonObj[presentKeys[0]]?.toString()
                    val secondVal = jsonObj[presentKeys[1]]?.toString()
                    if (firstVal != secondVal) {
                        return ManifestValidationResult(false, "Conflicting aliases detected for ${pair[0]}: $firstVal vs $secondVal")
                    }
                }
            }

            // 3. Field validation and type checking
            val pkgNameElement = jsonObj["packageName"] ?: jsonObj["package_name"]
                ?: return ManifestValidationResult(false, "Missing or invalid packageName")
            val pkgNamePrim = try { pkgNameElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid packageName type") }
            if (!pkgNamePrim.isString) {
                return ManifestValidationResult(false, "packageName must be a string")
            }
            val pkgName = pkgNamePrim.content
            if (pkgName != expectedPackageName) {
                return ManifestValidationResult(false, "Package name mismatch: expected $expectedPackageName, got $pkgName")
            }

            val versionCodeElement = jsonObj["versionCode"] ?: jsonObj["version_code"]
                ?: return ManifestValidationResult(false, "Missing or invalid versionCode")
            val versionCodePrim = try { versionCodeElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid versionCode type") }
            if (versionCodePrim.isString || versionCodePrim.booleanOrNull != null) {
                return ManifestValidationResult(false, "versionCode must be a number integer")
            }
            val versionCode = versionCodePrim.intOrNull ?: return ManifestValidationResult(false, "Missing or invalid versionCode")
            if (versionCode <= 0) {
                return ManifestValidationResult(false, "Invalid versionCode: must be positive")
            }

            val versionNameElement = jsonObj["versionName"] ?: jsonObj["version_name"]
                ?: return ManifestValidationResult(false, "Missing or invalid versionName")
            val versionNamePrim = try { versionNameElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid versionName type") }
            if (!versionNamePrim.isString) {
                return ManifestValidationResult(false, "versionName must be a string")
            }
            val versionName = versionNamePrim.content
            if (versionName.isBlank()) {
                return ManifestValidationResult(false, "Empty versionName")
            }

            val isPrerelease = versionName.contains("beta", true) || versionName.contains("rc", true) || versionName.contains("alpha", true)
            if (channel == UpdateChannel.STABLE && isPrerelease) {
                return ManifestValidationResult(false, "Stable channel cannot accept prerelease version: $versionName")
            }

            val apkUrlElement = jsonObj["apkUrl"] ?: jsonObj["apk_url"]
                ?: return ManifestValidationResult(false, "Missing or invalid apkUrl")
            val apkUrlPrim = try { apkUrlElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid apkUrl type") }
            if (!apkUrlPrim.isString) {
                return ManifestValidationResult(false, "apkUrl must be a string")
            }
            val apkUrl = apkUrlPrim.content
            if (!apkUrl.lowercase().startsWith("https://") || !isAuthorizedHost(apkUrl)) {
                return ManifestValidationResult(false, "Unauthorized or insecure apkUrl: $apkUrl")
            }
            val uriPath = try { java.net.URI(apkUrl).path?.lowercase() ?: "" } catch (_: Exception) { "" }
            if (!uriPath.endsWith(".apk") && !uriPath.contains(".apk")) {
                return ManifestValidationResult(false, "Invalid APK file path in apkUrl: $apkUrl")
            }

            val checksumElement = jsonObj["checksum"] ?: jsonObj["sha256Checksum"] ?: jsonObj["apkChecksum"]
                ?: return ManifestValidationResult(false, "Missing or invalid checksum")
            val checksumPrim = try { checksumElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid checksum type") }
            if (!checksumPrim.isString) {
                return ManifestValidationResult(false, "checksum must be a string")
            }
            val checksum = checksumPrim.content
            val checksumRegex = Regex("^[a-fA-F0-9]{64}$")
            if (!checksum.matches(checksumRegex)) {
                return ManifestValidationResult(false, "Invalid SHA-256 checksum format: $checksum")
            }

            val certFingerprintElement = jsonObj["certFingerprint"] ?: jsonObj["signatureCertFingerprint"] ?: jsonObj["cert_fingerprint"]
                ?: return ManifestValidationResult(false, "Missing or invalid certFingerprint")
            val certFingerprintPrim = try { certFingerprintElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid certFingerprint type") }
            if (!certFingerprintPrim.isString) {
                return ManifestValidationResult(false, "certFingerprint must be a string")
            }
            val certFingerprint = certFingerprintPrim.content
            val fpRegexHex64 = Regex("^[a-fA-F0-9]{64}$")
            val fpRegexColons = Regex("^([a-fA-F0-9]{2}:){31}[a-fA-F0-9]{2}$")
            if (!certFingerprint.matches(fpRegexHex64) && !certFingerprint.matches(fpRegexColons)) {
                return ManifestValidationResult(false, "Invalid SHA-256 certificate fingerprint format: $certFingerprint")
            }

            val apkSizeElement = jsonObj["apkSize"] ?: jsonObj["size"]
                ?: return ManifestValidationResult(false, "Missing or invalid apkSize")
            val apkSizePrim = try { apkSizeElement.jsonPrimitive } catch (_: Exception) { return ManifestValidationResult(false, "Invalid apkSize type") }
            if (apkSizePrim.isString || apkSizePrim.booleanOrNull != null) {
                return ManifestValidationResult(false, "apkSize must be a number integer/long")
            }
            val apkSize = apkSizePrim.longOrNull ?: return ManifestValidationResult(false, "Missing or invalid apkSize")
            if (apkSize <= 0) {
                return ManifestValidationResult(false, "Invalid apkSize: must be positive")
            }

            val releaseNotes = jsonObj["releaseNotes"]?.jsonPrimitive?.content
                ?: jsonObj["release_notes"]?.jsonPrimitive?.content
                ?: ""

            val publishedAt = jsonObj["publishedAt"]?.jsonPrimitive?.content
                ?: jsonObj["published_at"]?.jsonPrimitive?.content
                ?: ""

            val releaseInfo = ReleaseInfo(
                versionName = versionName,
                versionCode = versionCode,
                releaseNotes = releaseNotes,
                apkUrl = apkUrl,
                apkSize = apkSize,
                publishedAt = publishedAt,
                sha256Checksum = checksum,
                signatureCertFingerprint = certFingerprint,
                manifestSignature = signatureBase64
            )

            ManifestValidationResult(true, null, releaseInfo)
        } catch (e: Exception) {
            ManifestValidationResult(false, "Manifest validation error: ${e.localizedMessage}")
        }
    }
}
