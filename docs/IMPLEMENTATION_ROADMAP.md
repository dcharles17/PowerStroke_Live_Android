# Implementation Roadmap

This document outlines all tasks required to bring Powerstroke Live from initial project setup to production release.

## 🎉 Major Milestones Completed

### ✅ Phase 1: Dashboard UI (Completed)
- Complete Jetpack Compose dashboard with Material3 theming
- Reactive StateFlow architecture with SensorStore
- 5-sensor grid with status-based color coding
- Connection and regen status badges
- See [UI_IMPLEMENTATION_SUMMARY.md](UI_IMPLEMENTATION_SUMMARY.md) for details

### ✅ Phase 2: BLE Integration (Completed)
- Full Android BLE implementation with BluetoothLeScanner
- GATT connection management with characteristic discovery
- PID request/response handling over BLE
- Foreground service for persistent connection
- Permission management system
- Automatic sensor polling at 8 requests/second
- See [BLE_IMPLEMENTATION_SUMMARY.md](BLE_IMPLEMENTATION_SUMMARY.md) for details

### ✅ Phase 3: Navigation & Screens (Completed)
- Complete navigation system with Jetpack Navigation Compose
- Device picker screen with BLE scanning and device selection
- Settings screen with unit toggle and disconnect functionality
- Navigation routes and deep linking support
- "Connect Device" button on dashboard when disconnected

### ✅ Phase 4: Sensor Details & Android Auto (Completed)
- Sensor detail screen with min/max/average statistics
- Session stats display with reset functionality
- Android Auto CarAppService with IoT category
- GridTemplate dashboard for Android Auto
- PaneTemplate sensor details for Android Auto
- Proper manifest configuration and metadata

### 🔄 Phase 5: Next Up
- Real Ford PID codes for Mode 22 sensors
- Hardware testing with real OBD devices
- Service binding between phone and Auto modules
- Data synchronization across modules

---

## 🎯 Immediate Next Steps (Priority Order)

The following tasks should be completed next to make the app functional for real-world testing:

### 1. ✅ Navigation Component Setup (COMPLETED)
- [x] Add Navigation Compose dependency
- [x] Create NavHost in MainActivity
- [x] Define navigation routes (sealed class)
- [x] Implement navigation from DashboardScreen
- [x] Add back navigation support

### 2. ✅ Device Picker Screen (COMPLETED)
- [x] Create DevicePickerScreen composable
- [x] Implement BLE scanning UI with loading state
- [x] Display scan results in a list with signal strength
- [x] Add "Connect" button for each device
- [x] Filter known OBD devices with special highlight
- [x] Implement connection logic via BleManager
- [x] Handle connection errors with user feedback
- [x] Add back navigation

### 3. ✅ Settings Screen (COMPLETED)
- [x] Create SettingsScreen composable
- [x] Add unit system toggle (Imperial/Metric)
- [x] Add "Disconnect Device" button
- [x] Add app version and about section
- [x] Show current connection info when connected
- [ ] Persist settings via DataStore or SharedPreferences (TODO)
- [ ] Add sensor selection checkboxes (TODO - future feature)
- [ ] Add alert threshold sliders (TODO - future feature)

### 4. Real Ford PID Codes 🔧 CRITICAL FOR TESTING
**Why:** Current Mode 22 PIDs are placeholders and won't work on real vehicles
- [ ] Research Ford Powerstroke 6.7L Mode 22 PID codes
- [ ] Update SensorId enum with real PID values
- [ ] Test PID responses with real OBD device
- [ ] Document PID formulas for decoding
- **Estimated effort:** Research-dependent (could be 1-10 hours)

### 5. Hardware Testing 🚗 VALIDATION
**Why:** Validate BLE implementation with real OBD hardware
- [ ] Test BLE scanning on real Android device
- [ ] Test GATT connection with OBDLink CX/Veepeak
- [ ] Verify PID requests are being sent correctly
- [ ] Validate sensor data decoding accuracy
- [ ] Test connection stability over time
- [ ] Test foreground service persistence
- **Estimated effort:** 4-8 hours (access to vehicle required)

