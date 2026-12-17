// Kerangka. Isi (plugin Baseline Profile / Macrobenchmark) dikerjakan di F6.
plugins {
    alias(libs.plugins.android.test)
}

android {
    namespace = "com.diajarkoding.backupverifier.baselineprofile"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }
    defaultConfig {
        minSdk = 29
        targetSdk = 36
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    targetProjectPath = ":app"

    flavorDimensions += "distribution"
    productFlavors {
        create("personal") { dimension = "distribution" }
        create("play") { dimension = "distribution" }
    }
}
