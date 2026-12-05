plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}
android {
  namespace = "com.mozakra"
  compileSdk { version = release(36) { minorApiLevel = 1 } }
  defaultConfig {
    applicationId = "com.mozakra.app"
    minSdk = 24
    targetSdk = 36
    versionCode = 1
    versionName = "0.1"
    // Screenshot builds hide the ad banner (CI sets NO_ADS=1). Store builds always show ads.
    buildConfigField("boolean", "NO_ADS", (System.getenv("NO_ADS") == "1").toString())
  }
  signingConfigs {
    create("debugConfig") {
      storeFile = file("${rootDir}/debug.keystore")
      storePassword = "android"
      keyAlias = "androiddebugkey"
      keyPassword = "android"
    }
  }
  signingConfigs {
    // Release key comes from CI secrets only. Never commit it. It is permanent: do not rotate.
    val ks = System.getenv("RELEASE_KEYSTORE")
    if (ks != null) {
      create("release") {
        storeFile = file(ks)
        storePassword = System.getenv("RELEASE_STORE_PASSWORD")
        keyAlias = System.getenv("RELEASE_KEY_ALIAS")
        keyPassword = System.getenv("RELEASE_STORE_PASSWORD")
      }
    }
  }
  buildTypes {
    debug { signingConfig = signingConfigs.getByName("debugConfig") }
    release {
      signingConfigs.findByName("release")?.let { signingConfig = it }
      // Two ABIs, not one: a 64-bit-only APK refuses to install on a 32-bit phone, and the failure
      // reads as "the package appears to be invalid" rather than as a compatibility message.
      ndk { abiFilters += listOf("arm64-v8a", "armeabi-v7a") }
    }
  }
  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures { compose = true; buildConfig = true }
  lint { abortOnError = false }
}
dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.play.services.ads)
}
