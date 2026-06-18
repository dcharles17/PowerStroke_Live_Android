# Android Parity Status vs iOS WideOpen Live

## Current Status: **Phase 1 - Core Functionality (75% Complete)**

---

## ✅ Implemented Features

### Free Tier
1. **BLE Adapter Connection** ✅
   - Scan for BLE devices
   - Connect to OBD adapters
   - Connection state management
   - Auto-reconnect (partial - needs work)
   - Last connected device saved
   - **Files:** `BleManagerAndroid.kt`, `DevicePickerScreen.kt`

2. **Live Telemetry Dashboard** ✅ (Basic)
   - Real-time sensor data display
   - 70+ PIDs from Ford Powerstroke CSV imported
   - Grid layout (2 columns)
   - Auto sensor polling
   - **BUT:** Fixed 5 sensors only (not customizable yet)
   - **Files:** `DashboardScreen.kt`, `ObdService.kt`, `SensorStore.kt`

3. **OBD2 Protocol** ✅
   - ELM327 command support
   - Mode 01 (standard PIDs)
   - Mode 22 (manufacturer PIDs)
   - PID decoding (70+ PIDs with real formulas)
   - Response parsing
   - **Files:** `PidDecoder.kt`, `SensorId.kt`

4. **Settings Screen** ✅ (Basic)
   - Connection status
   - Disconnect button
   - Unit system toggle (Imperial/Metric)
   - Reset stats
   - **Files:** `SettingsScreen.kt`

5. **Sensor Detail View** ✅
   - Individual sensor view
   - Session min/max/average
   - Last updated time
   - **Files:** `SensorDetailScreen.kt`

---

## ❌ Missing for iOS Parity (Priority Order)

### HIGH PRIORITY - Free Tier

#### **1. Custom Dashboard Layouts** ❌ **← MOST CRITICAL**
**Why Critical:** We have 70+ PIDs but can only show 5 at a time
**iOS Feature #7 from spec**

**Requirements:**
- Allow user to select which sensors to display
- Create multiple layouts (e.g., "Performance", "Temperatures", "All Temps")
- Switch between layouts on the fly
- 5 preset layouts:
  - Performance (RPM, Speed, Boost, EGT)
  - Temperatures (All temp sensors)
  - Diesel Monitor (EGT, Regen, Oil/Trans temps)
  - Compact (1 column, essential sensors)
  - Everything (All 70 sensors scrollable)
- Allow 1-3 column grid layouts
- Save/load layouts from DataStore

**Implementation Plan:**
```kotlin
// New files needed:
- DashboardLayout.kt (data class for layout config)
- LayoutRepository.kt (Proto DataStore for persistence)
- LayoutEditorScreen.kt (Compose UI for editing)
- LayoutPickerDialog.kt (Quick switcher)

// Changes needed:
- DashboardScreen.kt: Make sensor list dynamic based on active layout
- SettingsScreen.kt: Add "Dashboard Layouts" button
```

**Estimated Work:** 4-6 hours

---

#### **2. PID Auto-Detection** ❌
**iOS: TelemetryService.startAutoDetection()**

**Why:** Currently tries to poll all 70 PIDs even if vehicle doesn't support them (lots of NO DATA errors)

**Requirements:**
- Send Mode 01 0100, 0120, 0140 to detect supported Mode 01 PIDs
- Send Mode 22 queries to test which respond vs NO DATA
- Build supported PID list per vehicle
- Only poll supported PIDs
- Save detected PIDs per vehicle

**Files to create:**
- `PidDetectionService.kt`

**Files to modify:**
- `ObdService.kt`: Add detection phase before polling
- `VehicleTelemetry.kt`: Store supported PID bitmap

**Estimated Work:** 3-4 hours

---

