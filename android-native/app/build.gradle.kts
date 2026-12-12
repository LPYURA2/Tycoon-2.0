plugins {
    id("com.android.application") version "8.7.3"
    id("org.jetbrains.kotlin.android") version "2.1.21"
}
android {
    namespace = "org.tycoon2.nativegame"
    compileSdk = 35
    defaultConfig { minSdk = 24; targetSdk = 35; versionCode = 18; versionName = "0.9.9-native" }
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
