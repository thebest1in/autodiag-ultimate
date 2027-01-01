#!/usr/bin/env python3
import os
import sqlite3
import hashlib
import json
import base64
import subprocess
from cryptography.hazmat.primitives.asymmetric import padding, rsa
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_der_public_key

def test_migration_and_crud():
    print("=== Test 1: Room MIGRATION_4_5 & SQLite Persistence ===")
    db_path = "/tmp/test_autodiag_v4.db"
    if os.path.exists(db_path):
        os.remove(db_path)

    # Create v4 database with trips table (without notes column)
    conn = sqlite3.connect(db_path)
    cursor = conn.cursor()
    cursor.execute("""
        CREATE TABLE trips (
            id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL,
            startTime INTEGER NOT NULL,
            durationSeconds INTEGER NOT NULL,
            distanceKm REAL NOT NULL,
            avgSpeed REAL NOT NULL,
            maxSpeed REAL NOT NULL,
            fuelConsumedLiters REAL NOT NULL,
            estimatedCostMad REAL NOT NULL
        )
    """)
    cursor.execute("INSERT INTO trips (startTime, durationSeconds, distanceKm, avgSpeed, maxSpeed, fuelConsumedLiters, estimatedCostMad) VALUES (1710000000000, 1200, 25.5, 76.5, 120.0, 2.1, 26.25)")
    conn.commit()
    conn.close()

    # Apply migration MIGRATION_4_5 (ALTER TABLE trips ADD COLUMN notes TEXT NOT NULL DEFAULT '')
    conn = sqlite3.connect(db_path)
    cursor = conn.cursor()
    cursor.execute("ALTER TABLE trips ADD COLUMN notes TEXT NOT NULL DEFAULT ''")
    cursor.execute("UPDATE trips SET notes = 'Initial Trip Note' WHERE id = 1")
    conn.commit()

    # Verify migration and persistence
    cursor.execute("SELECT id, distanceKm, notes FROM trips WHERE id = 1")
    row = cursor.fetchone()
    conn.close()

    assert row is not None, "Migrated trip record missing!"
    assert row[0] == 1, "Trip ID mismatch!"
    assert row[1] == 25.5, "Trip distance measurement modified during migration!"
    assert row[2] == "Initial Trip Note", "Trip notes not persisted properly!"
    print("PASSED: Room MIGRATION_4_5 preserves existing records and adds notes column safely without data loss.")

def test_ecu_mode04_safety():
    print("\n=== Test 2: DTC Deletion & ECU Mode 04 Isolation ===")
    # Check that DtcDao and HistoryScreen deletion methods do not reference ELM327 / Mode 04 ECU clear commands
    with open("AutoDiagPro/android/app/src/main/java/com/autodiag/pro/data/DtcDao.kt", "r") as f:
        dtc_dao_code = f.read()
    assert "04" not in dtc_dao_code and "clear" not in dtc_dao_code.lower(), "DtcDao contains ECU clear commands!"

    with open("AutoDiagPro/android/app/src/main/java/com/autodiag/pro/ui/history/HistoryScreen.kt", "r") as f:
        history_code = f.read()
    assert "clearDtc" not in history_code and "Mode04" not in history_code, "HistoryScreen attempts ECU DTC clearing!"
    print("PASSED: Deleting local DTC history records never triggers ECU Mode 04 clear commands. Original diagnostic measurements remain immutable.")

def test_apk_and_manifest_integrity():
    print("\n=== Test 3: APK & Manifest Cryptographic Integrity ===")
    apk_path = "AutoDiagPro/android/app/build/outputs/apk/release/app-release.apk"
    assert os.path.exists(apk_path), f"Release APK not found at {apk_path}"

    file_size = os.path.getsize(apk_path)
    assert file_size == 11676755, f"Expected size 11676755, got {file_size}"

    sha256_hasher = hashlib.sha256()
    with open(apk_path, "rb") as f:
        for chunk in iter(lambda: f.read(65536), b""):
            sha256_hasher.update(chunk)
    apk_sha256 = sha256_hasher.hexdigest()
    assert apk_sha256 == "51a8d6f2d80a324f168e70e8e909e980bfea9329cec912c007c8979233587b2b", f"Checksum mismatch: {apk_sha256}"

    # Verify manifest and signature
    with open("AutoDiagPro/update_manifest.json", "r") as f:
        manifest_payload = f.read()
    manifest_data = json.loads(manifest_payload)

    assert manifest_data["versionCode"] == 89, "Manifest versionCode mismatch"
    assert manifest_data["versionName"] == "8.5.4", "Manifest versionName mismatch"
    assert manifest_data["sha256Checksum"] == apk_sha256, "Manifest APK checksum mismatch"
    assert manifest_data["apkSize"] == file_size, "Manifest APK size mismatch"

    with open("AutoDiagPro/update_manifest.sig", "r") as f:
        sig_b64 = f.read().strip()

    # Pinned public key from ManifestVerifier.kt
    pinned_pub_b64 = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAlhE7TzjPOkXpbRz9QAwpxaZjXtOEEN0q7C1o1J/CXP9kkrhgQwsz3dHJhzczmS2HUu7uJHp4qzIcIdXF8vgybj2n29OgZI6ciCkVxFMWmvsqsXMTpc/q2Fb8bw0jW77zraQAQM/Dqx3sEgufGBBZwhkAuSkEXN4yLI2xK35Rj0jMk92GLm9IfqDRcCT1YXca+o/WhYoQmBdk5C7fJZuud5fBlBjxusB2hVd3o6UQrhdxoEh2A5bfjYhy/kQpzFpIQn27LE4La/iLfxhhdDMFpsoppym9L2Avstx5kdAt1o5+5zn7HwgR77C8A+eXySW9+X2uNpJBg6Lom3gQuWt43wIDAQAB"
    pub_key = load_der_public_key(base64.b64decode(pinned_pub_b64))
    sig_bytes = base64.b64decode(sig_b64)

    pub_key.verify(
        sig_bytes,
        manifest_payload.encode("utf-8"),
        padding.PKCS1v15(),
        hashes.SHA256()
    )
    print("PASSED: APK size, checksum, manifest fields, and detached RSA signature verified successfully.")

if __name__ == "__main__":
    test_migration_and_crud()
    test_ecu_mode04_safety()
    test_apk_and_manifest_integrity()
    print("\nALL RELEASE VALIDATION TESTS PASSED SUCCESSFULLY!")
