import json
import base64
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_pem_private_key

manifest_data = {
    "versionName": "9.0.2",
    "versionCode": 99,
    "packageName": "com.autodiag.pro",
    "apkUrl": "https://github.com/thebest1in/autodiag-ultimate/releases/download/v9.0.2/app-release.apk",
    "apkSize": 11697875,
    "sha256Checksum": "f98436c69b2965b02c091b430ab9c8970427e127a08fb3a96c02020d996f6b3b",
    "certFingerprint": "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03",
    "publishedAt": "2027-01-01T20:00:00Z",
    "releaseNotes": "AutoDiag Pro Ultimate v9.0.2 (versionCode 99, Pending Physical Road Testing) \u2014 Enhanced robustness for physical road testing: unsupported PID exclusion from recurring polling, dynamic per-PID refresh rate and recording frequency measurement, strict stale/disconnected interval safeguards against fabricated distance and fuel, locale-aware UI formatting with raw database precision preservation, multi-transport connectivity, universal OBD-II sensor engine, professional read-only diagnostics, and signed OTA manifest."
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

print("Successfully generated and signed update_manifest.json and update_manifest.sig for v9.0.2 (versionCode 99)")
