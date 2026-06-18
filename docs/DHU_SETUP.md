# Desktop Head Unit (DHU) Setup Guide

This guide covers setting up the Android Auto Desktop Head Unit emulator for testing PowerStroke Live.

## Prerequisites

1. **Android Studio** installed
2. **ADB** (Android Debug Bridge) installed and in PATH
3. **Physical Android device** with developer mode enabled
4. **USB cable** to connect your phone

## Step 1: Install DHU

The DHU tool comes with Android Studio's SDK Manager.

### Install via SDK Manager:

1. Open Android Studio
2. Go to **Tools > SDK Manager**
3. Select the **SDK Tools** tab
4. Check **Android Auto Desktop Head Unit**
5. Click **Apply** to install

### DHU Location:

After installation, DHU will be located at:
```
~/Library/Android/sdk/extras/google/auto/desktop-head-unit
```

## Step 2: Prepare Your Android Device

1. **Enable Developer Options:**
   - Go to Settings > About phone
   - Tap "Build number" 7 times

2. **Enable USB Debugging:**
   - Settings > Developer options
   - Enable "USB debugging"

3. **Install Android Auto App:**
   - Install from Google Play Store
   - Open and complete initial setup

4. **Enable Developer Mode in Android Auto:**
   - Open Android Auto app
   - Tap the hamburger menu (top-left)
   - Scroll to bottom and tap "About"
   - Tap "About Android Auto" header 10 times
   - Accept the developer mode prompt

5. **Configure Developer Settings:**
   - Go back to main menu
   - Tap the three dots (top-right) > "Developer settings"
   - Enable "Unknown sources" (allows your debug apps to run)
   - (Optional) Enable "Start head unit server"

## Step 3: Connect Your Device

1. Connect your Android phone via USB to your computer
2. Verify ADB connection:
   ```bash
   adb devices
   ```
   You should see your device listed

3. If device shows as "unauthorized", check your phone for the USB debugging authorization prompt

## Step 4: Launch DHU

Navigate to the DHU directory and run:

```bash
cd ~/Library/Android/sdk/extras/google/auto/desktop-head-unit
./desktop-head-unit
```

### DHU Command Options:

```bash
# Launch with default settings
./desktop-head-unit

# Specify resolution (1024x768, 1280x720, etc.)
./desktop-head-unit --resolution 1280x720

# Launch in day mode
./desktop-head-unit --day

# Launch in night mode
./desktop-head-unit --night

# Verbose logging
./desktop-head-unit -v
```

### Common DHU Resolutions:

- `800x480` - Small display
- `1024x768` - Standard
- `1280x720` - HD (recommended)
- `1920x1080` - Full HD

## Step 5: Install and Test PowerStroke Live

1. **Build and install the automotive module:**
   ```bash
   ./gradlew :automotive:installDebug
   ```

2. **Launch DHU** (if not already running):
   ```bash
   cd ~/Library/Android/sdk/extras/google/auto/desktop-head-unit
   ./desktop-head-unit
   ```

3. **In the DHU window**, you should see your app appear in the app launcher grid

## Troubleshooting

### DHU doesn't launch
- Make sure ADB is running: `adb start-server`
- Check device connection: `adb devices`
- Verify DHU is executable: `chmod +x desktop-head-unit`

### App doesn't appear in DHU
- Verify "Unknown sources" is enabled in Android Auto developer settings
- Check that automotive module is installed: `adb shell pm list packages | grep powerstroke`
- Verify AndroidManifest.xml has correct Car App metadata
- Check logcat for errors: `adb logcat | grep CarApp`

### "Unauthorized" ADB connection
- Check your phone screen for USB debugging authorization prompt
- Revoke and re-authorize: Settings > Developer options > Revoke USB debugging authorizations

### DHU shows black screen
- Disconnect and reconnect USB cable
- Restart Android Auto app on phone
- Restart DHU

### App crashes on launch
- Check logcat output: `adb logcat | grep AndroidRuntime`
- Verify minSdk is 29+ in automotive module
- Check that Car App Library dependencies are correct

## Testing Workflow

1. Make code changes in Android Studio
2. Build and install: `./gradlew :automotive:installDebug`
3. In DHU, go back to home and relaunch your app
4. Test functionality
5. Check logs: `adb logcat -s CarAppService`

## DHU Controls

- **Back button**: Navigate back
- **Home button**: Return to launcher
- **Click tiles**: Test tap interactions
- **Keyboard shortcuts**:
  - `D` - Toggle day/night mode
  - `P` - Toggle park/drive mode
  - `Q` - Quit DHU

## Useful ADB Commands

```bash
# View logs for Car App
adb logcat -s CarAppService

# View all logs
adb logcat

# Clear logs
adb logcat -c

# Uninstall app
adb uninstall com.powerstrokelive.app

# Restart ADB
adb kill-server && adb start-server
```

## Creating a Helper Script

Create a script to quickly launch DHU:

```bash
#!/bin/bash
# Save as: run-dhu.sh

cd ~/Library/Android/sdk/extras/google/auto/desktop-head-unit
./desktop-head-unit --resolution 1280x720 --day
```

Make it executable:
```bash
chmod +x run-dhu.sh
```

Run it:
```bash
./run-dhu.sh
```

## Next Steps

Once DHU is working:
1. Test all GridTemplate tiles render correctly
2. Verify sensor data updates properly
3. Test detail view navigation
4. Test day/night mode color schemes
5. Verify alert states display correctly
