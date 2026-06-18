# WideOpen Live - Feature Specification for Android Parity

## App Overview
WideOpen Live is a real-time OBD2 vehicle diagnostics and telemetry monitoring app for diesel trucks and performance vehicles. It connects to BLE (Bluetooth Low Energy) OBD2 adapters to display live engine data.

**Target Users:** Diesel truck owners, performance vehicle enthusiasts, fleet managers
**Supported Vehicles:** Diesel trucks (Ford, Ram, Chevy/GMC) and gasoline performance vehicles
**Supported Adapters:** Veepeak BLE+, OBDLink CX (BLE only)

---

## App Architecture (iOS Implementation)

### Architecture Pattern: MVVM with Combine
```
Models/
├─ VehicleTelemetry - Core telemetry data structure
├─ OBD2PID - PID definitions (Mode 01 & Mode 22)
├─ SensorType - Enum of all sensor types
├─ SensorReading - Individual sensor reading with formatting
├─ TripSession - Trip logging data structure
├─ TemperatureAlert - Alert configuration and events
├─ SensorLayout - Custom dashboard layout configuration
└─ VehicleProfile - Multi-vehicle profile data

Services/
├─ BLEService - CoreBluetooth wrapper for BLE adapter connection
├─ OBD2Service - ELM327 protocol implementation (AT commands, PID queries)
├─ TelemetryService - Auto-detection, PID polling, sensor management
├─ SubscriptionService - StoreKit 2 for in-app purchases
├─ AlertService - Temperature threshold monitoring and notifications
├─ TripLoggingService - Session recording and file persistence
├─ SensorLayoutService - Custom dashboard configuration management
└─ VehicleProfileService - Multi-vehicle profile management

ViewModels/
├─ AppViewModel - Root coordinator, manages all services
└─ DashboardViewModel - Dashboard state, connection management

Views/
├─ ContentView - Tab navigation container (4 tabs)
├─ DashboardView - Main telemetry display
├─ TripLoggingView - Trip history and session details
├─ AlertsView - Alert configuration and active alerts
├─ SettingsView - App preferences and subscription
├─ ConnectionSheetView - BLE adapter scanning/pairing
├─ SensorLayoutView - Custom dashboard editor
├─ VehicleProfileView - Vehicle profile management
└─ CarPlaySceneDelegate - CarPlay interface (iOS only)
```

**Android Equivalent:**
- Use MVVM with Kotlin Flow/LiveData
- Repository pattern for Services
- Jetpack Compose for Views
- Hilt/Koin for dependency injection

---

## Feature List

### ✅ Free Tier Features

#### 1. BLE Adapter Connection
- **What:** Scan, pair, and connect to BLE OBD2 adapters
- **How it works:**
  - Auto-scan for nearby BLE devices
  - Filter by known adapter names (Veepeek, OBDLink)
  - Show connection status (Disconnected, Scanning, Connecting, Connected, Failed)
  - Auto-reconnect on disconnect
  - Store last connected adapter
- **UI:** Bottom sheet with device list and connection status
- **Android:** Use Android Bluetooth LE APIs

#### 2. Live Telemetry Dashboard
- **What:** Real-time display of vehicle sensor data
- **Sensors Supported:**
  - Engine RPM
  - Vehicle Speed (MPH)
  - Coolant Temperature (°F)
  - Oil Temperature (°F) - Mode 22 diesel PID
  - Transmission Temperature (°F) - Mode 22 diesel PID
  - Intake Air Temperature (°F)
  - Boost Pressure (PSI) - Calculated from MAP/Baro
  - Exhaust Gas Temperature (EGT °F) - Mode 22 diesel PID
  - DPF Regeneration Status - Mode 22 diesel PID
- **Layout:** Grid of sensor tiles (2 columns default)
- **Refresh Rate:** ~1 second per sensor (depends on adapter speed)
- **Auto-detection:** Automatically detects which PIDs vehicle supports
- **UI:** Scrollable grid with color-coded tiles, Liquid Glass design
- **Android:** Material 3 design, LazyVerticalGrid

