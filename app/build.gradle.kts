plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}

android {
    namespace = "com.speech2text.app"
    compileSdk = 34

    defaultConfig {
        applicationId = "com.speech2text.app"
        minSdk = 26
        targetSdk = 34
        versionCode = 1
        versionName = "0.1.0"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a", "x86_64")
        }

        vectorDrawables {
            useSupportLibrary = true
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            // Kein eigener Release-Keystore noetig fuer diese persoenliche App;
            // Debug-Signing reicht, um die APK ueberhaupt installierbar zu machen.
            signingConfig = signingConfigs.getByName("debug")
        }
    }

    // Vosk laedt sein Modell ueber einen echten Dateisystem-Pfad (kein Asset-
    // Stream). AAPT komprimiert diese Endungen sonst, und Model.load() auf dem
    // extrahierten File schlaegt fehl. Endungen aus dem vosk-model-small-de-0.15-
    // Bundle: .mdl (am/final.mdl), .fst (graph/*.fst), .ie/.dubm/.mat/.stats
    // (ivector/*), .int (graph/*), .conf (conf/*, ivector/*).
    androidResources {
        noCompress += listOf("mdl", "fst", "ie", "dubm", "mat", "stats", "int", "conf")
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation("androidx.core:core-ktx:1.12.0")
    implementation("androidx.appcompat:appcompat:1.6.1")

    // Offline Spracherkennung. Deutsches Modell liegt in
    // app/src/main/assets/vosk/de/vosk-model-small-de-0.15/.
    implementation("com.alphacephei:vosk-android:0.3.47")
}
