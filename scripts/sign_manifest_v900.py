import json
import base64
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_pem_private_key

manifest_data = {
    "versionName": "9.0.0",
    "versionCode": 97,
    "packageName": "com.autodiag.pro",
    "apkUrl": "https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.0.0/app-release.apk",
    "apkSize": 11697271,
    "sha256Checksum": "57f1475e1f316bbad214b797972c3d8f4721e324a4c371a1d80de7d2ffdef249",
    "certFingerprint": "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03",
    "publishedAt": "2027-01-01T18:15:00Z",
    "releaseNotes": "AutoDiag Pro Ultimate v9.0.0 (versionCode 97) — Complete Functional Parity. Delivers comprehensive parity with Car Scanner Free/Pro + Torque Pro / OBD Auto Doctor / Infocar. Features multi-transport connectivity (Bluetooth Classic, BLE, Wi-Fi TCP, USB OTG), complete PID sensor engine, rigorous timestamp-based trip integration (TripCalculator), professional diagnostics (Modes 01, 02, 03, 06, 07, 09, 0A), Material 3 UI with multi-language RTL support, zero-trust OTA verification, and fully unlocked Pro features."
}

manifest_json_str = json.dumps(manifest_data, indent=2)

with open("AutoDiagPro/update_manifest.json", "w") as f:
    f.write(manifest_json_str)

with open("update_manifest.json", "w") as f:
    f.write(manifest_json_str)

with open("AutoDiagPro/.manifest_private_key.pem", "rb") as f:
    private_key_pem = f.read()

private_key = load_pem_private_key(private_key_pem, password=None)

signature = private_key.sign(
    manifest_json_str.encode('utf-8'),
    padding.PKCS1v15(),
    hashes.SHA256()
)

signature_b64 = base64.b64encode(signature).decode('utf-8')

with open("AutoDiagPro/update_manifest.sig", "w") as f:
    f.write(signature_b64)

with open("update_manifest.sig", "w") as f:
    f.write(signature_b64)

print("Successfully generated and signed update_manifest.json and update_manifest.sig for v9.0.0 (versionCode 97)")
