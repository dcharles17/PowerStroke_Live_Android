#!/bin/bash

# Test Android Auto app on phone without vehicle
# This simulates Android Auto on your phone screen

set -e

echo "======================================================"
echo "Phone-Only Android Auto Testing"
echo "======================================================"
echo ""

# Check if device is connected
echo "1. Checking for connected Android device..."
if ! adb devices | grep -q "device$"; then
    echo "❌ No Android device detected!"
    exit 1
fi
echo "✅ Device connected"
echo ""

# Install automotive app
echo "2. Installing automotive app..."
./gradlew :automotive:installDebug
echo "✅ Installed"
echo ""

echo "======================================================"
echo "Manual Steps:"
echo "======================================================"
echo ""
echo "On your phone:"
echo ""
echo "1. Open the Android Auto app"
echo ""
echo "2. Enable Developer Mode:"
echo "   • Tap menu (≡) → About"
echo "   • Tap 'About Android Auto' 10 times"
echo "   • Go to Settings → Developer settings"
echo "   • Enable 'Unknown sources'"
echo ""
echo "3. In Android Auto, tap the app launcher (grid icon)"
echo ""
echo "4. Find 'Powerstroke Live' in the IoT section"
echo ""
echo "5. Tap to launch and test!"
echo ""
echo "======================================================"
echo ""
echo "Note: This shows the Android Auto UI on your phone"
echo "screen instead of a vehicle head unit. It's great for"
echo "quick UI testing without needing a car."
echo ""
