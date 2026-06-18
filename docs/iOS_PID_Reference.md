# Ford 6.7L Powerstroke PID Reference

Reference document for iOS implementation of OBD-II sensor data parsing.

**Vehicle Compatibility:** 2017-2024 Ford 6.7L Powerstroke Diesel

---

## OBD Command Format

### Sending Commands

| Mode | Command Format | Example |
|------|----------------|---------|
| Mode 01 (Standard OBD) | `01 XX` | `01 05` (Coolant Temp) |
| Mode 22 (Ford Manufacturer) | `22 XXXX` | `22 F45C` (Oil Temp) |

### Response Format

| Mode | Response Format | Example |
|------|-----------------|---------|
| Mode 01 | `41 XX DD [DD...]` | `41 05 7B` |
| Mode 22 | `62 XXXX DD [DD...]` | `62 F45C 8A` |

**Parsing Notes:**
- Strip command echo if present
- First bytes are mode response (`41` for Mode 01, `62` for Mode 22)
- Data bytes follow the PID code
- Bytes are labeled A, B, C, D, E, F, G, H, I (A = first data byte)

---

## Temperature Sensors

### Oil Temperature
| Property | Value |
|----------|-------|
| PID | `F45C` |
| Mode | 22 |
| Command | `22 F45C` |
| Formula | `A - 40` |
| Native Unit | Celsius |
| Bytes Required | 1 |

### Coolant Temperature (Primary)
| Property | Value |
|----------|-------|
| PID | `05` |
| Mode | 01 |
| Command | `01 05` |
| Formula | `A - 40` |
| Native Unit | Celsius |
| Bytes Required | 1 |

### Coolant Temperature 2
| Property | Value |
|----------|-------|
| PID | `F467` |
| Mode | 22 |
| Command | `22 F467` |
| Formula | `C - 40` (use byte C, not A) |
| Native Unit | Celsius |
| Bytes Required | 3 |

### Transmission Temperature
| Property | Value |
|----------|-------|
| PID | `1E1C` |
| Mode | 22 |
| Command | `22 1E1C` |
| Formula | `((SIGNED(A) * 256) + B) * (5 / 80)` |
| Native Unit | Celsius |
| Bytes Required | 2 |
| Note | Byte A is **signed** (-128 to 127) |

### Ambient Air Temperature
| Property | Value |
|----------|-------|
| PID | `F446` |
| Mode | 22 |
| Command | `22 F446` |
| Formula | `A - 40` |
| Native Unit | Celsius |
| Bytes Required | 1 |

### Intake Air Temperature 1
| Property | Value |
|----------|-------|
| PID | `F468` |
| Mode | 22 |
| Command | `22 F468` |
| Formula | `B - 40` (use byte B) |
| Native Unit | Celsius |
| Bytes Required | 2 |

### Intake Air Temperature 2
| Property | Value |
|----------|-------|
| PID | `F477` |
| Mode | 22 |
| Command | `22 F477` |
| Formula | `B - 40` (use byte B) |
| Native Unit | Celsius |
| Bytes Required | 2 |

### EGR Cooler Inlet (EGRCIT)
| Property | Value |
|----------|-------|
| PID | `F480` |
| Mode | 22 |
| Command | `22 F480` |
| Formula | `A - 40` |
| Native Unit | Celsius |
| Bytes Required | 1 |
| Note | **Confirmed via ForScan** - Hot exhaust BEFORE entering EGR cooler (~392°F/200°C at idle) |

### EGR Cooler Outlet (EGRT11)
| Property | Value |
|----------|-------|
| PID | `F46B` |
| Mode | 22 |
| Command | `22 F46B` |
| Formula | `(((A * 256) + B) * 0.007) - 40` |
| Native Unit | Fahrenheit (convert to C: `(F - 32) * 5/9`) |
| Bytes Required | 2 |
| Note | Bank 1 Sensor 1, from ScanGauge/Torque forums |

---

## Exhaust Gas Temperature (EGT) Sensors

All EGT sensors use **PID F478** but read different byte positions.

### EGT Post Turbo
| Property | Value |
|----------|-------|
| PID | `F478` |
| Mode | 22 |
| Command | `22 F478` |
| Formula | `(((B * 256) + C) * 0.18) - 40` |
| Native Unit | Fahrenheit (convert to C) |
| Bytes Required | 3 (uses B, C) |

### EGT Post SCR / Pre DPF
| Property | Value |
|----------|-------|
| PID | `F478` |
| Mode | 22 |
| Command | `22 F478` |
| Formula | `(((D * 256) + E) * 0.18) - 40` |
| Native Unit | Fahrenheit (convert to C) |
| Bytes Required | 5 (uses D, E) |

### EGT Pre DPF
| Property | Value |
|----------|-------|
| PID | `F478` |
| Mode | 22 |
| Command | `22 F478` |
| Formula | `(((F * 256) + G) * 0.18) - 40` |
| Native Unit | Fahrenheit (convert to C) |
| Bytes Required | 7 (uses F, G) |

