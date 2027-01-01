// Top-level build file for ChessMe multi-module Android project.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.jvm) apply false
    alias(libs.plugins.compose.compiler) apply false
    alias(libs.plugins.kotlin.serialization) apply false
}

// Content validation replays the candidate before it replaces the last verified edition.
subprojects {
    val fixtures = rootProject.file(providers.gradleProperty("academyFixtures").getOrElse("scripts/data"))
    tasks.withType<Test>().configureEach {
        systemProperty("academyFixtures", fixtures.absolutePath)
        inputs.files(fixtures.resolve("content.json.gz"), fixtures.resolve("legal.tsv.gz"),
            rootProject.file("scripts/data/puzzles_cc0.csv"))
    }
}
