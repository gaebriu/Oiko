plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
    alias(libs.plugins.room)
}

val oikoVersionName = "0.10.0"

android {
    namespace = "com.gaebriu.oiko"
    compileSdk {
        version = release(37) { minorApiLevel = 1 }
    }

    defaultConfig {
        applicationId = "com.gaebriu.oiko"
        minSdk = 33
        targetSdk = 37
        versionCode = 10
        versionName = oikoVersionName
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    // The release key lives outside the repo, in ~/.gradle/gradle.properties (OIKO_RELEASE_*).
    // Every release must use it: Android only accepts updates signed with the same key.
    val releaseStore = providers.gradleProperty("OIKO_RELEASE_STORE_FILE").orNull
    signingConfigs {
        if (releaseStore != null) {
            create("release") {
                storeFile = file(releaseStore)
                storePassword = providers.gradleProperty("OIKO_RELEASE_STORE_PASSWORD").get()
                keyAlias = providers.gradleProperty("OIKO_RELEASE_KEY_ALIAS").get()
                keyPassword = providers.gradleProperty("OIKO_RELEASE_KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        // "Oiko Dev": a separate app, so test data never touches the real one.
        debug {
            applicationIdSuffix = ".dev"
            versionNameSuffix = "-dev"
            manifestPlaceholders["appLabel"] = "Oiko Dev"
        }
        release {
            manifestPlaceholders["appLabel"] = "Oiko"
            if (releaseStore != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
    }
    androidResources {
        generateLocaleConfig = true
    }
    bundle {
        language { enableSplit = false } // the app's language can differ from the phone's, so it needs them all
    }
}

kotlin {
    compilerOptions {
        optIn.add("androidx.compose.material3.ExperimentalMaterial3ExpressiveApi")
        optIn.add("androidx.compose.material3.ExperimentalMaterial3Api")
    }
}

room {
    schemaDirectory("$projectDir/schemas")
}

// ./gradlew exportApk: builds the signed release and copies it to ../apk/oiko-<version>.apk
tasks.register<Copy>("exportApk") {
    dependsOn("assembleRelease")
    from(layout.buildDirectory.dir("outputs/apk/release")) { include("*.apk") }
    into(rootDir.resolve("../apk"))
    val fileName = "oiko-$oikoVersionName.apk" // a local copy: the configuration cache cannot keep script objects
    rename { fileName }
}

dependencies {
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.room.runtime)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.graphics.shapes)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.work.runtime) // Glance asks for 2.7.1, too old for this toolchain
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.junit)
    androidTestImplementation(libs.androidx.test.runner)
}
