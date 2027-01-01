# PID Source Registry & Validation Evidence

This registry documents all ECU addresses, PID identifiers, scaling formulas, offsets, units, and validation evidence for standard OBD-II and manufacturer-specific diagnostics (Citroën Berlingo 1.6 HDi & Toyota Yaris Cross Hybrid).

## Standard OBD-II PIDs (Mode 01)
- **0104 (Engine Load)**: Formula `A * 100 / 255`, Unit `%`, Source: SAE J1979 / ISO 15031-5, ECU: Engine Control Unit (0x7E0), Provenance: MEASURED.
- **0105 (Coolant Temperature)**: Formula `A - 40`, Unit `°C`, Source: SAE J1979, ECU: 0x7E0, Provenance: MEASURED.
- **010C (Engine RPM)**: Formula `((A * 256) + B) / 4`, Unit `rpm`, Source: SAE J1979, ECU: 0x7E0, Provenance: MEASURED.
- **010F (Intake Air Temperature)**: Formula `A - 40`, Unit `°C`, Source: SAE J1979, ECU: 0x7E0, Provenance: MEASURED.
- **0110 (MAF Air Flow)**: Formula `((A * 256) + B) / 100`, Unit `g/s`, Source: SAE J1979, ECU: 0x7E0, Provenance: MEASURED.
- **0111 (Throttle Position)**: Formula `A * 100 / 255`, Unit `%`, Source: SAE J1979, ECU: 0x7E0, Provenance: MEASURED.

## Manufacturer-Specific Diagnostics (Citroën Berlingo / PSA & Toyota Hybrid)
- **Unverified Manufacturer PIDs (Mode 22)**: All non-standard PIDs (e.g. DPF soot load, hybrid block voltages, internal resistance) without verified protocol fixtures or public manufacturer specification sheets are marked `UNAVAILABLE` (`N/A`) to prevent unvalidated estimation or heuristic fabrication.
- **Hardware Validation Status (T145)**: Physical verification on actual Citroën Berlingo 1.6 HDi and Toyota Yaris Cross Hybrid vehicles remains `BLOCKED` pending physical adapter hardware connection.
