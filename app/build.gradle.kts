import java.time.Duration

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hilt)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.androidx.baselineprofile)
    alias(libs.plugins.roborazzi)
    alias(libs.plugins.room)
}

android {
    namespace = "com.heckmannch.birthdaybuddy"
    compileSdk = 37

    defaultConfig {
        applicationId = "com.heckmannch.birthdaybuddy"
        minSdk = 28
        targetSdk = 37
        versionCode = 56
        versionName = "2.19.0.1"

        testInstrumentationRunner = "com.heckmannch.birthdaybuddy.HiltTestRunner"
    }

    sourceSets {
        named("main") {
            res.directories += listOf("src/main/res", "src/main/res-messenger")
        }
        named("androidTest") {
            assets.directories += "schemas"
        }
    }


    @Suppress("UnstableApiUsage")
    androidResources {
        localeFilters += listOf("en", "de")
    }
    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
            // Safe to exclude: no kotlin-reflect dependency; saves ~3 KB APK size
            excludes += "**/*.kotlin_module"
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    lint {
        disable += "NewerVersionAvailable"
        disable += "GradleDependency"
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    compileSdkMinor = 2
}

room {
    schemaDirectory("$projectDir/schemas")
}

val configuredTestForks = providers.gradleProperty("testMaxParallelForks").orNull?.toIntOrNull()
val excludePlayStoreTests = providers.gradleProperty("excludePlayStoreTests").orNull == "true"
val isCiBuild = providers.environmentVariable("CI").orNull == "true"

tasks.withType<Test>().configureEach {
    timeout.set(Duration.ofMinutes(10))
    maxHeapSize = "2048m"
    maxParallelForks = configuredTestForks
        ?: (Runtime.getRuntime().availableProcessors() / 2).coerceIn(1, 4)
    if (excludePlayStoreTests) {
        filter {
            excludeTestsMatching("com.heckmannch.birthdaybuddy.screenshot.playstore.*")
        }
    }
    testLogging {
        if (isCiBuild) {
            events("skipped", "failed")
        } else {
            events("started", "passed", "skipped", "failed")
        }
        showStandardStreams = !isCiBuild
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
    }
}

dependencies {
    // Baseline Profile
    baselineProfile(project(":baselineprofile"))
    implementation(libs.androidx.profileinstaller)

    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.activity.compose)
    implementation(libs.bundles.compose.ui.core)
    implementation(libs.bundles.compose.adaptive)
    implementation(libs.bundles.navigation3)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.core.splashscreen)
    implementation(libs.bundles.lifecycle)
    implementation(libs.bundles.room)
    implementation(libs.coil.compose)
    implementation(libs.bundles.glance)
    implementation(libs.haze)
    implementation(libs.haze.blur)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.material)
    implementation(libs.material.color.utilities)
    implementation(libs.kotlinx.serialization.json)

    // Coroutines
    implementation(libs.kotlinx.coroutines.core)

    // Hilt
    implementation(libs.hilt.android)
    ksp(libs.hilt.compiler)
    implementation(libs.androidx.hilt.navigation.compose)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)

    // AppFunctions (Android AI agent integration, API 36+)
    implementation(libs.androidx.appfunctions)
    ksp(libs.androidx.appfunctions.compiler)

    ksp(libs.androidx.room.compiler)

    // Unit-Tests & Mocking: Mockito für Standard-Unit-Tests, MockK für statische Mocks (mockkStatic) & Object-Mocks
    testImplementation(libs.bundles.testing.unit)
    testImplementation(libs.mockito.kotlin)

    // Screenshot Tests mit Roborazzi (JVM-basiert, kein Emulator nötig)
    testImplementation(libs.bundles.testing.roborazzi)
    testImplementation(platform(libs.androidx.compose.bom))
    testImplementation(libs.androidx.compose.ui.test.junit4)

    // Instrumented Tests
    androidTestImplementation(platform(libs.androidx.compose.bom))
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.rules)
    androidTestImplementation(libs.androidx.room.testing)
    // Instrumented Mocking auf ART (Dexmaker / ByteBuddy Android)
    androidTestImplementation(libs.mockito.android)
    androidTestImplementation(libs.mockito.kotlin)
    androidTestImplementation(libs.truth)
    androidTestImplementation(libs.kotlinx.coroutines.test)
    androidTestImplementation(libs.hilt.android.testing)
    kspAndroidTest(libs.hilt.compiler)

    // Ensure KSP uses matching Kotlin metadata library version for Hilt compiler compatibility
    ksp(libs.kotlin.metadata.jvm)
    kspAndroidTest(libs.kotlin.metadata.jvm)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    debugImplementation(libs.androidx.compose.ui.tooling)
}

configurations.all {
    resolutionStrategy.eachDependency {
        if ((requested.group == "org.jetbrains.kotlin") && (requested.name == "kotlin-metadata-jvm")) {
            useVersion(libs.versions.kotlin.get())
        }
    }
}

ksp {
    arg("appfunctions:aggregateAppFunctions", "true")
}

kotlin {
    jvmToolchain(17)
}

