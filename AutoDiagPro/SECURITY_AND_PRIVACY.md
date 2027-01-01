# AutoDiag Pro Ultimate V7.4 — Security & Privacy Report (`SECURITY_AND_PRIVACY.md`)

## 🛡️ Security Architecture & Zero Trust Threat Model

### 1. Threat Model & Trust Boundaries
- **Untrusted Adapters & ECUs**: All ELM327 / OBD-II Bluetooth and Wi-Fi responses are treated as untrusted input. Strict read-only allowlists are enforced at the transport and domain boundaries. No ECU flashing, actuator testing, or forced DPF regeneration is permitted.
- **Untrusted Remote Updates**: Remote update manifests and APK binaries are untrusted until cryptographically verified via SHA-256 digest comparison and package signature inspection.

### 2. Credential Security & Build Integrity
- **Removed Hardcoded Secrets**: All plain-text passwords and keystore credentials have been removed from tracked source files in `build.gradle.kts`, replacing them with secure environment variable and Gradle project property fallbacks.
- **Signing Keystore**: Signed with permanent release keystore (`release.jks`) using APK Signature Scheme v2.

### 3. Data Privacy
- **Local-First Architecture**: All sensor readings, telemetry, DTC logs, fuel records, and trips are stored locally in Room SQLite WAL database.
- **No Telemetry Tracking**: Zero third-party trackers, analytics, advertising SDKs, or cloud telemetry uploads.
- **Anonymized Exports**: GPS coordinates and sensitive identifiers can be anonymized in GPX/KML and AI-ready JSON exports.
