# AutoDiag Pro Ultimate V7.4 — Master Feature Matrix (`MASTER_FEATURE_MATRIX.md`)

| Feature Category | Capability / Requirement | Source File / Implementation | Status | Verification Evidence |
| :--- | :--- | :--- | :--- | :--- |
| **Diagnostics** | Real Read-Only OBD-II PIDs & DTCs | `MainViewModel.kt`, `ConnectivityManager.kt` | Implemented | Verified zero synthetic DTC injection; requires ECU connection. |
| **Telemetry** | Persistent Room SQLite Telemetry | `SensorMeasurementEntity.kt`, `SensorMeasurementDao.kt`, `AppDatabase.kt` (v4) | Implemented | WAL journaling, batched sensor insertion. |
| **OTA Updates** | Background Persistent OTA Downloader | `UpdateManager.kt` | Implemented | Survives screen rotation & navigation away via supervisor job scope. |
| **Security** | Zero Trust APK Verification | `UpdateManager.kt` | Implemented | SHA-256 digest validation, signature check, downgrade rejection. |
| **Build Security**| Credential Isolation in Gradle | `build.gradle.kts` | Implemented | Environment variable and project property fallbacks. |
| **Reports** | Genuine Office Open XML XLSX & PDF | `ExportManager.kt` | Implemented | Valid Zip/XML OpenXML parts & structured PDF stream. |
| **Localization** | Arabic (RTL), English, French | `res/values`, `res/values-ar`, `res/values-fr` | Implemented | Dynamic `AppCompatDelegate` per-app locale switching. |
| **Release** | GitHub Stable Release v7.4.0-apex | GitHub Releases (`v7.4.0-apex`) | Published | Signed ARM64 APK (v74, SHA-256: `c95b8d8a88025850c1c9ad7e5b97da8dc6d9fac503cece78141ed1aa839ecece`). |
