#!/bin/bash
# Install mobile module for phone + real Android Auto
# Use this for actual use in your truck

ADB=~/Library/Android/sdk/platform-tools/adb
DEVICE=$($ADB devices | grep -v "List of devices" | grep "device$" | grep -v "emulator" | cut -f1 | head -1)

if [ -z "$DEVICE" ]; then
    echo "ERROR: No physical Android device connected!"
    exit 1
fi

echo "================================================"
echo "Installing MOBILE module for phone + real car"
echo "================================================"
echo ""
echo "Device: $DEVICE"
echo ""

# Build mobile module
echo "Building mobile module..."
./gradlew :mobile:assembleDebug

if [ $? -ne 0 ]; then
    echo "Build failed!"
    exit 1
fi

# Uninstall any existing version
echo ""
echo "Uninstalling existing app..."
$ADB -s $DEVICE uninstall com.powerstrokelive.app 2>/dev/null

# Install mobile APK
echo ""
echo "Installing mobile APK..."
$ADB -s $DEVICE install mobile/build/outputs/apk/debug/mobile-debug.apk

if [ $? -eq 0 ]; then
    echo ""
    echo "✓ Mobile module installed successfully!"
    echo ""
    echo "This version:"
    echo "  - Full phone app with Compose UI"
    echo "  - Android Auto interface (works in real car)"
    echo "  - BLE connection, settings, dashboard customization"
    echo "  - All features enabled"
    echo ""
    echo "Open 'PowerStroke Live' on your phone to use it."
    echo "Connect to Android Auto in your truck to see the dashboard."
else
    echo ""
    echo "✗ Installation failed!"
    exit 1
fi
