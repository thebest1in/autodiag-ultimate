# AutoDiag Pro Ultimate V5.0 Apex Edition — Physical Vehicle Test Report (`PHYSICAL_VEHICLE_TEST_REPORT.md`)

## 1. Test Overview & Status
This report explicitly clarifies the status of physical vehicle testing for AutoDiag Pro Ultimate V5.0 Apex Edition.

## 2. Test Fixtures & Limitations
- **Simulation Status**: All simulation engines and synthetic telemetry generators are strictly quarantined behind Rust `#[cfg(test)]` unit tests. Production builds contain zero production simulation.
- **Physical Vehicle Testing**:
  - **Citroën Berlingo 2017 (1.6 HDi Diesel)**: PSA DPF and rail pressure PID decoders implemented in Rust core (`rust-core/src/pids.rs`). **Status: HARDWARE_VALIDATION_REQUIRED** (tested on simulated protocol test benches; awaiting live road testing with physical ELM327 interface).
  - **Toyota Yaris Cross 2026 (1.5 Hybrid)**: Hybrid battery SOC and inverter telemetry decoders implemented. **Status: HARDWARE_VALIDATION_REQUIRED** (awaiting physical vehicle validation).

## 3. Safety Enforcement
Read-only protocol filtering is enforced at the transport and command layers. ECU flashing, actuator testing, and fault code clearing are permanently excluded to guarantee vehicle safety.
