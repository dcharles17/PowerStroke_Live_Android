# Custom Dashboard Layouts - Implementation Summary

## ✅ What's Been Implemented

### 1. Data Model & Storage
- **DashboardLayout.kt** - Core data class with 5 presets:
  - Default (5 essential sensors, 2 columns)
  - Performance (6 performance sensors, 2 columns)
  - Temperatures (9 temperature sensors, 2 columns)
  - Diesel Monitor (9 diesel-specific sensors, 2 columns)
  - Compact (5 essential sensors, 1 column)

- **LayoutRepository.kt** - Proto DataStore repository for persistence
  - Stores active layout ID
  - Stores custom layouts (for future Pro feature)
  - Provides Flows for reactive UI updates

- **dashboard_layout.proto** - Protocol buffer schema

### 2. UI Components
- **LayoutPickerDialog.kt** - Modal dialog for selecting layouts
  - Shows all preset layouts
  - Shows custom layouts (when implemented)
  - Displays sensor count and column count
  - Highlights active layout

- **DashboardScreen.kt** (Updated)
  - Added layout picker button in top bar
  - Dynamic grid with column count from layout
  - Displays current layout name
  - Renders sensors from active layout

### 3. Integration
- **MainActivity.kt** (Updated)
  - Initializes LayoutRepository
  - Collects activeLayout and allLayouts flows
  - Passes to DashboardScreen
  - Handles layout selection

## 🎯 How It Works

1. **App Startup:**
   - LayoutRepository loads from DataStore (or uses DEFAULT)
   - MainActivity collects active layout via Flow
   - DashboardScreen renders sensors from active layout

2. **Switching Layouts:**
   - User taps layout icon in top bar
   - Dialog shows all available layouts
   - User selects a layout
   - LayoutRepository saves to DataStore
   - Flow emits new layout
   - UI recomposes with new sensors

3. **Persistence:**
   - Layout selection saved to Proto DataStore
   - Survives app restarts
   - Fast access via Flows

## ✅ Custom Layout Editor (IMPLEMENTED - PRO FEATURE)

### What Was Implemented
- **CustomLayoutEditorScreen.kt** - Full-featured layout editor
  - Select sensors from all 70 PIDs organized by category
  - Set layout name
  - Choose column count (1-3 columns)
  - Create new layouts or edit existing ones
  - Real-time sensor count display

- **Enhanced LayoutPickerDialog**
  - "Create Custom Layout" button
  - Edit button for custom layouts
  - Separates presets from custom layouts

- **Navigation Integration**
  - New route: CustomLayoutEditor
  - Supports optional layoutId parameter for editing
  - Seamless integration with existing navigation

### How It Works
1. **Creating Custom Layout:**
   - User taps layout icon → "Create Custom Layout" button
   - Opens editor with all 70 sensors organized by category:
     - Temperature (7 sensors)
     - Exhaust (4 sensors)
     - Pressure (5 sensors)
     - DPF & Regen (4 sensors)
     - Fuel System (2 sensors)
     - Cylinder Data (16 sensors)
     - Electrical (3 sensors)
     - Engine Control (2 sensors)
     - Maintenance (2 sensors)
     - Tire Pressure (4 sensors)
     - ABS/Wheel Speed (4 sensors)
   - Checkbox selection for each sensor
   - Column count picker (1-3)
   - Name input field
   - Saves to LayoutRepository and activates immediately

2. **Editing Custom Layout:**
   - Custom layouts show edit icon in picker
   - Tap edit icon to open editor with pre-filled values
   - Make changes and save
   - Updates existing layout

### UI Features
- **Category Organization**: Sensors grouped by type
- **Visual Feedback**: Selected sensors highlighted
- **Validation**: Save button disabled until name and sensors selected
- **Sensor Counter**: Shows "X / 70 sensors" selected
- **PID Info**: Each sensor shows Mode and PID code
- **Checkmark Icons**: Clear visual indication of selection

