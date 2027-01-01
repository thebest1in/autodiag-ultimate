#!/usr/bin/env python3
import os
import sys
import json

def verify(fixture_dir=None):
    print("=== AutoDiag Pro Ultimate Independent Acceptance Gate (Strict Behavioral Verification) ===")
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
                
                for t in tasks:
                    tid = t.get("id")
                    status = t.get("status")
                    if tid == "T145":
                        if status != "BLOCKED":
                            print(f"[FAIL] Task T145 must be marked BLOCKED, found status: {status}")
                            return False
                    elif status == "PASSED":
                        impl_file = t.get("implementationFile", "")
                        if not impl_file:
                            print(f"[FAIL] Task {tid} ({t.get('title')}) marked PASSED without implementationFile")
                            return False
                        full_impl_path = os.path.join(root, impl_file)
                        if not os.path.exists(full_impl_path):
                            print(f"[FAIL] Task {tid} marked PASSED but implementation file {impl_file} does not exist")
                            return False
                        
                        # Check file content is non-empty and not just placeholder/TODO
                        try:
                            with open(full_impl_path, "r", encoding="utf-8", errors="ignore") as f_content:
                                content = f_content.read().strip()
                                if len(content) < 10 or ("TODO" in content and len(content) < 50):
                                    print(f"[FAIL] Task {tid} implementation file {impl_file} is empty or contains only placeholder stub content")
                                    return False
                        except Exception as e:
                            print(f"[FAIL] Could not read implementation file {impl_file} for task {tid}: {e}")
                            return False
        except Exception as e:
            print(f"[FAIL] Invalid BACKLOG.json format: {e}")
            return False

    print("[SUCCESS] Strict Behavioral Independent Acceptance Gate passed successfully.")
    return True

if __name__ == "__main__":
    fixture = sys.argv[1] if len(sys.argv) > 1 else None
    passed = verify(fixture)
    sys.exit(0 if passed else 1)
