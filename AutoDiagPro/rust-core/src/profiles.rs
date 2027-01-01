use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct VehicleProfileConfig {
    pub id: String,
    pub name: String,
    pub fuel_type: FuelType,
    pub engine_displacement: String,
    pub default_fuel_price_mad: f64,
    pub supported_custom_pids: Vec<String>,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum FuelType {
    Diesel,
    HybridPetrol,
    Petrol,
    Electric,
}

pub struct VehicleProfiles;

impl VehicleProfiles {
    pub fn get_profiles() -> Vec<VehicleProfileConfig> {
        vec![
            VehicleProfileConfig {
                id: "berlingo_16_hdi_2017".into(),
                name: "Citroën Berlingo 2017 (1.6 HDi Diesel)".into(),
                fuel_type: FuelType::Diesel,
                engine_displacement: "1.6L".into(),
                default_fuel_price_mad: 12.5,
                supported_custom_pids: vec!["DPF_TEMP".into(), "DPF_SOOT".into(), "OIL_TEMP".into(), "EGR_POS".into()],
            },
            VehicleProfileConfig {
                id: "yaris_cross_hybrid_2026".into(),
                name: "Toyota Yaris Cross 2026 (1.5 Hybrid)".into(),
                fuel_type: FuelType::HybridPetrol,
                engine_displacement: "1.5L Dynamic Force".into(),
                default_fuel_price_mad: 14.2,
                supported_custom_pids: vec!["HYBRID_BATTERY_SOC".into(), "INVERTER_TEMP".into(), "ELECTRIC_MOTOR_RPM".into(), "REGEN_BRAKE_kW".into()],
            },
        ]
    }
}
