import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.ksp)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
  Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use(::load)
  }

android {
  namespace = "fi.nikosavola.bedtimetile"
  compileSdk = 37

  defaultConfig {
    applicationId = "fi.nikosavola.bedtimetile"
    minSdk = 29
    targetSdk = 37
    versionCode = 1
    versionName = "1.0.0"
  }

  // A keystore.properties at the repo root (gitignored) signs the release; without it the release
  // build stays unsigned, which is what CI assembles.
  signingConfigs {
    if (keystorePropertiesFile.exists()) {
      create("release") {
        storeFile = file(keystoreProperties.getProperty("storeFile"))
        storePassword = keystoreProperties.getProperty("storePassword")
        keyAlias = keystoreProperties.getProperty("keyAlias")
        keyPassword = keystoreProperties.getProperty("keyPassword")
      }
    }
  }

  buildTypes {
    release {
      isMinifyEnabled = true
      isShrinkResources = true
      proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
      signingConfig = signingConfigs.findByName("release")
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
