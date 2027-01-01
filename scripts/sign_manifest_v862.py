import json
import base64
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_pem_private_key

manifest_data = {
    "versionName": "8.6.2",
    "versionCode": 96,
    "packageName": "com.autodiag.pro",
    "apkUrl": "https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.6.2/app-release.apk",
    "apkSize": 11697175,
    "sha256Checksum": "39e5a134cc929c01b4f06335f639129c7a0f6c4b9274dc684955baa976af5f47",
    "certFingerprint": "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03",
    "publishedAt": "2027-01-01T18:10:00Z",
    "releaseNotes": "AutoDiag Pro Ultimate v8.6.2 (versionCode 96) — Critical Trip Data Integrity Fix. Replaces synthetic/default trip calculations with rigorous timestamp-based speed integration (TripCalculator), actual ECU PID 015E fuel rate integration (with vehicle-appropriate estimation fallback), sample deduplication, disconnect gap handling (>60s), and comprehensive regression test suite."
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

print("Successfully generated and signed update_manifest.json and update_manifest.sig for v8.6.2 (versionCode 96)")
