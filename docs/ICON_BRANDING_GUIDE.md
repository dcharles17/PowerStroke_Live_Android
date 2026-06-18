# App Icon & Branding Guide

## 📱 Icon Requirements for Powerstroke Live

This guide outlines all required icon assets for the Powerstroke Live app, including phone app icons, Android Auto icons, and notification icons.

## Icon Design Concepts

### Brand Identity

**App Name:** Powerstroke Live
**Target Audience:** Ford Powerstroke 6.7L diesel truck owners (2017-2022)
**Brand Colors:**
- Primary: Deep Blue (#1565C0) - Trust, reliability, diesel performance
- Accent: Orange/Amber (#FF9800) - Warning alerts, automotive industry
- Background: Dark Gray/Charcoal (#212121) - Masculine, automotive aesthetic

### Design Elements to Consider

1. **Diesel Engine Theme**
   - Piston silhouette
   - Turbocharger outline
   - Gauge/dial imagery
   - Engine block profile

2. **Data/Monitoring Theme**
   - Graph lines
   - Digital readout
   - Dashboard gauge cluster
   - Temperature/pressure indicators

3. **Ford Powerstroke Connection**
   - Subtle Ford blue
   - Industrial/rugged aesthetic
   - Professional monitoring tool look

### Recommended Icon Concept

**Simple & Recognizable:**
- Central element: Stylized gauge/dial
- Background: Gradient from blue to charcoal
- Accent: Orange needle at warning position
- Text: "PS" monogram or full "Powerstroke" if legible

## Required Icon Sizes

### 1. Mobile App Icons (Launcher Icons)

All icons must be provided in both **PNG** and **XML (vector)** formats when possible.

#### Android Adaptive Icons (Recommended)

**Location:** `mobile/src/main/res/`

```
mipmap-mdpi/
  ├── ic_launcher.png (48x48)
  └── ic_launcher_round.png (48x48)

mipmap-hdpi/
  ├── ic_launcher.png (72x72)
  └── ic_launcher_round.png (72x72)

mipmap-xhdpi/
  ├── ic_launcher.png (96x96)
  └── ic_launcher_round.png (96x96)

mipmap-xxhdpi/
  ├── ic_launcher.png (144x144)
  └── ic_launcher_round.png (144x144)

mipmap-xxxhdpi/
  ├── ic_launcher.png (192x192)
  └── ic_launcher_round.png (192x192)
```

#### Adaptive Icon Layers (Android 8.0+)

**Location:** `mobile/src/main/res/`

```
mipmap-anydpi-v26/
  ├── ic_launcher.xml
  └── ic_launcher_round.xml

drawable/
  ├── ic_launcher_background.xml (or .png)
  └── ic_launcher_foreground.xml (or .png)
```

**Example ic_launcher.xml:**
```xml
<?xml version="1.0" encoding="utf-8"?>
<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">
    <background android:drawable="@drawable/ic_launcher_background"/>
    <foreground android:drawable="@drawable/ic_launcher_foreground"/>
</adaptive-icon>
```

### 2. Android Auto App Icon

**Location:** `automotive/src/main/res/`

Android Auto requires a **high contrast, simple icon** that's easily recognizable on car displays.

**Requirements:**
- Simple, bold design
- High contrast (white on dark or dark on light)
- No fine details (viewed at distance while driving)
- Square aspect ratio
- Clear at small sizes (48dp minimum)

```
mipmap-mdpi/
  └── ic_launcher.png (48x48)

mipmap-hdpi/
  └── ic_launcher.png (72x72)

mipmap-xhdpi/
  └── ic_launcher.png (96x96)

mipmap-xxhdpi/
  └── ic_launcher.png (144x144)

mipmap-xxxhdpi/
  └── ic_launcher.png (192x192)
```

**Android Auto Design Guidelines:**
- ✅ Monochromatic or two-tone
- ✅ Thick lines (minimum 2dp stroke)
- ✅ Clear silhouette
- ❌ No gradients
- ❌ No small text
- ❌ No complex details

### 3. Notification Icon

**Location:** `mobile/src/main/res/drawable/`

Used for the foreground service persistent notification.

**File:** `ic_notification.xml`

**Requirements:**
- White silhouette on transparent background
- Simple, recognizable shape
- 24x24dp target size
- Vector drawable (XML)

**Example:**
```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
    <path
        android:fillColor="@android:color/white"
        android:pathData="M12,2C6.48,2 2,6.48 2,12s4.48,10 10,10 10,-4.48 10,-10S17.52,2 12,2zM13,17h-2v-2h2v2zM13,13h-2L11,7h2v6z"/>
</vector>
```

### 4. Feature Graphic (Play Store)

**Size:** 1024 x 500 pixels
**Format:** PNG or JPEG
**Max File Size:** 1MB

**Usage:** Featured placement on Google Play Store

**Design Tips:**
- Showcase app screenshot with dashboard
- Include app name and tagline
- Show Android Auto compatibility
- Use brand colors
- Clear, professional typography

### 5. Screenshots (Play Store)

**Phone Screenshots:**
- Minimum: 2 screenshots
- Recommended: 4-8 screenshots
- Size: 16:9 aspect ratio (e.g., 1080x1920)
- Format: PNG or JPEG

**Tablet Screenshots (Optional):**
- Size: 1200x1920 or similar
- Showcase tablet-optimized layout

**Android Auto Screenshots:**
- Minimum: 2 screenshots
- Size: 1024x500 (landscape)
- Show: Dashboard view, sensor detail view
- Capture from DHU (Desktop Head Unit) or real vehicle

**Screenshot Sequence:**
1. Dashboard with all sensors displaying
2. Sensor detail screen with statistics
3. Settings screen showing features
4. Device picker with BLE scanning
5. Android Auto dashboard view
6. Android Auto sensor detail view

## Icon Generation Tools

### 1. Android Studio Image Asset Studio

**Path:** Right-click `res` → New → Image Asset

**Advantages:**
- Automatically generates all density sizes
- Creates adaptive icon layers
- Preview on different devices
- Built into Android Studio

**Process:**
1. Open Image Asset Studio
2. Select "Launcher Icons (Adaptive and Legacy)"
3. Choose foreground layer (icon graphic)
4. Choose background layer (solid color or image)
5. Preview and generate

### 2. Online Icon Generators

**App Icon Generator:**
- https://appicon.co/ - Generate all sizes from one image
- https://easyappicon.com/ - Android + iOS icons
- https://makeappicon.com/ - Batch resize

**Android Adaptive Icon:**
- https://adptive.github.io/adaptive-icon/ - Preview adaptive icon
- https://adapticon.tooo.io/ - Generate adaptive layers

### 3. Design Tools

**Figma/Sketch:**
- Design at 1024x1024 (largest size)
- Export at all required densities
- Use plugins for Android icon export

**Adobe Illustrator:**
- Create vector artwork
- Export as PNG at different sizes
- Or export as XML vector drawable

## Current Icon Status

### Mobile Module

**Current Files:**
```
mobile/src/main/res/
├── mipmap-mdpi/ic_launcher.png          ⚠️ Default Android icon
├── mipmap-hdpi/ic_launcher.png          ⚠️ Default Android icon
├── mipmap-xhdpi/ic_launcher.png         ⚠️ Default Android icon
├── mipmap-xxhdpi/ic_launcher.png        ⚠️ Default Android icon
├── mipmap-xxxhdpi/ic_launcher.png       ⚠️ Default Android icon
└── mipmap-anydpi-v26/ic_launcher.xml    ⚠️ Default adaptive icon
```

**Status:** ⚠️ Using default Android robot icon - **MUST REPLACE BEFORE RELEASE**

### Automotive Module

**Current Files:**
```
automotive/src/main/res/
├── mipmap-mdpi/ic_launcher.png          ⚠️ Default Android icon
├── mipmap-hdpi/ic_launcher.png          ⚠️ Default Android icon
└── ...                                   ⚠️ Default Android icon
```

**Status:** ⚠️ Using default Android robot icon - **MUST REPLACE BEFORE ANDROID AUTO SUBMISSION**

## Implementation Checklist

### Pre-Design
- [ ] Define brand colors (blue, orange, charcoal)
- [ ] Choose icon concept (gauge, engine, monitoring)
- [ ] Sketch initial concepts
- [ ] Get feedback on design direction

### Icon Creation
- [ ] Design 1024x1024 master icon (PNG or AI/Figma)
- [ ] Create adaptive icon foreground layer
- [ ] Create adaptive icon background layer
- [ ] Design Android Auto high-contrast variant
- [ ] Create notification icon (white silhouette)

### Mobile App Icons
- [ ] Generate mipmap-mdpi through xxxhdpi (5 densities)
- [ ] Create round launcher icon variants
- [ ] Set up adaptive icon XML files
- [ ] Update AndroidManifest.xml icon reference
- [ ] Test on different Android versions (8.0+, pre-8.0)
- [ ] Test on different launcher apps (Pixel, Samsung, etc.)

### Android Auto Icons
- [ ] Generate automotive module icons (all densities)
- [ ] Verify high contrast and visibility
- [ ] Test in Desktop Head Unit (DHU) emulator
- [ ] Test in real vehicle Android Auto display

### Play Store Assets
- [ ] Create feature graphic (1024x500)
- [ ] Capture phone screenshots (4-8 images)
- [ ] Capture Android Auto screenshots (2+ images)
- [ ] Write screenshot captions
- [ ] Create promo video (optional)

### Testing
- [ ] Install on physical device
- [ ] Check icon in launcher
- [ ] Verify notification icon in status bar
- [ ] Test adaptive icon on Android 8.0+
- [ ] Verify round icon on supported launchers
- [ ] Check Android Auto icon in car display

## Quick Start: Temporary Icon

### Option 1: Text-Based Icon (Fastest)

Create a simple icon with "PS" monogram:

**ic_launcher_foreground.xml:**
```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <group
        android:scaleX="0.5"
        android:scaleY="0.5"
        android:translateX="27"
        android:translateY="27">
        <path
            android:fillColor="#1565C0"
            android:pathData="M0,0h54v54h-54z"/>
        <text
            android:text="PS"
            android:textSize="32"
            android:fontFamily="sans-serif-black"
            android:textColor="#FFFFFF"
            android:x="27"
            android:y="38"
            android:textAnchor="middle"/>
    </group>
</vector>
```

**ic_launcher_background.xml:**
```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="108dp"
    android:height="108dp"
    android:viewportWidth="108"
    android:viewportHeight="108">
    <path
        android:fillColor="#212121"
        android:pathData="M0,0h108v108h-108z"/>
</vector>
```

### Option 2: Use App Icon Generator

1. Visit https://appicon.co/
2. Upload a simple graphic (gauge, engine symbol, or "PS" text)
3. Download Android icon pack
4. Copy files to `mobile/src/main/res/` and `automotive/src/main/res/`
5. Update AndroidManifest.xml if needed

## Brand Guidelines

### Color Palette

```kotlin
// Primary Color
val PrimaryBlue = Color(0xFF1565C0)      // Deep blue
val PrimaryBlueDark = Color(0xFF0D47A1)  // Darker blue

// Accent Color
val AccentOrange = Color(0xFFFF9800)     // Warning/alert orange
val AccentOrangeDark = Color(0xFFF57C00) // Darker orange

// Background
val BackgroundDark = Color(0xFF212121)   // Charcoal
val BackgroundLight = Color(0xFF424242)  // Light gray

// Status Colors
val StatusNormal = Color(0xFF1565C0)     // Blue
val StatusWarning = Color(0xFFFF9800)    // Orange
val StatusCritical = Color(0xFFF44336)   // Red
```

### Typography

**App Name:** "Powerstroke Live"
**Tagline:** "Real-time diesel monitoring for Ford Powerstroke 6.7L"
**Font Family:** Roboto (Android system font)
- Headings: Roboto Bold
- Body: Roboto Regular
- Monospace: Roboto Mono (for sensor values)

## Legal Considerations

### Trademark Notice

⚠️ **Important:**
- "Powerstroke" is a registered trademark of Ford Motor Company
- App is for Ford vehicle owners (informational/monitoring use)
- Icon should NOT use Ford logo or official branding
- Avoid implying official Ford endorsement
- Clear in app description: "For Ford Powerstroke vehicles" (descriptive use)

### Copyright

- Icon must be original work or properly licensed
- Don't copy existing automotive app icons
- If using stock graphics, verify commercial license

## Resources

### Icon Design Inspiration

- **Torque Pro** - Automotive OBD app
- **Car Scanner** - ELM327 OBD tool
- **DashCommand** - Performance monitoring
- **OBDLink** - OBD manufacturer app

### Design Assets

**Free Icon Resources:**
- Material Icons: https://fonts.google.com/icons
- Flaticon: https://www.flaticon.com (check license)
- Icons8: https://icons8.com (attribution required for free)

**Fonts:**
- Roboto: https://fonts.google.com/specimen/Roboto (free)
- Roboto Mono: https://fonts.google.com/specimen/Roboto+Mono

## Next Steps

1. **Design Icon** - Sketch or use design tool
2. **Generate Assets** - Use Image Asset Studio or online tool
3. **Replace Defaults** - Copy to mobile and automotive res folders
4. **Test** - Install on device and verify appearance
5. **Create Play Store Graphics** - Feature graphic + screenshots
6. **Submit for Review** - Include in Play Store listing

---

**Status:** Task 5 - Planning Complete, Assets Need Creation
**Action Required:** Design and generate icon files
**Tools Needed:** Figma/Sketch/Illustrator OR online icon generator
**Timeline:** 2-4 hours for design + generation + testing
