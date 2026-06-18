# Powerstroke Live ProGuard Rules
# Production release obfuscation and optimization rules

# ================================
# General Android Rules
# ================================

# Keep line numbers for better crash reports
-keepattributes SourceFile,LineNumberTable
-renamesourcefileattribute SourceFile

# Keep annotations
-keepattributes *Annotation*

# Keep native methods
-keepclasseswithmembernames class * {
    native <methods>;
}

# Keep custom exceptions for readable stack traces
-keep public class * extends java.lang.Exception

# ================================
# Kotlin Rules
# ================================

# Keep Kotlin metadata for reflection
-keep class kotlin.Metadata { *; }

# Keep Kotlin coroutines
-keepnames class kotlinx.coroutines.internal.MainDispatcherFactory {}
-keepnames class kotlinx.coroutines.CoroutineExceptionHandler {}
-keepclassmembernames class kotlinx.** {
    volatile <fields>;
}

# Kotlin serialization (if used in future)
-keepattributes *Annotation*, InnerClasses
-dontnote kotlinx.serialization.AnnotationsKt

# ================================
# Jetpack Compose Rules
# ================================

# Keep Composable functions
-keep @androidx.compose.runtime.Composable class * { *; }
-keep class androidx.compose.** { *; }
-keep interface androidx.compose.** { *; }

# Keep Compose runtime
-dontwarn androidx.compose.**

# ================================
# Proto DataStore Rules
# ================================

# Keep protobuf generated classes
-keep class com.powerstrokelive.app.shared.AppPreferences { *; }
-keep class com.powerstrokelive.app.shared.UnitSystem { *; }
-keep class com.powerstrokelive.app.shared.AlertThresholds { *; }

# Keep protobuf methods
-keepclassmembers class * extends com.google.protobuf.GeneratedMessageLite {
    <fields>;
    <methods>;
}

# DataStore
-keep class androidx.datastore.** { *; }

# ================================
# Bluetooth LE Rules
# ================================

# Keep BLE classes and callbacks
-keep class android.bluetooth.** { *; }
-keep class com.powerstrokelive.app.shared.ble.** { *; }

# Keep GATT callback methods
-keepclassmembers class com.powerstrokelive.app.shared.ble.BleManagerAndroid {
    public <methods>;
    private *Callback* <methods>;
}

# ================================
# Car App Library (Android Auto)
# ================================

# Keep Car App Service classes
-keep class androidx.car.app.** { *; }
-keep class com.powerstrokelive.app.automotive.** { *; }

# Keep Screen and Session classes
-keepclassmembers class * extends androidx.car.app.Screen {
    public <init>(...);
}

-keepclassmembers class * extends androidx.car.app.Session {
    public <init>(...);
}

# Keep template builders
-keep class androidx.car.app.model.** { *; }

# ================================
# Shared Module Models
# ================================

# Keep sensor data models (used in serialization and reflection)
-keep class com.powerstrokelive.app.shared.model.** { *; }
-keep enum com.powerstrokelive.app.shared.model.** { *; }

# Keep sensor store (accessed via reflection in some cases)
-keep class com.powerstrokelive.app.shared.sensor.SensorStore {
    public <methods>;
}

# ================================
# Service and Binder Rules
# ================================

# Keep foreground service
-keep class com.powerstrokelive.app.service.ObdService {
    public <methods>;
}

# Keep service binder
-keep class com.powerstrokelive.app.service.ObdService$LocalBinder {
    public <methods>;
}

# ================================
# Navigation Rules
# ================================

# Keep navigation destinations
-keep class com.powerstrokelive.app.navigation.** { *; }

# ================================
# R8 Optimization Rules
# ================================

# Aggressive optimization (safe for this app)
-optimizationpasses 5
-allowaccessmodification

# Remove logging in release (optional - uncomment to remove all logs)
# -assumenosideeffects class android.util.Log {
#     public static *** d(...);
#     public static *** v(...);
#     public static *** i(...);
#     public static *** w(...);
#     public static *** e(...);
# }

# ================================
# Warnings to Ignore
# ================================

# Ignore warnings from third-party libraries
-dontwarn org.jetbrains.annotations.**
-dontwarn javax.annotation.**
-dontwarn kotlinx.**

# ================================
# Testing & Debug Rules
# ================================

# Don't obfuscate test code
-dontnote junit.framework.**
-dontnote junit.runner.**
-dontwarn android.test.**
-dontwarn org.junit.**

# ================================
# Application-Specific Rules
# ================================

# Keep OBD PID decoder logic (business logic we want to keep)
-keep class com.powerstrokelive.app.shared.pid.PidDecoder {
    public <methods>;
}

# Keep alert engine threshold logic
-keep class com.powerstrokelive.app.shared.sensor.AlertEngine {
    public <methods>;
}

# ================================
# Crashlytics / Analytics
# (Uncomment when added)
# ================================

# -keepattributes *Annotation*
# -keepattributes SourceFile,LineNumberTable
# -keep public class * extends java.lang.Exception
# -keep class com.google.firebase.crashlytics.** { *; }

# ================================
# Play Billing (Future Pro Tier)
# (Uncomment when monetization added)
# ================================

# -keep class com.android.billingclient.** { *; }
