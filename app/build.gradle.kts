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
        // Shared APKs carry an empty key. Private developer builds may opt in explicitly.
        val personalBuildKey = providers.environmentVariable("CHANAKYA_EMBED_PRIVATE_KEY").orElse("false").get() == "true"
        val geminiKey = if (personalBuildKey) providers.environmentVariable("GEMINI_API_KEY").orElse("").get() else ""
        require(geminiKey.matches(Regex("[A-Za-z0-9_-]*")))
        buildConfigField("String", "GEMINI_API_KEY", "\"" + geminiKey + "\"")
        minSdk = 26
        targetSdk = 35
        versionCode = 8
        versionName = "0.7.1"
    }
}

dependencies {
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
