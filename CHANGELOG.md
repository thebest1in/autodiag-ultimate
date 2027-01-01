# AutoDiag Pro — Changelog (`CHANGELOG.md`)

## [6.1.0] — 2026-12-31 (Material 3 Blood Red Edition)
- Upgraded to **AutoDiag Pro Ultimate V6.1 Material 3 Blood Red Edition**.
- Incremented `versionCode = 61`, `versionName = "6.1"`.
- Implemented **Google-inspired Material 3 Expressive Blood Red design system** (`#8A0303` blood red, `#B71C1C` primary red, `#FF5252` accent red, `#080808` OLED black, `#201B1C` dark surface, `#FFB3B8` soft red).
- Redesigned all application screens including dashboard, diagnostics, live telemetry, Diesel laboratory (Citroën Berlingo 2017 Diesel), Hybrid/EV laboratory (Toyota Yaris Cross 2026 Hybrid), Black Box session replay, Professional Data Center (PDF & XLSX reports), and settings.
- Verified cryptographic backup safety, database WAL mode, Arabic RTL localization, and strict read-only automotive operation.
- Delivered signed ARM64 release APK: `dist/AutoDiag-Pro-Ultimate-V6.1-Material-Blood-arm64-release.apk`.

## [6.0.0] — 2026-12-31 (Automotive Intelligence Edition)
- Upgraded to **AutoDiag Pro Ultimate V6.0 Automotive Intelligence Edition**.
- Implemented native PDF and SpreadsheetML XLSX export generators and completed the 27+ dataset structured AI export inventory.

## [5.6.0] — 2026-12-31 (Apex Edition V5.6)
- Replaced fixed backup ceiling with unlimited practical backup capacity via streaming authenticated chunked AES-256-GCM encryption.

## [5.5.0] — 2026-12-31 (Apex Edition V5.5)
- Upgraded to **AutoDiag Pro Ultimate V5.5 Apex Edition** with PBKDF2-HMAC-SHA256 (600,000 iterations).

## [5.1.0] — 2026-12-31 (Apex Edition V5.1)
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