#### **3. Android Auto Integration** ❌
**iOS: CarPlay (Feature #3)**

**Requirements:**
- Read-only telemetry display
- List-based interface (not grid)
- Auto-updates with live data
- Simple navigation

**Files to create:**
- `automotive/src/main/java/.../auto/PowerstrokeAutoScreen.kt`
- Update `automotive/AndroidManifest.xml`

**Estimated Work:** 6-8 hours

---

### MEDIUM PRIORITY - Pro Tier

#### **4. Temperature Alerts** ❌
**iOS Feature #5**

**Requirements:**
- Custom thresholds for temp sensors
- Warning (yellow) and Critical (red) levels
- Local notifications when exceeded
- Alert configuration UI
- Alert history

**Files to create:**
- `Alert.kt`, `AlertRepository.kt`
- `AlertService.kt` (monitors sensor readings)
- `AlertsScreen.kt`
- `AlertConfigDialog.kt`

**Estimated Work:** 5-6 hours

---

#### **5. Trip Logging** ❌
**iOS Feature #6**

**Requirements:**
- Start/stop trip recording
- Capture max/average/min values
- Telemetry snapshots every 10s
- Alert events during trip
- Trip history with summary cards
- Export as JSON

**Files to create:**
- `TripSession.kt`, `TripRepository.kt`
- `TripLoggingService.kt`
- `TripsScreen.kt`
- `TripDetailScreen.kt`

**Estimated Work:** 8-10 hours

---

#### **6. Multi-Vehicle Profiles** ❌
**iOS Feature #8**

**Requirements:**
- Save vehicle info (name, make, model, year, VIN)
- Store supported PIDs per vehicle
- Store custom layout per vehicle
- Switch active profile
- Auto-detect when different vehicle connected

**Files to create:**
- `VehicleProfile.kt`, `VehicleProfileRepository.kt`
- `ProfilesScreen.kt`
- `ProfileEditorDialog.kt`

**Estimated Work:** 4-5 hours

---

#### **7. Google Play Billing** ❌
**iOS: StoreKit 2**

**Requirements:**
- Monthly: $4.99
- Annual: $39.99
- Unlock pro features
- Restore purchases
- Server-side receipt validation (recommended)

**Files to create:**
- `SubscriptionRepository.kt`
- `SubscriptionScreen.kt`
- `build.gradle`: Add Play Billing Library

**Estimated Work:** 6-8 hours

---

### LOW PRIORITY - Nice to Have

#### **8. Better UI Polish** ⚠️ (Partial)
- Material 3 dynamic theming ✅ (basic)
- Blur effects on cards ❌ (API 31+ RenderEffect)
- Smooth animations ❌
- Better spacing/padding ⚠️ (needs refinement)
- Liquid Glass equivalent ❌

**Estimated Work:** 4-6 hours

---

#### **9. Tablet Support** ❌
- 3-column layouts for tablets
- Landscape optimizations
- Foldable support

**Estimated Work:** 3-4 hours

---

#### **10. Home Screen Widgets** ❌
- Live sensor widgets
- Quick connection widget
- Glanceable sensor data

**Estimated Work:** 6-8 hours

---

## 📋 Recommended Implementation Order

### **Sprint 1: Essential Free Features (12-15 hours)**
1. ✅ **Custom Dashboard Layouts** (4-6h) - MOST IMPORTANT
2. ✅ **PID Auto-Detection** (3-4h) - Reduce errors
3. ✅ **Better Error Handling** (2-3h) - Handle NO DATA gracefully
4. ✅ **Connection Persistence** (2-3h) - Improve auto-reconnect

### **Sprint 2: Pro Features Foundation (15-18 hours)**
5. ✅ **Google Play Billing** (6-8h) - Enable monetization
6. ✅ **Temperature Alerts** (5-6h)
7. ✅ **Trip Logging** (8-10h)

### **Sprint 3: Advanced Pro Features (10-12 hours)**
8. ✅ **Multi-Vehicle Profiles** (4-5h)
9. ✅ **Android Auto** (6-8h)

### **Sprint 4: Polish (8-12 hours)**
10. ✅ **UI Refinements** (4-6h)
11. ✅ **Tablet Support** (3-4h)
12. ✅ **Testing & Bug Fixes** (4-6h)

---

## Current Architecture vs iOS

| Component | iOS | Android | Status |
|-----------|-----|---------|--------|
| **Architecture** | MVVM + Combine | MVVM + Flow | ✅ Match |
| **BLE Service** | CoreBluetooth | Android BLE API | ✅ Match |
| **OBD2 Protocol** | Custom ELM327 | Custom ELM327 | ✅ Match |
| **Sensor Polling** | TelemetryService | ObdService | ✅ Match |
| **Data Storage** | UserDefaults | Proto DataStore | ✅ Match |
| **UI Framework** | SwiftUI | Jetpack Compose | ✅ Match |
| **DI** | Manual | None (needs Hilt) | ⚠️ Should add |
| **Navigation** | SwiftUI Nav | Compose Nav | ✅ Match |

---

## Key Differences from iOS

### Android Advantages
- ✅ More OBD adapters available (cheaper options)
- ✅ Proto DataStore (better than UserDefaults)
- ✅ Material 3 dynamic theming out of the box

### Android Challenges
- ⚠️ BLE permission complexity (BLUETOOTH_SCAN, ACCESS_FINE_LOCATION)
- ⚠️ Background restrictions (harder to maintain connection)
- ⚠️ Fragmentation (many Android versions to support)

---

## Next Steps

**Immediate Priority: Custom Dashboard Layouts**

Since you have 70+ PIDs but can only display 5 at a time, implementing custom layouts is critical. Users need to:
1. Choose which sensors to monitor
2. Switch between different "views" (Performance, Temps, etc.)
3. See more than 5 sensors

**Should we start with Custom Dashboard Layouts now?**

This would involve:
1. Creating a layout data model
2. Building a layout editor UI
3. Adding layout picker/switcher
4. Making the dashboard dynamically load sensors from active layout
5. Creating 5 preset layouts

This will unlock the full value of having 70+ PIDs available!
