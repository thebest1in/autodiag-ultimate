import json
import base64
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_pem_private_key

manifest_data = {
    "versionName": "9.1.0",
    "versionCode": 100,
    "packageName": "com.autodiag.pro",
    "apkUrl": "https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.1.0/app-release.apk",
    "apkSize": 11704735,
    "sha256Checksum": "80142c5549329cccabbcad82feaedaee04bd8ea87253968a0a1ecc6b5db5d504",
    "certFingerprint": "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03",
    "publishedAt": "2027-01-01T22:00:00Z",
    "releaseNotes": "AutoDiag Pro Ultimate v9.1.0 (versionCode 100) \u2014 Advanced GPS + OBD-II Dual Recording Module: Three recording modes (GPS Only, OBD-II Only, GPS + OBD-II), high-accuracy GNSS positioning with 1 Hz sampling, stationary drift filtering, outlier rejection, accuracy validation, independent GPS vs OBD-II distance comparison with absolute and percentage differences, disconnection/signal loss handling with missing interval marking, offline route recording & visualization, GPX/KML/CSV/JSON export, offline-capable map tiles with attribution, local Room storage with explicit privacy authorization, and background screen-locked recording."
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

print("Successfully generated and signed update_manifest.json and update_manifest.sig for v9.1.0 (versionCode 100)")
