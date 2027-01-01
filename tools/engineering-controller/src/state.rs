use serde::{Deserialize, Serialize};
use std::fs;
use std::path::Path;

#[derive(Debug, Clone, Serialize, Deserialize, PartialEq)]
pub enum ControllerState {
    Initializing,
    SelectingTask,
    Implementing,
    Testing,
    IndependentQa,
    Remediating,
    Checkpointing,
    Relaunching,
    Completed,
    Blocked,
    Paused,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Task {
    pub id: String,
    pub title: String,
    pub priority: String,
    pub status: String,
    #[serde(default)]
    pub retries: u32,
    #[serde(default)]
    pub evidence: String,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct Backlog {
    pub milestone: String,
    #[serde(default)]
    pub versionCode: u32,
    #[serde(default)]
    pub versionName: String,
    #[serde(default)]
    pub totalTasks: u32,
    pub tasks: Vec<Task>,
}

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct ExecutionState {
    pub state: ControllerState,
    pub current_task_id: Option<String>,
    pub consecutive_no_progress_cycles: u32,
    pub max_retries: u32,
    pub execution_window_hours: u32,
}

impl ExecutionState {
    pub fn load_or_default(path: &Path) -> Self {
        if path.exists() {
            if let Ok(data) = fs::read_to_string(path) {
                if let Ok(state) = serde_json::from_str(&data) {
                    return state;
                }
            }
        }
        ExecutionState {
            state: ControllerState::Initializing,
            current_task_id: None,
            consecutive_no_progress_cycles: 0,
            max_retries: 3,
            execution_window_hours: 8,
        }
    }

    pub fn save(&self, path: &Path) {
        if let Ok(data) = serde_json::to_string_pretty(self) {
            let _ = fs::write(path, data);
        }
    }
}
