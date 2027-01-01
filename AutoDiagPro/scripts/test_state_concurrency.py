#!/usr/bin/env python3
import multiprocessing
import sys
import os
import json

sys.path.append(os.path.dirname(__file__))
from state_controller import atomic_update, STATE_FILE, get_all_canonical_task_ids

def worker_task(worker_id):
    def update_fn(data):
        statuses = data.setdefault("taskStatuses", {})
        # Update a specific task assigned to this worker
        task_id = f"T{worker_id % 150 + 1:03d}"
        statuses[task_id] = f"UPDATED_BY_WORKER_{worker_id}"
        return data
    try:
        atomic_update(update_fn)
    except Exception as e:
        print(f"Worker {worker_id} failed: {e}")

def run_concurrent_test():
    processes = []
    num_workers = 30
    for i in range(num_workers):
        p = multiprocessing.Process(target=worker_task, args=(i,))
        processes.append(p)
        p.start()
        
    for p in processes:
        p.join()
        
    with open(STATE_FILE, "r") as f:
        data = json.load(f)
        
    task_statuses = data.get("taskStatuses", {})
    canonical_ids = get_all_canonical_task_ids()
    
    missing = [tid for tid in canonical_ids if tid not in task_statuses]
    if missing:
        print(f"ERROR: Multiprocessing test failed! Missing task IDs: {missing}")
        sys.exit(1)
    else:
        print(f"SUCCESS: Multiprocessing test passed! All 150 task IDs preserved across {num_workers} concurrent updates.")
        sys.exit(0)

if __name__ == "__main__":
    run_concurrent_test()
