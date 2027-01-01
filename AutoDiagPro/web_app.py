#!/usr/bin/env python3
"""
AutoDiag Pro - Web Dashboard & Diagnostic Simulator
Runs locally in any web browser (Chrome, Firefox, Safari) on mobile or PC.
No Android Studio, no Git, no installation required!
"""

import http.server
import socketserver
import json
import urllib.parse
import threading
import time

state = {
    "profile": "berlingo_16_hdi_2017",
    "profile_name": "Citroën Berlingo 2017 (1.6 HDi Diesel)",
    "speed": 0.0,
    "rpm": 820.0,
    "load": 18.0,
    "coolant": 85.0,
    "voltage": 14.2,
    "battery_soc": 75.0,
    "inverter_temp": 38.0,
    "motor_rpm": 0.0,
    "dtcs": [
        {"code": "P0401", "system": "EGR System", "desc": "Exhaust Gas Recirculation Flow Insufficient", "cause": "Carbon buildup in EGR valve", "action": "Clean EGR valve and intake ports."}
    ],
    "timer": 0
}

def simulation_loop():
    while True:
        state["timer"] += 1
        t = state["timer"]
        cycle = t % 60
        if "berlingo" in state["profile"]:
            if cycle < 15:
                state["speed"] = 0.0; state["rpm"] = 820.0; state["load"] = 18.0
            elif cycle < 35:
                state["speed"] = 20.0 + (cycle - 15) * 3.5; state["rpm"] = 1500.0; state["load"] = 65.0
            else:
                state["speed"] = 90.0; state["rpm"] = 2200.0; state["load"] = 38.0
        else:
            if cycle < 15:
                state["speed"] = 0.0; state["rpm"] = 0.0; state["load"] = 15.0; state["battery_soc"] = 80.0; state["motor_rpm"] = 0.0
            elif cycle < 35:
                state["speed"] = 30.0 + (cycle - 15) * 3.0; state["rpm"] = 1200.0; state["load"] = 50.0; state["battery_soc"] = 68.0; state["motor_rpm"] = 2500.0
            else:
                state["speed"] = 90.0; state["rpm"] = 2000.0; state["load"] = 35.0; state["battery_soc"] = 60.0; state["motor_rpm"] = 5000.0
        
        if state["coolant"] < 90.0:
            state["coolant"] += 0.05
        time.sleep(0.5)

