#!/bin/bash
# Simplified DHU launcher - manually enable Head Unit Server first

# Set paths
ADB=~/Library/Android/sdk/platform-tools/adb
DHU=~/Library/Android/sdk/extras/google/auto/desktop-head-unit

echo "=========================================="
echo "Android Auto DHU Setup"
echo "=========================================="
echo ""
echo "MANUAL SETUP REQUIRED ON YOUR PHONE:"
echo ""
echo "1. Open Android Auto app on your phone"
echo "2. Tap the ☰ menu (top-left)"
echo "3. Scroll down and tap 'About'"
echo "4. Tap 'About Android Auto' 10 times quickly"
echo "   (You should see 'Developer mode enabled')"
echo "5. Go back to menu, tap ⋮ (three dots, top-right)"
echo "6. Tap 'Developer settings'"
echo "7. Enable 'Unknown sources'"
echo "8. Enable 'Start head unit server'"
echo ""
echo "=========================================="
echo ""
echo "Press ENTER after you've enabled 'Start head unit server'..."
read

# Get device
DEVICE=$($ADB devices | grep -v "List of devices" | grep "device$" | grep -v "emulator" | cut -f1 | head -1)

if [ -z "$DEVICE" ]; then
    echo "ERROR: No physical Android device connected!"
    exit 1
fi

echo "Using device: $DEVICE"

# Setup port forwarding
echo "Setting up ADB port forwarding..."
$ADB -s $DEVICE forward tcp:5277 tcp:5277

echo ""
echo "Launching DHU..."
echo "You should see the Android Auto interface appear in a window."
echo ""
echo "DHU Controls:"
echo "  D - Toggle day/night mode"
echo "  P - Toggle park/drive mode"
echo "  Q - Quit DHU"
echo ""

# Launch DHU
$DHU -i touch