#### 3. CarPlay Integration (iOS Only)
- **What:** Simplified read-only telemetry on CarPlay screen
- **Display:** List-based interface with sensor sections
- **Sections:** Engine, Temperatures, Performance, Diesel
- **Auto-updates:** Refreshes when new telemetry arrives
- **Android Equivalent:** Android Auto (read-only telemetry display)

#### 4. Settings & Preferences
- **Features:**
  - View connected adapter name
  - Connection status indicator
  - Supported adapters list
  - App version, support links, privacy policy
  - Subscription status display
- **UI:** Grouped list with sections
- **Android:** Preference fragments or Compose settings

---

### 💎 Pro Tier Features ($4.99/month or $39.99/year)

#### 5. Temperature Alerts
- **What:** Custom threshold alerts for temperature sensors
- **Supported Sensors:**
  - Coolant Temperature
  - Oil Temperature
  - Transmission Temperature
  - Intake Air Temperature
  - Exhaust Gas Temperature (EGT)
- **Alert Types:**
  - Warning threshold (yellow)
  - Critical threshold (red)
- **Notifications:** Local notifications when threshold exceeded
- **UI:**
  - Alert configuration screen (set thresholds)
  - Active alerts banner on dashboard
  - Alert history
- **Storage:** UserDefaults/SharedPreferences
- **Android:** Use WorkManager for background monitoring, notification channels

#### 6. Trip Logging
- **What:** Record driving sessions with telemetry snapshots
- **Data Captured:**
  - Start/end time, duration
  - Maximum values (speed, RPM, temps, boost, EGT)
  - Average values (speed, RPM, coolant temp)
  - Telemetry snapshots (every 10 seconds)
  - Alert events during trip
- **Features:**
  - Manual start/stop trip recording
  - Trip history list with summary cards
  - Detailed trip view with statistics
  - Export trip data as JSON
- **Storage:** JSON files in Documents directory
- **UI:**
  - Trip list with cards showing max values
  - Detail view with statistics sections
  - Export share sheet
- **Android:** Store in app-specific storage, use FileProvider for sharing

#### 7. Custom Dashboard Layouts
- **What:** Configure which sensors appear and how many columns
- **Features:**
  - Create multiple layouts (e.g., "Performance", "Temperatures", "Diesel Monitor")
  - Choose which sensors to display
  - Set column count (1-3 columns)
  - 5 preset layouts included
  - Switch layouts on the fly
- **Presets:**
  - Performance (RPM, Speed, Boost, EGT)
  - Temperatures (All temp sensors)
  - Diesel Monitor (EGT, Regen, Oil/Trans temps)
  - Compact (1 column, essential sensors)
  - Everything (All supported sensors)
- **Storage:** UserDefaults/SharedPreferences
- **UI:** Layout editor with sensor checklist and preview
- **Android:** Use Compose with dynamic grid layouts

#### 8. Multi-Vehicle Profiles
- **What:** Save different configurations for multiple vehicles
- **Per-Profile Data:**
  - Vehicle info (name, make, model, year, VIN)
  - Supported PIDs (auto-detected)
  - Custom dashboard layout
  - Last connected date
- **Features:**
  - Create/edit/delete profiles
  - Switch active profile
  - Auto-save PID support per vehicle
  - Auto-save custom layout per vehicle
- **Storage:** JSON encoding in UserDefaults/SharedPreferences
- **UI:** Profile list, detail editor, active profile indicator
- **Android:** Store in SharedPreferences or local database

---

## Navigation Structure

### Tab Bar (4 Tabs with Liquid Glass styling)

**Tab 1: Dashboard**
- Icon: Gauge icon
- Content: Live telemetry grid
- Toolbar: Connection status button (top-right)
- Sheet: Connection adapter picker (when disconnected)

