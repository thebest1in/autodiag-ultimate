import json
import base64
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_pem_private_key

manifest_data = {
    "versionName": "9.1.1",
    "versionCode": 101,
    "packageName": "com.autodiag.pro",
    "apkUrl": "https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.1.1/app-release.apk",
    "apkSize": 11704639,
    "sha256Checksum": "570cb3a68ca7c8f2c7f1bc355cb2b150cba39dcb2ea0a002509d1fdc9fa90855",
    "certFingerprint": "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03",
    "publishedAt": "2027-01-01T23:00:00Z",
    "releaseNotes": "AutoDiag Pro Ultimate v9.1.1 (versionCode 101) \u2014 Critical Startup Hotfix & Premium Live Driving Dashboard: Fixed critical startup freeze on physical POCO X6 Pro by adding missing Room MIGRATION_5_6 path and ensuring fully asynchronous initialization. Built premium automotive digital instrument cluster with customizable Sport, Diagnostic, Eco, GPS, and Custom profiles, real-time gauges, dual GPS + OBD-II live trip monitoring, real-time scrolling charts, robust localization (English, French, Arabic RTL), and zero-trust signed OTA manifest."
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

print("Successfully generated and signed update_manifest.json and update_manifest.sig for v9.1.1 (versionCode 101)")
