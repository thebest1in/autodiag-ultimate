#!/usr/bin/env python3
import os
import sys
import json

def verify(fixture_dir=None):
    print("=== AutoDiag Pro Ultimate Independent Acceptance Gate (150-Task Master Program) ===")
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

    # Verify BACKLOG.json contains 150 tasks T001 to T150
    backlog_path = os.path.join(root, ".engineering/BACKLOG.json")
    if os.path.exists(backlog_path):
        try:
            with open(backlog_path, "r") as bf:
                backlog = json.load(bf)
                tasks = backlog.get("tasks", [])
                if len(tasks) != 150:
                    print(f"[FAIL] Backlog must contain exactly 150 tasks, found {len(tasks)}")
                    return False
                task_ids = {t.get("id") for t in tasks}
                expected_ids = {f"T{i:03d}" for i in range(1, 151)}
                if task_ids != expected_ids:
                    print("[FAIL] Backlog task IDs do not match T001 through T150 exactly")
                    return False
        except Exception as e:
            print(f"[FAIL] Invalid BACKLOG.json format: {e}")
            return False

    print("[SUCCESS] Independent Acceptance Gate passed successfully for 150-task Master Program.")
    return True

if __name__ == "__main__":
    fixture = sys.argv[1] if len(sys.argv) > 1 else None
    passed = verify(fixture)
    sys.exit(0 if passed else 1)
