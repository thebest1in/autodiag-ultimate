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
    Voltage(f64),
    Protocol(String),
    Searching,
    NoData,
    Error(String),
}

pub struct ElmParser;

impl ElmParser {
    pub fn parse_raw(raw: &str) -> ElmResponse {
        let lines: Vec<String> = raw
            .split(['\r', '\n'])
            .map(|l| l.replace('>', "").trim().to_string())
            .filter(|l| !l.is_empty())
            .collect();

        if lines.is_empty() {
            return ElmResponse::NoData;
        }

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
            if line.starts_with("ISO") || line.starts_with("SAE") || line.starts_with("CAN") {
                return ElmResponse::Protocol(line.clone());
            }

            let hex_str: String = line.chars().filter(|c| c.is_ascii_hexdigit()).collect();
            if hex_str.len() >= 4 && hex_str.len() % 2 == 0 {
                let mut bytes = Vec::new();
                for i in (0..hex_str.len()).step_by(2) {
                    if let Ok(b) = u8::from_str_radix(&hex_str[i..i+2], 16) {
                        bytes.push(b);
                    }
                }
                if !bytes.is_empty() {
                    return ElmResponse::Data(bytes);
                }
            }
        }

        if lines.iter().any(|l| l.contains("SEARCHING")) {
            return ElmResponse::Searching;
        }

        ElmResponse::NoData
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
}
