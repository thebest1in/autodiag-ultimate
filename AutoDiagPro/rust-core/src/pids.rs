use serde::{Deserialize, Serialize};

#[derive(Debug, Clone, Serialize, Deserialize)]
pub struct SensorReading {
    pub code: String,
    pub name: String,
    pub raw_response: String,
    pub decoded_value: f64,
    pub unit: String,
    pub available: bool,
    pub timestamp_ms: u64,
    pub source: ReadingSource,
}

#[derive(Debug, Clone, Copy, PartialEq, Eq, Serialize, Deserialize)]
pub enum ReadingSource {
    Measured,
    Calculated,
    Estimated,
    Unavailable,
}

pub struct PidDecoder;

impl PidDecoder {
    pub fn decode(bytes: &[u8], timestamp: u64) -> Option<SensorReading> {
        if bytes.len() < 2 {
            return None;
        }
        let mode = bytes[0];
        let pid = bytes[1];
        let payload = &bytes[2..];

        match (mode, pid) {
            (0x41, 0x04) => {
                let val = if !payload.is_empty() { (payload[0] as f64 * 100.0) / 255.0 } else { 0.0 };
                Some(SensorReading { code: "0104".into(), name: "Engine Load".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "%".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x05) => {
                let val = if !payload.is_empty() { payload[0] as f64 - 40.0 } else { 0.0 };
                Some(SensorReading { code: "0105".into(), name: "Coolant Temperature".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "°C".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x0C) => {
                let val = if payload.len() >= 2 { ((payload[0] as f64 * 256.0) + payload[1] as f64) / 4.0 } else { 0.0 };
                Some(SensorReading { code: "010C".into(), name: "Engine RPM".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "RPM".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x0D) => {
                let val = if !payload.is_empty() { payload[0] as f64 } else { 0.0 };
                Some(SensorReading { code: "010D".into(), name: "Vehicle Speed".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "km/h".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x0F) => {
                let val = if !payload.is_empty() { payload[0] as f64 - 40.0 } else { 0.0 };
                Some(SensorReading { code: "010F".into(), name: "Intake Air Temperature".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "°C".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x10) => {
                let val = if payload.len() >= 2 { ((payload[0] as f64 * 256.0) + payload[1] as f64) / 100.0 } else { 0.0 };
                Some(SensorReading { code: "0110".into(), name: "Mass Air Flow (MAF)".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "g/s".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x11) => {
                let val = if !payload.is_empty() { (payload[0] as f64 * 100.0) / 255.0 } else { 0.0 };
                Some(SensorReading { code: "0111".into(), name: "Throttle Position".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "%".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x2F) => {
                let val = if !payload.is_empty() { (payload[0] as f64 * 100.0) / 255.0 } else { 0.0 };
                Some(SensorReading { code: "012F".into(), name: "Fuel Level".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "%".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x5C) => {
                let val = if !payload.is_empty() { payload[0] as f64 - 40.0 } else { 0.0 };
                Some(SensorReading { code: "015C".into(), name: "Engine Oil Temperature".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "°C".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            (0x41, 0x5E) => {
                let val = if payload.len() >= 2 { ((payload[0] as f64 * 256.0) + payload[1] as f64) / 20.0 } else { 0.0 };
                Some(SensorReading { code: "015E".into(), name: "Engine Fuel Rate".into(), raw_response: hex_enc(bytes), decoded_value: val, unit: "L/h".into(), available: true, timestamp_ms: timestamp, source: ReadingSource::Measured })
            }
            _ => None,
        }
    }
}

fn hex_enc(bytes: &[u8]) -> String {
    bytes.iter().map(|b| format!("{:02X}", b)).collect::<Vec<_>>().join(" ")
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_decode_engine_load() {
        let bytes = vec![0x41, 0x04, 0xFF];
        let reading = PidDecoder::decode(&bytes, 1000).unwrap();
        assert_eq!(reading.code, "0104");
        assert_eq!(reading.decoded_value, 100.0);
    }

    #[test]
    fn test_decode_coolant() {
        let bytes = vec![0x41, 0x05, 0x90];
        let reading = PidDecoder::decode(&bytes, 1000).unwrap();
        assert_eq!(reading.code, "0105");
        assert_eq!(reading.decoded_value, 104.0);
    }

    #[test]
    fn test_decode_rpm() {
        let bytes = vec![0x41, 0x0C, 0x1A, 0xF8];
        let reading = PidDecoder::decode(&bytes, 1000).unwrap();
        assert_eq!(reading.code, "010C");
        assert_eq!(reading.decoded_value, 1726.0);
    }

    #[test]
    fn test_decode_truncated() {
        let bytes = vec![0x41];
        assert!(PidDecoder::decode(&bytes, 1000).is_none());
    }

    #[test]
    fn test_boundary_bytes_decoding() {
        // Test boundary bytes 0x00, 0x7F, 0x80, 0xFF for Engine Load (0104)
        for &b in &[0x00, 0x7F, 0x80, 0xFF] {
            let bytes = vec![0x41, 0x04, b];
            let reading = PidDecoder::decode(&bytes, 1000).unwrap();
            assert!(reading.decoded_value >= 0.0);
            assert!(reading.decoded_value <= 100.0);
        }
    }
}
