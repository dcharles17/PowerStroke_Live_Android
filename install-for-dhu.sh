#!/bin/bash
# Install automotive module for DHU testing
# Use this when testing with Desktop Head Unit

ADB=~/Library/Android/sdk/platform-tools/adb
DEVICE=$($ADB devices | grep -v "List of devices" | grep "device$" | grep -v "emulator" | cut -f1 | head -1)

if [ -z "$DEVICE" ]; then
    echo "ERROR: No physical Android device connected!"
    exit 1
fi

echo "================================================"
echo "Installing AUTOMOTIVE module for DHU testing"
echo "================================================"
echo ""
echo "Device: $DEVICE"
echo ""

# Build automotive module
echo "Building automotive module..."
./gradlew :automotive:assembleDebug

if [ $? -ne 0 ]; then
    echo "Build failed!"
    exit 1
fi

# Uninstall any existing version
echo ""
echo "Uninstalling existing app..."
$ADB -s $DEVICE uninstall com.powerstrokelive.app 2>/dev/null

# Install automotive APK
echo ""
echo "Installing automotive APK..."
$ADB -s $DEVICE install automotive/build/outputs/apk/debug/automotive-debug.apk

if [ $? -eq 0 ]; then
    echo ""
    echo "✓ Automotive module installed successfully!"
    echo ""
    echo "This version:"
    echo "  - Works with DHU (Desktop Head Unit)"
    echo "  - Android Auto interface only"
    echo "  - No phone app UI"
    echo ""
    echo "To test, run: ./run-dhu-simple.sh"
else
    echo ""
    echo "✗ Installation failed!"
    exit 1
fi
