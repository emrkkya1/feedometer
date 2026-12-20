plugins {
    id("com.android.application")
    kotlin("android")
    kotlin("kapt")
    kotlin("plugin.compose")
}

val productVersion = providers.gradleProperty("feedometerVersion").get()
require(Regex("(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)\\.(0|[1-9][0-9]*)").matches(productVersion)) { "Use a stable numeric major.minor.patch version" }
val versionParts = productVersion.split('.').map(String::toInt)
require(versionParts[0] in 0..1999 && versionParts[1] in 0..999 && versionParts[2] in 0..999)
val productVersionCode = versionParts[0] * 1_000_000 + versionParts[1] * 1_000 + versionParts[2]
require(productVersionCode > 0) { "Version 0.0.0 cannot be published" }
val signingVariables = listOf("FEEDOMETER_KEYSTORE", "FEEDOMETER_STORE_PASSWORD", "FEEDOMETER_KEY_ALIAS", "FEEDOMETER_KEY_PASSWORD")
val signingValues = signingVariables.associateWith { providers.environmentVariable(it).orNull }
val signingConfigured = signingValues.values.all { !it.isNullOrBlank() }
val isolatedDeviceTests = providers.gradleProperty("isolatedDeviceTests").orNull == "true"
require(signingValues.values.none { !it.isNullOrBlank() } || signingConfigured) { "Provide all four Feedometer signing variables, or none" }

android {
    namespace = "app.feedometer"
    compileSdk = 36
    defaultConfig {
        applicationId = "app.feedometer"
        minSdk = 26
        targetSdk = 36
        versionCode = productVersionCode
        versionName = productVersion
        resValue("string", "app_version", productVersion)
        manifestPlaceholders["appLabel"] = "@string/app_name"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    buildFeatures { compose = true }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    signingConfigs {
        if (signingConfigured) create("production") {
            storeFile = file(signingValues.getValue("FEEDOMETER_KEYSTORE")!!)
            storePassword = signingValues.getValue("FEEDOMETER_STORE_PASSWORD")
            keyAlias = signingValues.getValue("FEEDOMETER_KEY_ALIAS")
            keyPassword = signingValues.getValue("FEEDOMETER_KEY_PASSWORD")
        }
    }
    buildTypes {
        debug {
            if (isolatedDeviceTests) {
                applicationIdSuffix = ".qa"
                manifestPlaceholders["appLabel"] = "Feedometer QA"
            }
        }
        release {
            if (signingConfigured) signingConfig = signingConfigs.getByName("production")
            isMinifyEnabled = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }
    packaging { resources.excludes += "/META-INF/{AL2.0,LGPL2.1}" }
}

tasks.register("verifyVersioning") {
    group = "verification"
    description = "Validate the single product version and Android version code"
    doLast { println("Feedometer $productVersion (Android versionCode $productVersionCode)") }
}

kapt { arguments { arg("room.schemaLocation", "$projectDir/schemas") } }

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.json:json:20240303")
    implementation(project(":core"))
    implementation("androidx.core:core-ktx:1.16.0")
    implementation("androidx.core:core-splashscreen:1.0.1")
    implementation("androidx.activity:activity-compose:1.10.1")
    implementation("androidx.compose.ui:ui:1.7.6")
    implementation("androidx.compose.ui:ui-tooling-preview:1.7.6")
    implementation("androidx.compose.material3:material3:1.3.1")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.8.7")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.8.7")
    implementation("androidx.room:room-runtime:2.7.1")
    implementation("androidx.room:room-ktx:2.7.1")
    kapt("androidx.room:room-compiler:2.7.1")
    implementation("androidx.datastore:datastore-preferences:1.1.4")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-android:1.9.0")
    debugImplementation("androidx.compose.ui:ui-tooling:1.7.6")
    androidTestImplementation("androidx.test.ext:junit:1.2.1")
    androidTestImplementation("androidx.test:runner:1.6.2")
    androidTestImplementation("androidx.room:room-testing:2.7.1")
    androidTestImplementation("androidx.compose.ui:ui-test-junit4:1.7.6")
    debugImplementation("androidx.compose.ui:ui-test-manifest:1.7.6")
}
