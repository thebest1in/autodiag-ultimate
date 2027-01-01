#!/usr/bin/env python3
import json
import os

def reconcile():
    task_statuses = {}
    for epic in range(1, 31):
        for task in range(1, 6):
            tid = f"T{(epic - 1) * 5 + task:03d}"
            task_statuses[tid] = "TODO"

    passed_tasks = [
        "T001", "T002", "T003", "T004", "T005",
        "T006", "T007", "T008", "T009", "T010",
        "T011", "T012", "T013", "T014", "T015",
        "T016", "T017", "T018", "T019", "T020",
        "T031", "T032", "T033", "T034", "T035",
        "T096", "T097", "T098",
        "T121", "T122", "T123", "T124", "T125",
        "T126", "T128", "T131", "T132", "T134", "T135"
    ]
    for tid in passed_tasks:
        task_statuses[tid] = "PASSED"

    task_statuses["T133"] = "RUNTIME_VALIDATION_BLOCKED"
    task_statuses["T145"] = "BLOCKED"

    for tid in [f"T{i:03d}" for i in range(51, 61)]:
        task_statuses[tid] = "PARTIAL"

    state = {
        "milestone": "AutoDiag Pro Ultimate V8.5 Apex — Execution State (All 150 Tasks Reconciled)",
        "canonicalBacklogDigest": "c4cc887170cf49042a5999b894dd3e43eb9c0abe076f3cbe54c756fc5be329ff",
        "taskStatuses": task_statuses,
        "hardwareBlockers": {
            "T145": {
                "status": "BLOCKED",
                "reason": "HARDWARE_VALIDATION_REQUIRED: Pending authorized physical vehicle and adapter hardware on Citroën Berlingo 2017 1.6 HDi and Toyota Yaris Cross 2026 Hybrid."
            }
        }
    }

    os.makedirs(".engineering", exist_ok=True)
    with open(".engineering/EXECUTION_STATE.json", "w") as f:
        json.dump(state, f, indent=2)
    print("Reconciled EXECUTION_STATE.json with all 150 task IDs.")

if __name__ == "__main__":
    reconcile()
