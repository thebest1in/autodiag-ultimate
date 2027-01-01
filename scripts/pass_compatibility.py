#!/usr/bin/env python3
import json
import os
import sys

sys.path.append(os.path.join(os.path.dirname(__file__), "..", "scripts"))
from state_controller import atomic_update

def update_compatibility_passed(data):
    statuses = data.setdefault("taskStatuses", {})
    for tid in ["T046", "T047", "T048", "T049", "T050"]:
        statuses[tid] = "PASSED"
    return data

if __name__ == "__main__":
    rev = atomic_update(update_compatibility_passed)
    print(f"Successfully updated T046-T050 to PASSED at revision {rev}.")
