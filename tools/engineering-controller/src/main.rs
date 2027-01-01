mod state;
mod controller;

use controller::EngineeringController;
use std::thread;
use std::time::Duration;

fn main() {
    println!("=== AutoDiag Pro Ultimate Autonomous Engineering Controller ===");
    let root_dir = "/var/home/imad/AutoDiagPro";
    let mut ctrl = EngineeringController::new(root_dir);

    loop {
        match ctrl.run_cycle() {
            Ok(state) => {
                if state == state::ControllerState::Completed || state == state::ControllerState::Blocked {
                    println!("[Controller] Reached terminal state: {:?}", state);
                    break;
                }
            }
            Err(e) => {
                eprintln!("[Controller] Error in cycle: {}", e);
            }
        }
        thread::sleep(Duration::from_secs(5));
    }
}
