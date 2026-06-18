# Complete PID Discovery Workflow

## Quick Answer: How to Get Real PIDs

**Shortest path (2-3 hours total):**

1. **Download FORScan** (free): https://forscan.org/
2. **Connect to your truck** with your OBD-II BLE adapter
3. **Find the PIDs** in FORScan's PID Configuration menu
4. **Update your app** with the real codes
5. **Test in vehicle** to verify

---

## What Happens When You Connect

### Current State (Before Real PIDs)
```
You connect phone → BLE OBD adapter → Truck OBD port
         ↓
App sends: "22 1234" (placeholder PID)
         ↓
Truck responds: "7F 22 12" (NOT SUPPORTED)
         ↓
App displays: "--" (no data)
```

### After You Find Real PIDs
```
You connect phone → BLE OBD adapter → Truck OBD port
         ↓
App sends: "22 11A1" (real Ford oil temp PID)
         ↓
Truck responds: "62 11 A1 8C" (data!)
         ↓
App decodes: 8C hex = 140 dec, 140-40 = 100°C
         ↓
App displays: "100°C" or "212°F"
```

---

## Step-by-Step: Your Complete Workflow

### Phase 1: Find PIDs (Using FORScan)

**Time:** 1-2 hours
**What you need:** Laptop, OBD adapter, your truck

1. **Install FORScan**
   - Download from https://forscan.org/
   - Windows version is easiest
   - macOS works via Wine/CrossOver

2. **Connect Hardware**
   ```
   Truck OBD port → OBD adapter (BLE/WiFi) → Laptop
   ```
   - Turn truck ignition to ON (engine can be off)
   - Your OBDLink CX/MX+ or Veepeak should work

3. **Open FORScan and Connect**
   - Select your adapter (Bluetooth/WiFi)
   - Click "Connect"
   - Wait for handshake

4. **Navigate to PID Configuration**
   - Menu → Service → PID Configuration
   - Or: Settings → PIDs

5. **Search for These Parameters**
   Look for:
   - "Engine Oil Temperature" or "EOT"
   - "Transmission Fluid Temperature" or "TFT"
   - "EGR Inlet Temperature" or "EGR Temp"

6. **Record the Information**
   For each parameter, note:
   ```
   Parameter Name: Engine Oil Temperature
   PID Code: 11A1 (or whatever it shows)
   Mode: 22
   Formula: A - 40
   Units: °C
   ```

7. **Test the PIDs**
   - Use FORScan's Monitor/Dashboard
   - Add each PID to the monitor
   - Start the engine
   - Verify values are reasonable:
     * Oil temp: Should start cold (~20°C) and warm up to 80-100°C
     * Trans temp: Similar to oil temp
     * EGR: Varies widely, 200-600°C when active

---

### Phase 2: Update Your App

**Time:** 10-30 minutes
**What you need:** The PID codes from Phase 1

#### Edit File: `shared/src/main/java/com/powerstrokelive/app/shared/model/SensorId.kt`

**Before:**
```kotlin
OIL_TEMP(
    displayName = "Oil Temp",
    mode = PidMode.MODE_22,
    pidCode = "1234" // ← PLACEHOLDER
),
```

**After:**
```kotlin
OIL_TEMP(
    displayName = "Oil Temp",
    mode = PidMode.MODE_22,
    pidCode = "11A1" // ← REAL PID from FORScan
),
```

Repeat for all 3 Mode 22 sensors:
- OIL_TEMP
- EGR_INLET_TEMP
- TRANS_TEMP

#### If Decoding Formula is Different

Check the formula FORScan showed. If it's NOT one of these:
- `A - 40` (single byte)
- `(A*256 + B) / 10 - 40` (two bytes)

Then edit: `shared/src/main/java/com/powerstrokelive/app/shared/pid/PidDecoder.kt`

Update the `decodeMode22Temp()` function with your specific formula.

---

### Phase 3: Test in Your App

**Time:** 30 minutes - 1 hour
**What you need:** Phone, OBD adapter, truck

1. **Rebuild the App**
   ```bash
   ./gradlew :mobile:assembleDebug
   ./gradlew :mobile:installDebug
   ```