### EGT Post DPF
| Property | Value |
|----------|-------|
| PID | `F478` |
| Mode | 22 |
| Command | `22 F478` |
| Formula | `(((H * 256) + I) * 0.18) - 40` |
| Native Unit | Fahrenheit (convert to C) |
| Bytes Required | 9 (uses H, I) |

**EGT vs EGRT Clarification:**
- **EGT** = Exhaust Gas Temperature (post-turbo exhaust path)
- **EGRT** = Exhaust Gas Recirculation Temperature (EGR cooler system)
- These are different sensor systems!

---

## Pressure Sensors

### Boost (Intake Manifold Absolute Pressure)
| Property | Value |
|----------|-------|
| PID | `87` |
| Mode | 01 |
| Command | `01 87` |
| Formula | `((((B * 256) + C) * 0.00393) + 2.25) - 14.7` |
| Native Unit | PSI (gauge) |
| Bytes Required | 3 (uses B, C) |
| Note | Subtracts ~14.7 PSI barometric for gauge pressure |

To convert PSI to kPa: `PSI * 6.89476`

### Fuel Rail Pressure (High)
| Property | Value |
|----------|-------|
| PID | `F46D` |
| Mode | 22 |
| Command | `22 F46D` |
| Formula | `((D * 65536) + (E * 256) + F) / 2560` |
| Native Unit | Bar |
| Bytes Required | 6 (uses D, E, F) |

### Fuel Rail Pressure (Low Side)
| Property | Value |
|----------|-------|
| PID | `064E` |
| Mode | 22 |
| Command | `22 064E` |
| Formula | `((A * 256) + B) / 2` |
| Native Unit | PSI |
| Bytes Required | 2 |

### Exhaust Back Pressure
| Property | Value |
|----------|-------|
| PID | `F473` |
| Mode | 22 |
| Command | `22 F473` |
| Formula | `((B * 256) + C) / 100` |
| Native Unit | kPa |
| Bytes Required | 3 (uses B, C) |

### DPF Differential Pressure
| Property | Value |
|----------|-------|
| PID | `F47A` |
| Mode | 22 |
| Command | `22 F47A` |
| Formula | `((D * 256) + E) / 100` |
| Native Unit | kPa |
| Bytes Required | 5 (uses D, E) |

---

## DPF / Regen Sensors

### DPF Soot Level
| Property | Value |
|----------|-------|
| PID | `042C` |
| Mode | 22 |
| Command | `22 042C` |
| Formula | `((((A * 256) + B) * (100 / 65535)) - 1) / 1.75 * 100` |
| Native Unit | Percent |
| Bytes Required | 2 |

### Regen Status
| Property | Value |
|----------|-------|
| PID | `F48B` |
| Mode | 22 |
| Command | `22 F48B` |
| Formula | `(B & 0x01) != 0 ? 1 : 0` |
| Native Unit | Binary (0 = off, 1 = active) |
| Bytes Required | 2 (uses bit 0 of byte B) |

### Distance Since Last Regen
| Property | Value |
|----------|-------|
| PID | `0434` |
| Mode | 22 |
| Command | `22 0434` |
| Formula | `((A * 65536) + (B * 256) + C) * 0.24` |
| Native Unit | Miles |
| Bytes Required | 3 |

### Average Regen Distance
| Property | Value |
|----------|-------|
| PID | `F48B` |
| Mode | 22 |
| Command | `22 F48B` |
| Formula | `(F * 256) + G` |
| Native Unit | Kilometers |
| Bytes Required | 7 (uses F, G) |

---

## Fuel System

### Fuel Rail Pressure Control
| Property | Value |
|----------|-------|
| PID | `03C3` |
| Mode | 22 |
| Command | `22 03C3` |
| Formula | `A / 2` |
| Native Unit | Percent |
| Bytes Required | 1 |

### DEF Level
| Property | Value |
|----------|-------|
| PID | `0487` |
| Mode | 22 |
| Command | `22 0487` |
| Formula | `A / 4` |
| Native Unit | Liters |
| Bytes Required | 1 |

---

## Cylinder Fuel Balance

All cylinder balance PIDs use the same formula:
```
Formula: (((SIGNED(B) * 65536) + (C * 256) + D) / 128) / 1000
Native Unit: Milligrams
Bytes Required: 4 (uses B signed, C, D unsigned)
```

| Cylinder | PID | Command |
|----------|-----|---------|
| Cylinder 1 | `098A` | `22 098A` |
| Cylinder 2 | `098B` | `22 098B` |
| Cylinder 3 | `098C` | `22 098C` |
| Cylinder 4 | `098D` | `22 098D` |
| Cylinder 5 | `11D3` | `22 11D3` |
| Cylinder 6 | `048F` | `22 048F` |
| Cylinder 7 | `04A6` | `22 04A6` |
| Cylinder 8 | `04A5` | `22 04A5` |

