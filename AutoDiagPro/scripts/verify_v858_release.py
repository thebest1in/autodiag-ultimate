import os
import hashlib
import json
import base64
import urllib.request
from cryptography.hazmat.primitives.asymmetric import padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import load_der_public_key

download_dir = "/tmp/autodiag_v858_verify"
os.makedirs(download_dir, exist_ok=True)

print("Downloading v8.5.8 release assets from GitHub...")
os.system(f"gh release download v8.5.8 -D {download_dir} -R thebest1in/autodiag-ultimate --clobber")

apk_path = os.path.join(download_dir, "app-release.apk")
manifest_path = os.path.join(download_dir, "update_manifest.json")
sig_path = os.path.join(download_dir, "update_manifest.sig")

assert os.path.exists(apk_path), "Downloaded APK missing"
assert os.path.exists(manifest_path), "Downloaded manifest missing"
assert os.path.exists(sig_path), "Downloaded signature missing"

# 1. Verify APK size and SHA-256 checksum
file_size = os.path.getsize(apk_path)
print(f"Downloaded APK size: {file_size} bytes")
assert file_size == 11692843, f"Size mismatch: {file_size}"

sha256 = hashlib.sha256()
with open(apk_path, "rb") as f:
    for chunk in iter(lambda: f.read(65536), b""):
        sha256.update(chunk)
apk_sha256 = sha256.hexdigest()
print(f"Downloaded APK SHA-256: {apk_sha256}")
assert apk_sha256 == "05396aaf8cabb9e3e22d553493a05d318d65c065bd969666adc745198c90fb08"

# 2. Verify Manifest and Detached Signature
with open(manifest_path, "r") as f:
    manifest_payload = f.read()
manifest_data = json.loads(manifest_payload)
assert manifest_data["versionCode"] == 93
assert manifest_data["sha256Checksum"] == apk_sha256

with open(sig_path, "r") as f:
    sig_b64 = f.read().strip()

pinned_pub_b64 = "MIIBIjANBgkqhkiG9w0BAQEFAAOCAQ8AMIIBCgKCAQEAlhE7TzjPOkXpbRz9QAwpxaZjXtOEEN0q7C1o1J/CXP9kkrhgQwsz3dHJhzczmS2HUu7uJHp4qzIcIdXF8vgybj2n29OgZI6ciCkVxFMWmvsqsXMTpc/q2Fb8bw0jW77zraQAQM/Dqx3sEgufGBBZwhkAuSkEXN4yLI2xK35Rj0jMk92GLm9IfqDRcCT1YXca+o/WhYoQmBdk5C7fJZuud5fBlBjxusB2hVd3o6UQrhdxoEh2A5bfjYhy/kQpzFpIQn27LE4La/iLfxhhdDMFpsoppym9L2Avstx5kdAt1o5+5zn7HwgR77C8A+eXySW9+X2uNpJBg6Lom3gQuWt43wIDAQAB"
pub_key = load_der_public_key(base64.b64decode(pinned_pub_b64))
sig_bytes = base64.b64decode(sig_b64)

pub_key.verify(
    sig_bytes,
    manifest_payload.encode("utf-8"),
    padding.PKCS1v15(),
    hashes.SHA256()
)
print("v8.5.8 Downloaded assets detached signature verification SUCCESS!")

# 3. Test GitHub /releases endpoint exposure
url = "https://api.github.com/repos/thebest1in/autodiag-ultimate/releases"
req = urllib.request.Request(url, headers={"User-Agent": "AutoDiagPro-OTA", "Accept": "application/vnd.github+json"})
with urllib.request.urlopen(req) as response:
    releases = json.loads(response.read().decode("utf-8"))

found_v858 = False
for rel in releases:
    if rel["tag_name"] == "v8.5.8":
        found_v858 = True
        num_assets = len(rel.get("assets", []))
        print(f"Found release v8.5.8 in /releases endpoint with {num_assets} assets.")
        assets = [a["name"] for a in rel.get("assets", [])]
        assert "app-release.apk" in assets
        assert "update_manifest.json" in assets
        assert "update_manifest.sig" in assets

assert found_v858, "v8.5.8 not found in GitHub /releases endpoint!"
print("GitHub /releases endpoint verification for v8.5.8 SUCCESS!")
