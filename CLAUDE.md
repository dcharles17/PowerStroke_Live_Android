# CLAUDE.md

This file provides guidance to Claude Code (claude.ai/code) when working with code in this repository.

## Project Overview

**Powerstroke Live** is an Android Auto IoT application for displaying real-time diesel engine telemetry from Bluetooth OBD devices. The app is designed for 2017-2024 Ford Powerstroke 6.7L diesel trucks with a focus on safety, readability, and Android Auto compliance.

**Key Constraints:**
- Android Auto IoT category (read-only, minimal interaction)
- BLE only (no Wi-Fi to avoid Android Auto disconnection)
- Minimalist UI (no animations, graphs, or scrolling)
- No ECU control, tuning, or diagnostics

## Architecture

### Data Flow Philosophy

The **phone app is the single source of truth** for all configuration:
- Dashboard layout and sensor selection
- Tile order and alert thresholds
- Units and preferences

Android Auto **only renders** what the phone app configures. This keeps AA compliant and read-only.

### Core Components

| Component | Purpose |
|-----------|---------|
| **BLE Manager** | OBD communication via Bluetooth Low Energy |
| **PID Engine** | Decode sensor values from Mode 01 and Mode 22 PIDs |
| **Sensor Store** | Live readings and state management |
| **Alert Engine** | Threshold-based warning logic |
| **Car App UI** | Android Auto GridTemplate display |
| **Configuration Store** | Proto DataStore for dashboard config (recommended) |

### Sensor IDs

The app supports 50+ sensors organized by category:

```kotlin
enum class SensorCategory {
    TEMPERATURE,    // Oil, Coolant, Trans, Ambient, Intake Air, EGR temps
    PRESSURE,       // Boost, Fuel Rail, Exhaust Back Pressure, DPF
    EXHAUST,        // EGT sensors (Post Turbo, Pre/Post DPF, Post SCR)
    DPF_REGEN,      // Soot level, Regen status, Distance since regen
    FUEL,           // Fuel rail control, DEF level
    CYLINDERS,      // Cylinder fuel balance and quantity (1-8)
    ELECTRICAL,     // Alternator monitors, Glow plug status
    ENGINE,         // Accelerator pedal, Transmission gear
    MAINTENANCE,    // Oil life %, Distance since oil change
    TPMS,           // Tire pressure (LF, RF, LR, RR)
    ABS             // Wheel speed sensors (LF, RF, LR, RR)
}
```

**Default dashboard sensors:**
- OIL_TEMP (Mode 22, PID F45C)
- COOLANT_TEMP (Mode 01, PID 05)
- INTAKE_AIR_TEMP_1 (Mode 22, PID F468)
- TRANS_TEMP (Mode 22, PID 1E1C)
- BOOST (Mode 01, PID 87)

### OBD Polling Strategy

- **Rate limit:** 5-8 PID requests/second
- **Priority-based polling** (critical sensors first)
- **Adaptive backoff** when responses slow
- **Foreground service** to maintain connection

### Supported Hardware

- OBDLink CX
- Veepeak BLE+
- OBDLink MX+

**Not supported:** Wi-Fi dongles, USB adapters, generic ELM327 clones

## Android Auto Compliance

The app must be categorized as **IoT** in Android Auto:

**Allowed:**
- Live data display (GridTemplate)
- Status monitoring
- Read-only interface
- BLE device connection

**Not allowed:**
- Diagnostics or ECU control
- Graphs or complex visualizations
- Tuning or flashing
- Complex user interaction while driving

### UI Requirements

- **Layout:** GridTemplate with 5 tiles
- **Update rate:** 500-750ms
- **Colors:** Dark background, white text, amber warnings, red critical
- **No green "OK" indicators**
- **No animations, gradients, or scrolling**

### Android Auto Rate Limiting (Critical)

Android Auto limits template refreshes to ~1/second. Rapidly changing gauge layouts while connected can trigger "cannot perform action while driving" lockout.

**Throttling implemented in DashboardScreen.kt:**
- Sensor updates: 750ms minimum interval
- Layout changes: 2000ms minimum interval
- Absolute minimum: 500ms between any invalidates

Once lockout occurs, requires disconnect/reconnect to recover.

### Sensor Detail View

Accessible by tapping any tile:
- Current value
- Session min/max
- Last updated time
- Status (Normal/Regen/Warning)

## Project Structure

The app uses a multi-module Android project:

