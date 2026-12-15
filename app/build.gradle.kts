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
        val geminiKey = providers.environmentVariable("GEMINI_API_KEY").orElse("").get().trim()
        buildConfigField("String", "GEMINI_API_KEY", groovy.json.JsonOutput.toJson(geminiKey))
        minSdk = 26
        targetSdk = 35
        versionCode = 14
        versionName = "0.8.1"
    }
}

val modelAssets = layout.buildDirectory.dir("generated/wakeAssets")
val prepareWakeModel by tasks.registering(Exec::class) {
    val script = rootProject.file("tools/wake_model.py")
    inputs.file(script)
    outputs.dir(modelAssets)
    commandLine("python3", script, modelAssets.get().asFile)
}
android.sourceSets["main"].assets.srcDir(modelAssets)
tasks.named("preBuild") { dependsOn(prepareWakeModel) }

dependencies {
    implementation("com.alphacephei:vosk-android:0.3.75@aar")
    implementation("net.java.dev.jna:jna:5.18.1@aar")
    testImplementation("junit:junit:4.13.2")
    implementation("androidx.activity:activity-ktx:1.9.3")
    implementation("androidx.camera:camera-camera2:1.4.2")
    implementation("androidx.camera:camera-lifecycle:1.4.2")
    implementation("androidx.camera:camera-view:1.4.2")
    implementation("com.google.android.gms:play-services-code-scanner:16.1.0")
}
