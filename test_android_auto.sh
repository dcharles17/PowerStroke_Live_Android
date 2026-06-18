#!/bin/bash

# Android Auto Testing Script for Powerstroke Live
# This script helps you test the Android Auto module with Desktop Head Unit (DHU)

set -e

echo "======================================================"
echo "Android Auto Testing Helper - Powerstroke Live"
echo "======================================================"
echo ""

# Check if device is connected
echo "1. Checking for connected Android device..."
if ! adb devices | grep -q "device$"; then
    echo "❌ No Android device detected!"
    echo "   Please connect a device or start an emulator"
    exit 1
fi
echo "✅ Device connected"
echo ""

# Build and install automotive module
echo "2. Building automotive module..."
./gradlew :automotive:assembleDebug
echo "✅ Build complete"
echo ""

echo "3. Installing automotive app..."
./gradlew :automotive:installDebug
echo "✅ App installed"
echo ""

# Forward Android Auto port
echo "4. Setting up port forwarding..."
adb forward tcp:5277 tcp:5277
echo "✅ Port 5277 forwarded"
echo ""

# Check if DHU exists
DHU_PATH="$HOME/Library/Android/sdk/extras/google/auto/desktop-head-unit"
if [ ! -f "$DHU_PATH" ]; then
    echo "❌ Desktop Head Unit (DHU) not found!"
    echo ""
    echo "To install DHU:"
    echo "1. Open Android Studio"
    echo "2. Go to: Tools → SDK Manager"
    echo "3. Click 'SDK Tools' tab"
    echo "4. Check 'Android Auto Desktop Head Unit Emulator'"
    echo "5. Click 'Apply' to install"
    echo ""
    echo "After installation, run this script again."
    exit 1
fi

echo "======================================================"
echo "Setup complete! Now launching Desktop Head Unit..."
echo "======================================================"
echo ""
echo "📱 Make sure Android Auto app is running on your device"
echo "🚗 DHU will open in a new window"
echo "🔍 Look for 'Powerstroke Live' in the app launcher"
echo ""
echo "Press Ctrl+C to stop DHU when done testing"
echo ""

# Launch DHU
exec "$DHU_PATH"
