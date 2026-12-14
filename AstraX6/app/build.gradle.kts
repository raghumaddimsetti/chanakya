plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "ai.chanakya.astra"; compileSdk = 35
 defaultConfig { applicationId = "ai.chanakya.astra"; minSdk = 26; targetSdk = 35; versionCode = 11; versionName = "0.11" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }; kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("com.google.mediapipe:tasks-genai:0.10.24") }
dependencies { implementation("ai.picovoice:porcupine-android:3.0.3") }
