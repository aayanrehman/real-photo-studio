plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.roborazzi)
}

android {
    namespace = "com.aayanrehman.realphotostudio"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.aayanrehman.realphotostudio"
        minSdk = 28
        targetSdk = 37
        // The number of commits. It is the same on the laptop and on GitHub.
        versionCode = providers.exec { commandLine("git", "rev-list", "--count", "HEAD") }
            .standardOutput.asText.get().trim().toInt()
        versionName = "0.1.$versionCode"
    }

    // One file for new phones and one for old 32-bit phones. Each file has only the code for its phone.
    splits.abi {
        isEnable = true
        reset()
        include("arm64-v8a", "armeabi-v7a")
        // Only for the start test on GitHub. A virtual phone has a different processor.
        if (providers.gradleProperty("virtualPhone").isPresent) include("x86_64")
        isUniversalApk = false
    }

    buildFeatures {
        compose = true
    }

    buildTypes {
        // The build for phones. It has only the code that the app uses, and it runs faster than the debug build.
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // The test key. A new build then installs over the old one. Google Play needs a different key.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    packaging {
        // Compressed libraries make the download much smaller.
        jniLibs.useLegacyPackaging = true
        dex.useLegacyPackaging = true
        // Libraries for computers, and tables for a signature type that the app does not use.
        resources.excludes += listOf("aix", "darwin", "dragonflybsd", "freebsd", "linux", "openbsd", "sunos", "win32").map { "com/sun/jna/$it-*/**" }
        resources.excludes += "org/bouncycastle/pqc/**/*.properties"
        resources.excludes += listOf("META-INF/versions/9/OSGI-INF/MANIFEST.MF", "META-INF/{AL2.0,LGPL2.1,LICENSE.md,NOTICE.md}")
    }

    testOptions {
        unitTests.isIncludeAndroidResources = true
        // Two groups of tests at the same time. More would need too much memory on a small laptop.
        unitTests.all { it.maxParallelForks = 2 }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.material3)
    implementation(libs.activity.compose)
    implementation(libs.lifecycle.runtime.compose)
    implementation(libs.lifecycle.viewmodel.compose)
    implementation(libs.camera.camera2)
    implementation(libs.camera.lifecycle)
    implementation(libs.camera.view)
    implementation(libs.camera.video)
    implementation(libs.exifinterface)
    implementation(libs.mlkit.face)
    implementation(libs.mlkit.barcode)
    implementation(libs.mlkit.pose)
    implementation(libs.mlkit.labels)
    implementation(libs.mlkit.objects)
    implementation(libs.mlkit.selfie)
    implementation(libs.mlkit.subject)
    implementation(libs.document.scanner)
    implementation(libs.onnx)
    implementation(libs.c2pa)
    implementation(libs.bouncycastle)
    implementation(libs.billing)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.lucide)
    testImplementation(libs.junit)
    testImplementation(platform(libs.compose.bom))
    testImplementation(libs.compose.ui.test)
    testImplementation(libs.robolectric)
    testImplementation(libs.roborazzi.core)
    testImplementation(libs.roborazzi.compose)
    debugImplementation(libs.compose.ui.test.manifest)
}
