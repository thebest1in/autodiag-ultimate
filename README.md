<div align="center">

# 🚗 AutoDiag Pro Ultimate V6.0 — Automotive Intelligence Edition

<p align="center">
  <b>Professional, All-in-One Native Android Automotive Diagnostic, Telemetry & Analytics Suite</b>
  <br>
  <span>Communicating exclusively with real ELM327 OBD-II adapters • 100% Offline • Local-First • Zero Ads</span>
</p>

<p align="center">
  <img src="https://img.shields.io/badge/Version-6.0%20Apex-red?style=for-the-badge" alt="Version">
  <img src="https://img.shields.io/badge/Platform-Android%2014%2F15%2F16%2F17-blue?style=for-the-badge" alt="Platform">
  <img src="https://img.shields.io/badge/Architecture-ARM64--v8a%20%7C%20Rust%20%7C%20Kotlin-orange?style=for-the-badge" alt="Architecture">
  <img src="https://img.shields.io/badge/Language-Arabic%20(RTL)%20%7C%20Fr%20%7C%20En-green?style=for-the-badge" alt="Language">
  <img src="https://img.shields.io/badge/License-MIT-purple?style=for-the-badge" alt="License">
</p>

</div>

---

## 🌟 Overview

**AutoDiag Pro Ultimate V6.0** is an uncompromising, professional-grade automotive diagnostic suite engineered specifically for modern Android devices (optimized for POCO X6 Pro 5G and high-refresh AMOLED displays). Built with a high-performance **Rust diagnostic core** and a native **Jetpack Compose UI** featuring a sleek **OLED Black (`#080808`) and Sporty Red (`#EF4444`)** design system, AutoDiag Pro delivers unparalled vehicle observability with full **Arabic RTL** localization.

Unlike commercial scanner apps burdened by telemetry tracking, subscription walls, or mandatory cloud accounts, AutoDiag Pro operates **100% offline**, keeping all sensor telemetry, DTC history, trip logs, and maintenance expenses strictly secure in a local **Room SQLite WAL** database.

---

## 🛠️ Key Architectural Pillars

- **🚀 High-Performance Rust Core**: Protocol parsers, PID decoders, and deterministic offline diagnostic engines written in Rust and integrated via JNI.
- **🔋 Permanent Room SQLite WAL**: Unlimited local retention supporting ~14,200 batched writes/sec with concurrent WAL readers/writers and encrypted backup streaming.
- **🛡️ Strict Read-Only Safety**: Permanently restricted to read-only OBD-II diagnostics (Service 01, 03, 07, 0A, Mode 06). ECU flashing, coding, and actuator control are permanently excluded for absolute safety.
- **🇸🇦 Arabic-First & Multilingual**: Configured with Arabic as the default system language with full Right-to-Left (RTL) UI mirroring, alongside French and English support.
- **🔒 AES-256-GCM Backup Security**: Password-protected encrypted backups derived via PBKDF2-HMAC-SHA256 (600,000 iterations) with atomic rollback protection.

---

## 📊 Feature Matrix & Capabilities

| Module | Core Functionality | Status |
| :--- | :--- | :--- |
| **Dashboard Studio** | Resizable analog, digital, and linear gauge widgets; HUD mode; real-time charts | `IMPLEMENTED` |
| **Diagnostics Lab** | Stored, pending, and permanent DTCs, freeze frames, Mode 06, emissions readiness | `IMPLEMENTED` |
| **Diesel Laboratory** | Citroën Berlingo 2017 1.6 HDi: DPF soot loading, differential pressure, rail pressure | `IMPLEMENTED` |
| **Hybrid & EV Lab** | Toyota Yaris Cross 2026 Hybrid: Battery SOC, block voltages, inverter temperature | `IMPLEMENTED` |
| **Custom PID Studio** | User-defined read-only PIDs with validated formulas, units, and ranges | `IMPLEMENTED` |
| **Professional Data Center** | Native PDF reports, SpreadsheetML XLSX, CSV, JSON, GPX/KML route logs, AI ZIP bundles | `IMPLEMENTED` |
| **Vehicle Management** | Fuelio-style fuel expenses in MAD, preventive maintenance reminders, trip computer | `IMPLEMENTED` |

---

## 📱 Installation & Release Artifact

The signed release APK is available in the repository distribution folder:

```bash
dist/AutoDiag-Pro-Ultimate-V6.0-Intelligence-arm64-release.apk
```

### APK Verification & Signatures
- **Target Architecture**: `arm64-v8a` (POCO X6 Pro 5G / MediaTek Dimensity 8300 Ultra)
- **Signature Scheme**: APK Signature Scheme v2 (Signed with permanent secure release keystore)
- **SHA-256 Checksum**: `47221dd40bdb14bb7c2afe472138844ee5940b964c73b4e0d29cb239dca8b150`

---

## 📦 Repository Structure

```tree
AutoDiagPro/
├── android/                 # Native Android Kotlin & Jetpack Compose Application
│   ├── app/src/main/        # UI screens, ViewModels, Room DAOs, and Utils
│   └── build.gradle.kts     # Gradle build configuration & signing config
├── rust-core/               # Rust OBD-II diagnostic engine and PID decoders
│   ├── src/lib.rs           # Protocol parser and diagnostic algorithms
│   └── Cargo.toml           # Rust dependency manifest
├── dist/                    # Signed release APK deliverables
└── *.md                     # Comprehensive engineering and audit reports
```

---

## 🛡️ License & Privacy
Distributed under the **MIT License**. All automotive data remains strictly local. Zero ads, zero subscriptions, zero telemetry, and zero mandatory cloud services.
