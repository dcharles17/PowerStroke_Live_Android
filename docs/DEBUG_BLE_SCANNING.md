# BLE Scanning Debug Guide

## Enhanced Debug Logging

I've added comprehensive debug logging throughout the BLE scanning flow to diagnose why scanning isn't working. All logs use the tag "Dillon" for easy filtering.

## What Was Added

### BleManagerAndroid.kt
- Logs when `startScan()` is called
- Checks if Bluetooth adapter exists
- Checks if Bluetooth is enabled
- Checks if BLE scanner is available
- Logs when scan starts successfully
- Catches and logs SecurityException (permission issues)
- Logs when devices are found
- Logs when scan fails with detailed error codes

### DevicePickerScreen.kt
- Logs when scan button is clicked
- Logs when scan flow collectors are set up
- Logs when devices are received in the flow
- Logs when devices are added to the list

## How to Debug

### Step 1: Run the App
Build and install the app with the new logging:
```bash
./gradlew :mobile:installDebug
```

### Step 2: Start Logcat
In a terminal, run this command to filter for our debug logs:
```bash
adb logcat -s Dillon:V
```

This will show ONLY logs with the "Dillon" tag.

### Step 3: Test Scanning
1. Open the app
2. Tap "Connect Device"
3. Tap the scan button (Bluetooth icon in top-right)
4. Watch the logcat output

## What to Look For

### Success Path (if everything works):
```
D/Dillon  : === SCAN BUTTON CLICKED ===
D/Dillon  : Starting new scan
D/Dillon  : Calling bleManager.startScan()
D/Dillon  : startScan() called with timeout: 10000ms
D/Dillon  : Bluetooth adapter is available and enabled
D/Dillon  : Connection state set to Scanning
D/Dillon  : BLE scanner obtained successfully
D/Dillon  : Starting BLE scan with 0 filters and LOW_LATENCY mode
D/Dillon  : BLE scan started successfully
D/Dillon  : Scan timeout scheduled for 10000ms
D/Dillon  : === onScanResult CALLED ===
D/Dillon  : Device found - Name: 'OBDLink CX', Address: AA:BB:CC:DD:EE:FF, RSSI: -65 dBm
D/Dillon  : Is known OBD device: true
D/Dillon  : Emitting device to scanResultsFlow: AA:BB:CC:DD:EE:FF
D/Dillon  : Device emitted successfully
D/Dillon  : Received device in flow: AA:BB:CC:DD:EE:FF (OBDLink CX)
D/Dillon  : Adding new device to list: AA:BB:CC:DD:EE:FF
```

### Common Issues

#### Issue 1: Bluetooth Disabled
```
E/Dillon  : Bluetooth is DISABLED - user needs to turn it on
```
**Solution:** Enable Bluetooth in Settings

#### Issue 2: Missing Permissions
```
E/Dillon  : SecurityException when starting scan - missing permissions?
```
**Solution:** Grant all permissions in Settings → Apps → Powerstroke Live

#### Issue 3: BLE Not Supported
```
E/Dillon  : BLE scanner is NULL - this device may not support BLE
```
**Solution:** Device doesn't support BLE, need different phone/emulator

#### Issue 4: Scan Fails
```
E/Dillon  : === BLE SCAN FAILED === Error code: 2
E/Dillon  : Error: App registration failed - check permissions
```
**Solution:** Check permissions and restart app

#### Issue 5: No Devices Found
```
D/Dillon  : BLE scan started successfully
D/Dillon  : Scan timeout scheduled for 10000ms
D/Dillon  : Scan timeout reached, stopping scan
```
(No "onScanResult" logs)

**Possible Causes:**
- No BLE devices nearby
- Location services disabled (required for BLE scanning)
- Device in airplane mode
- OBD device not powered on

#### Issue 6: Scan Never Starts
No logs appear at all when clicking scan button.

**Possible Causes:**
- BleManager is null (check for "BleManager is NULL!" log)
- UI not properly connected to BleManager
- onClick handler not wired correctly

## Additional Debugging

### Check Location Services
BLE scanning on Android requires location to be enabled:
```bash
adb shell settings get secure location_mode
```
Should return: `3` (location enabled)

If it returns `0`, location is disabled. Enable it:
- Settings → Location → ON

### Check Bluetooth Status
```bash
adb shell settings get global bluetooth_on
```
Should return: `1` (Bluetooth on)

### Check Granted Permissions
```bash
adb shell dumpsys package com.powerstrokelive.app | grep permission
```

Look for:
- `android.permission.BLUETOOTH_SCAN: granted=true`
- `android.permission.BLUETOOTH_CONNECT: granted=true`
- `android.permission.ACCESS_FINE_LOCATION: granted=true`

### Force Grant Permissions (for testing)
```bash
adb shell pm grant com.powerstrokelive.app android.permission.BLUETOOTH_SCAN
adb shell pm grant com.powerstrokelive.app android.permission.BLUETOOTH_CONNECT
adb shell pm grant com.powerstrokelive.app android.permission.ACCESS_FINE_LOCATION
```

## Real Device vs Emulator

### Emulator Limitations:
- Most emulators don't support BLE scanning
- Even with Bluetooth enabled, BLE scanner may be null
- Can't connect to real OBD devices

### Real Device Testing:
- BLE scanning should work on any Android 10+ device with BLE support
- Location must be enabled
- All permissions must be granted
- OBD device must be powered and in range

## Next Steps

1. Run the app with new logging
2. Run `adb logcat -s Dillon:V` in terminal
3. Tap scan button
4. Copy the entire logcat output
5. Share the output so we can see exactly what's happening

The logs will tell us:
- Is Bluetooth enabled?
- Is BLE scanner available?
- Are permissions granted?
- Is scan starting successfully?
- Are devices being found?
- Is the UI receiving the devices?
