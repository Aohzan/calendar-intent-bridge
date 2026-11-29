plugins {
    alias(libs.plugins.android.application)
}

// versionName comes from gradle.properties (set by semantic-release), and
// versionCode is derived from it so that every release upgrades the previous one.
val appVersionName = providers.gradleProperty("appVersionName").get()
val appVersionCode = run {
    val match = requireNotNull(Regex("""(\d+)\.(\d{1,2})\.(\d{1,2})""").matchEntire(appVersionName)) {
        "appVersionName must be X.Y.Z with Y and Z below 100: $appVersionName"
    }
    val (major, minor, patch) = match.destructured.toList().map { it.toInt() }
    major * 10_000 + minor * 100 + patch
}

android {
    namespace = "app.calendarbridge"
    compileSdk = 36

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

    // Kotlin's jvmTarget follows targetCompatibility.
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
}

dependencies {
    implementation(libs.androidx.core)

    testImplementation(libs.junit)
    testImplementation(libs.org.json)
}
