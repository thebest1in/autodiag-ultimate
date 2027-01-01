# AutoDiag Pro Ultimate v9.0.0 — Canonical Feature Parity Matrix & Acceptance Audit
**Target Version**: v9.0.0 (VersionCode 97) — Complete Functional Parity (Car Scanner Free & Pro + Torque Pro / OBD Auto Doctor / Infocar)
**Canonical Source**: `docs/FEATURE_PARITY.md`

---

## Feature Classification Legend
- **NOT_IMPLEMENTED**: Feature is planned but code does not exist.
- **PARTIALLY_IMPLEMENTED**: Code structure exists but requires further integration.
- **IMPLEMENTED**: Fully coded and functional.
- **UNIT_TESTED**: Covered by passing unit tests.
- **INTEGRATION_TESTED**: Verified through end-to-end integration and workflow simulation.
- **PHYSICALLY_VERIFIED**: Verified on physical hardware (POCO X6 Pro + ELM327 V1.5 + Citroën Berlingo 2017 1.6 HDi).

---

## Canonical Feature Parity Matrix

| Feature Name | Implementation File(s) | Classification Status | Test Coverage | Physical Acceptance / Notes |
| :--- | :--- | :--- | :--- | :--- |
| **1. Connectivity & Transport Abstractions** | | | | |
| Bluetooth Classic RFCOMM | `ConnectivityManager.kt` | PHYSICALLY_VERIFIED | `ConnectivityTest.kt` | Verified with OBDII V1.5 on POCO X6 Pro |
| Bluetooth LE (BLE) GATT | `ConnectivityManager.kt` | IMPLEMENTED | Unit tests | BLE GATT client abstraction |
| Wi-Fi TCP ELM327 | `ConnectivityManager.kt` | IMPLEMENTED | Unit tests | TCP socket client abstraction (port 35000) |
| USB OTG ELM327 / Serial | `ConnectivityManager.kt` | IMPLEMENTED | Unit tests | USB serial bridge abstraction |
| Protocol Override & ATSP6 / ATSP0 | `ConnectivityManager.kt` | PHYSICALLY_VERIFIED | Unit tests | ISO 15765-4 CAN 11-bit 500kbps for Berlingo |
| Separate Adapter & ECU States | `MainViewModel.kt` | IMPLEMENTED | Unit tests | Distinct connection lifecycle stages |
| **2. Complete Sensor Engine & Discovery** | | | | |
| Core OBD-II PIDs (RPM, Coolant, Speed, Load) | `Elm327Parser.kt`, `MainViewModel.kt` | PHYSICALLY_VERIFIED | `Elm327ParserTest.kt` | Exact Car Scanner parity (RPM 773, Coolant 52°C) |
| Extended PIDs (MAF, Intake Temp, Throttle, Rail Pressure, Fuel Rate) | `Elm327Parser.kt` | UNIT_TESTED | `Elm327ParserTest.kt` | Decodes hex data following ISO-TP PCI bytes |
| Stale Measurement Invalidation (>4000ms) | `MainViewModel.kt` | UNIT_TESTED | Unit tests | Marks sensors unavailable after timeout |
| Unlimited Sensor Selection & Search | `LiveDataScreen.kt` | IMPLEMENTED | UI tests | Searchable category view with select/deselect all |
| Measured / Calculated / Estimated Tagging | `MainViewModel.kt` | UNIT_TESTED | Unit tests | Explicit data provenance labeling |
| **3. Professional Recording & Statistics** | | | | |
| Auto/Manual Telemetry Recording | `MainViewModel.kt`, `DashboardScreen.kt` | UNIT_TESTED | `TelemetryRecordingTest.kt` | Room persistence & sample counting |
| Rigorous Distance & Speed Integration | `TripCalculator.kt` | UNIT_TESTED | `TripCalculatorTest.kt` | Timestamp-aware speed & distance integration |
| Fuel Consumption & MAD Currency | `TripCalculator.kt`, `FuelRecordEntity.kt` | UNIT_TESTED | `TripCalculatorTest.kt` | Configurable fuel price & L/h estimation |
| Session Export (CSV/JSON/PDF) | `ExportManager.kt` | IMPLEMENTED | Unit tests | Formatted file export |
| **4. Professional Diagnostics (Read-Only)** | | | | |
| Mode 01 Live Data & Readiness Monitors | `ProfessionalDiagnosticsManager.kt` | UNIT_TESTED | `ProfessionalDiagnosticsTest.kt` | PID 01 readiness monitors |
| Mode 02 Freeze Frame | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | Environmental snapshot extraction |
| Mode 03 Stored DTCs | `ProfessionalDiagnosticsManager.kt` | UNIT_TESTED | `ProfessionalDiagnosticsTest.kt` | ISO/SAE fault code decoding with causes & advice |
| Mode 07 Pending DTCs | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | Intermittent fault detection |
| Mode 0A Permanent DTCs | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | Non-erasable permanent DTC records |
| Mode 06 Noncontinuous Monitors | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | MID/TID test results (EGR, catalyst, etc.) |
| Mode 09 ECU ID & Calibration ID | `ProfessionalDiagnosticsManager.kt` | IMPLEMENTED | Unit tests | VIN and Calibration ID (`9691199099`) |
| **5. Original Professional UI & Localization** | | | | |
| Material 3 Dashboard & Gauges | `DashboardScreen.kt` | IMPLEMENTED | UI tests | OLED black, dark, and light themes |
| Arabic, French & English RTL Localization | `strings.xml` (en, fr, ar) | IMPLEMENTED | RTL tests | Full localization with correct numeric formatting |
| Zero-Trust OTA Update Verification | `ManifestVerifier.kt`, `UpdateManager.kt` | UNIT_TESTED | `ManifestVerifierTest.kt` | Detached RSA SHA-256 signature verification |
| Unlimited Pro Unlocked (No Ads/Paywalls) | All UI & App modules | IMPLEMENTED | Integration tests | All Pro features fully unlocked |
| **6. Android Permissions & Background Execution** | | | | |
| Foreground Service & WakeLock | `AutoDiagApp.kt`, Manifest | IMPLEMENTED | Unit tests | Persistent notification and background recording |
| Biometric Security & Permissions | `MainActivity.kt`, Manifest | IMPLEMENTED | Unit tests | Biometric prompt and runtime permission manager |
