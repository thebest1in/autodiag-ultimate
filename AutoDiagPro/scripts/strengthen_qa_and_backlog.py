#!/usr/bin/env python3
import json

def strengthen():
    path = "AutoDiagPro/.engineering/BACKLOG.json"
    with open(path, "r") as f:
        backlog = json.load(f)

    for t in backlog.get("tasks", []):
        tid = t["id"]
        if tid == "T021":
            t["title"] = "Functional biometric authentication"
        elif tid == "T022":
            t["title"] = "Secure PIN authentication"
        elif tid == "T023":
            t["title"] = "Android Keystore protection"
        elif tid == "T043":
            t["title"] = "Freeze-frame retrieval"
        elif tid == "T145":
            t["title"] = "Authorized physical vehicle and competitor testing"
            t["status"] = "BLOCKED"
            t["evidence"] = "BLOCKED: Requires physical vehicle hardware (Citroën Berlingo & Toyota Yaris Cross)."

    with open(path, "w") as f:
        json.dump(backlog, f, indent=2)
    print("Strengthened backlog task definitions and marked T145 as BLOCKED.")

if __name__ == "__main__":
    strengthen()
