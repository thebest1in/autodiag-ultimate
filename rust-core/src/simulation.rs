#![cfg(test)]

use crate::pids::{SensorReading, ReadingSource};

pub struct SimulationEngine {
    timer: u64,
    profile_id: String,
    speed: f64,
    rpm: f64,
    load: f64,
    coolant: f64,
    voltage: f64,
    maf: f64,
    battery_soc: f64,
    inverter_temp: f64,
    motor_rpm: f64,
}

impl SimulationEngine {
    pub fn new() -> Self {
        Self {
            timer: 0,
            profile_id: "berlingo_16_hdi_2017".into(),
            speed: 0.0,
            rpm: 820.0,
            load: 18.0,
            coolant: 85.0,
            voltage: 14.2,
            maf: 12.0,
            battery_soc: 75.0,
            inverter_temp: 38.0,
            motor_rpm: 0.0,
        }
    }

    pub fn set_profile(&mut self, profile_id: &str) {
        self.profile_id = profile_id.to_string();
    }

    pub fn update(&mut self) {
        self.timer += 1;
        let c = (self.timer % 60) as f64;
        if c < 15.0 {
            self.speed = 0.0;
            self.rpm = if self.profile_id.contains("yaris") { 0.0 } else { 820.0 };
            self.load = 15.0;
            self.maf = 10.0;
        } else if c < 35.0 {
            self.speed = 30.0 + (c - 15.0) * 2.5;
            self.rpm = 1800.0;
            self.load = 55.0;
            self.maf = 35.0;
        } else {
            self.speed = 90.0;
            self.rpm = 2400.0;
            self.load = 40.0;
            self.maf = 50.0;
        }
        if self.coolant < 90.0 {
            self.coolant += 0.01;
        }
        if self.profile_id.contains("yaris") {
            self.battery_soc = 75.0 + (c.sin() * 5.0);
            self.inverter_temp = 42.0 + (c.cos() * 2.0);
            self.motor_rpm = if self.speed > 5.0 { self.speed * 45.0 } else { 0.0 };
        }
    }

    pub fn get_reading(&self, code: &str, timestamp: u64) -> Option<SensorReading> {
        match code.to_uppercase().as_str() {
            "010C" => Some(SensorReading { code: code.into(), name: "Engine RPM".into(), raw_response: "41 0C 0B 54".into(), decoded_value: self.rpm, unit: "RPM".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured }),
            "010D" => Some(SensorReading { code: code.into(), name: "Vehicle Speed".into(), raw_response: "41 0D 3C".into(), decoded_value: self.speed, unit: "km/h".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured }),
            "0105" => Some(SensorReading { code: code.into(), name: "Coolant Temperature".into(), raw_response: "41 05 5A".into(), decoded_value: self.coolant, unit: "°C".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured }),
            "0104" => Some(SensorReading { code: code.into(), name: "Engine Load".into(), raw_response: "41 04 4C".into(), decoded_value: self.load, unit: "%".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured }),
            "0142" => Some(SensorReading { code: code.into(), name: "Control Module Voltage".into(), raw_response: "41 42 B9 50".into(), decoded_value: self.voltage, unit: "V".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured }),
            "BATTERY_SOC" => Some(SensorReading { code: code.into(), name: "Hybrid Battery SOC".into(), raw_response: "22 11 4B".into(), decoded_value: self.battery_soc, unit: "%".into(), available: self.profile_id.contains("yaris"), timestamp_ms: timestamp, source: ReadingSource::Estimated }),
            "MOTOR_RPM" => Some(SensorReading { code: code.into(), name: "Electric Motor RPM".into(), raw_response: "22 11 4D".into(), decoded_value: self.motor_rpm, unit: "RPM".into(), available: self.profile_id.contains("yaris"), timestamp_ms: timestamp, source: ReadingSource::Estimated }),
            _ => None,
        }
    }
}
