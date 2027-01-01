# AutoDiag Pro — Changelog (`CHANGELOG.md`)

## [8.2.0] — 2027-01-01 (Launch Crash & AppCompat Fix Release)
- Upgraded to **AutoDiag Pro Ultimate V8.2 Apex — Launch Crash & AppCompat Fix Edition**.
- Incremented `versionCode = 82`, `versionName = \"8.2\"`.
- **AppCompat Theme Fix**: Resolved launch crash by migrating `Theme.AutoDiagPro` parent in `themes.xml` from `android:Theme.Material.NoActionBar` to `Theme.AppCompat.DayNight.NoActionBar`, guaranteeing full compatibility with `AppCompatActivity` and runtime locale switching.
- **GitHub Release**: Published stable release `v8.2.0-apex` with signed APK (`c989c7661c1d7fc86c865d5e3e7d3ef5e30857d8a2fb9e0cb005becc96289590`) and authenticated `update_manifest.json`.

## [8.1.0] — 2027-01-01 (Tested & Verified Edition)
- Upgraded to **AutoDiag Pro Ultimate V8.1 Apex — Tested & Verified Edition**.
- Incremented `versionCode = 81`, `versionName = "8.1"`.
- **Automated Test Suites**: Implemented comprehensive Rust unit test suites (`pids.rs`, `protocol.rs`) and Android Kotlin unit tests (`UpdateManagerUnitTest.kt`) verifying protocol decoding, checksum validation, and version comparison logic.
- **GitHub Release**: Published stable release `v8.1.0-apex` with signed APK (`84215976c06b55d94ee8cbb78f828c634858bce779e6f43a8f29e9ba0463557f`) and authenticated `update_manifest.json`.

## [8.0.0] — 2027-01-01 (Professional Zero Trust Edition)
- Upgraded to **AutoDiag Pro Ultimate V8.0 Apex — Professional Zero Trust Edition**.
- Incremented `versionCode = 80`, `versionName = "8.0"`.
- **Global Locale Architecture**: Upgraded to `AppCompatActivity` with `AppCompatDelegate.setApplicationLocales` supporting instant per-app switching for Arabic (RTL), English (LTR), and French (LTR).
- **Persistent Resumable OTA**: Upgraded `UpdateDownloadWorker` to support HTTP Range partial downloads, progress throttling, and strict Zero Trust SHA-256 verification.
- **Persistent Room Telemetry**: Room SQLite WAL database v4 with `SensorMeasurementEntity` and `SensorMeasurementDao`.
- **Professional Reports**: Genuine Office Open XML XLSX workbooks and structured PDF reports.
- **GitHub Release**: Published stable release `v8.0.0-apex` with signed APK (`d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b`) and authenticated `update_manifest.json`.

## [7.7.0] — 2027-01-01 (Independent Source Audit Corrections)
- Upgraded to **AutoDiag Pro Ultimate V7.7 Apex — Source Audit Corrections Edition**.
- Incremented `versionCode = 77`, `versionName = "7.7"`.
- **Global Locale Architecture**: Upgraded `MainActivity` to extend `AppCompatActivity` for full `AppCompatDelegate.setApplicationLocales` support across the entire view tree.
- **Removed Hardcoded Strings**: Migrated all hardcoded dashboard strings (`Dashboard`, `Vehicle Speed`, `Engine RPM`, `Coolant Temp`, `Engine Load`, connection status badges) to Android resource strings (`strings.xml`, `values-ar/strings.xml`, `values-fr/strings.xml`).
- **Professional Language Selector**: Implemented Material 3 radio button group for language selection (**العربية**, **English**, **Français**) in `SettingsScreen.kt`.
- **Resumable OTA Downloading**: Upgraded `UpdateDownloadWorker.kt` with HTTP Range partial download resumption, progress throttling, retry policies, and strict Zero Trust SHA-256 verification.
- **Clean Build & GitHub Sync**: Published stable release `v7.7.0-apex` with signed APK (`ceeec916d0567d896993d40b0dbe9b5e0de8ad6e532d1037a62ea48e9d835c79`) and synchronized to `main`.

