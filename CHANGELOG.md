# AutoDiag Pro — Changelog (`CHANGELOG.md`)

## [6.0.0] — 2026-12-31 (Automotive Intelligence Edition)
- Upgraded to **AutoDiag Pro Ultimate V6.0 Automotive Intelligence Edition**.
- Incremented `versionCode = 60`, `versionName = "6.0"`.
- Expanded professional reporting with native PDF and SpreadsheetML XLSX export generators in `ExportManager.kt`.
- Completed the comprehensive structured AI export inventory (manifest version 6.0 bundling 27+ dataset streams including DPF logs, hybrid battery blocks, inverter telemetry, EV charging history, Mode 06 results, and checksum manifests).
- Preserved permanent signing identity (`release.jks`), verified via APK Signature Scheme v2.
- Delivered final signed release artifact: `dist/AutoDiag-Pro-Ultimate-V6.0-Intelligence-arm64-release.apk` (preserving previous artifacts without overwriting).

## [5.6.0] — 2026-12-31 (Apex Edition V5.6)
- Upgraded to **AutoDiag Pro Ultimate V5.6 Apex Edition**.
- Replaced fixed backup ceiling with unlimited practical backup capacity via streaming authenticated chunked AES-256-GCM encryption and decryption.

## [5.5.0] — 2026-12-31 (Apex Edition V5.5)
- Upgraded to **AutoDiag Pro Ultimate V5.5 Apex Edition**.
- Hardened `SecurityManager.kt` with **AES-256-GCM** authenticated encryption and **PBKDF2-HMAC-SHA256** (600,000 iterations).

## [5.1.0] — 2026-12-31 (Apex Edition V5.1)
- Upgraded to **AutoDiag Pro Ultimate V5.1 Apex Edition**.
- Implemented `ExportManager.kt` and `SecurityManager.kt`.

## [5.0.0] — 2026-12-31 (Apex Edition)
- Upgraded to **AutoDiag Pro Ultimate V5.0 Apex Edition**.

## [4.1.0] — 2026-12-31
- Implemented `CustomPidDao`. Room SQLite schema version 3.

## [3.1.0] — 2026-12-31
- Secured release signing key in repository storage (`android/app/keystore/release.jks`).
- Removed simulation from production binaries; real vehicle data only.
- Added structured AI-Ready Export feature (`تصدير للتحليل الذكي`).
- Enforced Black OLED and Sporty Red UI design (`#080808`, `#EF4444`).
- Configured Arabic as default language with full RTL support.