```
PowerStroke_Live/
├── mobile/                          # Phone app module
│   ├── src/main/java/com/powerstrokelive/app/
│   │   ├── MainActivity.kt
│   │   ├── MainApp.kt
│   │   ├── automotive/              # Car App Library screens
│   │   │   ├── DashboardScreen.kt
│   │   │   ├── PowerstrokeSession.kt
│   │   │   └── SensorDetailScreen.kt
│   │   ├── ui/screens/              # Jetpack Compose screens
│   │   │   ├── DashboardScreen.kt
│   │   │   ├── SettingsScreen.kt
│   │   │   ├── PidTestScreen.kt     # DEBUG: Live PID discovery
│   │   │   ├── AlertsScreen.kt
│   │   │   ├── DiagnosticsScreen.kt
│   │   │   ├── VehicleProfilesScreen.kt
│   │   │   └── TripHistoryScreen.kt
│   │   ├── ble/                     # Android BLE implementation
│   │   ├── service/                 # ObdService foreground service
│   │   └── billing/                 # Play Billing integration
│   └── build.gradle.kts
├── automotive/                      # Android Auto standalone module
│   ├── src/main/java/com/powerstrokelive/app/automotive/
│   │   ├── DashboardScreen.kt
│   │   ├── PowerstrokeSession.kt
│   │   └── SensorDetailScreen.kt
│   └── build.gradle.kts
├── shared/                          # Shared library
│   ├── src/main/java/com/powerstrokelive/app/shared/
│   │   ├── model/                   # SensorId, SensorReading, DashboardConfig
│   │   ├── ble/                     # BleManager interface, BleConstants
│   │   ├── pid/                     # PidDecoder, PidRequest, PidScheduler
│   │   ├── sensor/                  # SensorStore
│   │   ├── trip/                    # TripLoggingRepository
│   │   └── diagnostics/             # DiagnosticsRepository, DtcDecoder
│   ├── src/main/proto/              # Proto DataStore schemas
│   └── build.gradle.kts
├── build.gradle.kts
├── settings.gradle.kts
└── gradlew
```

**Module Details:**
- **mobile**: Phone UI + embedded Android Auto (Car App Library via phone projection)
- **automotive**: Standalone Android Automotive OS module (for built-in car displays)
- **shared**: Common code - BLE, PIDs, sensors, data stores (minSdk 29, targetSdk 36)

**Package name:** `com.powerstrokelive.app`

## Development Commands

Build and test commands:
- `./gradlew build` - Build all modules
- `./gradlew test` - Run unit tests
- `./gradlew connectedAndroidTest` - Run instrumented tests
- `./gradlew :mobile:installDebug` - Install phone app debug build
- `./gradlew :automotive:installDebug` - Install Android Auto debug build
- `./gradlew clean` - Clean build artifacts

**Build configuration:**
- Kotlin 1.9+ with JVM target 11
- Compile SDK: 36
- Min SDK: 29 (Android 10.0) - Required for Car App Library automotive module
- Target SDK: 36

## Configuration Management

Use **Proto DataStore** for configuration storage:

```kotlin
data class DashboardConfig(
    val selectedSensors: List<SensorId>,
    val sensorOrder: List<SensorId>,
    val unitSystem: UnitSystem,
    val layoutPreset: LayoutPreset,
    val lastUpdated: Long
)
```

Benefits:
- Type-safe
- Observable via Flow
- Supports migrations
- Lightweight for UI config sync

## Alert Thresholds

| Condition | Behavior |
|-----------|----------|
| Normal | No alert shown |
| Regen detected | Amber indicator |
| High temp | Warning |
| Critical temp | Red tile |

**No push notifications while driving.**

## Monetization Tiers

- **Free:** Live dashboard, Android Auto, core sensors
- **Pro ($4.99/mo or $39/yr):** Custom tiles, alerts, session stats, logging, profiles

## Code Style Notes

- Prioritize **readability and safety** over features
- Keep UI **minimal and OEM-like**
- Design for **zero interaction while driving**
- Follow Android Auto IoT guidelines strictly to avoid rejection
- Use **Kotlin** for all new code
- Prefer **Jetpack Compose** for phone app UI
- Use **Car App Library** for Android Auto screens

## Testing Requirements

Given the safety-critical nature of the app:
- Test BLE reconnection logic thoroughly
- Validate PID decoding accuracy
- Test Android Auto lifecycle (park/drive mode transitions)
- Verify polling rate limits under load
- Test with actual OBD hardware, not just simulators

## PID Testing & Discovery

**PidTestScreen.kt** provides live PID discovery for testing new model years (2024+ may have different PIDs):
- Access via: Settings > DEBUG Tools > "PID Test Tool"
- Quick test buttons for common PIDs (Oil Temp, Coolant, Trans, Boost, etc.)
- Manual PID entry for testing new codes
- Batch scan all defined SensorIds
- Automatic formula decoding (A-40, B-40, Trans formula, etc.)
- Check Logcat with tag "PidTest" for detailed debugging

## OBD Command Reference

| Mode | Format | Example | Response |
|------|--------|---------|----------|
| Mode 01 | `01 XX` | `01 05` (Coolant) | `41 05 XX` |
| Mode 22 | `22 XXXX` | `22 F45C` (Oil Temp) | `62 F45C XX XX` |

**EGT vs EGRT Clarification:**
- **EGT** = Exhaust Gas Temperature (post-turbo exhaust path) - PID F478 with byte offsets
- **EGRT** = Exhaust Gas Recirculation Temperature (EGR cooler) - PID F46B (EGRT11)

Both exist in the 6.7L - they are different sensor systems.