HTML_PAGE = """<!DOCTYPE html>
<html lang="en">
<head>
    <meta charset="UTF-8">
    <meta name="viewport" content="width=device-width, initial-scale=1.0">
    <title>AutoDiag Pro - Smart Vehicle Diagnostics</title>
    <style>
        :root {
            --bg-deep: #080808;
            --bg-surface: #151515;
            --surface-card: #202020;
            --border: #2A2A2A;
            --primary: #00E5FF;
            --secondary: #FFAB00;
            --error: #FF1744;
            --success: #00E676;
            --text-primary: #EDEDED;
            --text-muted: #A0A0A0;
        }
        body {
            margin: 0;
            font-family: system-ui, -apple-system, sans-serif;
            background: var(--bg-deep);
            color: var(--text-primary);
            padding: 16px;
        }
        .container {
            max-width: 600px;
            margin: 0 auto;
        }
        header {
            display: flex;
            justify-content: space-between;
            align-items: center;
            margin-bottom: 16px;
        }
        h1 { font-size: 20px; color: var(--primary); margin: 0; }
        .badge {
            background: var(--secondary);
            color: #000;
            padding: 4px 8px;
            border-radius: 6px;
            font-size: 11px;
            font-weight: bold;
        }
        .card {
            background: var(--surface-card);
            border: 1px solid var(--border);
            border-radius: 12px;
            padding: 16px;
            margin-bottom: 16px;
        }
        .gauges {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 16px;
            text-align: center;
        }
        .gauge-val {
            font-size: 42px;
            font-weight: bold;
            color: var(--primary);
        }
        .gauge-label {
            font-size: 12px;
            color: var(--text-muted);
        }
        .metrics-grid {
            display: grid;
            grid-template-columns: 1fr 1fr;
            gap: 12px;
            margin-top: 12px;
        }
        .metric-box {
            background: var(--bg-surface);
            padding: 12px;
            border-radius: 8px;
            border: 1px solid var(--border);
        }
        .metric-val { font-size: 18px; font-weight: bold; color: var(--text-primary); }
        .metric-title { font-size: 11px; color: var(--text-muted); }
        select, button {
            width: 100%;
            padding: 12px;
            background: var(--bg-surface);
            color: var(--text-primary);
            border: 1px solid var(--border);
            border-radius: 8px;
            font-size: 14px;
            margin-top: 8px;
            cursor: pointer;
        }
        button { background: var(--primary); color: #000; font-weight: bold; }
        .dtc-item {
            background: var(--bg-surface);
            border-left: 4px solid var(--error);
            padding: 12px;
            border-radius: 6px;
            margin-top: 8px;
        }
    </style>
</head>
<body>
    <div class="container">
        <header>
            <div>
                <h1>AutoDiag Pro</h1>
                <small id="profile-title" style="color: var(--text-muted);"></small>
            </div>
            <div class="badge">SIMULATION</div>
        </header>

        <div class="card">
            <label style="font-size: 12px; color: var(--text-muted);">Vehicle Profile:</label>
            <select id="profile-select" onchange="changeProfile()">
                <option value="berlingo_16_hdi_2017">Citroën Berlingo 2017 (1.6 HDi Diesel)</option>
                <option value="yaris_cross_hybrid_2026">Toyota Yaris Cross 2026 (1.5 Hybrid)</option>
            </select>
        </div>

        <div class="card">
            <div class="gauges">
                <div>
                    <div class="gauge-val" id="speed-val">0</div>
                    <div class="gauge-label">km/h</div>
                </div>
                <div>
                    <div class="gauge-val" id="rpm-val" style="color: var(--secondary);">820</div>
                    <div class="gauge-label">RPM</div>
                </div>
            </div>
            <div class="metrics-grid">
                <div class="metric-box">
                    <div class="metric-title">Coolant Temp</div>
                    <div class="metric-val" id="coolant-val">85.0 °C</div>
                </div>
                <div class="metric-box">
                    <div class="metric-title">Engine Load</div>
                    <div class="metric-val" id="load-val">18.0 %</div>
                </div>
                <div id="hybrid-box-1" class="metric-box" style="display:none;">
                    <div class="metric-title">Battery SOC</div>
                    <div class="metric-val" id="soc-val">75.0 %</div>
                </div>
                <div id="hybrid-box-2" class="metric-box" style="display:none;">
                    <div class="metric-title">Electric Motor RPM</div>
                    <div class="metric-val" id="motor-val">0 RPM</div>
                </div>
            </div>
        </div>

        <div class="card">
            <h3 style="margin-top:0; font-size:16px;">Diagnostic Trouble Codes (DTC)</h3>
            <button onclick="scanDtc()">Scan Diagnostic Codes</button>
            <div id="dtc-list">
                <div class="dtc-item">
                    <strong style="color: var(--error);">P0401 (EGR System)</strong>
                    <div style="font-size: 13px; margin-top: 4px;">Exhaust Gas Recirculation Flow Insufficient</div>
                    <div style="font-size: 11px; color: var(--text-muted); margin-top: 2px;">Action: Clean EGR valve and intake ports.</div>
                </div>
            </div>
        </div>
    </div>

    <script>
        function updateData() {
            fetch('/api/state')
                .then(res => res.json())
                .then(data => {
                    document.getElementById('profile-title').innerText = data.profile_name;
                    document.getElementById('speed-val').innerText = Math.round(data.speed);
                    document.getElementById('rpm-val').innerText = Math.round(data.rpm);
                    document.getElementById('coolant-val').innerText = data.coolant.toFixed(1) + ' °C';
                    document.getElementById('load-val').innerText = data.load.toFixed(1) + ' %';
                    
                    if (data.profile.includes('yaris')) {
                        document.getElementById('hybrid-box-1').style.display = 'block';
                        document.getElementById('hybrid-box-2').style.display = 'block';
                        document.getElementById('soc-val').innerText = data.battery_soc.toFixed(1) + ' %';
                        document.getElementById('motor-val').innerText = Math.round(data.motor_rpm) + ' RPM';
                    } else {
                        document.getElementById('hybrid-box-1').style.display = 'none';
                        document.getElementById('hybrid-box-2').style.display = 'none';
                    }

                    let dtcHtml = '';
                    data.dtcs.forEach(dtc => {
                        dtcHtml += `<div class="dtc-item">
                            <strong style="color: var(--error);">${dtc.code} (${dtc.system})</strong>
                            <div style="font-size: 13px; margin-top: 4px;">${dtc.desc}</div>
                            <div style="font-size: 11px; color: var(--text-muted); margin-top: 2px;">Action: ${dtc.action}</div>
                        </div>`;
                    });
                    document.getElementById('dtc-list').innerHTML = dtcHtml;
                });
        }

        function changeProfile() {
            let val = document.getElementById('profile-select').value;
            fetch('/api/profile?val=' + val).then(() => updateData());
        }

        function scanDtc() {
            fetch('/api/scan').then(res => res.json()).then(data => updateData());
        }

        setInterval(updateData, 500);
    </script>
</body>
</html>
"""

