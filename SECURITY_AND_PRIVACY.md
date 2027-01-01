# AutoDiag Pro Ultimate V3.0 — Security & Privacy (`SECURITY_AND_PRIVACY.md`)

## 1. Local Data Sovereignty
- All automotive telemetry, DTC history, trips, and expenses remain strictly in application-private Room SQLite storage.
- Zero mandatory cloud accounts, zero subscriptions, zero advertisements, and zero tracking SDKs.

## 2. Production Restrictions
- Zero embedded AI models or AI API keys.
- Read-only vehicle communication enforced at the protocol layer (ECU flashing, coding, and actuator commands are permanently excluded).
- Optional PIN/Biometric protection using Android Keystore.
