#!/usr/bin/env python3
import json
import os
import sys

sys.path.append(os.path.join(os.path.dirname(__file__), "..", "scripts"))
from state_controller import atomic_update

def update_diagnostics_passed(data):
    statuses = data.setdefault("taskStatuses", {})
    for tid in ["T041", "T042", "T043", "T044", "T045"]:
        statuses[tid] = "PASSED"
    return data

if __name__ == "__main__":
    rev = atomic_update(update_diagnostics_passed)
    print(f"Successfully updated T041-T045 to PASSED at revision {rev}.")