**Tab 2: Trips** (Pro Feature)
- Icon: Map icon
- Content (Free): Upgrade prompt with "Debug: Enable Pro" toggle (DEBUG builds only)
- Content (Pro): Trip history list, current trip card, trip detail views
- Toolbar: "End Trip" or "+" button

**Tab 3: Alerts** (Pro Feature)
- Icon: Bell icon
- Content (Free): Upgrade prompt with "Debug: Enable Pro" toggle (DEBUG builds only)
- Content (Pro): Alert configuration list, active alerts, alert history
- Features: Add/edit/delete alerts, enable/disable per alert

**Tab 4: Settings**
- Icon: Gear icon
- Content: Settings sections
- Sections:
  - Connection (adapter name, status)
  - Pro Features (if subscribed: links to Alerts, Trips, Layouts, Profiles)
  - Subscription (status or upgrade button)
  - About (version, support, privacy)
  - Supported Adapters

**Android:** Use Bottom Navigation or Navigation Rail

---

## Design System

### iOS 26 Liquid Glass Design
- **Materials:** Ultra-thin material backgrounds (translucent blur)
- **Tab Bar:** `.ultraThinMaterial` with translucency
- **Navigation Bars:** `.ultraThinMaterial` blur effect
- **Colors:** System dynamic colors, blue accent
- **Typography:** SF Pro (system font)
- **Spacing:** 16pt default padding, 24pt section spacing
- **Tiles:** Rounded corners (16pt radius), subtle shadows
- **Hierarchy:** 100% opacity for main content, 70% for secondary, 40% for dividers

**Android Equivalent:**
- **Material 3 Design**
- **Dynamic Color:** Material You theming
- **Blur:** Use RenderEffect blur on containers (API 31+)
- **Colors:** Surface containers with tonal elevation
- **Typography:** Roboto/system font
- **Spacing:** Match 16dp/24dp patterns
- **Cards:** Elevated cards with rounded corners

---

## Data Flow

### Connection Flow
```
1. User opens app
2. DashboardView appears
3. If no adapter connected → Show ConnectionSheetView
4. User taps "Scan" → BLEService.startScanning()
5. Devices appear → User selects device
6. BLEService.connect(device)
7. Connection established → Initialize OBD2Service
8. OBD2Service sends ELM327 init commands (ATZ, ATE0, ATL0, etc.)
9. TelemetryService.startAutoDetection() → Query PID support
10. TelemetryService.startPolling() → Poll supported PIDs
11. Updates flow: TelemetryService → DashboardViewModel → DashboardView
12. UI updates every ~1 second
```

### Telemetry Polling Flow
```
1. TelemetryService has list of supported PIDs
2. Timer fires every 1 second
3. Send Mode 01 request: "01 0C\r" (RPM example)
4. ELM327 responds: "41 0C 1A F8"
5. OBD2Service.parseResponse() → raw bytes
6. TelemetryService calculates value: RPM = ((0x1A * 256) + 0xF8) / 4 = 1726
7. Create SensorReading(type: .rpm, value: 1726, unit: "RPM")
8. Update VehicleTelemetry object
9. Publish via Combine/Flow
10. UI receives update and refreshes
```

### Trip Logging Flow (Pro)
```
1. User taps "Start Trip" → TripLoggingService.startTrip()
2. Create TripSession object with startTime
3. Subscribe to telemetry updates
4. On each update:
   - Update max values (speed, RPM, temps)
   - Calculate running averages
5. Every 10 seconds: Capture telemetry snapshot
6. If alert triggers: Log AlertTriggerEvent to trip
7. User taps "End Trip" → Set endTime, calculate final averages
8. Save to JSON file: Documents/Trips/{uuid}.json
9. Add to trip history array (max 100 trips)
10. Display in trip list
```

---

## OBD2 Protocol Details

