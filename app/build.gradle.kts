plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
}

android {
    namespace = "com.diajarkoding.backupverifier"
    compileSdk {
        // compileSdk 37.1 diwajibkan oleh Compose 1.13.1 / Material3 1.5.0 / core-ktx 1.20.0 (lihat docs/VERSIONS.md).
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.diajarkoding.backupverifier"
        minSdk = 29
        targetSdk = 36
        versionCode = 1
        versionName = "0.1.0-f0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    flavorDimensions += "distribution"
    productFlavors {
        // Sideload, pemakaian pribadi: memindai seluruh storage bawaan.
        create("personal") { dimension = "distribution" }
        // Kerangka kosong untuk V1 (SAF). Tidak boleh membawa izin storage luas.
        create("play") { dimension = "distribution" }
    }

    androidResources {
        localeFilters += listOf("id", "in", "en")
    }

    buildTypes {
        release {
            optimization {
                enable = true
            }
            isShrinkResources = true
        }
        // Untuk :benchmark. Sama dengan rilis (R8 + shrink) tetapi ditandatangani kunci debug supaya bisa dipasang
        // menimpa build debug (data aplikasi di HP tetap ada) dan profileable (lihat src/benchmark/AndroidManifest.xml).
        create("benchmark") {
            initWith(getByName("release"))
            signingConfig = signingConfigs.getByName("debug")
            matchingFallbacks += listOf("release")
            isDebuggable = false
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    // skema Room hasil ekspor (core:data) dipakai MigrationTestHelper di androidTest
    sourceSets.getByName("androidTest").assets.directories.add("${rootDir}/core/data/schemas")
}

composeCompiler {
    reportsDestination = layout.buildDirectory.dir("compose_compiler")
    metricsDestination = layout.buildDirectory.dir("compose_compiler")
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(project(":core:model"))
    implementation(project(":core:designsystem"))
    implementation(project(":core:data"))
    implementation(project(":core:work"))
    implementation(project(":feature:manifest"))
    implementation(project(":feature:scan"))
    implementation(project(":feature:results"))
    implementation(project(":feature:delete"))
    implementation(project(":feature:trash"))
    implementation(project(":feature:log"))
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)

    testImplementation(libs.junit)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.test.ext.junit)
    androidTestImplementation(libs.androidx.room.runtime)
    androidTestImplementation(libs.kotlinx.collections.immutable)
    androidTestImplementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
