use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct DtcAnalysis {
    pub code: String,
    pub system: String,
    pub description: String,
    pub confidence_level: String, // e.g. "High (92%)"
    pub evidence: Vec<String>,
    pub possible_causes: Vec<String>,
    pub recommended_inspection: String,
    pub severity: FaultSeverity,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum FaultSeverity {
    Low,
    Medium,
    High,
    Critical,
}

pub struct IntelligentDiagnosticEngine;

impl IntelligentDiagnosticEngine {
    pub fn analyze(code: &str, fuel_type: &str) -> DtcAnalysis {
        let code_upper = code.to_uppercase();
        match code_upper.as_str() {
            "P0401" => DtcAnalysis {
                code: code_upper,
                system: "Exhaust Gas Recirculation (EGR)".into(),
                description: "EGR Flow Insufficient Detected".into(),
                confidence_level: "High (94%)".into(),
                evidence: vec![
                    "MAF sensor readings lower than expected during EGR command".into(),
                    "Intake manifold pressure deviation".into(),
                ],
                possible_causes: vec![
                    "Heavy carbon/soot accumulation in EGR valve and intake manifold ports".into(),
                    "Stuck EGR valve actuator or vacuum leak".into(),
                ],
                recommended_inspection: "Inspect EGR valve physical movement, clean intake manifold carbon deposits, and check vacuum lines.".into(),
                severity: FaultSeverity::Medium,
            },
            "P242F" => DtcAnalysis {
                code: code_upper,
                system: "Diesel Particulate Filter (DPF)".into(),
                description: "DPF Restriction - Ash / Soot Accumulation".into(),
                confidence_level: "Critical (98%)".into(),
                evidence: vec![
                    "DPF differential pressure exceeds 65 kPa at 2500 RPM".into(),
                    "Exhaust gas temperature sensor upstream indicates regeneration failure".into(),
                ],
                possible_causes: vec![
                    "Excessive soot loading due to frequent short urban trips".into(),
                    "Faulty glow plugs or thermostat preventing passive regeneration".into(),
                ],
                recommended_inspection: "Check DPF differential pressure sensor, oil dilution level, and execute a forced dynamic regeneration cycle.".into(),
                severity: FaultSeverity::High,
            },
            "P0A80" => DtcAnalysis {
                code: code_upper,
                system: "Hybrid Battery Pack".into(),
                description: "Replace Hybrid Battery Pack".into(),
                confidence_level: "High (91%)".into(),
                evidence: vec![
                    "High voltage block voltage difference exceeds 0.6V".into(),
                    "Battery State of Charge (SOC) fluctuates rapidly under load".into(),
                ],
                possible_causes: vec![
                    "Degraded or unbalanced NiMH/Li-Ion battery modules".into(),
                    "Hybrid battery cooling fan obstruction or failure".into(),
                ],
                recommended_inspection: "Inspect battery block voltages using live data, check cooling fan filter, and perform battery balancing or module replacement.".into(),
                severity: FaultSeverity::Critical,
            },
            _ => DtcAnalysis {
                code: code_upper,
                system: "Powertrain / ECU".into(),
                description: "Diagnostic Trouble Code detected by ECU".into(),
                confidence_level: "Moderate (75%)".into(),
                evidence: vec!["DTC stored in ECU error memory".into()],
                possible_causes: vec!["Intermittent sensor signal or wiring harness anomaly".into()],
                recommended_inspection: "Review freeze-frame data and inspect related sensor wiring connectors.".into(),
                severity: FaultSeverity::Low,
            },
        }
    }
}
