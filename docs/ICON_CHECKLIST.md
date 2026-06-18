# Icon Implementation Checklist

## 🎨 Quick Reference: What You Need to Do

This is a simplified checklist for implementing app icons. See [ICON_BRANDING_GUIDE.md](ICON_BRANDING_GUIDE.md) for detailed instructions.

## Step 1: Design Your Icon (30-60 minutes)

### Option A: Use Online Generator (Easiest)
1. Visit https://appicon.co/
2. Upload a 1024x1024 PNG image with your icon design
3. Select "Android" platform
4. Download the generated ZIP file
5. Extract and copy files to project

### Option B: Use Android Studio (Recommended)
1. Open Android Studio
2. Right-click `mobile/src/main/res` → New → Image Asset
3. Select "Launcher Icons (Adaptive and Legacy)"
4. Upload foreground graphic (1024x1024 PNG with transparency)
5. Choose background color: `#212121` (charcoal)
6. Click "Next" → "Finish"
7. Repeat for `automotive` module

### Option C: Design from Scratch
Use Figma, Sketch, or Illustrator to create:
- Master icon: 1024x1024 PNG
- Foreground layer: 1024x1024 PNG (with transparency)
- Background layer: Solid color `#212121` or gradient

## Step 2: Mobile App Icon Files Needed

Copy these files to `mobile/src/main/res/`:

```
✅ mipmap-mdpi/ic_launcher.png (48x48)
✅ mipmap-hdpi/ic_launcher.png (72x72)
✅ mipmap-xhdpi/ic_launcher.png (96x96)
✅ mipmap-xxhdpi/ic_launcher.png (144x144)
✅ mipmap-xxxhdpi/ic_launcher.png (192x192)

✅ mipmap-mdpi/ic_launcher_round.png (48x48)
✅ mipmap-hdpi/ic_launcher_round.png (72x72)
✅ mipmap-xhdpi/ic_launcher_round.png (96x96)
✅ mipmap-xxhdpi/ic_launcher_round.png (144x144)
✅ mipmap-xxxhdpi/ic_launcher_round.png (192x192)

✅ drawable/ic_launcher_background.xml (or .png)
✅ drawable/ic_launcher_foreground.xml (or .png)

✅ mipmap-anydpi-v26/ic_launcher.xml
✅ mipmap-anydpi-v26/ic_launcher_round.xml
```

## Step 3: Android Auto Icon Files Needed

Copy these files to `automotive/src/main/res/`:

```
✅ mipmap-mdpi/ic_launcher.png (48x48)
✅ mipmap-hdpi/ic_launcher.png (72x72)
✅ mipmap-xhdpi/ic_launcher.png (96x96)
✅ mipmap-xxhdpi/ic_launcher.png (144x144)
✅ mipmap-xxxhdpi/ic_launcher.png (192x192)
```

**Note:** Android Auto icon should be:
- Simple, high-contrast design
- Easily visible at small sizes
- No fine details or gradients

## Step 4: Notification Icon

Create `mobile/src/main/res/drawable/ic_notification.xml`:

```xml
<vector xmlns:android="http://schemas.android.com/apk/res/android"
    android:width="24dp"
    android:height="24dp"
    android:viewportWidth="24"
    android:viewportHeight="24"
    android:tint="?attr/colorControlNormal">
    <path
        android:fillColor="@android:color/white"
        android:pathData="M12,2C9.24,2 7,4.24 7,7v7l-2,2v1h14v-1l-2,-2V7c0,-2.76 -2.24,-5 -5,-5zM13,19h-2c0,1.1 0.9,2 2,2s2,-0.9 2,-2h-2z"/>
</vector>
```

## Step 5: Verify Installation

### Test on Mobile
```bash
./gradlew :mobile:installDebug
```

1. Check home screen launcher icon
2. Open app → Settings → Verify version shows correctly
3. Check notification icon in status bar (when service running)
4. Test on Android 8.0+ for adaptive icon
5. Test on different launchers (Pixel, Samsung, OnePlus)

### Test on Android Auto
```bash
./gradlew :automotive:installDebug
```

1. Connect phone to Desktop Head Unit (DHU)
2. Verify icon appears in Android Auto app launcher
3. Check icon visibility and clarity

## Step 6: Play Store Graphics

### Feature Graphic
- Size: 1024 x 500 pixels
- Shows: App screenshot with branding
- Location: Upload to Play Console

### Screenshots
Phone (minimum 2):
1. Dashboard with sensors displaying
2. Settings screen
3. Sensor detail screen
4. Device picker

Android Auto (minimum 2):
1. Dashboard GridTemplate
2. Sensor detail PaneTemplate

## Current Status

| Component | Status | Action Needed |
|-----------|--------|---------------|
| Mobile launcher icon | ⚠️ Default | Replace with custom icon |
| Mobile round icon | ⚠️ Default | Replace with custom icon |
| Mobile adaptive icon | ⚠️ Default | Replace with custom layers |
| Automotive icon | ⚠️ Default | Replace with high-contrast icon |
| Notification icon | ❌ Missing | Create white silhouette |
| Feature graphic | ❌ Missing | Design for Play Store |
| Screenshots | ❌ Missing | Capture from app |

## Quick Commands

### Generate Icons with Android Studio
```
1. File → New → Image Asset
2. Select target module (mobile or automotive)
3. Upload 1024x1024 PNG
4. Configure colors and preview
5. Generate
```

### Install and Test
```bash
# Install mobile app
./gradlew :mobile:installDebug

# Install automotive app
./gradlew :automotive:installDebug

# Check on device
adb shell pm list packages | grep powerstroke
adb shell am start com.powerstrokelive.app/.MainActivity
```

### Verify Icon Files
```bash
# List mobile icons
ls -lh mobile/src/main/res/mipmap-*/ic_launcher.png

# List automotive icons
ls -lh automotive/src/main/res/mipmap-*/ic_launcher.png
```

## Recommended Icon Concept

**Simple Gauge Design:**
```
┌─────────────┐
│   ┌─────┐   │
│  ╱  210  ╲  │  ← Semicircle gauge
│ │   °F    │ │  ← Large value
│  ╲       ╱  │
│   └─────┘   │
│     ═══     │  ← Indicator
└─────────────┘
```

**Color Scheme:**
- Background: `#212121` (charcoal)
- Gauge: `#1565C0` (blue)
- Needle/Indicator: `#FF9800` (orange)
- Text: `#FFFFFF` (white)

## Final Checklist Before Release

- [ ] Custom icon designed
- [ ] All mobile densities generated
- [ ] All automotive densities generated
- [ ] Adaptive icon layers created
- [ ] Notification icon created
- [ ] Tested on Android 8.0+
- [ ] Tested on Android 13+
- [ ] Tested different launchers
- [ ] Tested in Android Auto DHU
- [ ] Feature graphic created
- [ ] Screenshots captured
- [ ] No trademark violations
- [ ] Original artwork or licensed

---

**Time Estimate:** 2-4 hours total
**Tools Needed:** Image editor OR online generator
**Priority:** HIGH - Required before Play Store submission
