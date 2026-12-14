import java.net.URI
plugins {
    id("com.android.application")
    id("org.jetbrains.kotlin.android")
}
android {
    namespace = "in.chanakya.assistance"
    compileSdk = 35
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    kotlinOptions { jvmTarget = "17" }
    buildFeatures { buildConfig = true }
    defaultConfig {
        applicationId = "in.chanakya.assistance"
        val endpoint = providers.environmentVariable("CHANAKYA_API_URL").orElse("").get()
        require(endpoint.isEmpty() || (URI(endpoint).scheme == "https" && !endpoint.contains('"') && !endpoint.contains('\\'))) { "Expected an HTTPS endpoint" }
        buildConfigField("String", "API_URL", "\"" + endpoint + "\"")
        minSdk = 26
        targetSdk = 35
        versionCode = 1
        versionName = "0.1.0"
    }
}

dependencies {
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
