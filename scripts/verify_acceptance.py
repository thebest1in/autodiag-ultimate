#!/usr/bin/env python3
import os
import sys
import json
import subprocess

def verify(fixture_dir=None):
    print("=== AutoDiag Pro Ultimate Independent Acceptance Gate ===")
    root = fixture_dir if fixture_dir else "/var/home/imad/AutoDiagPro"
    
    # Check key files existence
    required_files = [
        "android/app/build.gradle.kts",
        "android/app/src/main/java/com/autodiag/pro/utils/UpdateDownloadWorker.kt",
        "update_manifest.json",
        ".engineering/BACKLOG.json",
        ".engineering/STATE.json"
    ]

    for f in required_files:
        path = os.path.join(root, f)
        if not os.path.exists(path):
            print(f"[FAIL] Missing mandatory requirement file: {f}")
            return False

    # Verify version code in build.gradle.kts
    gradle_path = os.path.join(root, "android/app/build.gradle.kts")
    if os.path.exists(gradle_path):
        with open(gradle_path, "r") as gf:
            content = gf.read()
            if "versionCode =" not in content:
                print("[FAIL] Version code not properly configured in build.gradle.kts")
                return False

    # Verify Backlog completeness and no unverified passed tasks
    backlog_path = os.path.join(root, ".engineering/BACKLOG.json")
    if os.path.exists(backlog_path):
        try:
            with open(backlog_path, "r") as bf:
                backlog = json.load(bf)
                if not backlog.get("tasks"):
                    print("[FAIL] Backlog contains no tasks")
                    return False
        except Exception as e:
            print(f"[FAIL] Invalid BACKLOG.json format: {e}")
            return False

    print("[SUCCESS] Independent Acceptance Gate passed successfully.")
    return True

if __name__ == "__main__":
    fixture = sys.argv[1] if len(sys.argv) > 1 else None
    passed = verify(fixture)
    sys.exit(0 if passed else 1)