---

## Cylinder Fuel Quantity

Same formula as Cylinder Fuel Balance.

| Cylinder | PID | Command |
|----------|-----|---------|
| Cylinder 1 | `04AA` | `22 04AA` |
| Cylinder 2 | `04AB` | `22 04AB` |
| Cylinder 3 | `04AC` | `22 04AC` |
| Cylinder 4 | `04AD` | `22 04AD` |
| Cylinder 5 | `04AE` | `22 04AE` |
| Cylinder 6 | `04AF` | `22 04AF` |
| Cylinder 7 | `04B0` | `22 04B0` |
| Cylinder 8 | `04B1` | `22 04B1` |

---

## Electrical

### Alternator Monitor (1 & 2)
| Property | Value |
|----------|-------|
| PID | `0378` (Alt 1), `0455` (Alt 2) |
| Mode | 22 |
| Formula | `((A * 256) + B) * (100 / 32767)` |
| Native Unit | Percent |
| Bytes Required | 2 |

### Glow Plug Status
| Property | Value |
|----------|-------|
| PID | `0416` |
| Mode | 22 |
| Command | `22 0416` |
| Formula | `A - 4` |
| Native Unit | Binary (0 = off, >0 = on) |
| Bytes Required | 1 |

---

## Engine Control

### Accelerator Pedal Position
| Property | Value |
|----------|-------|
| PID | `4A` |
| Mode | 01 |
| Command | `01 4A` |
| Formula | `(A - 20) * 1.22` |
| Native Unit | Percent |
| Bytes Required | 1 |

### Transmission Gear
| Property | Value |
|----------|-------|
| PID | `1E14` |
| Mode | 22 |
| Command | `22 1E14` |
| Formula | `A` (direct value) |
| Native Unit | None (gear number) |
| Bytes Required | 1 |

---

## Maintenance

### Oil Life Remaining
| Property | Value |
|----------|-------|
| PID | `054B` |
| Mode | 22 |
| Command | `22 054B` |
| Formula | `A` (direct value) |
| Native Unit | Percent |
| Bytes Required | 1 |

### Distance Since Oil Change
| Property | Value |
|----------|-------|
| PID | `0542` |
| Mode | 22 |
| Command | `22 0542` |
| Formula | `(A * 256) + B` |
| Native Unit | Kilometers |
| Bytes Required | 2 |

---

## Tire Pressure (TPMS)

All TPMS PIDs use the same formula:
```
Formula: ((A * 256) + B) / 3 + 22 / 3
Native Unit: kPa
Bytes Required: 2
```

| Position | PID | Command |
|----------|-----|---------|
| Left Front | `2813` | `22 2813` |
| Right Front | `2814` | `22 2814` |
| Left Rear | `2816` | `22 2816` |
| Right Rear | `2815` | `22 2815` |

To convert kPa to PSI: `kPa / 6.89476`

---

## ABS Wheel Speed

All wheel speed PIDs use the same formula:
```
Formula: A (direct value)
Native Unit: km/h
Bytes Required: 1
```

| Position | PID | Command |
|----------|-----|---------|
| Left Front | `2B07` | `22 2B07` |
| Right Front | `2B06` | `22 2B06` |
| Left Rear | `2B09` | `22 2B09` |
| Right Rear | `2B08` | `22 2B08` |

---

## Quick Reference: Default Dashboard Sensors

| Sensor | PID | Mode | Formula |
|--------|-----|------|---------|
| Oil Temp | F45C | 22 | A - 40 (C) |
| Coolant Temp | 05 | 01 | A - 40 (C) |
| Intake Air Temp 1 | F468 | 22 | B - 40 (C) |
| Trans Temp | 1E1C | 22 | ((SIGNED(A)*256)+B)*(5/80) (C) |
| Boost | 87 | 01 | ((((B*256)+C)*0.00393)+2.25)-14.7 (PSI) |

---

## Implementation Notes

### Byte Handling
- Most bytes are **unsigned** (0-255)
- Some formulas use **signed** bytes (-128 to 127) - noted in formula
- All byte positions are 0-indexed in code (A=0, B=1, C=2, etc.)

### Unit Conversions for Display
```
Celsius to Fahrenheit: (C * 9/5) + 32
PSI to kPa: PSI * 6.89476
kPa to PSI: kPa / 6.89476
km to miles: km * 0.621371
```

### Polling Recommendations
- Rate limit: 5-8 PID requests/second
- Priority poll critical sensors (temps, boost)
- Adaptive backoff when responses slow

---

## PID Source
Formulas sourced from Ford 6.7L Powerstroke Torque Pro CSV and ScanGauge documentation.

**Note:** 2024+ model years may have different PIDs. Test on vehicle before release.
