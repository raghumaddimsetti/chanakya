plugins { id("com.android.application"); id("org.jetbrains.kotlin.android") }
android { namespace = "ai.chanakya.astra"; compileSdk = 36
 defaultConfig { applicationId = "ai.chanakya.astra.business"; minSdk = 26; targetSdk = 36; versionCode = 109; versionName = "10.9" }
 compileOptions { sourceCompatibility = JavaVersion.VERSION_17; targetCompatibility = JavaVersion.VERSION_17 }; kotlinOptions { jvmTarget = "17" }
}
dependencies { implementation("com.google.mediapipe:tasks-genai:0.10.24") }
dependencies { implementation("ai.picovoice:porcupine-android:3.0.3") }
dependencies {
    implementation("com.squareup.okhttp3:okhttp:4.12.0")
    implementation("com.google.zxing:core:3.5.3")
}

android {
 flavorDimensions += "channel"
 productFlavors {
  create("pilot") { dimension="channel"; applicationIdSuffix=if (providers.gradleProperty("recovery").isPresent) ".recovery" else if (providers.gradleProperty("preview9").isPresent) ".preview9" else ".testdrive" }
  create("play") {
    dimension="channel"
    resValue("string","account_origin",providers.gradleProperty("astraOrigin").orElse("").get())
  }
 }
}
android.sourceSets.getByName("pilot").java.srcDir("src/testdrive/java")
dependencies { add("playImplementation","com.android.billingclient:billing:8.0.0") }

dependencies {
    testImplementation("junit:junit:4.13.2")
    testImplementation("org.robolectric:robolectric:4.14.1")
}

dependencies {
    add("pilotImplementation", "com.alphacephei:vosk-android:0.3.75@aar")
    add("pilotImplementation", "net.java.dev.jna:jna:5.18.1@aar")
}
dependencies { add("pilotImplementation","com.google.android.gms:play-services-location:21.3.0") }
