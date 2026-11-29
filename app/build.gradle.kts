plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
}

// versionName comes from gradle.properties (set by semantic-release), and
// versionCode is derived from it so that every release upgrades the previous one.
val appVersionName = providers.gradleProperty("appVersionName").get()
val appVersionCode = appVersionName.split(".").map { it.toInt() }.let { (major, minor, patch) ->
    require(minor < 100 && patch < 100) { "Minor and patch must be below 100: $appVersionName" }
    major * 10_000 + minor * 100 + patch
}

android {
    namespace = "app.calendarbridge"
    compileSdk = 34

    defaultConfig {
        applicationId = "app.calendarbridge"
        minSdk = 26
        targetSdk = 34
        versionCode = appVersionCode
        versionName = appVersionName
    }

    signingConfigs {
        // The release keystore comes from the environment (CI secrets). Without
        // it, assembleRelease builds an unsigned APK.
        val keystorePath = providers.environmentVariable("KEYSTORE_PATH").orNull
        if (keystorePath != null) {
            create("release") {
                storeFile = file(keystorePath)
                storePassword = providers.environmentVariable("KEYSTORE_PASSWORD").get()
                keyAlias = providers.environmentVariable("KEY_ALIAS").get()
                keyPassword = providers.environmentVariable("KEY_PASSWORD").get()
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
}

dependencies {
    implementation(libs.androidx.core)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
