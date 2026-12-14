plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "ai.chanakya.astra"; compileSdk = 35
 defaultConfig { applicationId = "ai.chanakya.astra.smartdesk"; minSdk = 26; targetSdk = 35; versionCode = 60; versionName = "6.0" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }; kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("com.google.mediapipe:tasks-genai:0.10.24") }
dependencies { implementation("ai.picovoice:porcupine-android:3.0.3") }
dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.3")
}
