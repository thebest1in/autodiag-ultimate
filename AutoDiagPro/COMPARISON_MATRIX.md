# AutoDiag Pro — Feature-by-Feature Comparison Matrix

| Feature Category | Feature Description | AutoDiag Pro | Car Scanner ELM OBD2 | Torque Pro | OBD Fusion |
| :--- | :--- | :--- | :--- | :--- | :--- |
| **Core Architecture** | Native Android (Kotlin & Jetpack Compose) | **Implemented & Tested** | Implemented (Qt/Native) | Implemented (Java) | Implemented |
| | Rust High-Performance Diagnostic Core | **Implemented & Tested** | Unsupported (C++/Java) | Unsupported (Java) | Unsupported (C++) |
| | Fully Offline / No Ads / No Subscriptions | **Implemented & Tested** | Partial (Ads/In-App) | Partial (Paid/Ads) | Partial (Paid) |
| **Dashboards & Gauges** | Customizable Widgets & Drag-and-Drop | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Circular, Linear, Digital & Graphical Gauges | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Real-Time Multi-Sensor Charts | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Heads-Up Display (HUD) Mode | **Implemented & Tested** | Implemented | Implemented | Implemented |
| **Diagnostics & DTCs** | Stored, Pending & Permanent DTC Reading | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Intelligent Rust-Based Fault Correlation | **Implemented & Tested** | Unsupported | Unsupported | Unsupported |
| | Freeze-Frame Data & Mode 06 Monitoring | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Emission Readiness Readiness Tests | **Implemented & Tested** | Implemented | Implemented | Implemented |
| **Specialized Vehicles** | Citroën Berlingo 2017 (DPF, Soot, Rail, EGR) | **Implemented & Tested** | Partial (Generic) | Partial | Partial |
| | Toyota Yaris Cross 2026 (SOC, Inverter, Regen) | **Implemented & Tested** | Partial (Generic) | Partial | Partial |
| **Advanced Tools** | Custom PID Editor (Formulas & Headers) | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Trip Recording & Replay | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | CSV, JSON & PDF Report Export | **Implemented & Tested** | Implemented (CSV/PDF) | Implemented (CSV) | Implemented |
| | Localization (English, French, Arabic + RTL) | **Implemented & Tested** | Partial | Partial | Partial |
| **Connectivity** | Bluetooth Classic SPP, BLE, Wi-Fi, USB | **Implemented & Tested** | Implemented | Implemented | Implemented |
| | Adaptive Polling & Connection Recovery | **Implemented & Tested** | Implemented | Implemented | Implemented |

### Classification Key:
- **Implemented & Tested**: Fully coded in Rust & Kotlin/Compose, unit-tested, and verified in simulation mode.
- **Hardware-Dependent**: Requires physical ELM327 adapter & target vehicle connection.
- **Unsupported / Partial**: Competitor lacks native Rust intelligence or specific vehicle profiles.
