# Troubleshooting BLE Connection Issues

## Common Issues & Solutions

### Issue 1: "Connect Device" Button Not Working

**Symptoms:**
- Button appears on dashboard
- Tapping it does nothing

**Possible Causes:**
1. Navigation not set up correctly
2. Permissions not granted

**Solution:**
Check logcat for errors:
```bash
adb logcat | grep -i "powerstroke\|ble\|bluetooth"
```

### Issue 2: Can't See the Device Picker Screen

**Symptoms:**
- Tapping "Connect Device" doesn't navigate

**Solution:**
1. Check permissions in AndroidManifest.xml
2. Grant permissions manually in Settings → Apps → Powerstroke Live → Permissions

**Required Permissions:**
- ✅ Bluetooth (Android 11 and below)
- ✅ Nearby devices (Android 12+)
- ✅ Location (required for BLE scanning)

### Issue 3: Scan Button Doesn't Find Devices

**Symptoms:**
- Device Picker screen opens
- Tap scan button
- Shows "Scanning..." but never finds devices

**Possible Causes:**
1. Bluetooth is off
2. Permissions not granted
3. Location services disabled
4. No OBD device nearby

**Solution:**
1. **Enable Bluetooth:**
   - Pull down notification shade
   - Turn on Bluetooth

2. **Enable Location:**
   - Required for BLE scanning on Android
   - Settings → Location → On

3. **Grant Permissions:**
   - Settings → Apps → Powerstroke Live → Permissions
   - Allow "Nearby devices"
   - Allow "Location" (While using the app)

4. **Check OBD Device:**
   - Is it plugged into vehicle?
   - Is vehicle ignition ON?
   - Is OBD device powered (LED should be on)?

### Issue 4: Devices Found But Connection Fails

**Symptoms:**
- Devices appear in list
- Tap device → shows "Connecting..."
- Returns to dashboard showing "Disconnected"

**Possible Causes:**
1. Wrong device selected (not an OBD device)
2. OBD device not paired
3. Device already connected to another app

**Solution:**
1. **Identify Your OBD Device:**
   - Look for devices with names like:
     - OBDLink CX
     - Veepeak
     - OBDLink MX+
   - Should show "Compatible OBD Device" label

2. **Forget Other Pairings:**
   - Settings → Bluetooth
   - Find your OBD device
   - Tap settings (gear icon) → Forget
   - Try connecting from app again

3. **Close Other OBD Apps:**
   - Torque
   - Car Scanner
   - Any other OBD apps
   - Make sure they're fully closed (not just backgrounded)

### Issue 5: Connection Drops Immediately

**Symptoms:**
- Connects successfully
- Shows "Connected" for a moment
- Immediately disconnects

**Possible Causes:**
1. GATT connection fails
2. Service discovery fails
3. OBD device not responding

**Solution:**
Check logs:
```bash
adb logcat -s PowerstrokeLive:V BleManagerAndroid:V
```

Look for:
- "GATT connection state changed"
- "Services discovered"
- "Characteristic found"

### Issue 6: Permissions Dialog Not Appearing

**Symptoms:**
- App opens
- Never asks for Bluetooth/Location permissions

**Solution:**
1. **Manually Grant Permissions:**
   - Settings → Apps → Powerstroke Live
   - Permissions
   - Allow all requested permissions

2. **Check Manifest:**
   - Make sure permissions are declared in AndroidManifest.xml
   - Should have:
     - BLUETOOTH_SCAN
     - BLUETOOTH_CONNECT
     - BLUETOOTH (for Android 11-)
     - BLUETOOTH_ADMIN (for Android 11-)
     - ACCESS_FINE_LOCATION
     - FOREGROUND_SERVICE
     - POST_NOTIFICATIONS

## Debugging Steps

### Step 1: Check Bluetooth is Working
```bash
# Check if Bluetooth is enabled
adb shell settings get global bluetooth_on
# Should return: 1
```

### Step 2: Check Permissions
```bash
# List granted permissions
adb shell dumpsys package com.powerstrokelive.app | grep permission
```

Should show:
- `android.permission.BLUETOOTH_SCAN: granted=true`
- `android.permission.BLUETOOTH_CONNECT: granted=true`
- `android.permission.ACCESS_FINE_LOCATION: granted=true`

### Step 3: Test BLE Scanning
```bash
# Watch for scan results in logcat
adb logcat -s ScanCallback:V BleManagerAndroid:V
```

Look for:
- "onScanResult" messages
- Device names and addresses

### Step 4: Test Connection
```bash
# Watch connection process
adb logcat -s BluetoothGatt:V BleManagerAndroid:V
```

Look for:
- "connect()"
- "onConnectionStateChange"
- "onServicesDiscovered"

## Known Issues

### Android 12+ Permission Changes
On Android 12 and higher, you need:
- **BLUETOOTH_SCAN** (instead of BLUETOOTH)
- **BLUETOOTH_CONNECT** (instead of BLUETOOTH_ADMIN)
- **Location permission** is still required for BLE scanning

### Some Devices Require Pairing
Some OBD adapters require traditional Bluetooth pairing before BLE connection:
1. Go to Settings → Bluetooth
2. Find your OBD device in "Available devices"
3. Tap to pair (may ask for PIN, try: 1234 or 0000)
4. Return to app and try connecting

### Location Services Must Be ON
Even though the app doesn't use GPS, Android requires Location to be enabled for BLE scanning. This is an Android system requirement, not an app bug.

## Quick Checklist

Before reporting an issue, verify:

- [ ] Bluetooth is ON
- [ ] Location is ON (required for BLE)
- [ ] All permissions granted
- [ ] OBD device is powered (plugged into vehicle with ignition ON)
- [ ] OBD device LED is blinking/on
- [ ] No other OBD apps are connected
- [ ] Vehicle is 2017-2022 Ford Powerstroke 6.7L (or compatible)

## Still Not Working?

If you've tried everything above:

1. **Collect logs:**
```bash
adb logcat -s PowerstrokeLive:V BleManagerAndroid:V > debug.log
```

2. **Try in a real vehicle:**
   - Some OBD devices only work when plugged into a running vehicle
   - Desktop testing may not work

3. **Test with another OBD app:**
   - Install Torque Lite
   - Try connecting to your OBD device
   - If Torque works, the device is good
   - If Torque fails, the device or vehicle may have issues

4. **Check OBD device compatibility:**
   - OBDLink CX (BLE) - ✅ Best compatibility
   - OBDLink MX+ (BLE) - ✅ Good
   - Veepeak BLE+ - ✅ Good
   - Generic ELM327 - ⚠️ Hit or miss
   - WiFi adapters - ❌ Not supported

## Getting More Help

If connection still fails:

1. Note the exact error message
2. Note your device model and Android version
3. Note your OBD adapter model
4. Note your vehicle year/make/model
5. Collect logcat output
6. Report the issue with all above information

---

**Most Common Fix:** Make sure Location is ON! This catches 80% of BLE scanning issues.
