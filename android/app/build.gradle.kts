plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android {
    namespace = "hu.giraffeland.pubsimulator"
    compileSdk = 35
    buildToolsVersion = "35.0.0"
    defaultConfig {
        applicationId = "hu.giraffeland.pubsimulator"
        minSdk = 21
        targetSdk = 28
        versionCode = 18
        versionName = "1.3.4"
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
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
        create("release") {
            storeFile = file("../keystore/giraffe-pub.keystore")
            storePassword = "giraffepub123"
            keyAlias = "giraffe-pub"
            keyPassword = "giraffepub123"
            // v1+v2+v3 aláírás együtt (v1.3.4): a v1.3.3-ban az
            // apksigner szerint a v1 séma valójában false volt (minSdk 24
            // mellett az AGP kihagyta), a régi projektor-telepítő pedig
            // "problem parsing the package" hibát adott. minSdk 21 +
            // mindhárom séma együtt a maximálisan kompatibilis forma.
            enableV1Signing = true
            enableV2Signing = true
            enableV3Signing = true
        }
    }
    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.getByName("release")
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_1_8; targetCompatibility = JavaVersion.VERSION_1_8; isCoreLibraryDesugaringEnabled = true }
    kotlinOptions { jvmTarget = "1.8" }
    lint { checkReleaseBuilds = false }
    packaging { resources { excludes += "/META-INF/{AL2.0,LGPL2.1}" } }
    // resources.arsc stored (tömörítetlen): régi telepítők parse-hibát
    // adhatnak tömörített arsc-re; így biztosan tömörítetlen marad.
    androidResources { noCompress += listOf("arsc") }
}
dependencies {
    coreLibraryDesugaring("com.android.tools:desugar_jdk_libs:2.1.4")
    implementation("androidx.core:core-ktx:1.15.0")
    implementation("androidx.media3:media3-exoplayer:1.5.1")
    implementation("androidx.media3:media3-exoplayer-hls:1.5.1")
    implementation("androidx.media3:media3-session:1.5.1")
}
