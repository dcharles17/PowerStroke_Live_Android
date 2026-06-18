# Extracted Ford 6.7L Powerstroke PIDs

## Critical PIDs Found in Your CSV

Based on the Torque Pro CSV file, here are the **exact PIDs** you need for your app:

### 1. Engine Oil Temperature (EOT)
```
Name: Engine Oil Temperature Sensor 6.7L
PID: 22F45C
Mode: 22
Formula: A - 40
Units: °C
Range: 0-400°C
```

### 2. Transmission Fluid Temperature (TFT)
```
Name: Transmission Fluid Temperature Sensor 6.7L
PID: 221E1C
Mode: 22
Formula: ((SIGNED(A)*256)+B)*(5/80)
Units: °C
Range: 0-400°C
```

### 3. EGR Inlet Temperature Options

You have multiple EGT (Exhaust Gas Temperature) sensors:

**Option A - Post Turbo EGT11 (Best for monitoring)**
```
Name: Exhaust Gas Temperature Sensor Post Turbo EGT11 6.7L
PID: 22F478
Mode: 22
Formula: (((B*256)+C)*0.18)-40.0
Units: °F (need to convert to °C)
Range: 0-100°F (but actually goes much higher)
Data bytes: B and C (multi-byte response)
```

**Option B - Intake Air Temperature 1 (Alternative)**
```
Name: Intake Air Temperature 1 6.7L
PID: 22F468
Mode: 22
Formula: B - 40
Units: °C
Range: 0-100°C
Data byte: B (second byte)
```

### 4. Coolant Temperature (Already Correct!)
```
Name: Engine Coolant Temperature ECT 1 6.7L
PID: 105 (Mode 01, PID 05)
Mode: 01
Formula: A - 40
Units: °C
Your current code: ✅ Correct!
```

### 5. Boost Pressure
```
Name: Boost 6.7L
PID: 187 (Mode 01, PID 87)
Mode: 01
Formula: ((((B*256)+C)*0.00393)+2.25)-Baro()
Units: PSI
Note: Complex formula, needs baro correction
```

---

## Recommended Configuration

Here's what I recommend for your app:

| Sensor | PID Code | Mode | Formula | Notes |
|--------|----------|------|---------|-------|
| **Oil Temp** | `F45C` | 22 | `A - 40` | Simple, single byte |
| **Trans Temp** | `1E1C` | 22 | `((SIGNED(A)*256)+B)*(5/80)` | Two bytes, signed |
| **EGR/Intake Temp** | `F468` | 22 | `B - 40` | Use byte B, not A |
| **Coolant** | `05` | 01 | `A - 40` | Already correct ✅ |
| **Boost** | `0B` | 01 | `A` (simplified) | Or use PID 87 for more accuracy |

---

## Code Changes Needed

### File 1: Update PID Codes in SensorId.kt

```kotlin
OIL_TEMP(
    displayName = "Oil Temp",
    mode = PidMode.MODE_22,
    pidCode = "F45C"  // ← REAL FORD PID
),

TRANS_TEMP(
    displayName = "Trans Temp",
    mode = PidMode.MODE_22,
    pidCode = "1E1C"  // ← REAL FORD PID
),

EGR_INLET_TEMP(
    displayName = "EGR Inlet Temp",
    mode = PidMode.MODE_22,
    pidCode = "F468"  // ← Using IAT1 as closest match
),
```

### File 2: Update Decoding in PidDecoder.kt

The **Trans Temp** formula is complex and different from the others. You'll need a custom decoder:

```kotlin
private fun decodeTransTemp(response: PidResponse): Double? {
    if (response.data.size < 2) return null

    // Formula from CSV: ((SIGNED(A)*256)+B)*(5/80)
    val a = response.data[0].toByte().toInt()  // Signed byte
    val b = response.data[1].toInt() and 0xFF  // Unsigned byte

    return ((a * 256) + b) * (5.0 / 80.0)
}
```

And for **EGR/IAT** which uses byte B instead of A:

```kotlin
private fun decodeIAT(response: PidResponse): Double? {
    if (response.data.size < 2) return null

    // Formula: B - 40 (use second byte)
    val b = response.data[1].toInt() and 0xFF
    return (b - 40).toDouble()
}
```

---

## Additional Sensors You Could Add Later

Your CSV has tons of useful data! Here are some you might want to add in the future:

### DPF/Regen Related
- **DPF Soot Level %** (PID `22042C`) - Shows when regen is needed
- **DPF Regen Status** (PID `22F48B`) - Active regen indicator
- **Distance Since Last Regen** (PID `220434`) - Miles since regen

### Fuel System
- **Fuel Rail Pressure** (PID `22F46D`) - High pressure fuel
- **Low Side Fuel Pressure** (PID `22064E`) - Low pressure fuel

### Exhaust Temps
- **EGT Post Turbo** (PID `22F478` bytes B,C) - Very useful!
- **EGT Pre DPF** (PID `22F478` bytes F,G)
- **EGT Post DPF** (PID `22F478` bytes H,I)

### Other
- **Ambient Air Temp** (PID `22F446`)
- **DEF Level** (PID `220487`)
- **Oil Life %** (PID `22054B`)

---

## Next Steps

1. **Update SensorId.kt** with the 3 new PIDs
2. **Update PidDecoder.kt** with custom decoders for Trans Temp and IAT
3. **Test with your truck** to verify values
4. **Optionally add more sensors** from the CSV later

Want me to make these code changes for you now?