class ThreadedTCPServer(socketserver.ThreadingMixIn, socketserver.TCPServer):
    allow_reuse_address = True

class RequestHandler(http.server.SimpleHTTPRequestHandler):
    def do_GET(self):
        parsed = urllib.parse.urlparse(self.path)
        path = parsed.path
        query = urllib.parse.parse_qs(parsed.query)

        if path == "/" or path == "/index.html":
            self.send_response(200)
            self.send_header("Content-Type", "text/html")
            self.end_headers()
            self.wfile.write(HTML_PAGE.encode())
        elif path == "/api/state":
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.end_headers()
            self.wfile.write(json.dumps(state).encode())
        elif path == "/api/profile":
            val = query.get("val", ["berlingo_16_hdi_2017"])[0]
            state["profile"] = val
            if "berlingo" in val:
                state["profile_name"] = "Citroën Berlingo 2017 (1.6 HDi Diesel)"
            else:
                state["profile_name"] = "Toyota Yaris Cross 2026 (1.5 Hybrid)"
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.end_headers()
            self.wfile.write(json.dumps({"status": "ok"}).encode())
        elif path == "/api/scan":
            if "berlingo" in state["profile"]:
                new_dtc = {"code": "P242F", "system": "DPF / Emissions", "desc": "Diesel Particulate Filter Restriction", "cause": "Soot accumulation", "action": "Perform DPF regeneration cycle."}
            else:
                new_dtc = {"code": "P0A80", "system": "Hybrid Battery Pack", "desc": "Replace Hybrid Battery Pack", "cause": "Cell imbalance", "action": "Inspect hybrid battery cooling fan."}
            if new_dtc not in state["dtcs"]:
                state["dtcs"].insert(0, new_dtc)
            self.send_response(200)
            self.send_header("Content-Type", "application/json")
            self.end_headers()
            self.wfile.write(json.dumps({"status": "ok"}).encode())
        else:
            self.send_response(404)
            self.end_headers()

def run_server():
    threading.Thread(target=simulation_loop, daemon=True).start()
    # Bind to port 0 to let the OS pick any available free port
    with ThreadedTCPServer(("", 0), RequestHandler) as httpd:
        port = httpd.server_address[1]
        print(f"[+] AutoDiag Pro Web Dashboard running at http://localhost:{port}")
        httpd.serve_forever()

if __name__ == "__main__":
    run_server()
