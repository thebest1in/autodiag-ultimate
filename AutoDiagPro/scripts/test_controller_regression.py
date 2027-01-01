#!/usr/bin/env python3
import os
import sys
import tempfile
import shutil
import subprocess
import json

def run_regression_tests():
    print("=== AutoDiag Pro Ultimate Controller & Acceptance Gate Regression Tests ===")
    base_root = "/var/home/imad/AutoDiagPro"
    verifier_script = os.path.join(base_root, "scripts/verify_acceptance.py")

    passed_tests = 0
    total_tests = 7

    # Helper to setup a temp fixture
    def setup_fixture():
        tmp = tempfile.mkdtemp()
        # Copy essential files
        os.makedirs(os.path.join(tmp, "android/app/src/main/java/com/autodiag/pro/utils"), exist_ok=True)
        os.makedirs(os.path.join(tmp, ".engineering"), exist_ok=True)
        
        with open(os.path.join(tmp, "android/app/build.gradle.kts"), "w") as f:
            f.write("versionCode = 85\n")
        with open(os.path.join(tmp, "android/app/src/main/java/com/autodiag/pro/utils/UpdateDownloadWorker.kt"), "w") as f:
            f.write("class UpdateDownloadWorker {}\n")
        with open(os.path.join(tmp, "update_manifest.json"), "w") as f:
            f.write("{\"version\": \"8.5\"}\n")
        
        # Create minimal 150 tasks backlog
        tasks = []
        for i in range(1, 151):
            tid = f"T{i:03d}"
            status = "TODO"
            impl_file = "rust-core/src/protocol.rs"
            if i == 1:
                status = "PASSED"
                impl_file = "rust-core/src/protocol.rs"
            elif i == 145:
                status = "BLOCKED"
                impl_file = "rust-core/src/hardware.rs"
            
            tasks.append({
                "id": tid,
                "epic": "Test Epic",
                "title": f"Task {tid}",
                "priority": "P0",
                "status": status,
                "implementationFile": impl_file,
                "dependencies": [],
                "evidence": "Test evidence"
            })
        
        backlog = {
            "milestone": "Test Milestone",
            "versionCode": 85,
            "versionName": "8.5",
            "totalTasks": 150,
            "tasks": tasks
        }
        with open(os.path.join(tmp, ".engineering/BACKLOG.json"), "w") as f:
            json.dump(backlog, f)
        with open(os.path.join(tmp, ".engineering/STATE.json"), "w") as f:
            json.dump({"state": "Running", "current_task_id": None}, f)
            
        return tmp

    # Test 1: Checkpoint-only implementation (impl file missing) -> should reject
    tmp1 = setup_fixture()
    res1 = subprocess.run([sys.executable, verifier_script, tmp1], capture_output=True)
    if res1.returncode != 0:
        print("[PASS] Test 1: Rejects checkpoint-only implementation (missing file)")
        passed_tests += 1
    else:
        print("[FAIL] Test 1: Falsely accepted checkpoint-only implementation")
    shutil.rmtree(tmp1)

    # Test 2: Existing but empty source file -> should reject
    tmp2 = setup_fixture()
    os.makedirs(os.path.join(tmp2, "rust-core/src"), exist_ok=True)
    # create empty protocol.rs
    open(os.path.join(tmp2, "rust-core/src/protocol.rs"), "w").close()
    res2 = subprocess.run([sys.executable, verifier_script, tmp2], capture_output=True)
    if res2.returncode != 0:
        print("[PASS] Test 2: Rejects empty source file")
        passed_tests += 1
    else:
        print("[FAIL] Test 2: Falsely accepted empty source file")
    shutil.rmtree(tmp2)

    # Test 3: Source file containing only placeholder functionality (TODO / stub) -> should reject
    tmp3 = setup_fixture()
    os.makedirs(os.path.join(tmp3, "rust-core/src"), exist_ok=True)
    with open(os.path.join(tmp3, "rust-core/src/protocol.rs"), "w") as f:
        f.write("// TODO: implement later\n")
    res3 = subprocess.run([sys.executable, verifier_script, tmp3], capture_output=True)
    if res3.returncode != 0:
        print("[PASS] Test 3: Rejects placeholder-only source file")
        passed_tests += 1
    else:
        print("[FAIL] Test 3: Falsely accepted placeholder-only source file")
    shutil.rmtree(tmp3)

    # Test 4: Task with invalid backlog (e.g. T145 not blocked) -> should reject
    tmp4 = setup_fixture()
    os.makedirs(os.path.join(tmp4, "rust-core/src"), exist_ok=True)
    with open(os.path.join(tmp4, "rust-core/src/protocol.rs"), "w") as f:
        f.write("pub fn transport() {}\n")
    # modify T145 to be PASSED instead of BLOCKED
    with open(os.path.join(tmp4, ".engineering/BACKLOG.json"), "r") as f:
        bg = json.load(f)
    for t in bg["tasks"]:
        if t["id"] == "T145":
            t["status"] = "PASSED"
            t["implementationFile"] = "rust-core/src/protocol.rs"
    with open(os.path.join(tmp4, ".engineering/BACKLOG.json"), "w") as f:
        json.dump(bg, f)
    res4 = subprocess.run([sys.executable, verifier_script, tmp4], capture_output=True)
    if res4.returncode != 0:
        print("[PASS] Test 4: Rejects hardware task T145 not marked BLOCKED")
        passed_tests += 1
    else:
        print("[FAIL] Test 4: Falsely accepted unblocked T145")
    shutil.rmtree(tmp4)

    # Test 5: Backlog with incorrect task count != 150 -> should reject
    tmp5 = setup_fixture()
    os.makedirs(os.path.join(tmp5, "rust-core/src"), exist_ok=True)
    with open(os.path.join(tmp5, "rust-core/src/protocol.rs"), "w") as f:
        f.write("pub fn transport() {}\n")
    with open(os.path.join(tmp5, ".engineering/BACKLOG.json"), "r") as f:
        bg = json.load(f)
    bg["tasks"] = bg["tasks"][:10] # only 10 tasks
    with open(os.path.join(tmp5, ".engineering/BACKLOG.json"), "w") as f:
        json.dump(bg, f)
    res5 = subprocess.run([sys.executable, verifier_script, tmp5], capture_output=True)
    if res5.returncode != 0:
        print("[PASS] Test 5: Rejects backlog with incorrect task count")
        passed_tests += 1
    else:
        print("[FAIL] Test 5: Falsely accepted backlog with != 150 tasks")
    shutil.rmtree(tmp5)

    # Test 6: Missing mandatory requirement file -> should reject
    tmp6 = setup_fixture()
    os.makedirs(os.path.join(tmp6, "rust-core/src"), exist_ok=True)
    with open(os.path.join(tmp6, "rust-core/src/protocol.rs"), "w") as f:
        f.write("pub fn transport() {}\n")
    os.remove(os.path.join(tmp6, "update_manifest.json"))
    res6 = subprocess.run([sys.executable, verifier_script, tmp6], capture_output=True)
    if res6.returncode != 0:
        print("[PASS] Test 6: Rejects missing mandatory manifest file")
        passed_tests += 1
    else:
        print("[FAIL] Test 6: Falsely accepted missing manifest file")
    shutil.rmtree(tmp6)

    # Test 7: Genuinely implemented and tested task with valid file and backlog -> should pass
    tmp7 = setup_fixture()
    os.makedirs(os.path.join(tmp7, "rust-core/src"), exist_ok=True)
    with open(os.path.join(tmp7, "rust-core/src/protocol.rs"), "w") as f:
        f.write("pub fn transport() { println!(\"transport active\"); }\n")
    res7 = subprocess.run([sys.executable, verifier_script, tmp7], capture_output=True)
    if res7.returncode == 0:
        print("[PASS] Test 7: Accepts genuinely implemented task and valid fixture")
        passed_tests += 1
    else:
        print("[FAIL] Test 7: Rejected valid implementation fixture, stderr:", res7.stderr.decode())
    shutil.rmtree(tmp7)

    print(f"=== Regression Tests Complete: {passed_tests}/{total_tests} passed ===")
    if passed_tests == total_tests:
        print("[SUCCESS] All controller and acceptance gate regression tests passed!")
        return True
    else:
        print("[FAIL] Some regression tests failed.")
        return False

if __name__ == "__main__":
    success = run_regression_tests()
    sys.exit(0 if success else 1)