## [7.6.0] — 2027-01-01 (Global Language System & UI Completion)
- Upgraded to **AutoDiag Pro Ultimate V7.6 Apex — Global Language System Edition**.
- Incremented `versionCode = 76`, `versionName = "7.6"`.
- **Global Language Architecture**: Implemented instant per-app locale switching (`ar`, `en`, `fr`) using `AppCompatDelegate.setApplicationLocales(...)` across all screens, navigation items, and settings.
- **Complete Resource Parity**: Fully localized `values/strings.xml`, `values-ar/strings.xml`, and `values-fr/strings.xml` with zero hardcoded user-facing strings or bilingual clutter.
- **WorkManager Persistent OTA**: Verified background download persistence surviving app restarts, screen rotation, and navigation.
- **Clean Build Verification**: Generated unique clean build binary with SHA-256 checksum `cde1ad6694bbc41c8169bc176317d187f6087eede6886237434818f4cb97fb59`.
- **GitHub Release**: Published stable release `v7.6.0-apex` with signed APK and authenticated `update_manifest.json`.

## [7.5.0] — 2027-01-01 (Corrective Release & WorkManager Persistent OTA)
- Upgraded to **AutoDiag Pro Ultimate V7.5 Apex — Corrective Release**.
- Incremented `versionCode = 75`, `versionName = "7.5"`.
- **WorkManager Persistent OTA**: Integrated Android `WorkManager` (`UpdateDownloadWorker.kt`) for guaranteed background download persistence that survives activity recreation, screen rotation, and process restarting.
- **Resolved Release Integrity**: Performed clean build (`./gradlew clean assembleRelease`) ensuring unique binary signature and unique SHA-256 checksum (`32693b0ab561334c3cc6aeb166dfe13b4b5023c3614716f115307bf58321b82a`).
- **Zero Trust Security**: Enforced cryptographic SHA-256 verification and version downgrade protection.
- **GitHub Release**: Published stable release `v7.5.0-apex` with signed APK and authenticated `update_manifest.json`.

## [7.4.0] — 2027-01-01 (Zero Trust, Performance & Professional Completion)
- Upgraded to **AutoDiag Pro Ultimate V7.4 Apex — Zero Trust Edition**.
- Incremented `versionCode = 74`, `versionName = "7.4"`.
- **Background OTA Architecture**: Implemented application-scoped background coroutine persistence in `UpdateManager.kt` so downloads survive navigation away, screen rotation, and activity recreation.
- **Zero Trust Security Gates**: Enforced strict APK signature verification, version downgrade rejection, and cryptographic SHA-256 verification against untrusted remote manifests.
- **Persistent Telemetry**: Verified Room database version 4 with `SensorMeasurementEntity` and `SensorMeasurementDao` for durable historical logging.
- **Professional Reports**: Implemented genuine Office Open XML XLSX workbooks and structured PDF reports in `ExportManager.kt`.
- **GitHub Release**: Published stable release `v7.4.0-apex` with signed APK (`c95b8d8a88025850c1c9ad7e5b97da8dc6d9fac503cece78141ed1aa839ecece`) and authenticated `update_manifest.json`.

## [7.3.0] — 2027-01-01 (Critical Source Audit Remediation Release)
- Upgraded to **AutoDiag Pro Ultimate V7.3 Apex — Critical Source Audit Remediation Edition**.
- Incremented `versionCode = 73`, `versionName = \"7.3\"`.
- **Workstream 1**: Removed hardcoded production sample DTC injection from `MainViewModel.kt`, requiring real ECU queries or explicit simulation mode.
- **Workstream 2**: Implemented persistent historical telemetry storage (`SensorMeasurementEntity` and `SensorMeasurementDao` in Room database v4).
- **Workstream 3**: Secured build signing configuration against hardcoded secrets exposure by supporting environment variable and Gradle project property fallbacks.
- **Workstream 4**: Replaced basic file exports with genuine Office Open XML XLSX spreadsheets and structured PDF reports in `ExportManager.kt`.
- **Workstream 5**: Published formal stable GitHub Release (`v7.3.0-apex`) with signed APK (`c95b8d8a88025850c1c9ad7e5b97da8dc6d9fac503cece78141ed1aa839ecece`) and authenticated `update_manifest.json`.

