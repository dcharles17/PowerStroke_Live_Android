# Session Reset Implementation Summary

## ✅ Session Reset Complete!

Users can now safely reset session statistics with confirmation dialogs to prevent accidental data loss.

## What Was Built

### 1. Sensor Detail Screen Confirmation Dialog

Updated [mobile/src/main/java/com/powerstrokelive/app/ui/screens/SensorDetailScreen.kt](mobile/src/main/java/com/powerstrokelive/app/ui/screens/SensorDetailScreen.kt):

**Changes:**
- Added `showResetDialog` state
- Created AlertDialog with destructive styling
- Reset button now shows dialog instead of immediately resetting
- Dialog clearly explains what will be reset

**Code:**
```kotlin
var showResetDialog by remember { mutableStateOf(false) }

if (showResetDialog) {
    AlertDialog(
        onDismissRequest = { showResetDialog = false },
        title = { Text("Reset Statistics?") },
        text = {
            Text(
                "This will clear all session statistics (min, max, and average) for all sensors. This action cannot be undone.",
                style = MaterialTheme.typography.bodyMedium
            )
        },
        confirmButton = {
            TextButton(
                onClick = {
                    onResetStats()
                    showResetDialog = false
                },
                colors = ButtonDefaults.textButtonColors(
                    contentColor = MaterialTheme.colorScheme.error
                )
            ) {
                Text("Reset")
            }
        },
        dismissButton = {
            TextButton(onClick = { showResetDialog = false }) {
                Text("Cancel")
            }
        }
    )
}
```

### 2. Settings Screen Global Reset

Updated [mobile/src/main/java/com/powerstrokelive/app/ui/screens/SettingsScreen.kt](mobile/src/main/java/com/powerstrokelive/app/ui/screens/SettingsScreen.kt):

**Changes:**
- Added `onResetStats` callback parameter
- Created "Session Data" card section
- Added full-width "Reset All Statistics" button
- Styled with error container colors
- Same confirmation dialog as sensor detail

**UI:**
```
┌─────────────────────────────┐
│ Session Data                │
│                             │
│ Clear all session           │
│ statistics for a fresh      │
│ start                       │
│                             │
│ ┌───────────────────────┐  │
│ │ Reset All Statistics  │  │
│ └───────────────────────┘  │
└─────────────────────────────┘
```

### 3. MainActivity Integration

Updated [mobile/src/main/java/com/powerstrokelive/app/MainActivity.kt](mobile/src/main/java/com/powerstrokelive/app/MainActivity.kt:191-195):

**Changes:**
- Added `onResetStats` callback to SettingsScreen composable
- Calls `sensorStore.resetStats()` when confirmed
- Logs reset action for debugging

**Code:**
```kotlin
SettingsScreen(
    // ... other parameters
    onResetStats = {
        sensorStore.resetStats()
        Log.d(TAG, "All session statistics reset from Settings")
    }
)
```

## User Experience

### From Sensor Detail Screen:

1. User taps refresh icon in top bar
2. Dialog appears: "Reset Statistics?"
3. Message explains all sensors will be affected
4. User choices:
   - **Cancel** - Dialog closes, nothing happens
   - **Reset** (red text) - All statistics cleared

### From Settings Screen:

1. User scrolls to "Session Data" card
2. User taps "Reset All Statistics" button (red background)
3. Same dialog appears
4. User confirms or cancels

## Technical Details

### What Gets Reset

When `sensorStore.resetStats()` is called:
- ✅ Minimum values cleared for all sensors
- ✅ Maximum values cleared for all sensors
- ✅ Average values cleared for all sensors
- ✅ Sample count reset to 0
- ✅ Applies to all 5 sensors simultaneously

### What Stays

- ✅ Current sensor readings (live data)
- ✅ Connection state
- ✅ User preferences (unit system, saved device)
- ✅ Dashboard layout

## Safety Features

### 1. Confirmation Required
- No accidental taps can clear data
- Clear warning message
- Explicit "Reset" button (not default action)

