plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
}

import java.util.Properties

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties = Properties()
if (keystorePropertiesFile.exists()) {
    keystoreProperties.load(keystorePropertiesFile.inputStream())
}

android {
    namespace = "com.powerstrokelive.app"
    compileSdk = 36

    lint {
        // Disable false positive - Fragment version is satisfied via transitive dependencies
        disable += "InvalidFragmentVersionForActivityResult"
    }

    signingConfigs {
        create("release") {
            storeFile = file(keystoreProperties.getProperty("storeFile", ""))
            storePassword = keystoreProperties.getProperty("storePassword", "")
            keyAlias = keystoreProperties.getProperty("keyAlias", "")
            keyPassword = keystoreProperties.getProperty("keyPassword", "")
        }
    }

    defaultConfig {
        applicationId = "com.powerstrokelive.app"
        minSdk = 29
        targetSdk = 36

        // Semantic versioning: MAJOR.MINOR.PATCH
        versionCode = 4  // Integer for Play Store (increment with each release)
        versionName = "1.0.3"  // Human-readable version

        // BuildConfig fields for feature flags and configuration
        buildConfigField("String", "BUILD_TIME", "\"${System.currentTimeMillis()}\"")
        buildConfigField("boolean", "ENABLE_DEBUG_LOGGING", "false")  // Override in debug build type
        buildConfigField("boolean", "IS_PRO_VERSION", "false")  // Set true for Pro tier

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    buildTypes {
        debug {
            // Temporarily removed suffix to fix launch issue
            // applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"

            // Enable debug logging in debug builds
            buildConfigField("boolean", "ENABLE_DEBUG_LOGGING", "true")

            // Debug builds are not minified for easier debugging
            isMinifyEnabled = false
        }

        release {
            // Enable code minification and obfuscation
            isMinifyEnabled = true
            isShrinkResources = true

            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )

            signingConfig = signingConfigs.getByName("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_11
        targetCompatibility = JavaVersion.VERSION_11
    }
    kotlinOptions {
        jvmTarget = "11"
    }
    buildFeatures {
        compose = true
        buildConfig = true  // Enable BuildConfig generation
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.activity.compose)

    // Compose BOM
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.material3)

    // Navigation
    implementation(libs.androidx.navigation.compose)

    // Billing
    implementation(libs.billing)

    // JSON Serialization
    implementation(libs.gson)

    // Android Auto Car App Library (phone app - NOT automotive OS)
    implementation(libs.androidx.car.app)

    // Protocol Buffers (needed for proto classes from shared module)
    implementation(libs.protobuf.kotlin.lite)

    // Shared module
    implementation(project(":shared"))

    // Testing
    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}