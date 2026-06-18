# Powerstroke Live

A safety-focused Android application for monitoring real-time diesel engine telemetry on 2017–2024 Ford 6.7L Powerstroke trucks. Built for Android Auto and Android Automotive OS, the app connects to an OBD adapter via Bluetooth Low Energy and displays live sensor data directly in the vehicle's head unit.

![Android Auto dashboard showing Oil Temp, Coolant Temp, Intake Air, Trans Temp, and Boost tiles live in a Ford truck](screenshots/android_auto_dashboard.png)

---

## Features

### Android Auto / Android Automotive OS
- Live 5-tile dashboard via Android Auto `GridTemplate` (IoT category, fully drive-safe)
- Color-coded status tiles: white (normal), amber (warning), red (critical)
- Tap any tile to see session min/max, last-updated time, and status
- Throttled refresh (750ms sensor / 2s layout) to avoid Android Auto rate-limit lockout

### Phone App (Jetpack Compose)
- Custom dashboard layout editor — drag, reorder, and assign any of 50+ sensors to tiles
- Per-sensor alert thresholds with warning and critical levels
- Trip history with session statistics
- DTC / diagnostic code reader
- Vehicle profiles for managing multiple trucks
- Onboarding and BLE device picker
- PID test tool for live discovery of unknown sensor codes (debug builds)

### Sensor Coverage
| Category | Examples |
|----------|---------|
| Temperature | Oil, Coolant, Trans, Intake Air, EGR Inlet/Outlet |
| Exhaust | EGT post-turbo, pre/post-DPF, post-SCR |
| Pressure | Boost, Fuel Rail, Exhaust Back Pressure, DPF |
| DPF / Regen | Soot level, regen status, distance since regen |
| Fuel & DEF | Fuel rail control, DEF level |
| Cylinder Balance | Fuel quantity per cylinder (1–8) |
| Electrical | Alternator, glow plug status |
| Drivetrain | Accelerator pedal position, transmission gear |
| TPMS | All four tire pressures |
| ABS | Wheel speed sensors (all four corners) |

---

## Architecture

The phone app is the **single source of truth** for configuration. Android Auto only renders what the phone configures — keeping the head-unit interface stateless and drive-safe.

```
┌─────────────────────────────────────────────────────────┐
│                     Phone App                           │
│  ┌─────────────┐   ┌──────────────┐  ┌───────────────┐ │
│  │ BLE Manager │──▶│  PID Engine  │─▶│ Sensor Store  │ │
│  │ (OBD link)  │   │ (decode PIDs)│  │ (StateFlow)   │ │
│  └─────────────┘   └──────────────┘  └───────┬───────┘ │
│                                              │          │
│  ┌──────────────────────────────────────────▼────────┐ │
│  │          Configuration Store (Proto DataStore)    │ │
│  │   Dashboard layout · Alert thresholds · Units     │ │
│  └──────────────────────────────────────────┬────────┘ │
└─────────────────────────────────────────────┼──────────┘
                                              │
              ┌───────────────────────────────▼──────────┐
              │         Android Auto / AAOS               │
              │   DashboardScreen (GridTemplate, 5 tiles) │
              │   SensorDetailScreen (tap-to-expand)      │
              └──────────────────────────────────────────┘
```

### OBD Polling Strategy
- **BLE only** — Wi-Fi adapters intentionally unsupported (Wi-Fi disconnects Android Auto)
- Priority-based `PidScheduler`: critical sensors (coolant, oil, boost) polled first
- 5–8 PID requests/second with adaptive backoff when responses slow
- Foreground service maintains connection across app lifecycles

---

## Tech Stack

| Layer | Technology |
|-------|-----------|
| Language | Kotlin |
| Phone UI | Jetpack Compose + Material 3 |
| Car UI | Android Car App Library (`GridTemplate`) |
| Async | Kotlin Coroutines + Flow |
| Config storage | Proto DataStore |
| BLE | Android BLE APIs |
| Serialization | Protocol Buffers (lite) + Gson |
| Billing | Google Play Billing Library |
| Build | Gradle (Kotlin DSL), multi-module |

---

## Project Structure

```
PowerStroke_Live/
├── mobile/          # Phone app — Compose UI, BLE, foreground service, billing
├── automotive/      # Standalone Android Automotive OS module
├── shared/          # Common library — BLE, PIDs, sensors, models, DataStore
│   ├── model/       # SensorId, SensorReading, DashboardConfig
│   ├── pid/         # PidDecoder, PidScheduler, PidRequest, DidCatalog
│   ├── sensor/      # SensorStore (StateFlow-backed live readings)
│   ├── trip/        # TripLoggingRepository
│   └── diagnostics/ # DTC decoder
└── docs/            # Design docs, PID research, implementation notes
```

**Package:** `com.powerstrokelive.app`  
**Min SDK:** 29 (Android 10) · **Target SDK:** 36 · **Version:** 1.0.3

---

## Supported Hardware

| Adapter | Status |
|---------|--------|
| OBDLink CX | Supported |
| OBDLink MX+ | Supported |
| Veepeak BLE+ | Supported |
| Wi-Fi dongles | Not supported |
| Generic ELM327 clones | Not supported |

---

## Getting Started

### Prerequisites
- Android Studio Hedgehog or later
- Android SDK 36
- A physical Android device (Android 10+) for BLE testing
- An OBD adapter from the supported list above

### Build

```bash
# Build all modules
./gradlew build

# Install phone app debug build
./gradlew :mobile:installDebug

# Install Android Automotive debug build
./gradlew :automotive:installDebug

# Run unit tests
./gradlew test
```

### Keystore (release builds)
Create `keystore.properties` in the project root (excluded from version control):

```properties
storeFile=../your-keystore.jks
storePassword=your_password
keyAlias=your_alias
keyPassword=your_password
```

---

## Android Auto Compliance

The app is categorized as **IoT** in Android Auto, which allows live data display but restricts user interaction while driving. Key constraints honored by this implementation:

- Read-only interface — no controls or input while driving
- `GridTemplate` only — no scrolling lists or complex layouts
- Refresh rate stays under the 1/second Android Auto limit
- No push notifications while driving
- No ECU control, tuning, or diagnostics exposed to the head unit

---

## Monetization

| Tier | Price | Includes |
|------|-------|---------|
| Free | Free | Live dashboard, Android Auto, 5 core sensors |
| Pro | $4.99/mo or $39/yr | Custom tile layout, alerts, trip logging, session stats, vehicle profiles |
