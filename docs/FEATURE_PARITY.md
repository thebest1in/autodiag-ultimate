# AutoDiag Pro Ultimate — Feature Parity Matrix & Functional Gap Analysis
**Target Version**: v9.0 (Car Scanner Free + Pro Functional Parity)
**Current Version**: v8.5.7 (VersionCode 92)
**Target Hardware Baseline**: POCO X6 Pro (Android), Citroën Berlingo 2017 1.6 HDi Diesel (ISO 15765-4 CAN 11-bit 500kbps / ATSP6), Generic ELM327 V1.5 Bluetooth Classic.

---

## Executive Functional Gap Analysis

AutoDiag Pro Ultimate is engineered to provide complete, independent, read-only automotive diagnostic capabilities matching Car Scanner Free and Pro editions without advertisements, subscriptions, or cloud dependencies. 

This document tracks the phased implementation roadmap, feature completeness, architectural parity, test coverage, and physical hardware acceptance status across all five development phases.

---

## Comprehensive Feature Parity Matrix

| Feature Name | Existing Implementation (v8.5.7) | Missing Functionality | Required Changes for v9.0 Parity | Test Coverage | Physical Acceptance Status |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Phase 1: Stabilization & Core Telemetry** | | | | | |
| Bluetooth Classic RFCOMM Connection | Fully implemented (`ConnectivityManager.kt`, BLUETOOTH_CONNECT/SCAN permissions, retry & timeout logic) | BLE & Wi-Fi transports | Add BLE (GATT) and Wi-Fi ELM327 (TCP/UDP) socket connectors | Unit tests (`ConnectivityManagerTest`) | **Passed** (POCO X6 Pro + ELM327 V1.5) |
| ELM327 Initialization & ATSP6 | Implemented (`ATZ`, `ATE0`, `ATL0`, `ATS0`, `ATH1`, `ATSP6`) | Advanced adaptive timing (ATAT2) and custom baud rates | Add adaptive timing & baud rate configuration settings | Unit tests (`Elm327ParserTest`) | **Passed** (Citroën Berlingo 2017 1.6 HDi) |
| Core OBD-II Sensor Decoding | Implemented (`Elm327Parser.kt`: RPM, Coolant, Load, Speed, MAP, Voltages) | Extended Mode 01 PIDs and proprietary manufacturer PIDs | Implement full Mode 01 supported PID bitmask discovery & decoding | Unit tests (`Elm327ParserTest`) | **Passed** (Regression fixtures verified) |
| Stale Measurement Invalidation | Live polling active with timestamp tracking | Automatic invalidation timeout for disconnected sensors | Add timestamp age check to mark stale readings as `available = false` | Unit & ViewModel tests | **In Progress (Phase 1)** |
| History CRUD & Recording Workflows | Room database entities & DAO operations | Real-time start/stop recording UI & export tools | Add recording controls, session playback, CSV/JSON export | Room DB tests | **In Progress (Phase 1)** |
| **Phase 2: Standard OBD-II Parity** | | | | | |
| Dynamic Supported PID Discovery | Basic Mode 01 PID queries (`0100`, `0120`, `0140`, etc.) | Full bitmask parsing for PIDs 00 through E0 | Parse supported PID bitmasks dynamically to populate sensor catalog | Integration tests | Pending Phase 2 |
| Stated, Pending & Permanent DTCs | Mode 03 stored DTC decoding (`ProfessionalDiagnosticsManager.kt`) | Mode 07 pending and Mode 0A permanent DTC decoding | Implement Mode 07 and Mode 0A decoders with full recommendation database | Diagnostic unit tests | Pending Phase 2 |
| Freeze-Frame Information | Basic structure | Full Mode 02 freeze-frame snapshot decoder | Implement Mode 02 parameter extraction for freeze frames | Parser unit tests | Pending Phase 2 |
| Readiness & Emission Monitors | Mode 01 PID 01 readiness status | Complete test evaluation for spark/compression ignition monitors | Implement Readiness monitor decoder (MIL status, DTC count, test results) | Parser unit tests | Pending Phase 2 |
| Mode 06 Noncontinuous Monitors | Basic test structure | Full MID and TID decoding (e.g. EGR MID 31 / TID 87, Manufacturer MIDs) | Implement Mode 06 test result decoder with limits & pass/fail status | Unit tests | Pending Phase 2 |
| Mode 09 ECU Identifiers & VIN | Basic VIN extraction | Calibration ID (`9691199099`) and CVN retrieval | Implement Mode 09 PID 02 (VIN), PID 04 (Calibration ID), PID 06 (CVN) | Parser unit tests | Pending Phase 2 |
| **Phase 3: Professional Parity & Analytics** | | | | | |
| Customizable Dashboard Layouts | Fixed Compose grid layout | Drag-and-drop / customizable widget positioning | Implement grid customization state and persistent layout storage | UI Compose tests | Pending Phase 3 |
| Digital & Analog Gauges | Text-based gauge widgets | Circular progress gauges, needle meters, bar graphs | Implement custom Jetpack Compose canvas gauges | UI tests | Pending Phase 3 |
| Real-Time Charts | None | Multiple scrolling real-time telemetry charts | Implement MPAndroidChart / Compose canvas charts for live sensor history | UI tests | Pending Phase 3 |
| Custom PID Editor | Entity and DAO support | In-app formula builder with mathematical expression parser | Implement expression evaluator for custom PIDs with syntax validation | Unit tests | Pending Phase 3 |
| Trip Statistics & Fuel Costs | Fuel record entities | Distance, duration, average speed, fuel consumption, cost in MAD | Implement trip analyzer calculating consumption & cost from fuel records | Unit tests | Pending Phase 3 |
| Acceleration Measurements | None | 0-100 km/h, 1/4 mile timer | Implement GPS/OBD speed-based acceleration timer with safety warnings | Integration tests | Pending Phase 3 |
| PDF/CSV Export | None | Export diagnostics, trip logs, and sensor graphs to PDF and CSV | Implement PDF document generator and CSV file writer | Unit tests | Pending Phase 3 |
| **Phase 4: Manufacturer-Specific Diagnostics** | | | | | |
| Citroën Berlingo (1.6 HDi) | Diesel profile & basic PIDs | EGR position, DPF regeneration status, turbo pressure, rail pressure | Implement PSA/Citroën specific UDS / OBD PIDs with physical verification | Integration tests | Pending Phase 4 |
| Toyota Yaris Cross (Hybrid) | Hybrid profile & basic PIDs | Hybrid battery SOC, block voltages, temperatures, inverter params | Implement Toyota hybrid proprietary PIDs with physical verification | Integration tests | Pending Phase 4 |
| **Phase 5: Ultimate UI, Localization & Release** | | | | | |
| Car Scanner-Inspired UI | Material 3 Dashboard & Navigation | Home screen feature grid, separate adapter/ECU state indicators | Refine main navigation and dashboard widgets to match pro UX | UI tests | Pending Phase 5 |
| Multilingual RTL Localization | English, French, Arabic string resources | Full RTL formatting for numbers, negative values, and units | Audit all Compose layouts for `LocalLayoutDirection` and number formatting | UI tests | Pending Phase 5 |
| Zero-Trust OTA & Release Pipeline | v8.5.7 release, signed APK, detached RSA manifest verification | Automated release pipeline checks | Maintain signed release manifests and SHA-256 integrity verification | Pipeline tests | Pending Phase 5 |

---

## Phased Implementation Strategy

1. **Phase 1 (Current)**: Stabilization, stale measurement invalidation, core telemetry validation against Car Scanner reference, and history recording workflows.
2. **Phase 2**: Standard OBD-II functional parity (Modes 01, 02, 03, 06, 07, 09, supported PID bitmasks).
3. **Phase 3**: Professional parity (custom dashboards, charts, custom PID editor, trip stats, MAD fuel costs, PDF/CSV export).
4. **Phase 4**: Manufacturer-specific diagnostics (Citroën Berlingo 1.6 HDi diesel/DPF parameters & Toyota Yaris Cross Hybrid battery telemetry).
5. **Phase 5**: Ultimate UI polish, Arabic/French/English RTL localization, and final v9.0 production release.