### 6. ✅ Sensor Detail Screen (COMPLETED)
**Why:** Provides detailed view of individual sensors
- [x] Create SensorDetailScreen composable
- [x] Display large current value
- [x] Show session min/max/average
- [x] Add last updated timestamp
- [ ] Consider simple line chart (optional - future feature)
- See [PHASE4_SUMMARY.md](PHASE4_SUMMARY.md) for details

---

## Project Setup & Configuration

### Branding & Package

- [x] Rename package from `com.example.myapplication` to production package (`com.powerstrokelive.app`)
- [x] Update application name in `strings.xml` from "My Application" to "Powerstroke Live"
- [ ] Create app icon and update launcher icons in all modules
- [ ] Design and add Android Auto app icon (must meet automotive guidelines)
- [x] Update `rootProject.name` in `settings.gradle.kts`
- [ ] Create proper ProGuard rules for release builds
- [ ] Set up proper signing configuration for release builds

### Build Configuration

- [ ] Add version management strategy (semantic versioning)
- [ ] Configure BuildConfig fields for feature flags
- [x] Add Compose BOM and dependencies to mobile module
- [x] Add Car App Library dependencies to automotive module
- [x] Add BLE permissions and dependencies to shared module
- [ ] Configure proper minification and obfuscation rules
- [ ] Set up build variants (free/pro) if needed for monetization

## Shared Module - Core Functionality

### Data Models

- [x] Create `SensorId` enum with all supported sensors
  - Oil Temp (Mode 22)
  - Coolant Temp (Mode 01)
  - EGR Inlet Temp (Mode 22)
  - Transmission Temp (Mode 22)
  - Boost Pressure (Mode 01)
- [x] Create `SensorReading` data class (value, timestamp, unit, status)
- [x] Create `SensorStatus` enum (Normal, Regen, Warning, Critical, Error)
- [x] Create `UnitSystem` enum (Imperial, Metric)
- [x] Create `AlertThreshold` data class
- [x] Create `DashboardConfig` data class
- [x] Create `SessionStats` data class (min, max, average)

### BLE Manager

- [x] Implement BLE device scanner with filtering for OBD devices
- [x] Create connection manager with auto-reconnect logic
- [x] Implement GATT characteristic discovery
- [x] Add connection state monitoring (Connected, Disconnected, Connecting, Error, Scanning)
- [x] Implement write command queue for PID requests (Android BleManagerAndroid)
- [x] Add notification handler for OBD responses (GATT callback implemented)
- [x] Implement connection timeout handling
- [x] Add BLE error handling and recovery (comprehensive error handling)
- [x] Create device compatibility checker (OBDLink CX, Veepeak BLE+, OBDLink MX+)
- [x] Implement MTU negotiation for optimal throughput (Android 13+ and legacy support)
- [x] **COMPLETED: Full Android BLE implementation with BluetoothLeScanner, GATT operations, and response handling**

### PID Engine

- [x] Create PID request builder
  - Mode 01 PID formatter
  - Mode 22 PID formatter
- [x] Implement PID response parser
  - Header validation
  - Multi-frame response handling
  - Checksum verification
- [x] Add Mode 01 decoders
  - Coolant temp (PID 05)
  - Boost pressure (PID 0B or 0F for MAP)
- [x] Add Mode 22 decoders
  - Oil temp (custom Ford PID - needs real PID codes)
  - EGR inlet temp (custom Ford PID - needs real PID codes)
  - Transmission temp (custom Ford PID - needs real PID codes)
- [x] Create unit conversion utilities (C to F, kPa to PSI)
- [x] Add PID polling scheduler with priority queue
- [x] Implement adaptive polling rate (5-8 requests/second)
- [x] Add response timeout handling

### Sensor Store

- [x] Create StateFlow-based sensor value store
- [x] Implement sensor update logic with timestamp
- [x] Add session statistics tracking (min/max/avg)
- [x] Create alert evaluation logic
- [x] Implement regen detection logic
- [x] Add sensor data validation
- [x] Create data staleness detection (flag old readings)
- [x] Implement sensor error state management

