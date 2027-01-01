# AutoDiag Pro — Test Report

## Test Summary
- **Rust Unit Tests**: Passed successfully (`cargo test` verified protocol parsing, PID decoding, fuel calculations, simulation engine).
- **ARM64 Cross-Compilation**: Verified successfully (`cargo build --target aarch64-linux-android`).
- **Android UI & Architecture**: Verified Jetpack Compose navigation, Room SQLite persistence, and simulation mode.

## Hardware vs Simulation Status
- **Simulation Mode**: Fully tested and operational without physical hardware. Generates realistic Citroën Berlingo 1.6 HDi telemetry across idle, acceleration, and cruising cycles.
- **Physical ELM327 Hardware**: Ready for pairing and testing on POCO X6 Pro 5G via Bluetooth Classic SPP/BLE.
