#!/usr/bin/env python3
import os
import sys
import tempfile
import shutil
import subprocess

def test_acceptance_gate_with_fixtures():
    print("=== Testing Independent Acceptance Gate Rejection of Incomplete Fixtures ===")
    base_root = "/var/home/imad/AutoDiagPro"
    
    # Test Case 1: Completely empty temp directory (should fail)
    with tempfile.TemporaryDirectory() as temp_dir:
        res = subprocess.run([sys.executable, os.path.join(base_root, "scripts/verify_acceptance.py"), temp_dir], capture_output=True)
        if res.returncode != 0:
            print("[PASS] Fixture 1 (Empty Dir) correctly rejected with exit code:", res.returncode)
        else:
            print("[FAIL] Fixture 1 (Empty Dir) incorrectly passed!")
            sys.exit(1)

    # Test Case 2: Directory with missing BACKLOG.json (should fail)
    with tempfile.TemporaryDirectory() as temp_dir:
        os.makedirs(os.path.join(temp_dir, "android/app/src/main/java/com/autodiag/pro/utils"), exist_ok=True)
        os.makedirs(os.path.join(temp_dir, ".engineering"), exist_ok=True)
        with open(os.path.join(temp_dir, "android/app/build.gradle.kts"), "w") as f:
            f.write("versionCode = 81")
        with open(os.path.join(temp_dir, "android/app/src/main/java/com/autodiag/pro/utils/UpdateDownloadWorker.kt"), "w") as f:
            f.write("// worker")
        with open(os.path.join(temp_dir, "update_manifest.json"), "w") as f:
            f.write("{}")
        # Omit .engineering/BACKLOG.json
        res = subprocess.run([sys.executable, os.path.join(base_root, "scripts/verify_acceptance.py"), temp_dir], capture_output=True)
        if res.returncode != 0:
            print("[PASS] Fixture 2 (Missing Backlog) correctly rejected with exit code:", res.returncode)
        else:
            print("[FAIL] Fixture 2 (Missing Backlog) incorrectly passed!")
            sys.exit(1)

    print("[SUCCESS] All acceptance gate fixture rejection tests passed!")

if __name__ == "__main__":
    test_acceptance_gate_with_fixtures()
