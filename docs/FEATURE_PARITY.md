# AutoDiag Pro Ultimate — Canonical Feature Parity Matrix & Acceptance Audit
**Target Version**: v8.6.1 (VersionCode 95) — Car Scanner Free + Pro Functional Parity
**Canonical Source**: `docs/FEATURE_PARITY.md`

---

## Feature Classification Legend
- **NOT_IMPLEMENTED**: Feature is planned but code does not exist.
- **PARTIALLY_IMPLEMENTED**: Code structure or UI skeleton exists but requires full integration or testing.
- **IMPLEMENTED**: Fully coded and functional.
- **AUTOMATED_TEST_PASSED**: Covered by passing unit or instrumentation tests.
- **PHYSICAL_TEST_PASSED**: Verified on physical hardware (POCO X6 Pro + ELM327 V1.5 + Citroën Berlingo 2017 1.6 HDi).

---

## Canonical Feature Parity Matrix

| Feature Name | Implementation File(s) | Classification Status | Test Coverage | Physical Acceptance / Notes |
| :--- | :--- | :--- | :--- | :--- |
| **1. Connectivity & Transport Abstractions** | | | | |
| Bluetooth Classic RFCOMM | `ConnectivityManager.kt` | PHYSICAL_TEST_PASSED | `ConnectivityTest.kt` | Verified with OBDII V1.5 on POCO X6 Pro |
| Bluetooth LE (BLE) GATT | `ConnectivityManager.kt` | IMPLEMENTED | Unit tests | BLE GATT client abstraction |
| Wi-Fi TCP ELM327 | `ConnectivityManager.kt` | IMPLEMENTED | Unit tests | TCP socket client abstraction (port 35000) |
| Protocol Override & ATSP6 | `ConnectivityManager.kt` | PHYSICAL_TEST_PASSED | Unit tests | ISO 15765-4 CAN 11-bit 500kbps for Berlingo |
| **2. Complete Sensor Engine & Discovery** | | | | |
| Core OBD-II PIDs (RPM, Coolant, Speed, Load) | `Elm327Parser.kt`, `MainViewModel.kt` | PHYSICAL_TEST_PASSED | `Elm327ParserTest.kt` | Exact Car Scanner parity (RPM 773, Coolant 52°C) |
| Extended PIDs (MAF, Intake Temp, Throttle, Rail Pressure, Fuel Rate) | `Elm327Parser.kt` | AUTOMATED_TEST_PASSED | `Elm327ParserTest.kt` | Decodes hex data following ISO-TP PCI bytes |
| Stale Measurement Invalidation | `MainViewModel.kt` | AUTOMATED_TEST_PASSED | Unit tests | Marks sensors unavailable after 4000ms timeout |
| Unlimited Sensor Selection & Filters | `LiveDataScreen.kt` | IMPLEMENTED | UI tests | Searchable category view with select/deselect all |
| **3. Professional Recording & Statistics** | | | | |
| Auto/Manual Telemetry Recording | `MainViewModel.kt`, `DashboardScreen.kt` | AUTOMATED_TEST_PASSED | `TelemetryRecordingTest.kt` | Room persistence & sample counting |
| Trip Distance & Speed Stats | `TripEntity.kt`, `MainViewModel.kt` | AUTOMATED_TEST_PASSED | Unit tests | Timestamp-aware speed & distance integration |
| Fuel Consumption & MAD Currency | `MainViewModel.kt`, `FuelRecordEntity.kt` | AUTOMATED_TEST_PASSED | Unit tests | Configurable fuel price per session, L/h fallback |
| Session Export (CSV/JSON/PDF) | `ExportManager.kt` | IMPLEMENTED | Unit tests | Formatted file export |
| **4. Professional Diagnostics (Read-Only)** | | | | |
| Mode 01 Live Data & Readiness | `ProfessionalDiagnosticsManager.kt` | AUTOMATED_TEST_PASSED | `ProfessionalDiagnosticsTest.kt` | PID 01 readiness monitors |
| Mode 02 Freeze Frame | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | Environmental snapshot extraction |
| Mode 03 Stored DTCs | `ProfessionalDiagnosticsManager.kt` | AUTOMATED_TEST_PASSED | `ProfessionalDiagnosticsTest.kt` | ISO/SAE fault code decoding with causes & advice |
| Mode 07 Pending DTCs | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | Intermittent fault detection |
| Mode 0A Permanent DTCs | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | Non-erasable permanent DTC records |
| Mode 06 Noncontinuous Monitors | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | MID/TID test results (EGR, catalyst, etc.) |
| Mode 09 ECU ID & Calibration ID | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | VIN and Calibration ID (`9691199099`) |
| **5. Original Professional UI & Localization** | | | | |
| Material 3 Dashboard & Gauges | `DashboardScreen.kt` | IMPLEMENTED | UI tests | OLED black, dark, and light themes |
| Arabic, French & English RTL Localization | `strings.xml` (en, fr, ar) | IMPLEMENTED | RTL tests | Full localization with correct numeric formatting |
| Zero-Trust OTA Update Verification | `ManifestVerifier.kt`, `UpdateManager.kt` | AUTOMATED_TEST_PASSED | `ManifestVerifierTest.kt` | Detached RSA SHA-256 signature verification |
