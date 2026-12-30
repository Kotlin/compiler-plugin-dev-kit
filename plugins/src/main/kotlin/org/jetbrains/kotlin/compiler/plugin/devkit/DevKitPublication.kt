package org.jetbrains.kotlin.compiler.plugin.devkit

import org.gradle.api.Project
import org.gradle.api.artifacts.Configuration
import org.gradle.api.component.SoftwareComponentFactory
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.the
import org.jetbrains.kotlin.gradle.plugin.HasProject

/**
 * Suppresses the KMP publications that KGP creates automatically. Without this, KGP publishes a
 * `kotlinMultiplatform` root publication whose plain jar is near-empty metadata, under the same
 * coordinates as the publication created by [createDevKitMavenPublication] (see #92, #100).
 *
 * KGP reads the property while `kotlin("multiplatform")` applies, if `maven-publish` is already
 * applied then — as it is in every project of a build with the DevKit settings plugin — or when
 * `maven-publish` applies later, and memoizes the value for the rest of the build. Both callers run
 * this before `applyNeededPlugins` applies `kotlin("multiplatform")`, so KGP never reads the
 * property unset, however early `maven-publish` applies. Only a build script that applies
 * `kotlin("multiplatform")` before the DevKit plugin defeats that: KGP then reads the property
 * before this plugin runs, and [removeKgpMultiplatformPublication] is the fallback.
 */
internal fun Project.suppressKgpDefaultMultiplatformPublications() {
    extensions.extraProperties.set(
        "kotlin.internal.mpp.createDefaultMultiplatformPublications",
        "false",
    )
}

/**
 * Removes the root `kotlinMultiplatform` publication that KGP created before this plugin applied
 * (see [suppressKgpDefaultMultiplatformPublications]), together with the tasks `maven-publish`
 * already registered for it, which it does not unregister on removal.
 *
 * This can only fire when a build script applies `kotlin("multiplatform")` before the DevKit plugin
 * while `maven-publish` is already applied — the settings plugin's testkit applies it to every
 * project. The removal warns, because tools that inspect publications when they are created have
 * already seen the publication it removes.
 */
internal fun Project.removeKgpMultiplatformPublication() {
    plugins.withId("maven-publish") {
        val publications = the<PublishingExtension>().publications
        val rootPublication = publications.findByName("kotlinMultiplatform") ?: return@withId
        logger.warn(
            "KGP created the kotlinMultiplatform publication before the DevKit plugin applied, " +
                "because the build script applies kotlin(\"multiplatform\") before it while maven-publish is " +
                "already applied. The DevKit removed that publication. Apply the DevKit plugin first: " +
                "KGP then never creates it, so tools that inspect publications when they are created " +
                "never see a publication that later disappears.",
        )
        publications.remove(rootPublication)
        tasks
            .matching { it.name.contains("KotlinMultiplatformPublication") }
            .configureEach {
                enabled = false
            }
    }
}

context(_: HasProject)
internal fun createDevKitMavenPublication(
    softwareComponentFactory: SoftwareComponentFactory,
    apiElements: Configuration,
    runtimeElements: Configuration,
    sourcesElements: Configuration,
) {
    val component = softwareComponentFactory.adhoc("devkit")
    project.components.add(component)
    component.addVariantsFromConfiguration(apiElements) { mapToMavenScope("compile") }
    component.addVariantsFromConfiguration(runtimeElements) { mapToMavenScope("runtime") }
    // Sources publish as the `-sources` classifier artifact only, with no Maven scope.
    component.addVariantsFromConfiguration(sourcesElements) {}
    project.plugins.withId("maven-publish") {
        project.the<PublishingExtension>().publications.create<MavenPublication>("maven") {
            from(component)
        }
    }
}