## 📝 Still TODO

### High Priority
1. **Update ObdService sensor polling** ⚠️ CRITICAL
   - Currently polls hardcoded 5 sensors
   - Need to poll sensors from active layout
   - Should subscribe to layout changes

2. **Handle "NO DATA" gracefully**
   - Some PIDs won't work on all vehicles
   - Don't throw exceptions, just skip/hide sensor

### Medium Priority
3. **Layout Management in Settings** (FUTURE)
   - Link to layout picker from settings
   - Delete custom layouts
   - Export/import layouts

### Low Priority
5. **PID Auto-Detection**
   - Query which PIDs vehicle supports
   - Only poll supported PIDs
   - Hide unsupported sensors

## 🚀 Testing Instructions

### Build & Run
```bash
./gradlew :mobile:assembleDebug
./gradlew :mobile:installDebug
```

### Test Layout Switching
1. Open app
2. Connect to OBD device (or just open dashboard)
3. Tap the grid icon (ViewModule) in top bar
4. Select different layouts:
   - **Default** → Should show 5 sensors in 2 columns
   - **Performance** → Should show 6 sensors in 2 columns
   - **Temperatures** → Should show 9 temp sensors in 2 columns
   - **Diesel Monitor** → Should show 9 diesel sensors in 2 columns
   - **Compact** → Should show 5 sensors in 1 column (vertical list)
5. Close and reopen app → Should remember last selected layout

### Expected Behavior
- ✅ Layout picker dialog appears
- ✅ Current layout is highlighted
- ✅ Selecting layout closes dialog and updates dashboard
- ✅ Grid columns change based on layout
- ✅ Correct sensors appear for each layout
- ✅ Layout name shows under status badges
- ✅ Selection persists across app restarts

### Known Issues
1. ⚠️ **ObdService still polls only 5 hardcoded sensors**
   - Even if you select "Temperatures" (9 sensors), only 5 will get data
   - Need to update ObdService polling logic

2. ⚠️ **"NO DATA" sensors cause exceptions**
   - If layout includes unsupported PIDs, you'll see errors in logcat
   - Doesn't crash but logs exceptions

## 📂 Files Created/Modified

### New Files
```
shared/src/main/java/com/powerstrokelive/app/shared/model/DashboardLayout.kt
shared/src/main/java/com/powerstrokelive/app/shared/layout/LayoutRepository.kt
shared/src/main/proto/dashboard_layout.proto
mobile/src/main/java/com/powerstrokelive/app/ui/components/LayoutPickerDialog.kt
mobile/src/main/java/com/powerstrokelive/app/ui/screens/CustomLayoutEditorScreen.kt  ← NEW (PRO FEATURE)
```

### Modified Files
```
mobile/src/main/java/com/powerstrokelive/app/MainActivity.kt
  - Added CustomLayoutEditorScreen import
  - Added navigation route for custom layout editor
  - Added onCreateCustomLayout and onEditCustomLayout callbacks
  - Wired up layout editor save functionality

mobile/src/main/java/com/powerstrokelive/app/ui/screens/DashboardScreen.kt
  - Added onCreateCustomLayout and onEditCustomLayout parameters
  - Passed callbacks to LayoutPickerDialog

mobile/src/main/java/com/powerstrokelive/app/ui/components/LayoutPickerDialog.kt
  - Added "Create Custom Layout" button with + icon
  - Added edit icon for custom layouts
  - Added onCreateCustom and onEditCustom callback parameters

mobile/src/main/java/com/powerstrokelive/app/navigation/Routes.kt
  - Added CustomLayoutEditor route with optional layoutId parameter
```

### Files That Need Updates
```
mobile/src/main/java/com/powerstrokelive/app/service/ObdService.kt  ← NEXT PRIORITY
```

## 🎨 UI Screenshots (Conceptual)

