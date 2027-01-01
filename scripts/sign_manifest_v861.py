import json
import base64
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_pem_private_key

manifest_data = {
    "versionName": "8.6.1",
    "versionCode": 95,
    "packageName": "com.autodiag.pro",
    "apkUrl": "https://github.com/thebest1in/autodiag-ultimate/releases/download/v8.6.1/app-release.apk",
    "apkSize": 11695447,
    "sha256Checksum": "005a08df006b9118fab183e00908c32904fbd29415179d9ab00194ca40d66af0",
    "certFingerprint": "A5:8E:B9:3E:E1:FC:9B:02:DF:7C:2C:20:D1:EC:55:61:F4:6A:4A:84:49:8C:97:41:A2:16:76:FC:48:A8:25:03",
    "publishedAt": "2027-01-01T19:00:00Z",
    "releaseNotes": "AutoDiag Pro Ultimate v8.6.1 (versionCode 95) — Car Scanner Free + Pro Functional Parity & Transport Abstractions. Implements independent Bluetooth Classic RFCOMM, BLE GATT, and Wi-Fi TCP ELM327 transport clients; canonical feature matrix audit; and zero-trust OTA verification."
}

manifest_json_str = json.dumps(manifest_data, indent=2)

with open("AutoDiagPro/update_manifest.json", "w") as f:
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

print("Successfully generated and signed update_manifest.json and update_manifest.sig for v8.6.1 (versionCode 95)")
