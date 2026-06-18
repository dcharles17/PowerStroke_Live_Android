# 📘 Product Requirements Document (PRD)
## Project: Powerstroke Live  
**Version:** 2.0  
**Platform:** Android + Android Auto  
**Category:** Internet of Things (IoT)  
**Target Vehicles:** 2017–2022 Ford Powerstroke (6.7L)

---

## 1. Product Summary

**Powerstroke Live** is a minimalist Android Auto application that displays **real-time diesel engine data** from a Bluetooth OBD device in a clean, distraction-free interface.

The app is designed specifically for:
- Diesel truck owners
- Towing and long-haul driving
- Real-time temperature monitoring
- Android Auto–first usage

The product prioritizes:
- Safety
- Readability
- Reliability
- Android Auto compliance

---

## 2. Problem Statement

Current OBD solutions fail diesel drivers because:

- ❌ Most apps do not support Android Auto
- ❌ Wi-Fi OBD devices disconnect Android Auto
- ❌ Interfaces are cluttered and unreadable while driving
- ❌ Generic apps do not expose diesel-specific metrics clearly
- ❌ Many apps are designed for diagnostics, not driving

---

## 3. Product Goals

### Primary Goals
- Display live diesel telemetry in Android Auto
- Avoid Wi-Fi conflicts (BLE only)
- Maintain high readability at speed
- Require zero interaction while driving
- Pass Google Play review as an IoT app

### Non-Goals
- ECU tuning
- Flashing or coding
- Emissions modification
- Diagnostic scanning
- Apple CarPlay (v1)

---

## 4. Supported Platforms

| Platform | Support |
|--------|--------|
| Android Phone | ✅ |
| Android Auto | ✅ |
| Android Automotive OS | ❌ |
| iOS | ❌ |
| Apple CarPlay | ❌ |

---

## 5. Supported Vehicles (v1)

| Vehicle | Support |
|------|------|
| Ford Powerstroke 6.7L | ✅ |
| Model Years | 2017–2022 |
| ECU | OBD-II + Mode 22 |

Future support planned:
- Older Powerstroke generations
- Cummins
- Duramax

---

## 6. Core Features

### 6.1 Android Auto Dashboard

**Display Type:** GridTemplate  
**Layout:** 5 tiles  

| Tile | Data |
|------|------|
| Oil Temp | °F |
| Coolant Temp | °F |
| EGR Inlet Temp | °F |
| Transmission Temp | °F |
| Boost | PSI |

#### Behavior
- Updates every 500–750ms
- No animations
- No graphs
- No scrolling
- Color only when abnormal

---

### 6.2 Sensor Detail View

Displays:
- Current value
- Min / Max (session)
- Last updated time
- Status (Normal / Regen / Warning)

Accessible by tapping any tile.

---

### 6.3 Alerts

Shown only when needed:

| Condition | Behavior |
|--------|---------|
| Regen | Amber indicator |
| High temp | Warning |
| Critical temp | Red |
| Normal | No alert shown |

No push notifications while driving.

---

## 7. UI / UX Design Rules

### Design Philosophy
- Minimal
- OEM-like
- Calm
- High contrast
- No clutter

### Visual Rules
- Dark background
- White text
- Amber for warnings
- Red for critical states
- No green “OK” indicators
- No gradients
- No animations

---

## 8. Architecture Overview

---

## 9. Technical Architecture

### Core Components
| Component | Purpose |
|------|------|
| BLE Manager | OBD communication |
| PID Engine | Decode sensor values |
| Sensor Store | Live readings |
| Alert Engine | Threshold logic |
| Car App UI | Android Auto display |

---

## 10. OBD Strategy

### Connection
- Bluetooth Low Energy (BLE)
- Auto reconnect
- Foreground service

### Supported PIDs (v1)
| Sensor | Mode |
|------|------|
| Oil Temp | Mode 22 |
| Coolant Temp | Mode 01 |
| EGR Temp | Mode 22 |
| Transmission Temp | Mode 22 |
| Boost | Mode 01 |

### Polling Rules
- 5–8 total PID requests/sec
- Priority-based polling
- Adaptive backoff

---

## 11. Hardware Support

### Officially Supported
- OBDLink CX  
- Veepeak BLE+  
- OBDLink MX+  

### Not Supported
- Wi-Fi dongles
- USB adapters
- ELM327 clones

---

## 12. Android Auto Compliance

### Category
✅ Internet of Things (IoT)

### Allowed
- Live data display
- Status monitoring
- Read-only interface
- BLE-connected devices

### Not Allowed
- Diagnostics
- ECU control
- Graphs
- Tuning
- Complex interaction

---

## 13. Monetization

### Free Tier
- Live dashboard
- Android Auto support
- Core sensors

### Pro Tier ($4.99/mo or $39/yr)
- Custom tiles
- Alerts
- Session min/max
- Logging
- Profiles

### Future Tier
- Multi-vehicle
- History
- Export
- Cloud sync

---

## 14. Security & Privacy

- No cloud required
- No user account needed
- No personal data collected
- BLE-only communication
- No ECU control

---

## 15. Risks & Mitigation

| Risk | Mitigation |
|----|----|
| Android Auto rejection | IoT category, minimal UI |
| BLE instability | Supported dongles only |
| PID variance | Vehicle profiles |
| Battery drain | Foreground service |
| UI clutter | Minimalist design |

---

## 16. Roadmap

### Phase 1 (MVP)
- Android Auto support
- 5 sensors
- BLE connection
- Alerts

### Phase 2
- Phone app UI
- Logging
- Profiles

### Phase 3
- Multi-vehicle support
- Cloud sync
- Additional engines

---

## 17. Product Positioning

> **Powerstroke Live is a driver-focused Android Auto app that delivers real-time diesel engine data in a clean, distraction-free interface designed for towing and everyday driving.**

---

## 18. Next Steps

- Finalize UI design
- Implement BLE service
- Build Android Auto screens
- Internal testing
- Play Store submission

---