### Dashboard with Layout Picker
```
┌─────────────────────────────┐
│ Powerstroke Live      [≡]  │  ← Grid icon opens picker
├─────────────────────────────┤
│ ● Connected  ○ Regen        │
│ Default                     │  ← Shows active layout name
│                             │
│ ┌──────────┐  ┌──────────┐ │
│ │ Oil Temp │  │ Coolant  │ │
│ │  210°F   │  │  195°F   │ │
│ └──────────┘  └──────────┘ │
│ ┌──────────┐  ┌──────────┐ │
│ │ Intake   │  │  Trans   │ │
│ │  75°F    │  │  180°F   │ │
│ └──────────┘  └──────────┘ │
│ ┌──────────┐                │
│ │  Boost   │                │
│ │  15 PSI  │                │
│ └──────────┘                │
└─────────────────────────────┘
```

### Layout Picker Dialog
```
┌─────────────────────────────┐
│ Select Dashboard Layout     │
│                             │
│ ┌─────────────────────────┐ │
│ │ + Create Custom Layout  │ │  ← NEW
│ └─────────────────────────┘ │
│                             │
│ PRESETS                     │
│ ┌─────────────────────────┐ │
│ │ ✓ Default          ●    │ │  ← Active
│ │   5 sensors • 2 columns │ │
│ └─────────────────────────┘ │
│ ┌─────────────────────────┐ │
│ │ Performance             │ │
│ │   6 sensors • 2 columns │ │
│ └─────────────────────────┘ │
│                             │
│ CUSTOM                      │
│ ┌─────────────────────────┐ │
│ │ Towing Mode    [✏️]     │ │  ← Edit icon
│ │   8 sensors • 2 columns │ │
│ └─────────────────────────┘ │
│                             │
│                      Cancel │
└─────────────────────────────┘
```

### Custom Layout Editor Screen
```
┌─────────────────────────────┐
│ ← Create Custom Layout SAVE │
├─────────────────────────────┤
│ Layout Name                 │
│ ┌─────────────────────────┐ │
│ │ e.g., 'Towing Mode'     │ │
│ └─────────────────────────┘ │
│                             │
│ Grid Columns                │
│ [1 Column] [2 Columns] [3]  │
│                             │
│ ┌─────────────────────────┐ │
│ │ Selected Sensors    8/70│ │
│ └─────────────────────────┘ │
│                             │
│ TEMPERATURE                 │
│ ☑ Oil Temp                  │
│   MODE_22 • PID F45C        │
│ ☑ Coolant Temp              │
│   MODE_01 • PID 05          │
│ ☐ Trans Temp                │
│   MODE_22 • PID 1E1C        │
│                             │
│ PRESSURE                    │
│ ☑ Boost                     │
│   MODE_01 • PID 87          │
│ ☑ Fuel Rail Pressure        │
│   MODE_22 • PID F46D        │
│                             │
│ DPF & REGEN                 │
│ ☑ DPF Soot %                │
│   MODE_22 • PID 042C        │
│ ...                         │
└─────────────────────────────┘
```

## 🎉 Success Criteria

✅ User can switch between 5 preset layouts
✅ Layout selection persists across app restarts
✅ Grid column count changes based on layout
✅ Correct sensors display for each layout
✅ User can create custom layouts (PRO FEATURE)
✅ User can edit custom layouts
✅ Custom layouts persist via DataStore
✅ All 70 PIDs available for selection
✅ Sensors organized by category in editor
⚠️ ObdService polls all sensors in active layout (TODO)
⚠️ Unsupported sensors handled gracefully (TODO)

## 💡 Next Steps

**Immediate (30 min):**
1. Update ObdService to poll sensors from active layout
2. Add layout change subscription to ObdService

**Short-term (2-3 hours):**
3. Better error handling for NO DATA responses
4. Add loading/empty states for sensors

**Future (Pro Features):**
5. Custom layout editor
6. Layout management screen
7. Import/export layouts