2. **Connect to Truck**
   - Start your truck (or ignition ON)
   - Open Powerstroke Live app
   - Tap "Connect Device"
   - Select your OBD adapter
   - Wait for connection

3. **Check Dashboard**
   You should now see:
   - ✅ Oil Temp: Real value (e.g., "95°C")
   - ✅ Coolant Temp: Real value (e.g., "88°C")
   - ✅ EGR Inlet Temp: Real value (e.g., "450°C")
   - ✅ Trans Temp: Real value (e.g., "82°C")
   - ✅ Boost: Real value (e.g., "15 PSI")

4. **Verify Values Make Sense**
   - Cold engine: Oil/coolant/trans should be 20-40°C
   - Warm engine: Oil/coolant/trans should be 80-100°C
   - EGR can be 0°C (inactive) or 200-700°C (active)
   - Boost should be 0 PSI at idle, increase with throttle

5. **Cross-Check with FORScan**
   - Run FORScan and your app simultaneously
   - Compare values - should match within 1-2°C/PSI

---

## Alternative: If You Don't Have FORScan

### Use the Community (Fastest)

Search these forums for "6.7 powerstroke PIDs":
- https://www.ford-trucks.com/forums/
- https://www.dieseltruckresource.com/
- https://forscan.org/forum/

Someone has likely already found and posted these PIDs.

### Use Torque Pro ($4.95)

1. Install Torque Pro on Android
2. Download "Ford 6.7 Powerstroke" PID pack
3. View the PID details in Settings → Manage Extra PIDs
4. Note the codes and update your app

### Use the Debug Screen I Created

I created a `PidTestScreen.kt` for you to test PIDs directly in your app:

1. Add it to your navigation
2. Enter test PID codes
3. Send requests to your truck
4. See responses in real-time
5. Try different decoding formulas

(Would need to wire this up to your navigation if you want to use it)

---

## Expected PIDs (Community Knowledge)

⚠️ **These are ESTIMATES** based on other Ford 6.7L owners. VERIFY before using!

| Sensor | Likely PID | Confidence |
|--------|------------|-----------|
| Engine Oil Temp | `11A1` or `1234` | Medium |
| Trans Fluid Temp | `xxxx` | Low - needs research |
| EGR Inlet Temp | `xxxx` | Low - needs research |

I **strongly recommend** using FORScan to get the exact PIDs for your specific truck year.

---

## Troubleshooting

### "FORScan won't connect to my adapter"

**Solution:**
- Make sure adapter supports your truck (2017-2022 should work)
- Try WiFi adapter instead of BLE
- Update FORScan to latest version
- Check OBD port isn't damaged

### "PID shows in FORScan but not in my app"

**Possible causes:**
1. Wrong PID code format (check hex formatting)
2. Wrong decoding formula
3. BLE communication issue

**Debug steps:**
- Add logging to see raw OBD responses
- Compare raw response between FORScan and your app
- Verify PID request format (should be "22XXXX\r" via ELM327)

### "Values are way off (like 3000°C)"

**Cause:** Wrong decoding formula

**Solution:**
- Check what formula FORScan uses for that PID
- Update `PidDecoder.kt` with correct formula
- Common mistake: Using single-byte formula for two-byte PID

---

## Summary: What You'll Do

1. ✅ Download FORScan (10 mins)
2. ✅ Connect to truck (5 mins)
3. ✅ Find 3 Mode 22 PIDs (30-60 mins)
4. ✅ Update `SensorId.kt` (5 mins)
5. ✅ Rebuild and install app (5 mins)
6. ✅ Test in truck (15-30 mins)

**Total time: 2-3 hours**

Then you'll have a fully functional app with real-time sensor data from your Powerstroke!

---

## Next Steps After PIDs Work

Once you have real data flowing:

1. **Test Android Auto** - See your sensors on the truck's head unit
2. **Test alert thresholds** - Verify warning colors appear correctly
3. **Test regen detection** - Drive until DPF regen activates
4. **Capture screenshots** - For Play Store listing
5. **Create app icon** - Last item before release
6. **Beta test** - Share with other Powerstroke owners

Need help with any of these steps? Let me know!
