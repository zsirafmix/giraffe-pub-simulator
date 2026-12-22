plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "hu.giraffeland.pubsimulator"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = "hu.giraffeland.pubsimulator"
        minSdk = 24
        targetSdk = 35
        versionCode = 17
        versionName = "1.3.3"
    }
    // ÁLLANDÓ aláírókulcs (v1.3.3): korábban minden build környezet
    // saját debug kulcsot generált, ezért a projektor frissítésként
    // elutasította az APK-t (aláírás-ütközés). Mostantól minden kiadás
    // ugyanazzal a kulccsal készül: android/keystore/giraffe-pub.keystore
    // (alias: giraffe-pub, jelszó: giraffepub123 – csak ehhez az apphoz,
    // nem titok; a kulcsot SOHA ne cseréld le, különben újra törölni
    // kell a régi változatot a készülékről).
    signingConfigs {
        getByName("debug") {
            storeFile = file("../keystore/giraffe-pub.keystore")
            storePassword = "giraffepub123"
            keyAlias = "giraffe-pub"
            keyPassword = "giraffepub123"
        }
        create("release") {
            storeFile = file("../keystore/giraffe-pub.keystore")
            storePassword = "giraffepub123"
            keyAlias = "giraffe-pub"
            keyPassword = "giraffepub123"
            // v1+v2 aláírás: régebbi projektor-telepítők is elfogadják.
            enableV1Signing = true
            enableV2Signing = true
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    lint { checkReleaseBuilds = false }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
}
dependencies {
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
}
