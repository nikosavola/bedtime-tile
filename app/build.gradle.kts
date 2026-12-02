import java.util.Properties

plugins {
  alias(libs.plugins.android.application)
  alias(libs.plugins.compose.compiler)
  alias(libs.plugins.ksp)
}

val keystorePropertiesFile = rootProject.file("keystore.properties")
val keystoreProperties =
  Properties().apply {
    if (keystorePropertiesFile.exists()) keystorePropertiesFile.inputStream().use(::load)
  }

android {
  namespace = "fi.nikosavola.bedtimetile"
  // 37.2 because Compose UI 1.13 compiles against the 37.1 minor APIs. targetSdk stays 37.
  compileSdk { version = release(37) { minorApiLevel = 2 } }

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

  buildFeatures { compose = true }

  lint {
    warningsAsErrors = true
    // Dependabot owns version bumps.
    disable += setOf("GradleDependency", "NewerVersionAvailable", "AndroidGradlePluginVersion")
  }
}

kotlin { compilerOptions { allWarningsAsErrors = true } }

dependencies {
  implementation(platform(libs.compose.bom))
  implementation(libs.compose.material3)
  implementation(libs.compose.ui)
  implementation(libs.compose.ui.tooling.preview)
  implementation(libs.androidx.activity.compose)
  implementation(libs.androidx.lifecycle.runtime.compose)
  debugImplementation(libs.compose.ui.tooling)

  testImplementation(libs.junit)
  testImplementation(libs.kotlin.test)

  implementation(libs.androidx.appfunctions)
  ksp(libs.androidx.appfunctions.compiler)
  // The generated service is written against coroutines, which appfunctions only brings at runtime.
  implementation(libs.kotlinx.coroutines.android)
}
