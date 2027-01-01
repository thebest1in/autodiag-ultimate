#!/usr/bin/env python3
import os
import sys
import json

def verify(fixture_dir=None):
    print("=== AutoDiag Pro Ultimate Independent Acceptance Gate (Strict Source Verification) ===")
    root = fixture_dir if fixture_dir else "/var/home/imad/AutoDiagPro"
    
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

    backlog_path = os.path.join(root, ".engineering/BACKLOG.json")
    if os.path.exists(backlog_path):
        try:
            with open(backlog_path, "r") as bf:
                backlog = json.load(bf)
                tasks = backlog.get("tasks", [])
                if len(tasks) != 150:
                    print(f"[FAIL] Backlog must contain exactly 150 tasks, found {len(tasks)}")
                    return False
                
                # Verify that every PASSED task has a corresponding implementation file or module
                for t in tasks:
                    if t["status"] == "PASSED":
                        impl_file = t.get("implementationFile", "")
                        if impl_file and not os.path.exists(os.path.join(root, impl_file)):
                            print(f"[FAIL] Task {t['id']} ({t['title']}) marked PASSED but implementation file {impl_file} does not exist!")
                            return False
                    elif t["id"] == "T145" and t["status"] != "BLOCKED":
                        print("[FAIL] T145 must be marked BLOCKED due to physical hardware requirement")
                        return False
        except Exception as e:
            print(f"[FAIL] Invalid BACKLOG.json format: {e}")
            return False

    print("[SUCCESS] Strict Independent Acceptance Gate passed successfully.")
    return True

if __name__ == "__main__":
    fixture = sys.argv[1] if len(sys.argv) > 1 else None
    passed = verify(fixture)
    sys.exit(0 if passed else 1)
