# Tool and Library Versions

Checked on **2026-11-27** against official upstream feeds (`services.gradle.org`, Google Maven `dl.google.com/dl/android/maven2`, and Maven Central `repo1.maven.org/maven2`). All versions below are the newest **stable** releases (no alpha, beta, or RC versions).

| Component | Version | Source |
| --- | --- | --- |
| Gradle | `9.9.2` | `https://services.gradle.org/versions/current` |
| Android Gradle Plugin (AGP) | `9.5.3` | Google Maven (`com.android.tools.build:gradle`) |
| Kotlin | `2.4.21` | Maven Central (`org.jetbrains.kotlin:kotlin-gradle-plugin`) |
| KSP | `2.3.14` | Maven Central (`com.google.devtools.ksp:symbol-processing-gradle-plugin`) |
| Android `compileSdk` / `targetSdk` | `37.2` / `37` | Installed Android SDK `android-37.2` (required by Compose BOM `2026.11.01`) |
| Android `minSdk` | `26` | SPEC 4.2 (Android 8.0) |
| Jetpack Compose BOM | `2026.11.01` | Google Maven (`androidx.compose:compose-bom`) |
| `androidx.core:core-ktx` | `1.19.1` | Google Maven |
| `androidx.core:core-splashscreen` | `1.2.0` | Google Maven |
| `androidx.activity:activity-compose` | `1.13.0` | Google Maven |
| `androidx.fragment:fragment-ktx` | `1.9.1` | Google Maven |
| `androidx.lifecycle:*` | `2.11.1` | Google Maven |
| `androidx.navigation:navigation-compose` | `2.10.2` | Google Maven |
| `androidx.room:*` | `2.8.5` | Google Maven |
| `androidx.datastore:datastore-preferences` | `1.3.0` | Google Maven |
| `androidx.work:work-runtime-ktx` | `2.12.0` | Google Maven |
| `kotlinx-coroutines-*` | `1.11.0` | Maven Central |
| `kotlinx-serialization-json` | `1.13.0` | Maven Central |
| `cz.adaptech.tesseract4android:tesseract4android` | `4.9.0` | JitPack (`adaptech-cz/Tesseract4Android`) |
| `com.google.mlkit:text-recognition` *(GitHub only)* | `16.0.1` | Google Maven |
| `androidx.camera:camera-*` (CameraX) | `1.7.0` | Google Maven |
| `androidx.exifinterface:exifinterface` | `1.4.2` | Google Maven |
| `org.opencv:opencv` | `4.14.0` | Maven Central (Apache-2.0) |
| `com.google.android.gms:play-services-mlkit-document-scanner` *(GitHub only)* | `16.0.0` | Google Maven |
| `junit:junit` | `4.13.2` | Maven Central |
| `androidx.test.ext:junit` | `1.3.0` | Google Maven |
| `androidx.test.espresso:espresso-core` | `3.7.0` | Google Maven |
