plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.ksp)
}

android {
  namespace = "fi.nikosavola.bedtimetile"
  compileSdk = 37

  defaultConfig {
    applicationId = "fi.nikosavola.bedtimetile"
    minSdk = 29
    targetSdk = 37
    versionCode = 1
    versionName = "1.0"
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
    }
  }

  compileOptions {
    sourceCompatibility = JavaVersion.VERSION_17
    targetCompatibility = JavaVersion.VERSION_17
  }

  lint { abortOnError = true }
}

dependencies {
  implementation(libs.androidx.appfunctions)
  ksp(libs.androidx.appfunctions.compiler)
  // The generated service is written against coroutines, which appfunctions only brings at runtime.
  implementation(libs.kotlinx.coroutines.android)
}
