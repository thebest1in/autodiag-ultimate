# AutoDiag Pro Ultimate V3.0 — Database Schema (`DATABASE_SCHEMA.md`)

## Overview
AutoDiag Pro uses **Room SQLite** for permanent, high-performance local automotive data recording. Write-Ahead Logging (WAL) is enabled for concurrent read/write operations without blocking ECU polling or UI rendering.

## Logical Entities & Tables

### 1. `vehicles`
Stores registered vehicles with identification and profile metadata.
- `id` (INTEGER, PRIMARY KEY, AUTOINCREMENT)
- `vin` (TEXT, UNIQUE)
- `make` (TEXT)
- `model` (TEXT)
- `year` (INTEGER)
- `engine` (TEXT)
- `fuel_type` (TEXT)
- `mileage_km` (REAL)
- `created_at` (INTEGER)

### 2. `dtc_history`
Stores stored, pending, and permanent Diagnostic Trouble Codes (DTCs).
- `id` (INTEGER, PRIMARY KEY, AUTOINCREMENT)
- `vehicle_id` (INTEGER)
- `code` (TEXT)
- `system` (TEXT)
- `description` (TEXT)
- `possible_causes` (TEXT)
- `recommended_inspection` (TEXT)
- `severity` (TEXT)
- `timestamp` (INTEGER)

### 3. `sensor_measurements`
Stores historical and real-time sensor telemetry.
- `id` (INTEGER, PRIMARY KEY, AUTOINCREMENT)
- `vehicle_id` (INTEGER)
- `sensor_code` (TEXT)
- `sensor_name` (TEXT)
- `raw_value` (TEXT)
- `unit` (TEXT)
- `source` (TEXT)
- `timestamp` (INTEGER)

### 4. `trips`
Stores automatically recorded driving trips and fuel consumption metrics.
- `id` (INTEGER, PRIMARY KEY, AUTOINCREMENT)
- `vehicle_id` (INTEGER)
- `start_time` (INTEGER)
- `end_time` (INTEGER)
- `distance_km` (REAL)
- `avg_speed_kmh` (REAL)
- `max_speed_kmh` (REAL)
- `fuel_used_liters` (REAL)
- `estimated_cost_mad` (REAL)

### 5. `fuel_records` & `maintenance_records`
Stores refueling events, fuel prices in MAD, and preventive maintenance logs.