### ELM327 Commands Used
```
Initialization:
ATZ          - Reset adapter
ATE0         - Echo off
ATL0         - Line feeds off
ATS0         - Spaces off
ATH1         - Headers on
ATSP0        - Auto protocol detection
0100         - Request supported PIDs 01-20
0120         - Request supported PIDs 21-40
0140         - Request supported PIDs 41-60

Mode 01 PIDs (Standard):
010C         - Engine RPM
010D         - Vehicle Speed
0105         - Coolant Temperature
010F         - Intake Air Temperature
010B         - Intake Manifold Pressure (for boost calc)
0133         - Barometric Pressure (for boost calc)

Mode 22 PIDs (Manufacturer-specific, Diesel):
220405       - Oil Temperature (Ford/Ram)
220407       - Transmission Temperature (Ford/Ram)
221011       - EGT Bank 1 Sensor 1 (example - varies by make)
22xxxx       - DPF Regen Status (varies by make)
```

### Response Parsing Example
```
Request:  010C\r
Response: 41 0C 1A F8\r
Parse:
  - 41 = Mode 01 response
  - 0C = PID 0C (RPM)
  - 1A F8 = Data bytes (hex)
  - Value = ((0x1A * 256) + 0xF8) / 4 = 1726 RPM
```

---

## Subscription/Monetization

### StoreKit 2 (iOS) / Google Play Billing (Android)

**Products:**
- Monthly: $4.99/month (auto-renewable)
- Annual: $39.99/year (auto-renewable, 33% savings)

**Features Unlocked:**
- Temperature Alerts
- Trip Logging
- Custom Dashboard Layouts
- Multi-Vehicle Profiles

**Implementation:**
- Server-side receipt validation (recommended for production)
- Local entitlement checking via `isProSubscriber` flag
- Graceful degradation for free tier
- Restore purchases functionality

**Android:** Use Google Play Billing Library v5+

---

## Key Files (iOS) → Android Equivalent

| iOS File | Purpose | Android Equivalent |
|----------|---------|-------------------|
| `ContentView.swift` | Tab navigation container | `MainActivity.kt` with NavHost |
| `DashboardView.swift` | Main dashboard | `DashboardScreen.kt` composable |
| `BLEService.swift` | Bluetooth wrapper | `BleRepository.kt` with BLE APIs |
| `OBD2Service.swift` | ELM327 protocol | `Obd2Repository.kt` |
| `TelemetryService.swift` | Polling & sensor management | `TelemetryRepository.kt` |
| `AppViewModel.swift` | Root coordinator | `AppViewModel.kt` (Hilt ViewModel) |
| `VehicleTelemetry.swift` | Data model | `VehicleTelemetry.kt` data class |
| `SensorTileView.swift` | Individual sensor tile | `SensorTileCard.kt` composable |
| `TripLoggingService.swift` | Trip persistence | `TripRepository.kt` with Room DB or files |
| `SensorLayoutService.swift` | Layout management | `LayoutRepository.kt` with DataStore |

---

## Testing Strategy

### Unit Tests (iOS: XCTest, Android: JUnit)
- BLE connection/disconnection
- OBD2 command formatting
- PID response parsing
- Sensor value calculations
- Trip statistics calculation
- Alert threshold checking

### UI Tests (iOS: XCUITest, Android: Espresso/Compose Test)
- Tab navigation
- Connection flow
- Dashboard sensor display
- Trip start/stop
- Alert creation

### Manual Hardware Testing
- Test with Veepeak BLE+ and OBDLink CX adapters
- Test on real vehicles (diesel and gasoline)
- Verify PID support detection
- Verify real-time update performance

---

## Debug Features (DEBUG Builds Only)

### Pro Feature Testing Toggle
- Located at bottom of Pro feature locked screens
- Button: "Debug: Enable Pro"
- Toggles `isProSubscriber` flag
- Allows testing Pro features without subscription
- Automatically removed in Release builds (`#if DEBUG`)

