 📱 Dashboard Configuration & Android Auto Sync
## Powerstroke Live — UI & Data Architecture

---

## ✅ Overview

The phone app acts as the **single source of truth** for:
- Dashboard layout
- Selected sensors
- Tile order
- Alert thresholds
- Units

Android Auto **only renders** what the phone app configures.

This design:
- Matches Android Auto requirements
- Keeps AA read-only
- Prevents distractions
- Allows real-time layout updates

---

## 🏗️ Architecture Overview

### High-Level Flow

---

## 🔑 Core Design Principle

> **The phone controls configuration.  
Android Auto only displays data.**

This avoids:
- AA UI complexity
- Disallowed interactions
- Review rejection

---

## 📦 Configuration Storage

### Recommended: Proto DataStore

Why:
- Type-safe
- Observable via Flow
- Easy migrations
- Lightweight
- Perfect for UI config

---

## 📊 Stored Configuration Model

### DashboardConfig
```kotlin
data class DashboardConfig(
    val selectedSensors: List<SensorId>,
    val sensorOrder: List<SensorId>,
    val unitSystem: UnitSystem,
    val layoutPreset: LayoutPreset,
    val lastUpdated: Long
)

enum class SensorId {
    OIL_TEMP,
    COOLANT_TEMP,
    EGR_INLET_TEMP,
    TRANS_TEMP,
    BOOST,
// we will add more later 
}