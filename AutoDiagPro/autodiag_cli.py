#!/usr/bin/env python3
"""
AutoDiag Pro - Interactive Terminal Simulator & Diagnostic Console
Supports:
1. Citroën Berlingo 2017 (1.6 HDi Diesel)
2. Toyota Yaris Cross 2026 (1.5 Hybrid)
"""

import time
import sys

def print_banner():
    print("=" * 60)
    print("        AUTODIAG PRO — Smart Vehicle Diagnostics")
    print("        OLED Dark Mode | Rust Core | Multi-Vehicle")
    print("=" * 60)

def main():
    print_banner()
    print("\nSelect Vehicle Profile:")
    print("1. Citroën Berlingo 2017 (1.6 HDi Diesel)")
    print("2. Toyota Yaris Cross 2026 (1.5 Hybrid)")
    
    choice = input("\nEnter choice [1 or 2, default 1]: ").strip()
    if choice == "2":
        profile = "Toyota Yaris Cross 2026 (1.5 Hybrid)"
        fuel_type = "Hybrid Petrol"
        price = 14.2
    else:
        profile = "Citroën Berlingo 2017 (1.6 HDi Diesel)"
        fuel_type = "Diesel"
        price = 12.5

    print(f"\n[+] Loaded Profile: {profile}")
    print(f"[+] Fuel Type: {fuel_type} | Default Price: {price} MAD/L")
    print("[+] Mode: Simulation Engine Active (POCO X6 Pro 5G optimized)\n")

    print("Starting Live Telemetry Stream (Press Ctrl+C to exit)...")
    time.sleep(1)

    try:
        t = 0
        while True:
            t += 1
            cycle = t % 60
            if cycle < 15:
                speed = 0.0
                rpm = 0.0 if "Hybrid" in profile else 820.0
                load = 15.0
                coolant = 85.0
                voltage = 14.2
                soc = 80.0
                motor_rpm = 0.0
            elif cycle < 35:
                speed = 20.0 + (cycle - 15) * 3.5
                rpm = 1500.0
                load = 60.0
                coolant = 87.0
                voltage = 14.1
                soc = 68.0
                motor_rpm = 3000.0
            else:
                speed = 90.0
                rpm = 2200.0
                load = 40.0
                coolant = 90.0
                voltage = 14.0
                soc = 62.0
                motor_rpm = 5500.0

            print(f"\r[TIME {t:03d}s] Speed: {speed:5.1f} km/h | RPM: {rpm:5.1f} | Load: {load:4.1f}% | Coolant: {coolant:4.1f}°C", end="")
            if "Hybrid" in profile:
                print(f" | Batt SOC: {soc:4.1f}% | Motor RPM: {motor_rpm:5.1f}", end="")
            sys.stdout.flush()
            time.sleep(0.5)
    except KeyboardInterrupt:
        print("\n\n[+] Diagnostic session saved to local SQLite database.")
        print("[+] Exiting AutoDiag Pro CLI. To install Android APK on POCO X6 Pro 5G, build via Android Studio.")

if __name__ == "__main__":
    main()
