# Versi toolchain dan library (dicek 17 Des 2026)

Sumber: `maven-metadata.xml` di Google Maven (dl.google.com/android/maven2) dan Maven Central; Gradle dari
services.gradle.org; catatan rilis AGP 9.5 (developer.android.com/build/releases/agp-9-5-0-release-notes).
Kolom "stabil" = versi terbaru tanpa alpha/beta/rc.

| Komponen | Dipakai | Catatan |
| --- | --- | --- |
| Gradle | 9.9.4 | stabil terbaru; checksum wrapper dicocokkan dengan hash zip yang diunduh. AGP 9.5 mensyaratkan >= 9.6.0 |
| AGP | 9.5.3 | stabil terbaru (9.6.0-rc01 diabaikan). Maks API 37 |
| Kotlin | **2.4.21** | stabil terbaru 2.5.0, **tidak dipakai**: Hilt 2.61 gagal ("Metadata version 2.5.0, maximum supported 2.4.0") |
| KSP | 2.3.16 | rilis ini menyebut perbaikan untuk AGP built-in Kotlin (github.com/google/ksp) |
| Hilt / hilt-compiler | 2.61 | |
| androidx.hilt (work, compiler, navigation-compose) | 1.4.0 | |
| Compose BOM | 2026.12.00 | Compose UI/foundation 1.13.1 |
| Material3 | 1.5.0 | 1.6.0 masih alpha |
| Navigation Compose | 2.10.2 | |
| Lifecycle | 2.11.1 | 2.12.0 masih RC |
| Activity Compose | 1.13.0 | |
| core-ktx | 1.20.0 | |
| Room | 2.8.5 | |
| Paging | 3.5.3 | 3.6.0 masih alpha |
| WorkManager | 2.12.0 | |
| DataStore | 1.3.0 | 1.4.0 masih alpha |
| ProfileInstaller | 1.4.1 | |
| Benchmark / Baseline Profile plugin | 1.5.0 | belum dipakai (F6) |
| Coroutines | 1.11.0 | |
| collections-immutable | 0.5.2 | |
| JUnit | 4.13.2 | |
| androidx.test.ext:junit | 1.3.0 | |
| UI Automator | 2.4.1 | |
| Kotest property | 6.2.7 | dipakai di F1 |
| Turbine | 1.2.1 | |

## SDK
- `minSdk` 29, `targetSdk` 36 (sesuai prompt).
- `compileSdk` **37.1** (prompt: 36). Compose UI 1.13.1 mensyaratkan 37.1; Material3 1.5.0 dan core-ktx 1.20.0 mensyaratkan 37. Tidak mengubah perilaku runtime (itu urusan `targetSdk`). Paket `platforms;android-37.1` dipasang lewat `sdkmanager`.

## BELUM DIVERIFIKASI
- Dukungan resmi KSP 2.3.16 terhadap Kotlin 2.4.21 di luar bukti build lulus.
- `androidx.baselineprofile` 1.5.0 dengan AGP 9.5 (baru dipasang di F6).
- Properti `androidResources.localeFilters` dan `isShrinkResources` terkompilasi di AGP 9.5.3, tetapi efek penyusutan locale/resource belum diukur.
