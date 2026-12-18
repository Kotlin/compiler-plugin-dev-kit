pluginManagement {
    includeBuild("build-logic")
    includeBuild("plugins")
    repositories {
        gradlePluginPortal()
        mavenCentral()
    }
}

plugins {
    kotlin("compiler.plugin.devkit")
    id("org.jetbrains.kotlinx.artifacts-validator-plugin") version "0.0.2"
}

// The DevKit plugin sets the same property when it applies, but that is too late to stop KGP from
// creating the root `kotlinMultiplatform` publication: the testkit plugin applied by the settings
// plugin above already applied `maven-publish`, so KGP reads the property while
// `kotlin("multiplatform")` applies, before any build script plugin runs. Removing the publication
// later (see DevKitPublication.kt) is enough for publishing, but the artifacts validator captures
// publications when they are created, so it would keep listing the removed one. This build has no
// other Kotlin multiplatform projects, so the property is safe to set on all of them.
gradle.beforeProject {
    extensions.extraProperties.set(
        "kotlin.internal.mpp.createDefaultMultiplatformPublications",
        "false",
    )
}

dependencyResolutionManagement {
    includeBuild("version-resolution")
    versionCatalogs {
        // Gradle already imported this one from the conventional `gradle/libs.versions.toml`, so
        // there is no `from` here - a second one is an error.
        create("libs") {
            // A release build overrides the checked-in `-SNAPSHOT` version; see AGENTS.md.
            providers.environmentVariable("DEVKIT_PUBLISH_VERSION").orNull?.let {
                version("devkit-version", it)
            }
        }
    }
    repositories {
        mavenCentral()
        maven("https://repo.gradle.org/gradle/libs-releases/")
    }
}

include("compiler-plugin-runtime")

include("compiler-plugin-runtime-compat")

include("compiler-plugin-test")

include("compiler-plugin-test-compat")

include("compiler-plugin-test-generator")

include("gradle-plugin-runtime")

rootProject.name = "compiler-plugin-dev-kit"
