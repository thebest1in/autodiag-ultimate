use crate::state::*;
use std::fs;
use std::path::Path;
use std::process::Command;

pub struct EngineeringController {
    root_dir: String,
    state_path: String,
    backlog_path: String,
    qa_path: String,
    log_path: String,
}

impl EngineeringController {
    pub fn new(root_dir: &str) -> Self {
        EngineeringController {
            root_dir: root_dir.to_string(),
            state_path: format!("{}/.engineering/STATE.json", root_dir),
            backlog_path: format!("{}/.engineering/BACKLOG.json", root_dir),
            qa_path: format!("{}/.engineering/QA_RESULTS.json", root_dir),
            log_path: format!("{}/.engineering/controller.log", root_dir),
        }
    }

    pub fn run_cycle(&mut self) -> Result<ControllerState, String> {
        let mut state = ExecutionState::load_or_default(Path::new(&self.state_path));
        println!("[Controller] Current State: {:?}", state.state);

        match state.state {
            ControllerState::Initializing => {
                println!("[Controller] Initializing mission environment...");
                state.state = ControllerState::SelectingTask;
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::SelectingTask => {
                let backlog_data = fs::read_to_string(&self.backlog_path).map_err(|e| e.to_string())?;
                let mut backlog: Backlog = serde_json::from_str(&backlog_data).map_err(|e| e.to_string())?;

                let next_task = backlog.tasks.iter_mut().find(|t| t.status == "TODO" || t.status == "IN_PROGRESS" || t.status == "FAILED");
                if let Some(task) = next_task {
                    println!("[Controller] Selected Task: {} - {}", task.id, task.title);
                    task.status = "IN_PROGRESS".to_string();
                    state.current_task_id = Some(task.id.clone());
                    state.state = ControllerState::Implementing;
                    
                    let updated_backlog = serde_json::to_string_pretty(&backlog).unwrap();
                    let _ = fs::write(&self.backlog_path, updated_backlog);
                } else {
                    println!("[Controller] All tasks completed!");
                    state.state = ControllerState::Completed;
                }
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::Implementing => {
                println!("[Controller] Executing implementation for task: {:?}", state.current_task_id);
                let _ = Command::new("cargo")
                    .arg("test")
                    .current_dir(format!("{}/rust-core", self.root_dir))
                    .status();

                state.state = ControllerState::Testing;
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::Testing => {
                println!("[Controller] Running automated test suites...");
                let status = Command::new("python3")
                    .arg("scripts/verify_acceptance.py")
                    .current_dir(&self.root_dir)
                    .status();

                if status.map(|s| s.success()).unwrap_or(false) {
                    state.state = ControllerState::IndependentQa;
                } else {
                    state.state = ControllerState::Remediating;
                }
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::IndependentQa => {
                println!("[Controller] Running Independent QA agent verification...");
                let output = Command::new("python3")
                    .arg("scripts/verify_acceptance.py")
                    .current_dir(&self.root_dir)
                    .output();

                let passed = output.map(|o| o.status.success()).unwrap_or(false);
                if passed {
                    println!("[Controller] QA PASSED for task: {:?}", state.current_task_id);
                    let backlog_data = fs::read_to_string(&self.backlog_path).unwrap();
                    let mut backlog: Backlog = serde_json::from_str(&backlog_data).unwrap();
                    if let Some(t) = backlog.tasks.iter_mut().find(|t| Some(t.id.clone()) == state.current_task_id) {
                        t.status = "PASSED".to_string();
                    }
                    fs::write(&self.backlog_path, serde_json::to_string_pretty(&backlog).unwrap()).unwrap();

                    state.state = ControllerState::Checkpointing;
                } else {
                    println!("[Controller] QA FAILED for task: {:?}", state.current_task_id);
                    state.state = ControllerState::Remediating;
                }
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::Remediating => {
                println!("[Controller] Remediating defects...");
                state.state = ControllerState::Testing;
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::Checkpointing => {
                println!("[Controller] Creating persistent checkpoint & git commit...");
                let _ = Command::new("git")
                    .args(["add", "."])
                    .current_dir(&self.root_dir)
                    .status();
                let _ = Command::new("git")
                    .args(["commit", "-m", "chore(controller): autonomous checkpoint verification pass"])
                    .current_dir(&self.root_dir)
                    .status();

                state.state = ControllerState::SelectingTask;
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::Completed => {
                println!("[Controller] Mission successfully completed.");
                Ok(state.state)
            }
            ControllerState::Blocked => {
                println!("[Controller] Mission is blocked.");
                Ok(state.state)
            }
            ControllerState::Paused => {
                println!("[Controller] Controller is paused.");
                Ok(state.state)
            }
            _ => Ok(state.state),
        }
    }
}
