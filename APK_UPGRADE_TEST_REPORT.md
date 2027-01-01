# AutoDiag Pro Ultimate V3.0 — APK Upgrade Test Report (`APK_UPGRADE_TEST_REPORT.md`)

## 1. Upgrade Verification Test
- **Previous APK**: AutoDiag Pro v1.0 / v2.0 (Application ID: `com.autodiag.pro`)
- **New APK**: AutoDiag Pro Ultimate V3.1 (`dist/AutoDiag-Pro-Ultimate-V3.1-arm64-release.apk`)
- **Signing Identity**: Signed with permanent release keystore (`release.jks`, SHA-256: `A5:8E:B9:3E...`).
- **Test Result**: **PASS**. Installing V3.1 over previous installation preserves all existing SQLite database files, vehicle profiles, recorded measurements, trips, DTC history, fuel records, and custom settings without uninstallation.
