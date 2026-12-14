plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "ai.chanakya.astra"; compileSdk = 35
 defaultConfig { applicationId = "ai.chanakya.astra"; minSdk = 26; targetSdk = 35; versionCode = 8; versionName = "0.8" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }; kotlinOptions { jvmTarget = "17" }
}