### 2. Visual Warnings
- Buttons styled with error colors (red)
- "Cannot be undone" warning text
- Descriptive dialog title

### 3. Scoped Reset
- Only affects statistics, not live readings
- Doesn't disconnect from device
- Doesn't clear user settings

## Future Enhancements

### Toast Confirmation (Nice-to-Have)
Show confirmation after reset:
```kotlin
onResetStats = {
    sensorStore.resetStats()
    Toast.makeText(
        context,
        "All statistics reset",
        Toast.LENGTH_SHORT
    ).show()
}
```

### Selective Reset (Pro Feature)
Allow resetting individual sensors:
```kotlin
fun resetStats(sensorId: SensorId? = null) {
    if (sensorId != null) {
        // Reset single sensor
        _stats[sensorId] = SessionStats()
    } else {
        // Reset all sensors
        _stats.clear()
    }
}
```

### Export Before Reset (Pro Feature)
```kotlin
suspend fun exportAndReset() {
    val statsJson = exportStatisticsToJson()
    saveToFile(statsJson)
    resetStats()
}
```

## Testing

### Manual Test Steps

1. **Sensor Detail Reset:**
   - Navigate to any sensor detail
   - Tap refresh icon
   - Verify dialog appears
   - Tap "Cancel" - dialog closes, stats unchanged
   - Tap refresh icon again
   - Tap "Reset" - stats cleared to "0"

2. **Settings Global Reset:**
   - Navigate to Settings
   - Scroll to "Session Data" card
   - Tap "Reset All Statistics"
   - Verify same dialog
   - Confirm - all sensor stats cleared

3. **Cancel Safety:**
   - Trigger reset dialog
   - Tap outside dialog (dismiss)
   - Verify stats not cleared
   - Tap "Cancel" button
   - Verify stats not cleared

4. **Cross-Screen Verification:**
   - Reset from Settings
   - Navigate to Sensor Detail
   - Verify stats show "No data" or zeros
   - Navigate to Dashboard
   - Verify session stats not visible

## Files Modified

```
mobile/src/main/java/com/powerstrokelive/app/
├── MainActivity.kt                        # Added onResetStats callback
└── ui/screens/
    ├── SensorDetailScreen.kt              # Added confirmation dialog
    └── SettingsScreen.kt                  # Added Session Data card + dialog
```

**Total Lines Changed:** ~70 lines
**New UI Components:** 2 AlertDialogs, 1 Card section

## Benefits

### For Users
- ✅ Safe reset with confirmation
- ✅ Two convenient locations to reset
- ✅ Clear understanding of what will happen
- ✅ Fresh statistics for new trips

### For Production
- ✅ Prevents accidental data loss
- ✅ Consistent UX across screens
- ✅ Material Design 3 compliant
- ✅ Accessible and clear

## Known Limitations

1. **No Undo** - Once confirmed, data is permanently cleared
   - Mitigation: Clear warning in dialog

2. **No Partial Reset** - Can't reset individual sensors from Settings
   - Mitigation: Sensor detail screen only resets all (consistency)
   - Future: Add per-sensor reset in Pro tier

3. **No Toast Feedback** - No visual confirmation after reset
   - Current: Stats immediately show as cleared
   - Future: Add toast message

4. **No Export Option** - Can't save stats before resetting
   - Future: Pro feature to export CSV before reset

## Integration with Other Features

### Works With:
- ✅ DataStore preferences (doesn't affect saved settings)
- ✅ BLE connection (doesn't disconnect)
- ✅ Live sensor readings (continues polling)
- ✅ Navigation (works from any screen)

### Doesn't Affect:
- ✅ Unit system preference
- ✅ Last connected device
- ✅ Dashboard layout
- ✅ Current sensor values

---

**Status:** Task 2 Complete - Session Reset with Confirmation
**Build Status:** ✅ Code complete
**Testing:** Ready for manual testing
**Next Task:** Build Configuration & Version Management
