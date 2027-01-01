# AutoDiag Pro Ultimate — In-App OTA Update Guide (`OTA_UPDATE_GUIDE.md`)

## 🌐 Overview
AutoDiag Pro Ultimate features a native Over-The-Air (OTA) update system powered by GitHub Releases. Users can check for, download, verify, and install updates directly within the application without manual APK file transfers or Telegram downloads.

---

### 📋 Update Architecture & Workflow

1. **Check for Updates**:
   - The app queries the GitHub Releases API: `https://api.github.com/repos/thebest1in/autodiag-ultimate/releases/latest`.
   - Compares the remote `versionCode` (e.g. `62`) with the currently installed local `versionCode` (`61`).
   - Ensures downgrades or identical versions are rejected automatically.

2. **Download & Progress Monitoring**:
   - Background downloading via coroutine streams.
   - Real-time progress indicators (percentage, downloaded/total size, transfer speed in KB/s, estimated time remaining).

3. **Security & Cryptographic Verification**:
   - Verifies transport over HTTPS.
   - Computes and verifies the **SHA-256 checksum** of the downloaded APK against the expected release manifest.
   - Validates package name (`com.autodiag.pro`) and signing certificate compatibility before launching the installer.

4. **Native Android Installation**:
   - Launches the system PackageInstaller via `FileProvider` (`${applicationId}.fileprovider`) with secure read URI permissions.
   - Requests `REQUEST_INSTALL_PACKAGES` permission when required.
   - Preserves Room SQLite database, user vehicle profiles, custom PIDs, historical telemetry, and settings intact without uninstallation.
