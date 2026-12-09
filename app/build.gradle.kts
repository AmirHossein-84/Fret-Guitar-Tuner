plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.kotlin.compose)
}

val releaseKeystore = providers.environmentVariable("KEYSTORE_PATH")
val releaseStorePassword = providers.environmentVariable("STORE_PASSWORD")
val releaseKeyPassword = providers.environmentVariable("KEY_PASSWORD")
val releaseKeyAlias = providers.environmentVariable("KEY_ALIAS").orElse("upload")

android {
  namespace = "com.example"
  compileSdk { version = release(36) { minorApiLevel = 1 } }

  defaultConfig {
    applicationId = "com.aistudio.frettuner.qxvmrk"
    minSdk = 26
    targetSdk = 36
    versionCode = providers.environmentVariable("FRET_VERSION_CODE").orNull?.toInt() ?: 1
    versionName = providers.environmentVariable("FRET_VERSION_NAME").orElse("1.0.0").get()

    testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
  }

  signingConfigs {
    if (releaseKeystore.isPresent) {
      create("githubRelease") {
        storeFile = file(releaseKeystore.get())
        storePassword = releaseStorePassword.get()
        keyAlias = releaseKeyAlias.get()
        keyPassword = releaseKeyPassword.get()
      }
    }
  }

  buildTypes {
    release {
      signingConfig = signingConfigs.findByName("githubRelease")
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
    }
    debug {
      val studioDebugKey = rootProject.file("debug.keystore")
      if (studioDebugKey.isFile) {
        signingConfig = signingConfigs.getByName("debug").apply { storeFile = studioDebugKey }
      }
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_11
    targetCompatibility = JavaVersion.VERSION_11
  }
  buildFeatures {
    compose = true
    buildConfig = true
  }
  testOptions { unitTests { isIncludeAndroidResources = true } }
  dependenciesInfo {
    includeInApk = false
    includeInBundle = true
  }
}

dependencies {
  implementation(platform(libs.androidx.compose.bom))
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.compose.material.icons.core)
  implementation(libs.androidx.compose.material.icons.extended)
  implementation(libs.androidx.compose.material3)
  implementation(libs.androidx.compose.ui)
  implementation(libs.androidx.compose.ui.graphics)
  implementation(libs.androidx.compose.ui.tooling.preview)
  implementation(libs.androidx.core.ktx)
  implementation(libs.androidx.datastore.preferences)
  implementation(libs.androidx.lifecycle.runtime.compose)
  implementation(libs.androidx.lifecycle.runtime.ktx)
  implementation(libs.androidx.lifecycle.viewmodel.compose)
  implementation(libs.androidx.navigation.compose)

  implementation(libs.kotlinx.coroutines.android)
  implementation(libs.kotlinx.coroutines.core)
  testImplementation(platform(libs.androidx.compose.bom))
  testImplementation(libs.androidx.compose.ui.test.junit4)
  testImplementation(libs.androidx.core)
  testImplementation(libs.androidx.junit)
  testImplementation(libs.junit)
  testImplementation(libs.kotlinx.coroutines.test)
  testImplementation(libs.robolectric)
  androidTestImplementation(platform(libs.androidx.compose.bom))
  androidTestImplementation(libs.androidx.compose.ui.test.junit4)
  androidTestImplementation(libs.androidx.espresso.core)
  androidTestImplementation(libs.androidx.junit)
  androidTestImplementation(libs.androidx.runner)
  debugImplementation(libs.androidx.compose.ui.test.manifest)
  debugImplementation(libs.androidx.compose.ui.tooling)
}
