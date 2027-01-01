#[derive(Debug, Clone, PartialEq, Eq)]
pub enum ElmCommand {
    Reset,               // ATZ
    EchoOff,             // ATE0
    LineFeedOff,         // ATL0
    SpacesOff,           // ATS0
    HeaderOn,            // ATH1
    SetProtocol(u8),     // ATSP0
    DescribeProtocol,    // ATDP
    Voltage,             // ATRV
    Custom(String),
}

impl ElmCommand {
    pub fn to_string_cmd(&self) -> String {
        match self {
            ElmCommand::Reset => "ATZ\r".to_string(),
            ElmCommand::EchoOff => "ATE0\r".to_string(),
            ElmCommand::LineFeedOff => "ATL0\r".to_string(),
            ElmCommand::SpacesOff => "ATS0\r".to_string(),
            ElmCommand::HeaderOn => "ATH1\r".to_string(),
            ElmCommand::SetProtocol(p) => format!("ATSP{}\r", p),
            ElmCommand::DescribeProtocol => "ATDP\r".to_string(),
            ElmCommand::Voltage => "ATRV\r".to_string(),
            ElmCommand::Custom(s) => format!("{}\r", s.trim()),
        }
    }
}

#[derive(Debug, Clone, PartialEq)]
pub enum ElmResponse {
    Ok,
    Data(Vec<u8>),
    MultiEcuData { ecu: String, data: Vec<u8> },
    MultiFrameData(Vec<u8>),
    Voltage(f64),
    Protocol(String),
    Searching,
    NoData,
    Timeout,
    Malformed(String),
    Error(String),
}

pub struct ElmParser;

impl ElmParser {
    pub fn parse_raw(raw: &str) -> ElmResponse {
        let raw_trimmed = raw.trim();
        if raw_trimmed.is_empty() {
            return ElmResponse::NoData;
        }
        if raw_trimmed.contains("TIMEOUT") || raw_trimmed.contains("BUFFER FULL") {
            return ElmResponse::Timeout;
        }

        let lines: Vec<String> = raw
            .split(['\r', '\n'])
            .map(|l| l.replace('>', "").trim().to_string())
            .filter(|l| !l.is_empty())
            .collect();

        if lines.is_empty() {
            return ElmResponse::NoData;
        }

        let mut all_hex_bytes = Vec::new();
        let mut ecu_address: Option<String> = None;

        for line in &lines {
            if line == "OK" {
                return ElmResponse::Ok;
            }
            if line == "NO DATA" || line == "?" {
                return ElmResponse::NoData;
            }
            if line.starts_with("ERROR") || line.contains("UNABLE TO CONNECT") || line.contains("BUS INIT") {
                return ElmResponse::Error(line.clone());
            }
            if line.ends_with('V') || line.starts_with("ELM") {
                let v_str: String = line.chars().filter(|c| c.is_ascii_digit() || *c == '.').collect();
                if let Ok(v) = v_str.parse::<f64>() {
                    return ElmResponse::Voltage(v);
                }
            }
            if line.starts_with("ISO") || line.starts_with("SAE") || line.starts_with("CAN") || line.starts_with("KWP") {
                return ElmResponse::Protocol(line.clone());
            }

            let tokens: Vec<&str> = line.split_whitespace().collect();
            if !tokens.is_empty() {
                let mut start_idx = 0;
                if tokens[0].len() == 3 && tokens[0].chars().all(|c| c.is_ascii_hexdigit()) {
                    ecu_address = Some(tokens[0].to_string());
                    start_idx = 1;
                }

                let mut line_bytes = Vec::new();
                for token in &tokens[start_idx..] {
                    if token.len() == 2 && token.chars().all(|c| c.is_ascii_hexdigit()) {
                        if let Ok(b) = u8::from_str_radix(token, 16) {
                            line_bytes.push(b);
                        }
                    } else if token.len() > 2 && token.len() % 2 == 0 && token.chars().all(|c| c.is_ascii_hexdigit()) {
                        for i in (0..token.len()).step_by(2) {
                            if let Ok(b) = u8::from_str_radix(&token[i..i+2], 16) {
                                line_bytes.push(b);
                            }
                        }
                    }
                }

                if !line_bytes.is_empty() {
                    all_hex_bytes.extend(line_bytes);
                }
            }
        }

        if lines.iter().any(|l| l.contains("SEARCHING")) {
            return ElmResponse::Searching;
        }

        if !all_hex_bytes.is_empty() {
            if all_hex_bytes.len() >= 2 && (all_hex_bytes[0] & 0xF0) == 0x10 {
                return ElmResponse::MultiFrameData(all_hex_bytes);
            }
            if let Some(ecu) = ecu_address {
                return ElmResponse::MultiEcuData { ecu, data: all_hex_bytes };
            }
            return ElmResponse::Data(all_hex_bytes);
        }

        ElmResponse::Malformed(lines.first().cloned().unwrap_or_else(|| raw_trimmed.to_string()))
    }
}

#[cfg(test)]
mod tests {
    use super::*;

    #[test]
    fn test_parser() {
        assert_eq!(ElmParser::parse_raw("OK\r\n>"), ElmResponse::Ok);
        assert_eq!(ElmParser::parse_raw("12.4V\r\n>"), ElmResponse::Voltage(12.4));
        assert_eq!(ElmParser::parse_raw("41 0C 1A F8\r\n>"), ElmResponse::Data(vec![0x41, 0x0C, 0x1A, 0xF8]));
    }

    #[test]
    fn test_multi_ecu_and_protocols() {
        let resp = ElmParser::parse_raw("7E8 41 04 50\r\n>");
        assert_eq!(resp, ElmResponse::MultiEcuData { ecu: "7E8".to_string(), data: vec![0x41, 0x04, 0x50] });

        let proto = ElmParser::parse_raw("ISO 15765-4 (CAN 11/500)\r\n>");
        assert_eq!(proto, ElmResponse::Protocol("ISO 15765-4 (CAN 11/500)".to_string()));
    }

    #[test]
    fn test_multiframe_and_timeout() {
        let mf = ElmParser::parse_raw("10 14 49 02 01 02 03 04\r\n>");
        match mf {
            ElmResponse::MultiFrameData(bytes) => assert_eq!(bytes[0], 0x10),
            _ => panic!("Expected MultiFrameData"),
        }

        let timeout = ElmParser::parse_raw("BUFFER FULL\r\n>");
        assert_eq!(timeout, ElmResponse::Timeout);

        let malformed = ElmParser::parse_raw("INVALID RESP\r\n>");
        assert_eq!(malformed, ElmResponse::Malformed("INVALID RESP".to_string()));
    }
}
