import org.jetbrains.kotlin.gradle.dsl.JvmTarget

// Modul JVM murni: tanpa dependensi Android.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

java {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
}

kotlin {
    compilerOptions {
        jvmTarget = JvmTarget.JVM_17
    }
}

dependencies {
    testImplementation(libs.junit)
    testImplementation(libs.kotest.property)
    testImplementation(libs.kotlinx.coroutines.core)
}

tasks.test {
    // Iterasi property test: ./gradlew :core:hashing:test -Dbv.iterations=1000000 (CI malam)
    System.getProperty("bv.iterations")?.let { systemProperty("bv.iterations", it) }
    testLogging { events("passed", "failed", "skipped"); showStandardStreams = false }
}
