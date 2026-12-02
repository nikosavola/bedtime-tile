// AGP 9's built-in Kotlin would otherwise compile with whatever Kotlin it bundles. Pin ours so the
// compose compiler plugin, which must match exactly, stays aligned. A literal because the version
// catalog isn't available this early; keep in sync with `kotlin` in gradle/libs.versions.toml.
buildscript { dependencies { classpath("org.jetbrains.kotlin:kotlin-gradle-plugin:2.5.0") } }

plugins {
  alias(libs.plugins.android.application) apply false
  // No kotlin.android: AGP 9's built-in Kotlin errors on a duplicate `kotlin` extension.
  alias(libs.plugins.compose.compiler) apply false
  alias(libs.plugins.ktfmt) apply false
  alias(libs.plugins.ktlint) apply false
  alias(libs.plugins.detekt) apply false
  alias(libs.plugins.ksp) apply false
}

// On the root project too, so ktfmtFormat/ktfmtCheck cover this file and settings.gradle.kts.
apply(plugin = "com.ncorti.ktfmt.gradle")

configure<com.ncorti.ktfmt.gradle.KtfmtExtension> { googleStyle() }

subprojects {
  apply(plugin = "com.ncorti.ktfmt.gradle")
  apply(plugin = "org.jlleitschuh.gradle.ktlint")
  // dev.detekt 2.0 is a pre-release, picked because it's the first line compatible with Gradle 9.
  apply(plugin = "dev.detekt")

  configure<com.ncorti.ktfmt.gradle.KtfmtExtension> { googleStyle() }

  // AGP 9's built-in Kotlin registers no KGP source sets, so ktfmt needs an explicit tree.
  tasks.register<com.ncorti.ktfmt.gradle.tasks.KtfmtCheckTask>("ktfmtCheckKotlin") {
    source(fileTree("src") { include("**/*.kt") })
  }
  tasks.register<com.ncorti.ktfmt.gradle.tasks.KtfmtFormatTask>("ktfmtFormatKotlin") {
    source(fileTree("src") { include("**/*.kt") })
  }

  // An empty source tree makes the ktfmt tasks NO-SOURCE and passes silently, so fail loudly.
  tasks.register("ktfmtSourcesNotEmpty") {
    val sources = fileTree("src") { include("**/*.kt") }
    doLast { check(!sources.isEmpty) { "ktfmt matched no .kt files in ${project.path}/src" } }
  }

  configure<dev.detekt.gradle.extensions.DetektExtension> {
    buildUponDefaultConfig = true
    parallel = true
    config.setFrom(files(rootProject.layout.projectDirectory.file("config/detekt/detekt.yml")))
  }

  // Same empty-source-set problem as ktfmt above, so point detekt at an explicit tree too.
  tasks.withType<dev.detekt.gradle.Detekt> { setSource(fileTree("src") { include("**/*.kt") }) }
}

tasks.register("formatAll") {
  group = "formatting"
  description = "Auto-format the Kotlin codebase with ktfmt and ktlint"
  dependsOn("ktfmtFormat", ":app:ktfmtFormatScripts", ":app:ktfmtFormatKotlin", ":app:ktlintFormat")
}

// No Android Lint here: it needs a resolved SDK and stays runnable as :app:lintDebug.
tasks.register("lintAll") {
  group = "verification"
  description = "Run ktfmt, ktlint and detekt checks"
  dependsOn(
    "ktfmtCheck",
    ":app:ktfmtCheckScripts",
    ":app:ktfmtSourcesNotEmpty",
    ":app:ktfmtCheckKotlin",
    ":app:ktlintCheck",
    ":app:detekt",
  )
}

tasks.register("clean", Delete::class) { delete(rootProject.layout.buildDirectory) }
