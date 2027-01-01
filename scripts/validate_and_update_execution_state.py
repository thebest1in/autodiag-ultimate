#!/usr/bin/env python3
import json
import os
import fcntl

STATE_FILE = ".engineering/EXECUTION_STATE.json"

def get_all_canonical_task_ids():
    ids = []
    for epic in range(1, 31):
        for task in range(1, 6):
            ids.append(f"T{(epic - 1) * 5 + task:03d}")
    return ids

def load_and_validate_state():
    if not os.path.exists(STATE_FILE):
        raise FileNotFoundError(f"{STATE_FILE} does not exist.")
    
    with open(STATE_FILE, "r") as f:
        fcntl.flock(f, fcntl.LOCK_SH)
        try:
            data = json.load(f)
        finally:
            fcntl.flock(f, fcntl.LOCK_UN)
            
    task_statuses = data.get("taskStatuses", {})
    canonical_ids = get_all_canonical_task_ids()
    
    missing = [tid for tid in canonical_ids if tid not in task_statuses]
    if missing:
        raise ValueError(f"Schema Validation Failed: Missing task IDs in EXECUTION_STATE.json: {missing}")
        
    return data

def atomic_update_state(updater_fn):
    os.makedirs(os.path.dirname(STATE_FILE), exist_ok=True)
    with open(STATE_FILE, "a+") as f:
        fcntl.flock(f, fcntl.LOCK_EX)
        try:
            f.seek(0)
            content = f.read()
            data = json.loads(content) if content.strip() else {}
            
            new_data = updater_fn(data)
            
            task_statuses = new_data.get("taskStatuses", {})
            canonical_ids = get_all_canonical_task_ids()
            missing = [tid for tid in canonical_ids if tid not in task_statuses]
            if missing:
                raise ValueError(f"Atomic Update Rejected: Update would remove task IDs: {missing}")
                
            temp_file = STATE_FILE + ".tmp"
            with open(temp_file, "w") as tf:
                json.dump(new_data, tf, indent=2)
            os.replace(temp_file, STATE_FILE)
        finally:
            fcntl.flock(f, fcntl.LOCK_UN)

if __name__ == "__main__":
    state = load_and_validate_state()
    print(f"EXECUTION_STATE.json successfully validated. Total tasks tracked: {len(state['taskStatuses'])}")