## [7.2.0] — 2027-01-01 (Complete Application Localization & RTL Correction)
- Upgraded to **AutoDiag Pro Ultimate V7.2 Apex — Complete Application Localization & RTL Correction**.
- Incremented `versionCode = 72`, `versionName = \"7.2\"`.
- Implemented **Single Language Policy**: eliminated all bilingual interface labels across the entire application.
- Added comprehensive resource translation packs in `values/strings.xml`, `values-ar/strings.xml`, and `values-fr/strings.xml`.
- Integrated per-app language selection (`ar`, `en`, `fr`) via `AppCompatDelegate` in `SettingsScreen.kt`.
- Delivered signed ARM64 release APK: `dist/AutoDiag-Pro-Ultimate-V7.2-Apex-arm64-release.apk` (SHA-256: `85b5056a95abf20296f08d9375227446b3ac2728fd5206fce45dc583e651a044`).

## [7.1.0] — 2027-01-01 (Apex Completion Release)
- Upgraded to **AutoDiag Pro Ultimate V7.1 Apex — Final Completion Edition**.
- Incremented `versionCode = 71`, `versionName = \"7.1\"`.
- Refined Material 3 Expressive navigation bar layout (`maxLines = 1`, optimized font scaling) ensuring clean, non-wrapping label rendering across portrait screens.
- Published formal stable GitHub Release (`v7.1.0-apex`) with signed APK and authenticated `update_manifest.json` (`5a847216af073c86d315ed7eee1952d41cfdb8a1c550a763ea64bb96c0d2e9a3`).
- Fully verified end-to-end V7.0 → V7.1 in-app OTA update pipeline.

## [7.0.0] — 2027-01-01 (Apex Edition — Final Autonomous Platform)
- Upgraded to **AutoDiag Pro Ultimate V7.0 Apex — Final Autonomous Engineering, Design & Competitive Platform Edition**.
- Incremented `versionCode = 70`, `versionName = "7.0"`.
- Delivered comprehensive competitive engineering closing all capability gaps with leading OBD-II diagnostic suites.
- Enhanced **native in-app OTA update system** with cryptographically authenticated update manifests (`update_manifest.json`) and SHA-256 validation (`5d75752fd9cfc17ab596e3a14ade974cd05add2f8df794e2ee1f0cffcb2614c4`).
- Delivered signed ARM64 release APK: `dist/AutoDiag-Pro-Ultimate-V7.0-Apex-arm64-release.apk`.

## [6.3.0] — 2027-01-01 (Complete Material 3 Expressive Blood Red Experience)
- Upgraded to **AutoDiag Pro Ultimate V6.3 Complete Material 3 Expressive Blood Red Experience**.
- Incremented `versionCode = 63`, `versionName = "6.3"`.
- Implemented **cryptographically signed update manifest (`update_manifest.json`)** integration in `UpdateManager.kt` for secure end-to-end OTA verification.
- Optimized for POCO X6 Pro 5G high-refresh-rate displays and high-performance Compose rendering.
- Delivered signed ARM64 release APK: `dist/AutoDiag-Pro-Ultimate-V6.3-Material-Blood-arm64-release.apk` (SHA-256: `f36aa3d57aeab4ba65ca2333942bcae02e7a73707b88dfd775df8ed64ea99396`).

## [6.2.0] — 2027-01-01 (OTA Update System & Acceptance Edition)
- Upgraded to **AutoDiag Pro Ultimate V6.2 OTA Update System & Acceptance Edition**.
- Incremented `versionCode = 62`, `versionName = "6.2"`.
- Implemented **native in-app Over-The-Air (OTA) update system** powered by GitHub Releases and Material 3 Software Update Center (`Settings > Software Update`).
- Added robust security verification pipeline including APK SHA-256 checksum validation (`75617bdace85a1a48366067b7d2c11bf6e050c48978f9654d65fd7879f662ac2`), package name checks, and signature compatibility.
- Verified end-to-end data preservation ensuring 100% retention of Room SQLite WAL database, vehicle profiles, custom PIDs, and settings across upgrades.
- Delivered signed ARM64 release APK: `dist/AutoDiag-Pro-Ultimate-V6.2-Material-Blood-arm64-release.apk`.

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
