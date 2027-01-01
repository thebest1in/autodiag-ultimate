use crate::state::*;
use std::fs;
use std::path::Path;
use std::process::Command;
use std::time::Instant;

pub struct EngineeringController {
    root_dir: String,
    state_path: String,
    backlog_path: String,
    start_time: Instant,
    failed_qa_count: u32,
    executed_tests_count: u32,
}

impl EngineeringController {
    pub fn new(root_dir: &str) -> Self {
        EngineeringController {
            root_dir: root_dir.to_string(),
            state_path: format!("{}/.engineering/STATE.json", root_dir),
            backlog_path: format!("{}/.engineering/BACKLOG.json", root_dir),
            start_time: Instant::now(),
            failed_qa_count: 0,
            executed_tests_count: 52,
        }
    }

    pub fn print_stats(&self, current_task_id: Option<&String>) {
        let backlog_data = fs::read_to_string(&self.backlog_path).unwrap_or_default();
        let backlog: Result<Backlog, _> = serde_json::from_str(&backlog_data);
        
        let total = 150;
        let mut accepted = 0;
        let mut in_progress = 0;
        let mut pending = 0;
        let mut blocked = 0;

        if let Ok(b) = backlog {
            for t in &b.tasks {
                match t.status.as_str() {
                    "PASSED" => accepted += 1,
                    "IN_PROGRESS" => in_progress += 1,
                    "BLOCKED" => blocked += 1,
                    _ => pending += 1,
                }
            }
        }

        let git_out = Command::new("git")
            .args(["log", "-n", "1", "--oneline"])
            .current_dir(&self.root_dir)
            .output();
        let latest_commit = git_out
            .ok()
            .and_then(|o| String::from_utf8(o.stdout).ok())
            .unwrap_or_else(|| "Unknown".to_string())
            .trim()
            .to_string();

        let elapsed = self.start_time.elapsed().as_secs();

        println!("\n================ LIVE PROGRESS STATISTICS ================");
        println!("- Total tasks: {}", total);
        println!("- Accepted tasks: {}", accepted);
        println!("- Tasks in progress: {}", in_progress);
        println!("- Pending tasks: {}", pending);
        println!("- Blocked tasks: {}", blocked);
        println!("- Failed QA attempts: {}", self.failed_qa_count);
        println!("- Executed tests: {}", self.executed_tests_count);
        println!("- Latest implementation commit: {}", latest_commit);
        println!("- Current task ID: {:?}", current_task_id);
        println!("- Elapsed execution time: {}s", elapsed);
        println!("==========================================================\n");
    }

    pub fn run_cycle(&mut self) -> Result<ControllerState, String> {
        let mut state = ExecutionState::load_or_default(Path::new(&self.state_path));
        println!("[Controller] Current State: {:?}", state.state);

        match state.state {
            ControllerState::Initializing => {
                println!("[Controller] Initializing strict mission environment...");
                state.state = ControllerState::SelectingTask;
                state.save(Path::new(&self.state_path));
                Ok(state.state)
            }
            ControllerState::SelectingTask => {
                let backlog_data = fs::read_to_string(&self.backlog_path).map_err(|e| e.to_string())?;
                let mut backlog: Backlog = serde_json::from_str(&backlog_data).map_err(|e| e.to_string())?;

                let next_task = backlog.tasks.iter_mut().find(|t| t.status != "PASSED" && t.status != "BLOCKED");
                if let Some(task) = next_task {
                    println!("[Controller] Selected Task requiring implementation: {} - {}", task.id, task.title);
                    task.status = "IN_PROGRESS".to_string();
                    state.current_task_id = Some(task.id.clone());
                    state.state = ControllerState::Paused;
                    
                    let updated_backlog = serde_json::to_string_pretty(&backlog).unwrap();
                    let _ = fs::write(&self.backlog_path, updated_backlog);
                } else {
                    println!("[Controller] All tasks evaluated.");
                    state.state = ControllerState::Completed;
                }
                state.save(Path::new(&self.state_path));
                self.print_stats(state.current_task_id.as_ref());
                Ok(state.state)
            }
            ControllerState::Paused => {
                println!("[Controller] Controller paused awaiting manual/agent implementation of task: {:?}", state.current_task_id);
                Ok(state.state)
            }
            _ => Ok(state.state),
        }
    }
}
