#!/usr/init/env python3
import json
import os
import fcntl
import time

STATE_FILE = ".engineering/EXECUTION_STATE.json"
LOCK_FILE = ".engineering/EXECUTION_STATE.lock"

def get_all_canonical_task_ids():
    ids = []
    for epic in range(1, 31):
        for task in range(1, 6):
            ids.append(f"T{(epic - 1) * 5 + task:03d}")
    return ids

def atomic_update(updater_fn):
    os.makedirs(os.path.dirname(STATE_FILE), exist_ok=True)
    os.makedirs(os.path.dirname(LOCK_FILE), exist_ok=True)
    
    with open(LOCK_FILE, "w") as lock_f:
        fcntl.flock(lock_f, fcntl.LOCK_EX)
        try:
            data = {}
            revision = 0
            if os.path.exists(STATE_FILE):
                with open(STATE_FILE, "r") as sf:
                    content = sf.read()
                    if content.strip():
                        data = json.loads(content)
                        revision = data.get("revision", 0)
            
            # Apply updater
            new_data = updater_fn(data)
            new_data["revision"] = revision + 1
            
            # Validate all 150 task IDs are present
            task_statuses = new_data.get("taskStatuses", {})
            canonical_ids = get_all_canonical_task_ids()
            missing = [tid for tid in canonical_ids if tid not in task_statuses]
            if missing:
                raise ValueError(f"State Update Rejected: Missing canonical task IDs: {missing}")
                
            # Write atomically using unique temp file and fsync
            temp_file = STATE_FILE + f".tmp.{os.getpid()}.{time.time_ns()}"
            with open(temp_file, "w") as tf:
                json.dump(new_data, tf, indent=2)
                tf.flush()
                os.fsync(tf.fileno())
            os.replace(temp_file, STATE_FILE)
            return new_data["revision"]
        finally:
            fcntl.flock(lock_f, fcntl.LOCK_UN)

if __name__ == "__main__":
    def init_state(data):
        if not data.get("taskStatuses"):
            data["taskStatuses"] = {tid: "TODO" for tid in get_all_canonical_task_ids()}
            data["taskStatuses"]["T145"] = "BLOCKED"
        return data
    rev = atomic_update(init_state)
    print(f"State controller initialized at revision {rev}.")
