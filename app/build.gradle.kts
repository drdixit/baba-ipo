import java.util.Properties

plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.plugin.compose")
}

// This file is private and not in git. Without it the app still builds, but cannot load IPOs.
if (file("google-services.json").exists()) apply(plugin = "com.google.gms.google-services")

// The permanent signing key lives outside the project. Only the owner's computer has it.
val signing = Properties().apply {
    val file = File(System.getProperty("user.home"), "Documents/baba-ipo-android-keys/signing.properties")
    if (file.exists()) file.inputStream().use(::load)
}

android {
    namespace = "dev.pages.babaipo"
    compileSdk = 36

    defaultConfig {
        applicationId = "dev.pages.babaipo"
        minSdk = 26
        targetSdk = 36
        versionCode = 8
        versionName = "0.4.4"
        // Tests can point this at a server on this computer.
        val updateUrl = providers.gradleProperty("updateUrl").getOrElse("https://github.com/drdixit/baba-ipo/releases")
        buildConfigField("String", "UPDATE_URL", "\"$updateUrl\"")
        manifestPlaceholders["cleartext"] = updateUrl.startsWith("http:").toString()
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }
    if (!signing.isEmpty) signingConfigs.create("release") {
        storeFile = file(signing.getProperty("storeFile"))
        storePassword = signing.getProperty("password")
        keyAlias = signing.getProperty("alias")
        keyPassword = signing.getProperty("password")
    }
    buildTypes.getByName("release") {
        isMinifyEnabled = true
        isShrinkResources = true
        proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        signingConfig = signingConfigs.findByName("release")
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
}

dependencies {
    val bom = platform("androidx.compose:compose-bom:2026.06.00")
    implementation(bom)
    implementation("androidx.compose.material3:material3")
    implementation("androidx.compose.ui:ui")
    implementation("androidx.activity:activity-compose:1.13.0")
    implementation("androidx.lifecycle:lifecycle-viewmodel-compose:2.9.4")
    implementation("androidx.lifecycle:lifecycle-runtime-compose:2.9.4")
    implementation("androidx.navigation:navigation-compose:2.9.8")
    implementation("androidx.work:work-runtime-ktx:2.11.2")
    implementation(platform("com.google.firebase:firebase-bom:35.3.0"))
    implementation("com.google.firebase:firebase-firestore")
    implementation("org.jetbrains.kotlinx:kotlinx-coroutines-play-services:1.9.0")

    testImplementation("junit:junit:4.13.2")
    androidTestImplementation(bom)
    androidTestImplementation("androidx.compose.ui:ui-test-junit4")
    androidTestImplementation("androidx.test.ext:junit:1.3.0")
    androidTestImplementation("androidx.test:runner:1.7.0")
    debugImplementation("androidx.compose.ui:ui-test-manifest")
}
