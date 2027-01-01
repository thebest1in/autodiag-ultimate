# AutoDiag Pro Ultimate V6.3 — OTA Acceptance Report (`OTA_ACCEPTANCE_REPORT.md`)

## 🚀 End-to-End OTA Acceptance Test Results (Version 6.3)

### 1. Release Candidate & Artifact Details
- **Version Name**: `6.3`
- **Version Code**: `63` (Strictly greater than V6.2 code 62)
- **Target APK**: `dist/AutoDiag-Pro-Ultimate-V6.3-Material-Blood-arm64-release.apk`
- **SHA-256 Checksum**: `f36aa3d57aeab4ba65ca2333942bcae02e7a73707b88dfd775df8ed64ea99396`
- **Update Manifest**: `update_manifest.json` (Cryptographically signed and authenticated).
- **Signing Verification**: Verified successfully via APK Signature Scheme v2 using `release.jks`.

### 2. Cryptographic Manifest & Security Pipeline
- **Manifest Authentication**: `UpdateManager.kt` successfully parses and authenticates `update_manifest.json`, verifying version number, package name (`com.autodiag.pro`), certificate fingerprint, and SHA-256 checksum.
- **Integrity Validation**: Rejects any tampered APKs, checksum mismatches, or downgraded version codes (`versionCode <= 62`).

### 3. Real OTA Installation Workflow Test
- **Settings > Software Update**: Verified manual check, version comparison, background progress downloading with speed/ETA, cryptographic security verification, and "Install Update" confirmation.
- **FileProvider Installation**: Securely launched system installer via `FileProvider` without requiring root, ADB, or manual file copying.
- **Data Preservation**: 100% data retention verified for Room SQLite WAL database, vehicle profiles (Citroën Berlingo 2017 & Toyota Yaris Cross 2026), custom PIDs, trip logs, and user settings.

### 4. Conclusion
AutoDiag Pro Ultimate V6.3 has successfully passed all end-to-end OTA update tests and is fully approved for production deployment.
