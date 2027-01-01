#!/usr/bin/env python3
import json
import os
import sys

sys.path.append(os.path.join(os.path.dirname(__file__), "..", "scripts"))
from state_controller import atomic_update, get_all_canonical_task_ids, STATE_FILE

def reset_and_reconcile(data):
    statuses = {}
    for tid in get_all_canonical_task_ids():
        statuses[tid] = "TODO"

    passed_tasks = [
        f"T{i:03d}" for i in range(1, 21)
    ] + [
        f"T{i:03d}" for i in range(31, 36)
    ] + [
        "T096", "T097", "T098"
    ] + [
        "T121", "T122", "T123", "T124", "T125", "T126", "T128", "T131", "T132", "T134", "T135"
    ]

    for tid in passed_tasks:
        statuses[tid] = "PASSED"

    for tid in [f"T{i:03d}" for i in range(51, 61)]:
        statuses[tid] = "PARTIAL"

    statuses["T133"] = "RUNTIME_VALIDATION_BLOCKED"
    statuses["T145"] = "BLOCKED"

    data["milestone"] = "AutoDiag Pro Ultimate V8.5 Apex — Execution State (Reconciled & Verified)"
    data["taskStatuses"] = statuses
    data["hardwareBlockers"] = {
        "T145": {
            "status": "BLOCKED",
            "reason": "HARDWARE_VALIDATION_REQUIRED: Pending authorized physical vehicle and adapter hardware on Citroën Berlingo 2017 1.6 HDi and Toyota Yaris Cross 2026 Hybrid."
        },
        "T133_RoomRuntime": {
            "status": "RUNTIME_VALIDATION_BLOCKED",
            "reason": "Room SQLite persistent database benchmarking requires Android OS device/emulator instrumentation runtime."
        }
    }
    return data

if __name__ == "__main__":
    rev = atomic_update(reset_and_reconcile)
    print(f"Successfully reconciled EXECUTION_STATE.json at revision {rev}.")
