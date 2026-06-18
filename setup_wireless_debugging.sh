#!/bin/bash

# Setup wireless ADB for in-vehicle debugging
# This allows you to view logs while phone is connected to car via USB

set -e

echo "======================================================"
echo "Wireless ADB Setup for Vehicle Testing"
echo "======================================================"
echo ""

# Check if device is connected
echo "1. Checking for USB-connected device..."
if ! adb devices | grep -q "device$"; then
    echo "❌ No Android device detected!"
    echo "   Please connect your phone via USB first"
    exit 1
fi
echo "✅ Device connected via USB"
echo ""

# Get device IP
echo "2. Getting device IP address..."
DEVICE_IP=$(adb shell ip route | grep -v wlan | awk '{print $9}' | grep -v '^$' | head -1)
if [ -z "$DEVICE_IP" ]; then
    echo "⚠️  Could not auto-detect IP. Finding it manually..."
    adb shell ip addr show wlan0 | grep "inet "
    echo ""
    read -p "Enter your phone's IP address: " DEVICE_IP
fi
echo "✅ Device IP: $DEVICE_IP"
echo ""

# Enable TCP/IP mode
echo "3. Enabling ADB over TCP/IP..."
adb tcpip 5555
sleep 2
echo "✅ TCP/IP mode enabled on port 5555"
echo ""

# Connect wirelessly
echo "4. Connecting wirelessly..."
adb connect $DEVICE_IP:5555
sleep 2
echo ""

# Verify connection
echo "5. Verifying wireless connection..."
adb devices -l
echo ""

echo "======================================================"
echo "Setup Complete!"
echo "======================================================"
echo ""
echo "You can now:"
echo "1. Disconnect the USB cable from your computer"
echo "2. Connect phone to vehicle via USB"
echo "3. View logs from your laptop:"
echo ""
echo "   adb logcat | grep -i powerstroke"
echo ""
echo "Note: Phone and laptop must be on the same WiFi network"
echo ""
echo "To reconnect later:"
echo "   adb connect $DEVICE_IP:5555"
echo ""
echo "To disable wireless ADB:"
echo "   adb usb"
echo ""
