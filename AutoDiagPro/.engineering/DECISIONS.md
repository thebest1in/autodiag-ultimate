# Architectural Decisions (`DECISIONS.md`)

1. **Locale Management**: Use `AppCompatDelegate.setApplicationLocales` backed by `AppCompatActivity` for immediate runtime language selection across Arabic (RTL), English (LTR), and French (LTR).
2. **Background OTA**: Use Android WorkManager (`UpdateDownloadWorker`) with HTTP Range requests for persistent resumable downloads.
3. **Database Persistence**: Room SQLite WAL database with version 4 schema supporting telemetry, trips, DTCs, maintenance, fuel, and custom PIDs.
4. **Build Integrity**: Mandatory clean release builds (`./gradlew clean assembleRelease`) to prevent build caching artifacts and guarantee unique binary digests for every version bump.
