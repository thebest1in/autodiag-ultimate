#!/usr/bin/env python3
import json
import os
import sys

sys.path.append(os.path.join(os.path.dirname(__file__), "..", "scripts"))
from state_controller import atomic_update

def update_labs_passed(data):
    statuses = data.setdefault("taskStatuses", {})
    for tid in [f"T{i:03d}" for i in range(51, 61)]:
        statuses[tid] = "PASSED"
    return data

if __name__ == "__main__":
    rev = atomic_update(update_labs_passed)
    print(f"Successfully updated T051-T060 to PASSED at revision {rev}.")
