#!/usr/bin/env python3
import json

def populate():
    task_statuses = {}
    for epic_num in range(1, 31):
        for task_idx in range(1, 6):
            tid = f"T{(epic_num - 1) * 5 + task_idx:03d}"
            # Assign status based on delivery progress
            if tid in ["T145"]:
                task_statuses[tid] = "BLOCKED"
            elif tid in [f"T{i:03d}" for i in range(51, 61)]:
                task_statuses[tid] = "PARTIAL"
            elif tid in [f"T{i:03d}" for i in range(1, 21)] or tid in [f"T{i:03d}" for i in range(96, 101)] or tid in [f"T{i:03d}" for i in range(121, 136)]:
                task_statuses[tid] = "PASSED"
            else:
                task_statuses[tid] = "TODO"

    state = {
        "milestone": "AutoDiag Pro Ultimate V8.5 Apex — Execution State (All 150 Tasks)",
        "canonicalBacklogDigest": "c4cc887170cf49042a5999b894dd3e43eb9c0abe076f3cbe54c756fc5be329ff",
        "taskStatuses": task_statuses,
        "hardwareBlockers": {
            "T145": {
                "status": "BLOCKED",
                "reason": "HARDWARE_VALIDATION_REQUIRED: Pending authorized physical vehicle and adapter hardware on Citroën Berlingo 2017 1.6 HDi and Toyota Yaris Cross 2026 Hybrid."
            }
        }
    }

    with open(".engineering/EXECUTION_STATE.json", "w") as f:
        json.dump(state, f, indent=2)
    print("Successfully populated EXECUTION_STATE.json with all 150 tasks.")

if __name__ == "__main__":
    populate()
