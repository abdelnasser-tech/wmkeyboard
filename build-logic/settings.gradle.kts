// Composite build carrying the convention plugins shared by the library
// modules (currently just wmkeyboard.detekt). Versions here must track
// gradle/libs.versions.toml; they cannot reference it directly because this
// build compiles before the main build's catalog exists.
pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        // Google mirror of Maven Central first: repo.maven.apache.org
        // rate-limits CI runners with 429s and killed two 0.6.9.10
        // assemble jobs before compilation (2026-12-24). Central stays
        // as the fallback.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2") }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    repositories {
        google()
        // Google mirror of Maven Central first: repo.maven.apache.org
        // rate-limits CI runners with 429s and killed two 0.6.9.10
        // assemble jobs before compilation (2026-12-24). Central stays
        // as the fallback.
        maven { url = uri("https://maven-central.storage-download.googleapis.com/maven2") }
        mavenCentral()
        gradlePluginPortal()
    }
}

rootProject.name = "build-logic"