### Alert Engine

- [x] Define default alert thresholds for each sensor
- [x] Create threshold comparison logic
- [x] Implement alert state machine (Normal → Warning → Critical)
- [ ] Add hysteresis to prevent alert flapping
- [x] Create alert priority system
- [x] Implement regen mode detection logic

### Configuration Store

- [ ] Set up Proto DataStore schema
- [ ] Create `DashboardConfig` proto definition
- [ ] Implement config read/write repository
- [ ] Add config migration logic
- [ ] Create default configuration factory
- [ ] Implement config sync between phone and Auto modules
- [ ] Add config validation logic

### Foreground Service

- [x] Create OBD connection foreground service (ObdService)
- [x] Add persistent notification for service (with connection status updates)
- [x] Implement service lifecycle management (START_STICKY for auto-restart)
- [x] Create service binder for communication (LocalBinder with getBleManager/getSensorStore)
- [x] Implement automatic sensor polling (8 requests/sec with priority queue)
- [x] Add notification channel creation (Android O+)
- [ ] Add wakelock management for connection stability (optional enhancement)
- [ ] Add service restart logic on crash (system handles with START_STICKY)
- [x] **COMPLETED: Full foreground service with BLE integration and automatic polling**

## Mobile Module - Phone App

### UI Framework

- [x] Set up Jetpack Compose
- [x] Create theme (colors matching Auto UI)
- [x] Design typography system
- [x] Create reusable composables (SensorCard, StatusBadge)
- [x] Integrate MainActivity with ObdService (service binding implemented)
- [x] Implement reactive UI updates from StateFlow
- [x] Implement navigation (NavHost) - **COMPLETED**

### Screens

- [ ] **Onboarding Screen**
  - Welcome message
  - BLE permissions request
  - OBD device pairing flow
  - Vehicle compatibility check
- [x] **Dashboard Screen** (complete)
  - Live sensor grid
  - Connection status indicator
  - Regen mode indicator
  - "Connect Device" button when disconnected
- [x] **Settings Screen** (complete)
  - Unit system toggle (UI only, persistence pending)
  - Disconnect device button
  - Connection info display
  - App version and about
  - [ ] Sensor selection and ordering (future feature)
  - [ ] Alert threshold configuration (future feature)
- [x] **Sensor Detail Screen** (complete)
  - Large current value display
  - Session min/max/average statistics
  - Status-based color coding
  - Reset statistics button
  - Last updated timestamp
  - Sensor PID information
  - [ ] Historical graph (future feature, Pro tier)
  - [ ] Alert threshold editor (future feature)
- [x] **Device Picker Screen** (complete)
  - BLE scanner with start/stop toggle
  - Real-time scan results with RSSI
  - Known OBD device highlighting
  - Current connection display
  - Connect button for each device
  - [ ] Saved devices list (future feature)
  - [ ] Connection test (future feature)

### Features

- [ ] Implement sensor tile drag-and-drop reordering
- [ ] Add pull-to-refresh for manual sensor update
- [ ] Create alert threshold slider controls
- [ ] Implement unit system toggle with live preview
- [ ] Add haptic feedback for alerts
- [ ] Create session reset functionality
- [x] Implement dark theme (match Auto UI)

### Permissions

- [x] Request BLUETOOTH_SCAN permission (Android 12+)
- [x] Request BLUETOOTH_CONNECT permission (Android 12+)
- [x] Request ACCESS_FINE_LOCATION (required for BLE scanning on older Android)
- [x] Request POST_NOTIFICATIONS (Android 13+, for foreground service)
- [x] Create permission helper (PermissionHelper with version-aware checks)
- [x] Implement permission request flow in MainActivity
- [x] Handle permission denial gracefully (toast message)
- [ ] Create permission rationale dialogs (currently using simple toast)
- [x] **COMPLETED: Full permission flow with ActivityResultContracts**

## Automotive Module - Android Auto

### Car App Setup

