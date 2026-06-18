# Testing Powerstroke Live in a Real Vehicle

## Prerequisites

1. **Vehicle with Android Auto**
   - 2016+ vehicle with built-in Android Auto
   - OR aftermarket head unit (Pioneer, Kenwood, Sony, etc.)
   - Make sure Android Auto works with other apps first

2. **Phone Setup**
   - Install both mobile and automotive modules
   - Enable Developer Mode in Android Auto app
   - Enable "Unknown sources" in AA Developer Settings

3. **Cable**
   - High-quality USB cable (poor cables cause connection issues)
   - Use the shortest cable possible
   - Avoid cheap/damaged cables

## Step-by-Step Testing

### 1. Install Apps on Phone

```bash
# Install mobile app (for BLE connection and config)
./gradlew :mobile:installDebug

# Install automotive app (for Android Auto display)
./gradlew :automotive:installDebug
```

### 2. Enable Android Auto Developer Mode

On your phone:
1. Open **Android Auto** app
2. Tap hamburger menu (≡) → **About**
3. Tap **"About Android Auto"** 10 times rapidly
4. Toast: "Developer mode enabled"
5. Go to **Settings** → **Developer settings**
6. Enable:
   - ✅ **Unknown sources** (allows unsigned apps)
   - ✅ **Developer mode**

### 3. Connect to OBD Device (Optional for Initial Test)

If you have an OBD-II BLE device:
1. Open **Powerstroke Live mobile app**
2. Tap **"Connect Device"**
3. Scan for your OBD device
4. Connect and verify sensor readings

If no OBD device:
- App will show `--` for all sensors
- You can still test the UI and navigation

### 4. Connect Phone to Vehicle

1. **Start your vehicle** (engine must be running)
2. **Plug USB cable** from phone to USB port
3. **Unlock your phone**
4. Android Auto should launch automatically
5. If prompted, grant permissions

### 5. Launch Powerstroke Live

On the vehicle's head unit:
1. Tap the **app launcher icon** (grid of dots)
2. Look for **"Powerstroke Live"** under IoT category
3. Tap to launch
4. You should see:
   - 5-tile sensor grid
   - "Connected" or "Disconnected" header
   - Current sensor values (or `--` if no OBD)

### 6. Test Navigation

1. **Tap a sensor tile** (e.g., Oil Temperature)
2. Should navigate to **sensor detail screen**
3. Shows current value, min/max, status
4. **Tap back** to return to dashboard

### 7. Test While Driving (Safety First!)

**IMPORTANT: Do not interact with the screen while driving!**

- Have a passenger test tap interactions
- Verify sensors update in real-time
- Check color coding (blue/amber/red)
- Verify regen indicator appears if active

## Common Issues & Solutions

### App Doesn't Appear in Android Auto

**Problem:** Powerstroke Live not in app launcher

**Solutions:**
1. Check "Unknown sources" is enabled in AA Developer Settings
2. Verify automotive app is installed: `adb shell pm list packages | grep powerstroke`
3. Disconnect and reconnect USB cable
4. Restart Android Auto app
5. Restart vehicle head unit

### Connection Drops

**Problem:** Android Auto disconnects randomly

**Solutions:**
1. Use a **better USB cable** (most common fix)
2. Try different USB port in vehicle
3. Disable battery optimization for Android Auto app
4. Keep phone screen unlocked during testing

### Sensors Show `--`

**Problem:** All sensors display `--` instead of values

**Explanation:** This is normal if:
- No OBD device connected
- OBD device not paired in mobile app
- Vehicle not a 2017-2022 Ford Powerstroke

**Solution:**
1. Open mobile app first
2. Connect to OBD device via BLE
3. Verify sensors show data in mobile app
4. Then connect to Android Auto

### App Crashes or Freezes

**Problem:** App crashes when launched in Android Auto

**Solutions:**
1. Check logcat for errors: `adb logcat | grep PowerstrokeLive`
2. Verify all dependencies are included
3. Test in DHU first to isolate issue
4. Check ProGuard rules aren't stripping needed classes

## Testing Checklist

- [ ] App appears in Android Auto launcher
- [ ] Dashboard displays 5 sensor tiles
- [ ] Connection status shows correctly
- [ ] Can tap tiles to view details
- [ ] Back navigation works
- [ ] Sensor values update in real-time (if OBD connected)
- [ ] Color coding works (blue/amber/red)
- [ ] Regen indicator appears when active
- [ ] No crashes or freezes
- [ ] Performance is smooth (no lag)

## Advanced: Testing Park/Drive Modes

Android Auto has different restrictions based on vehicle state:

**Park Mode:**
- More interactions allowed
- Can have text input (not applicable for this app)

**Drive Mode:**
- Limited interactions (read-only)
- Meets our IoT requirements

**To Test:**
1. Launch app while parked
2. Verify full functionality
3. Put vehicle in Drive
4. Verify app still displays (should be read-only already)

## Logging and Debugging

### View Logs While Connected to Vehicle

```bash
# Keep phone connected via USB to vehicle
# Also connect phone to computer via wireless ADB
# Or use a USB hub with two ports

# Enable wireless ADB first (phone must be on same WiFi as computer)
adb tcpip 5555
adb connect <phone-ip>:5555

# Then view logs
adb logcat | grep -i "powerstroke\|CarApp\|AndroidAuto"
```

### Common Log Tags to Watch

- `PowerstrokeCarAppService` - Service lifecycle
- `DashboardScreen` - Dashboard rendering
- `SensorDetailScreen` - Detail screen navigation
- `CarAppService` - Android Auto framework

## Performance Considerations

- **Update rate:** Sensor tiles should update every 500-750ms
- **No lag:** Tile taps should be instant
- **No ANR:** App should never show "App Not Responding"
- **Memory:** Monitor for memory leaks during long sessions

## Next Steps After Successful Test

1. **Take screenshots** for Play Store listing
2. **Note any bugs** or UX issues
3. **Test with real OBD device** for full validation
4. **Test different screen sizes** (different vehicles)
5. **Test extended sessions** (long drives)

## Safety Reminder

⚠️ **NEVER interact with Android Auto while driving!**
- Have a passenger operate the interface
- Or test while vehicle is parked
- Driver should only glance at sensor values
- This app is designed for monitoring, not interaction while driving
