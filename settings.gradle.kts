pluginManagement {
    repositories {
        google {
            content {
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
                includeGroupByRegex("androidx.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}
plugins {
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}
dependencyResolutionManagement {
    repositoriesMode.set(RepositoriesMode.FAIL_ON_PROJECT_REPOS)
    repositories {
        google()
        mavenCentral()
    }
}

rootProject.name = "Backup Verifier"
include(":app")
include(
    ":core:model", ":core:designsystem", ":core:hashing", ":core:storage", ":core:data", ":core:work",
    ":feature:manifest", ":feature:scan", ":feature:results", ":feature:delete", ":feature:trash", ":feature:log",
    ":baselineprofile", ":benchmark",
)
 