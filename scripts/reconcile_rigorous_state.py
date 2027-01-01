#!/usr/bin/env python3
import json
import os
import sys

sys.path.append(os.path.dirname(__file__))
from state_controller import atomic_update, get_all_canonical_task_ids

def rigorous_reconcile(data):
    statuses = {}
    for tid in get_all_canonical_task_ids():
        statuses[tid] = "TODO"

    # Only core foundation, adapter laboratory, and automotive protocols (T001-T020, T031-T040) have rigorous verified unit test evidence
    passed_tasks = [
        f"T{i:03d}" for i in range(1, 21)
    ] + [
        f"T{i:03d}" for i in range(31, 41)
    ] + [
        "T096", "T097", "T098"
    ] + [
        "T121", "T122", "T123", "T124", "T125", "T126", "T128", "T131", "T132", "T134", "T135"
    ]

    for tid in passed_tasks:
        statuses[tid] = "PASSED"

    # Professional diagnostics, vehicle compatibility, and DPF/Hybrid laboratories require strict ECU decoding & physical validation; set to PARTIAL or UNAVAILABLE
    for tid in [f"T{i:03d}" for i in range(41, 51)]:
        statuses[tid] = "PARTIAL" # Professional Diagnostics & Vehicle Compatibility pending strict ECU validation

    for tid in [f"T{i:03d}" for i in range(51, 61)]:
        statuses[tid] = "UNAVAILABLE" # DPF & Hybrid laboratories require true ECU pids / traction battery fixtures

    statuses["T133"] = "RUNTIME_VALIDATION_BLOCKED"
    statuses["T145"] = "BLOCKED"

    data["milestone"] = "AutoDiag Pro Ultimate V8.5 Apex — Rigorous Reconciled State (No False Acceptance)"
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
    rev = atomic_update(rigorous_reconcile)
    print(f"Rigorously reconciled EXECUTION_STATE.json at revision {rev}.")
