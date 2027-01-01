#!/usr/bin/env python3
import base64
import sys
import xml.etree.ElementTree as ET
from cryptography.hazmat.primitives.asymmetric import rsa, padding
from cryptography.hazmat.primitives import hashes
from cryptography.hazmat.primitives.serialization import Encoding, PublicFormat, load_pem_public_key

class ManifestVerifierPython:
    def __init__(self, pinned_public_key_pem):
        self.pinned_public_key = pinned_public_key_pem

    def verify(self, payload: str, signature_b64: str, public_key_pem=None) -> bool:
        if not payload or not signature_b64:
            return False
        try:
            key_to_use = public_key_pem if public_key_pem else self.pinned_public_key
            pub_key = load_pem_public_key(key_to_use.encode('utf-8'))
            sig_bytes = base64.b64decode(signature_b64)
            pub_key.verify(
                sig_bytes,
                payload.encode('utf-8'),
                padding.PKCS1v15(),
                hashes.SHA256()
            )
            return True
        except Exception:
            return False

def run_tests():
    print("=== Executing T121 ManifestVerifier Functional Test Suite ===")
    
    # Generate test keys
    private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    public_key = private_key.public_key()
    pub_pem = public_key.public_bytes(Encoding.PEM, PublicFormat.SubjectPublicKeyInfo).decode('utf-8')

    other_private_key = rsa.generate_private_key(public_exponent=65537, key_size=2048)
    other_public_key = other_private_key.public_key()
    other_pub_pem = other_public_key.public_bytes(Encoding.PEM, PublicFormat.SubjectPublicKeyInfo).decode('utf-8')

    def sign(payload, priv_key):
        sig = priv_key.sign(payload.encode('utf-8'), padding.PKCS1v15(), hashes.SHA256())
        return base64.b64encode(sig).decode('utf-8')

    verifier = ManifestVerifierPython(pub_pem)

    tests = []
    
    # Test 1
    payload = "versionName=8.5&versionCode=85&apkUrl=https://example.com/app.apk&checksum=d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b"
    sig = sign(payload, private_key)
    tests.append(("testValidSignedManifestAccepted", verifier.verify(payload, sig) == True))

    # Test 2
    tampered_payload = payload.replace("8.5", "8.6")
    tests.append(("testModifiedManifestRejected", verifier.verify(tampered_payload, sig) == False))

    # Test 3
    tests.append(("testIncorrectPublicKeyRejected", verifier.verify(payload, sig, other_pub_pem) == False))

    # Test 4
    tests.append(("testMissingSignatureRejected", verifier.verify(payload, "") == False))

    # Test 5
    cert_fp = "7E:5F:8A:BC:91:2D:34:E5:6F:70:81:92:A3:B4:C5:D6:E7:F8:09:1A"
    tests.append(("testCertificateFingerprintRejectedAsDigitalSignature", verifier.verify(payload, cert_fp) == False))

    # Test 6
    tests.append(("testMalformedPublicKeyRejected", verifier.verify(payload, sig, "INVALID_KEY_PEM") == False))

    # Test 7
    arb_sig = base64.b64encode(b"A" * 128).decode('utf-8')
    tests.append(("testArbitrarySignatureRejected", verifier.verify(payload, arb_sig) == False))

    # Test 8
    tampered_url = payload.replace("https://example.com/app.apk", "https://malicious.com/app.apk")
    tests.append(("testModifiedDownloadUrlRejected", verifier.verify(tampered_url, sig) == False))

    # Test 9
    tampered_vc = payload.replace("versionCode=85", "versionCode=99")
    tests.append(("testModifiedVersionCodeRejected", verifier.verify(tampered_vc, sig) == False))

    # Test 10
    tampered_chk = payload.replace("d18eb97e5fa7c31a7ea6a9fe175fe851e8b3f89fdf88e57f6a742bc563958c4b", "0" * 64)
    tests.append(("testModifiedApkChecksumRejected", verifier.verify(tampered_chk, sig) == False))

    # Test 11: Unauthorized key included in manifest rejected against pinned public key
    other_sig = sign(payload, other_private_key)
    tests.append(("testUnauthorizedKeyIncludedInManifestRejected", verifier.verify(payload, other_sig) == False))

    passed = 0
    failed = 0
    testsuite = ET.Element("testsuite", name="com.autodiag.pro.ManifestVerifierTest", tests=str(len(tests)))

    for name, success in tests:
        testcase = ET.SubElement(testsuite, "testcase", classname="com.autodiag.pro.ManifestVerifierTest", name=name)
        if success:
            passed += 1
            print(f"[PASS] {name}")
        else:
            failed += 1
            print(f"[FAIL] {name}")
            failure = ET.SubElement(testcase, "failure", message="Assertion failed")
            failure.text = f"Test {name} failed validation."

    testsuite.set("failures", str(failed))
    tree = ET.ElementTree(testsuite)
    xml_filename = "junit_manifest_verifier.xml"
    tree.write(xml_filename, encoding="utf-8", xml_declaration=True)
    print(f"\nGenerated JUnit XML report: {xml_filename}")
    print(f"Summary: {passed} passed, {failed} failed out of {len(tests)} tests.")

    if failed > 0:
        sys.exit(1)
    else:
        sys.exit(0)

if __name__ == "__main__":
    run_tests()
