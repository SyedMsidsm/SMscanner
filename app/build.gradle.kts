import org.gradle.api.tasks.bundling.AbstractArchiveTask
import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val versionProps = Properties().apply {
    rootProject.file("version.properties").inputStream().use { load(it) }
}
val appVersionCode = versionProps.getProperty("versionCode").trim().toInt()
val appVersionName = versionProps.getProperty("versionName").trim()

val keystoreProps = Properties().apply {
    val file = rootProject.file("keystore.properties")
    if (file.exists()) {
        file.inputStream().use { load(it) }
    }
}

fun signingValue(envName: String, propName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProps.getProperty(propName)?.takeIf { it.isNotBlank() }

val releaseStoreFile = signingValue("KEYSTORE_PATH", "storeFile")
val releaseStorePassword = signingValue("KEYSTORE_PASSWORD", "storePassword")
val releaseKeyAlias = signingValue("KEY_ALIAS", "keyAlias")
val releaseKeyPassword = signingValue("KEY_PASSWORD", "keyPassword")
val hasReleaseSigning = listOf(
    releaseStoreFile,
    releaseStorePassword,
    releaseKeyAlias,
    releaseKeyPassword,
).all { it != null }
val fdroidUnsigned = (findProperty("fdroidUnsigned") as String?)?.toBoolean() == true

android {
    namespace = "io.github.syedmsidsm.smscanner"
    compileSdk {
        version = release(libs.versions.compileSdk.get().toInt()) {
            minorApiLevel = 2
        }
    }

    defaultConfig {
        applicationId = "io.github.syedmsidsm.smscanner"
        minSdk = libs.versions.minSdk.get().toInt()
        targetSdk = libs.versions.targetSdk.get().toInt()
        versionCode = appVersionCode
        versionName = appVersionName

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"

        ndk {
            abiFilters += listOf("arm64-v8a", "armeabi-v7a")
        }
    }

    flavorDimensions += "store"
    productFlavors {
        create("github") {
            dimension = "store"
            buildConfigField("boolean", "IS_GITHUB_FLAVOR", "true")
        }
        create("fdroid") {
            dimension = "store"
            buildConfigField("boolean", "IS_GITHUB_FLAVOR", "false")
        }
    }

    signingConfigs {
        create("release") {
            if (hasReleaseSigning) {
                storeFile = file(releaseStoreFile!!)
                storePassword = releaseStorePassword
                keyAlias = releaseKeyAlias
                keyPassword = releaseKeyPassword
            }
        }
    }

    buildTypes {
        debug {
            applicationIdSuffix = ".debug"
            versionNameSuffix = "-debug"
            resValue("string", "app_name", "SMscanner (debug)")
        }
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            signingConfig = if (hasReleaseSigning) signingConfigs.getByName("release") else null
            resValue("string", "app_name", "SMscanner")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    buildFeatures {
        compose = true
        buildConfig = true
        resValues = true
    }

    lint {
        abortOnError = true
        warningsAsErrors = false
        checkReleaseBuilds = true
    }

    // Omit Google's encrypted SigningBlock dependency metadata for F-Droid & reproducible builds (Block 14)
    dependenciesInfo {
        includeInApk = false
        includeInBundle = false
    }

    testOptions {
        unitTests.isReturnDefaultValues = true
        unitTests.all { test ->
            val flavor = if (test.name.contains("Fdroid", ignoreCase = true)) "fdroidDebug" else "githubDebug"
            val mergeTask = "merge${flavor.replaceFirstChar { it.uppercase() }}Assets"
            test.dependsOn(mergeTask)
            test.classpath += files(layout.buildDirectory.dir("intermediates/assets/$flavor/$mergeTask"))
        }
    }

    packaging {
        jniLibs {
            useLegacyPackaging = true
        }
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// Reproducible archive timestamps and ordering (SPEC Block 14 step 4)
tasks.withType<AbstractArchiveTask>().configureEach {
    isPreserveFileTimestamps = false
    isReproducibleFileOrder = true
}

// Fail clearly if a release APK/bundle is requested without signing config (SPEC 11.4, Block 0 step 4).
// F-Droid's own build server passes -PfdroidUnsigned=true to build an unsigned fdroidRelease APK.
gradle.taskGraph.whenReady {
    val releaseBuildRegex = Regex("^(assemble|bundle|package)(Github|Fdroid)Release$")
    val githubReleaseRegex = Regex("^(assemble|bundle|package)GithubRelease$")
    val wantsRelease = allTasks.any { task ->
        task.project == project && releaseBuildRegex.matches(task.name)
    }
    val wantsGithubRelease = allTasks.any { task ->
        task.project == project && githubReleaseRegex.matches(task.name)
    }
    if (wantsRelease && !hasReleaseSigning && !(fdroidUnsigned && !wantsGithubRelease)) {
        throw GradleException(
            "Release signing is not configured. Provide KEYSTORE_PATH, KEYSTORE_PASSWORD, KEY_ALIAS, and KEY_PASSWORD " +
                "environment variables (or a gitignored keystore.properties file). Release builds never fall back to the debug key.",
        )
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.graphics)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.compose.foundation)

    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)

    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.work.runtime.ktx)

    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.kotlinx.serialization.json)

    // Block 1 winning OCR engines (decision D26)
    implementation(libs.tesseract4android)
    "githubImplementation"(libs.mlkit.text.recognition)

    // Block 2 CameraX & EXIF orientation
    implementation(libs.androidx.camera.core)
    implementation(libs.androidx.camera.camera2)
    implementation(libs.androidx.camera.lifecycle)
    implementation(libs.androidx.camera.view)
    implementation(libs.androidx.exifinterface)

    // Block 3 OpenCV page-edge detection (Apache-2.0) & Google Document Scanner (GitHub flavor only)
    implementation(libs.opencv)
    "githubImplementation"(libs.mlkit.document.scanner)

    // Block 6 PDF generation (Apache-2.0, works on both GitHub and F-Droid)
    implementation(libs.pdfbox.android)
    implementation(libs.zxing.core)

    // Block 20 On-device translation (GitHub flavor only; F-Droid stays 100% Google-free)
    "githubImplementation"(libs.mlkit.translate)

    // Block 26 Copy to Google Drive (GitHub flavor only; Google Identity Services drive.file scope, SPEC S10)
    "githubImplementation"(libs.play.services.auth)

    debugImplementation(libs.androidx.compose.ui.tooling)
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.androidx.test.junit)
    androidTestImplementation(libs.androidx.test.espresso.core)
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.room.testing)
}
