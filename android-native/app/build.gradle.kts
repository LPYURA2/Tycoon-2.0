plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.1.21"
}
android {
    namespace = "org.tycoon2.nativegame"
    compileSdk = 35
    defaultConfig { minSdk = 24; targetSdk = 35; versionCode = 106; versionName = "0.97-native" }
    val stableStore = System.getenv("TYCOON_KEYSTORE_FILE")
    val stablePassword = System.getenv("TYCOON_KEYSTORE_PASSWORD")
    if (!stableStore.isNullOrBlank()) {
        require(!stablePassword.isNullOrBlank()) { "Missing signing password" }
        signingConfigs.getByName("debug").apply {
            storeFile = file(stableStore)
            storePassword = stablePassword
            keyAlias = "tycoon"
            keyPassword = stablePassword
            storeType = "PKCS12"
        }
    }
    buildFeatures { buildConfig = true }
    flavorDimensions += "edition"
    productFlavors {
        create("automotive") { dimension = "edition"; applicationId = "org.tycoon2.automotive"; resValue("string", "app_name", "Automotive Empire") }
        create("technology") { dimension = "edition"; applicationId = "org.tycoon2.technology"; resValue("string", "app_name", "Technology Empire") }
    }
    compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }
    kotlinOptions { jvmTarget = "17" }
    sourceSets.getByName("test").java.srcDir("../tests")
}

dependencies { testImplementation("junit:junit:4.13.2") }

// Preserve exact failing scenario and campaign metrics in CI output.
tasks.withType<org.gradle.api.tasks.testing.Test>().configureEach {
    testLogging {
        events("failed", "standardOut", "standardError")
        exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
        showCauses = true
        showStackTraces = true
    }
}
