#!/bin/bash
# Helper script to launch Android Auto Desktop Head Unit

# Set paths
ADB=~/Library/Android/sdk/platform-tools/adb
DHU=~/Library/Android/sdk/extras/google/auto/desktop-head-unit

echo "Checking for connected devices..."
DEVICES=$($ADB devices | grep -v "List of devices" | grep "device$" | grep -v "emulator" | cut -f1)

if [ -z "$DEVICES" ]; then
    echo "ERROR: No physical Android device connected!"
    echo "Please connect your phone via USB and enable USB debugging."
    exit 1
fi

DEVICE=$(echo "$DEVICES" | head -1)
echo "Using device: $DEVICE"

echo ""
echo "Setting up ADB port forwarding..."
$ADB -s $DEVICE forward tcp:5277 tcp:5277

echo ""
echo "Starting Android Auto app on device..."
echo "(This will launch Android Auto - you should see it open on your phone)"
$ADB -s $DEVICE shell am force-stop com.google.android.projection.gearhead
sleep 1
$ADB -s $DEVICE shell am start -n com.google.android.projection.gearhead/.SetupActivity

echo ""
echo "IMPORTANT: On your phone, you should now:"
echo "  1. See Android Auto open"
echo "  2. If prompted, grant permissions"
echo "  3. Complete any setup if this is the first time"
echo ""
echo "Press ENTER when Android Auto is running on your phone..."
read

echo ""
echo "Launching Desktop Head Unit..."
echo ""
echo "DHU Controls:"
echo "  D - Toggle day/night mode"
echo "  P - Toggle park/drive mode"
echo "  Q - Quit"
echo ""

# Launch DHU with touch input
$DHU -i touch