**Implementation:**
```swift
#if DEBUG
Button {
    appViewModel.isProSubscriber.toggle()
} label: {
    HStack {
        Image(systemName: appViewModel.isProSubscriber ? "checkmark.circle.fill" : "circle")
        Text("Debug: Enable Pro")
    }
}
#endif
```

**Android:**
```kotlin
if (BuildConfig.DEBUG) {
    TextButton(onClick = { viewModel.toggleProStatus() }) {
        Icon(if (isProSubscriber) Icons.Filled.CheckCircle else Icons.Outlined.Circle)
        Text("Debug: Enable Pro")
    }
}
```

---

## Performance Targets

- **Connection time:** < 3 seconds to establish BLE connection
- **PID detection:** < 10 seconds to detect all supported PIDs
- **Update rate:** 1-2 updates per second per sensor
- **UI responsiveness:** 60 FPS minimum
- **Memory:** < 100 MB RAM usage
- **Battery:** < 5% drain per hour when connected

---

## Security & Privacy

- **No cloud storage:** All data stored locally on device
- **No analytics tracking:** No third-party analytics
- **No account required:** App works without sign-in
- **Bluetooth only:** No internet connection required for core features
- **Trip data privacy:** User controls export, no auto-upload
- **Subscription privacy:** No user data collected beyond Apple/Google's payment system

---

## Accessibility

- **VoiceOver/TalkBack support:** All UI elements labeled
- **Dynamic Type:** Text scales with system settings
- **High Contrast:** Respect system accessibility settings
- **Reduce Transparency:** Fallback for users with motion sensitivity
- **Color blind friendly:** Don't rely solely on color for state

---

## Platform Differences

### iOS-Specific Features
- CarPlay integration (no Android Auto equivalent initially)
- Liquid Glass design (Material 3 equivalent on Android)
- StoreKit 2 (Google Play Billing on Android)

### Android-Specific Considerations
- BLE permissions (BLUETOOTH_SCAN, BLUETOOTH_CONNECT on API 31+)
- Background location permission may be needed for BLE on older Android
- Different OBD2 adapter availability
- Material 3 dynamic theming
- Android Auto integration (future)

---

## Open Questions for Android Team

1. **BLE Stack:** Any known issues with specific Android BLE implementations?
2. **Background Polling:** Should app support background telemetry monitoring?
3. **Widget Support:** Should we add home screen widgets for key sensors?
4. **Android Auto:** Priority for Android Auto vs. iPhone CarPlay?
5. **Tablet Support:** Need separate tablet layouts?
6. **Wear OS:** Any interest in Wear OS complication?

---

## Getting Started (Android Team)

### Phase 1: Core Functionality
1. Set up MVVM architecture with Jetpack Compose
2. Implement BLE connection service
3. Implement ELM327 protocol (OBD2 service)
4. Build basic dashboard with sensor tiles
5. Test with real adapters

### Phase 2: Pro Features
1. Implement subscription with Google Play Billing
2. Add temperature alerts
3. Add trip logging
4. Add custom layouts
5. Add vehicle profiles

### Phase 3: Polish
1. Material 3 design refinement
2. Accessibility improvements
3. Performance optimization
4. Android Auto integration
5. Testing and bug fixes

---

## Resources

- **OBD2 Reference:** https://en.wikipedia.org/wiki/OBD-II_PIDs
- **ELM327 Datasheet:** https://www.elmelectronics.com/wp-content/uploads/2017/01/ELM327DS.pdf
- **iOS Code Reference:** This repository (Swift/SwiftUI)
- **Design Reference:** iOS-26-Liquid-Glass-Reference.md

---

## Contact

For questions about iOS implementation details, architecture decisions, or feature clarifications, refer to the iOS codebase or reach out to the iOS team.

**Last Updated:** January 3, 2026
**iOS Version:** 26.0+
**Target Android Version:** 14+ (API 34+)
