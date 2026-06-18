# Finding Real Ford Powerstroke 6.7L PIDs

## The Problem

Your app currently has **placeholder PID codes** for Mode 22 (manufacturer-specific) sensors:

| Sensor | Current PID | Status |
|--------|-------------|--------|
| Oil Temp | `1234` | ❌ Placeholder |
| EGR Inlet Temp | `5678` | ❌ Placeholder |
| Trans Temp | `9ABC` | ❌ Placeholder |
| Coolant Temp | `05` | ✅ Standard (works) |
| Boost | `0B` | ✅ Standard (works) |

## The Solution: How to Find Real PIDs

### Method 1: Use FORScan (Recommended - Easiest)

**FORScan** is a diagnostic app specifically for Ford vehicles that can show you all available PIDs.

#### Step 1: Get FORScan
- Download: https://forscan.org/
- Available for Windows, macOS (via Wine), Android
- Free for basic use (extended license ~$20)

#### Step 2: Get OBD Adapter
You likely already have one for your Powerstroke Live app:
- OBDLink CX (BLE)
- OBDLink MX+ (BLE + WiFi)
- Veepeak BLE+

#### Step 3: Connect to Your Truck
1. Plug OBD adapter into your truck's OBD-II port (under dash, driver's side)
2. Turn ignition to ON (engine doesn't need to run)
3. Open FORScan on laptop/phone
4. Connect to your OBD adapter

#### Step 4: Find PIDs
In FORScan:
1. Go to **"Service"** → **"PID Configuration"**
2. Look for these parameters:
   - **Engine Oil Temperature** (EOT)
   - **Transmission Fluid Temperature** (TFT)
   - **EGR Temperature**
3. Note the **PID code** (will be in format like `22XXXX`)
4. Note the **formula** for decoding

#### Example FORScan Output:
```
Parameter: Engine Oil Temperature
PID: 221234
Formula: (A*256+B)/10-40
Units: °C
```

#### Step 5: Test PIDs
In FORScan, use the **"Monitor"** tab to verify:
- PID responds with data
- Values are reasonable (e.g., oil temp 80-120°C is normal)
- Values change when conditions change

---

### Method 2: Use Torque Pro with Extended PIDs

**Torque Pro** is an Android app with Ford-specific PID packs available.

#### Step 1: Get Torque Pro
- Cost: $4.95 on Google Play
- Very reliable for reading PIDs

#### Step 2: Download Ford PID Pack
1. In Torque, go to **Settings** → **Manage extra PIDs**
2. Search for "Ford Powerstroke 6.7"
3. Download the PID pack
4. Or manually import PIDs from forums

#### Step 3: Monitor Values
1. Connect to your truck via BLE OBD adapter
2. Go to **Realtime Information**
3. Add the sensors you need
4. Note the PID codes shown

#### Step 4: Export PID List
In Torque:
1. Settings → Manage extra PIDs
2. Select a PID → View details
3. Note the Mode and PID code

---

### Method 3: Reverse Engineering (Advanced)

If you can't use FORScan or Torque, you can sniff the OBD traffic:

#### Tools Needed:
- OBD adapter with logging capability
- Wireshark or serial monitor
- Factory diagnostic tool or dealer scan tool

#### Process:
1. Connect both your OBD adapter AND the factory tool
2. Use a Y-cable or OBD splitter
3. Monitor the CAN bus traffic
4. When the factory tool reads oil temp, capture the PID request
5. Decode the request to find the PID code

**Warning:** This is time-consuming and requires technical knowledge of CAN bus protocols.

---

### Method 4: Online Forums and Databases

The Ford/diesel community has likely documented these PIDs already.

#### Resources:
1. **Ford Truck Enthusiasts Forum**
   - https://www.ford-trucks.com/forums/
   - Search: "6.7 powerstroke PIDs"
   - Search: "FORScan 6.7 custom PIDs"

2. **PowerstrokeHelp.com**
   - Active community of 6.7L owners
   - Many use custom gauges and know PIDs

3. **FORScan Forum**
   - https://forscan.org/forum/
   - Ford-specific PID discussions
   - Users share PID databases

4. **Diesel Truck Resource**
   - https://www.dieseltruckresource.com/
   - Technical discussions on Ford PIDs

#### What to Search For:
- "6.7 powerstroke Mode 22 PIDs"
- "Ford 6.7 oil temperature PID"
- "FORScan custom PIDs 6.7"
- "OBD2 PIDs 2017-2022 F-250/F-350"

---

## Step-by-Step: Testing PIDs with Your OBD Adapter

Once you have potential PID codes, test them before updating your app:

### Option 1: Test with OBD Terminal App

1. **Install a terminal app** on Android:
   - "OBD Terminal" (free)
   - "Car Scanner ELM OBD2" (free)

2. **Connect to your truck** via BLE

3. **Send manual PID requests**:
   ```
   Mode 22 format: 22XXXX

   Example: 221234

   Response format: 62 12 34 AA BB
   Where AA BB are data bytes
   ```

4. **Verify reasonable values**:
   - Oil temp should be 60-120°C (140-250°F)
   - Trans temp should be 60-100°C (140-212°F)
   - EGR temp varies widely (200-700°C possible)

### Option 2: Test with Your App (Debug Mode)

I can create a debug screen that lets you test PIDs directly:

1. Enter a PID code manually
2. Send the request
3. See the raw response
4. See the decoded value
5. Save working PIDs

Would you like me to create this debug screen?

---

## Updating Your App with Real PIDs

Once you find the correct PIDs, here's how to update the app:

### File to Edit: `shared/src/main/java/com/powerstrokelive/app/shared/model/SensorId.kt`

```kotlin
OIL_TEMP(
    displayName = "Oil Temp",
    mode = PidMode.MODE_22,
    pidCode = "1234" // ← Replace with real PID (e.g., "11A1")
),
```

### If Decoding Formula is Different:

Edit: `shared/src/main/java/com/powerstrokelive/app/shared/pid/PidDecoder.kt`

The `decodeMode22Temp()` function currently tries two common formulas:
1. Two-byte: `(A * 256 + B) / 10 - 40`
2. One-byte: `A - 40`

If your PID uses a different formula, update this function.

**Common Ford Mode 22 formulas:**
- Temperature: `A - 40` (single byte, °C)
- Temperature: `(A * 256 + B) / 10 - 40` (two bytes, °C)
- Temperature: `A * 0.75 - 40` (some sensors)
- Pressure: `A * 10` (kPa)
- Percent: `A * 100 / 255` (0-100%)

---

## Expected PIDs for 2017-2022 Ford 6.7L Powerstroke

Based on community knowledge, here are **likely** PID codes (verify before using):

| Parameter | Likely PID | Formula | Source |
|-----------|------------|---------|--------|
| Engine Oil Temp | `221234` or `2211A1` | `A - 40` | Community reports |
| Trans Fluid Temp | `22xxxx` | `(A*256+B)/10-40` | Needs verification |
| EGR Inlet Temp | `22xxxx` | `(A*256+B)/10-40` | Needs verification |

⚠️ **These are estimates!** You MUST verify with FORScan or testing.

---

## Testing Workflow: Once You Connect to Your Truck

Here's the complete workflow once you have your OBD adapter:

### Week 1: Find PIDs (2-4 hours)
1. Install FORScan on laptop
2. Connect to truck via OBD adapter
3. Navigate to PID configuration
4. Find and document all 3 Mode 22 PIDs
5. Note formulas and units

### Week 2: Test PIDs (1-2 hours)
1. Use FORScan Monitor to verify PIDs respond
2. Start engine and verify values change
3. Compare to factory gauge (if available)
4. Document working PIDs and formulas

### Week 3: Update App (30 mins)
1. Edit `SensorId.kt` with real PID codes
2. Update `PidDecoder.kt` if formulas differ
3. Rebuild app
4. Test in vehicle

### Week 4: Validate (1-2 hours)
1. Install app on phone
2. Connect to truck via BLE
3. Verify all sensors show realistic values
4. Compare to FORScan values
5. Test while driving (passenger operates!)

---

## Quick Reference: OBD-II PID Format

### Mode 01 (Standard PIDs)
```
Request:  01 05
Response: 41 05 5A
          ↑  ↑  ↑
          |  |  Data byte (A)
          |  PID echo
          Mode + 40
```

### Mode 22 (Ford Manufacturer PIDs)
```
Request:  22 12 34
Response: 62 12 34 5A 6B
          ↑  ↑  ↑  ↑  ↑
          |  |  |  |  Data byte B
          |  |  |  Data byte A
          |  PID echo
          Mode + 40
```

---

## What Happens After You Update PIDs?

Once you have real PIDs in your app:

1. **Connect to OBD** - App scans for BLE OBD devices
2. **Start polling** - App requests each PID every ~125ms (8 requests/sec)
3. **Decode responses** - Raw bytes decoded using formulas
4. **Display values** - UI shows real-time sensor data
5. **Update statistics** - Min/max/average tracked per session

---

## Need Help Finding PIDs?

If you get stuck, I can help you:

1. **Create a PID testing screen** in the app
2. **Parse FORScan export files**
3. **Write a Python script** to brute-force test PIDs
4. **Add logging** to capture raw OBD responses

Just let me know what you need!

---

## Summary: Recommended Path

**Easiest and fastest:**
1. Download FORScan (free)
2. Connect to your truck
3. Find the 3 Mode 22 PIDs you need
4. Update `SensorId.kt` with real codes
5. Test in vehicle

**Total time:** 2-3 hours including testing

Would you like me to create a PID testing/debugging screen to help with this process?
