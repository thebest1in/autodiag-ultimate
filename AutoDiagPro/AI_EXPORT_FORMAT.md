# AutoDiag Pro Ultimate V3.0 — AI Export Format (`AI_EXPORT_FORMAT.md`)

## 1. Overview
AutoDiag Pro features dedicated export for external AI analysis (**تصدير البيانات للتحليل بالذكاء الاصطناعي**). It exports a structured ZIP archive containing machine-readable JSON and CSV files along with an offline analysis prompt template (`analysis_prompt.txt`).

## 2. Package Structure
- `manifest.json`
- `vehicle.json`
- `sensor_measurements.csv`
- `diagnostic_trouble_codes.json`
- `trips.csv`
- `fuel_records.csv`
- `maintenance_records.csv`
- `analysis_prompt.txt`
- `checksums.sha256`

## 3. Privacy & Anonymization
VIN, registration numbers, and GPS coordinates are excluded by default to ensure user privacy before sharing with external AI tools (ChatGPT, Claude, Gemini, etc.).