- [x] Add Car App Library dependencies
- [x] Create `CarAppService` extending `androidx.car.app.CarAppService` (PowerstrokeCarAppService)
- [x] Implement `Session` and `Screen` classes (PowerstrokeSession, DashboardScreen, SensorDetailScreen)
- [x] Register CarAppService in AndroidManifest with proper intent filters
- [x] Add automotive_app_desc.xml for Android Auto descriptor
- [x] Configure app category as IoT

### Screens

- [x] **Main Dashboard Screen (GridTemplate)** (complete - awaiting data binding)
  - 5-tile grid layout (Oil Temp, Coolant Temp, EGR Inlet, Trans Temp, Boost)
  - Large sensor values with units
  - Color-coded tiles (white/amber/red/gray based on status)
  - Connection status in header action
  - Click handlers to navigate to detail screen
  - [ ] Regen indicator in header (future enhancement)
  - [ ] Real-time data updates (needs service binding)
- [x] **Sensor Detail Screen (PaneTemplate)** (complete - awaiting data binding)
  - Large sensor value display
  - Status row (Normal/Warning/Critical/Regen/Error)
  - Sensor info display
  - Back navigation
  - [ ] Session min/max (future enhancement)
  - [ ] Last updated timestamp (future enhancement)
- [ ] **Connection Error Screen** (future feature)
  - Error message
  - Retry action
  - Instructions to check phone app

### Features

- [ ] Implement 500-750ms update rate for live data (needs service binding)
- [x] Add GridTemplate item click handlers (navigate to detail screen)
- [x] Create color-coded tile backgrounds based on status (white/amber/red/gray)
- [x] Add "No Data" placeholder state (shows "--" with gray color)
- [x] Ensure compliance with Android Auto driver distraction guidelines (IoT category, read-only, minimal interaction)
- [ ] Implement connection status polling (needs service binding)
- [ ] Add proper focus handling for Android Auto UI (needs testing with DHU)

### Communication

- [ ] Create MessagingClient for phone-to-Auto communication
- [ ] Implement config sync from phone app
- [ ] Add sensor data subscription via bound service
- [ ] Handle Android Auto lifecycle (park/drive mode)
- [ ] Implement graceful degradation when phone app not running

## Testing

### Unit Tests

- [ ] Test PID encoding/decoding logic
- [ ] Test unit conversion accuracy
- [ ] Test alert threshold logic
- [ ] Test sensor value validation
- [ ] Test configuration serialization
- [ ] Test session statistics calculations
- [ ] Test regen detection logic

### Instrumented Tests

- [ ] Test BLE connection flow (with mock device)
- [ ] Test foreground service lifecycle
- [ ] Test DataStore read/write operations
- [ ] Test UI navigation flows
- [ ] Test permission handling
- [ ] Test Android Auto service lifecycle

### Integration Tests

- [ ] Test end-to-end sensor reading flow
- [ ] Test phone-to-Auto config sync
- [ ] Test alert triggering with real thresholds
- [ ] Test connection recovery after disconnect
- [ ] Test polling rate under load

### Hardware Tests

- [ ] Test with OBDLink CX on real vehicle
- [ ] Test with Veepeak BLE+ on real vehicle
- [ ] Test with OBDLink MX+ on real vehicle
- [ ] Test connection stability during drive
- [ ] Test Android Auto disconnect/reconnect scenarios
- [ ] Verify sensor accuracy against known values
- [ ] Test during active regen cycle
- [ ] Test in extreme temperatures

## Android Auto Compliance

- [x] Verify app categorized as IoT (configured in manifest and automotive_app_desc.xml)
- [x] Ensure no user input while driving (read-only GridTemplate and PaneTemplate)
- [x] Verify no animations or distracting visuals (static templates only)
- [ ] Test with Android Auto Developer Mode (needs DHU setup)
- [x] Ensure text readability at glance (large fonts with CarText variants)
- [ ] Verify proper lifecycle handling (park/drive transitions - needs testing)
- [ ] Test with Android Auto Desktop Head Unit (DHU) emulator
- [x] Ensure no Wi-Fi usage (BLE only communication)
- [ ] Submit for Android Auto review (after data binding and testing)

## Monetization (Optional)

### Free Tier

- [ ] Implement basic 5-sensor dashboard
- [ ] Enable Android Auto display
- [ ] Provide default alert thresholds

### Pro Tier ($4.99/mo or $39/yr)

- [ ] Set up Google Play Billing
- [ ] Create subscription products in Play Console
- [ ] Implement paywall UI
- [ ] Add custom sensor selection (beyond core 5)
- [ ] Enable custom alert thresholds
- [ ] Add session logging and export
- [ ] Create multiple dashboard profiles
- [ ] Add historical data graphing
- [ ] Implement restore purchases flow

## Security & Privacy

- [ ] Add ProGuard rules to obfuscate code
- [ ] Ensure no telemetry or analytics without consent
- [ ] Implement local-only data storage (no cloud sync)
- [ ] Add privacy policy
- [ ] Ensure BLE communication security
- [ ] Add certificate pinning if using any network calls
- [ ] Implement secure storage for sensitive settings

## Release Preparation

### Documentation

- [ ] Write user guide (how to pair OBD device)
- [ ] Create FAQ document
- [ ] Document supported vehicles (2017-2022 Ford Powerstroke 6.7L)
- [ ] Write troubleshooting guide
- [ ] Create developer README

### Play Store Assets

- [ ] Create app description (short and long)
- [ ] Design feature graphic
- [ ] Create screenshots (phone and Android Auto)
- [ ] Record promo video (optional)
- [ ] Write release notes
- [ ] Add privacy policy URL
- [ ] Add support email/website

### Pre-Launch

- [ ] Internal testing with alpha track
- [ ] Closed beta testing with 20+ testers
- [ ] Open beta testing
- [ ] Address beta tester feedback
- [ ] Perform security audit
- [ ] Test on multiple Android versions (9-14+)
- [ ] Test on multiple phone models
- [ ] Test on multiple Android Auto head units

### Launch

- [ ] Submit to Google Play Store
- [ ] Submit to Android Auto review (separate process)
- [ ] Set up crash reporting (Firebase Crashlytics or similar)
- [ ] Monitor Play Console for crashes
- [ ] Prepare support response templates
- [ ] Plan post-launch updates

## Post-Launch

### Monitoring

- [ ] Set up crash analytics
- [ ] Monitor ANR (Application Not Responding) reports
- [ ] Track user reviews and ratings
- [ ] Monitor BLE connection success rates
- [ ] Track subscription conversion (if applicable)

### Future Features (Backlog)

- [ ] Add more sensors (EGT, fuel pressure, etc.)
- [ ] Support for other diesel engines (Cummins, Duramax)
- [ ] Add data logging to CSV export
- [ ] Create companion wear OS app
- [ ] Add voice alerts via Android Auto
- [ ] Implement predictive maintenance alerts
- [ ] Add trip summary reports
- [ ] Create desktop companion app for data analysis

## Timeline Estimates

This is a rough guide - actual time may vary:

- **Project Setup & Configuration**: 1-2 days
- **Shared Module Core**: 2-3 weeks
- **Mobile Module**: 2-3 weeks
- **Automotive Module**: 1-2 weeks
- **Testing (all types)**: 2-3 weeks
- **Hardware Testing**: 1-2 weeks (requires vehicle access)
- **Polish & Compliance**: 1 week
- **Release Preparation**: 1 week
- **Beta Testing Period**: 2-4 weeks

**Total Estimated Time**: 12-16 weeks (3-4 months)

## Priority Phases

### Phase 1: MVP (Minimum Viable Product)
Focus on core functionality with one sensor end-to-end:
- BLE connection
- Single PID read (coolant temp)
- Basic phone UI
- Basic Android Auto display
- Manual testing

### Phase 2: Full Sensor Suite
- All 5 sensors working
- Alert system
- Configuration persistence
- Session statistics

### Phase 3: Polish & Compliance
- UI refinement
- Android Auto compliance
- Comprehensive testing
- Documentation

### Phase 4: Release
- Beta testing
- Play Store submission
- Android Auto review
- Launch
