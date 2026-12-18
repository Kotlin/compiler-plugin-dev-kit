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
 * KGP runs its publishing setup while `kotlin("multiplatform")` is being applied: it waits only for
 * `maven-publish`, then reads this property, and `PropertiesBuildService` memoizes the value for
 * the rest of the build. So this apply-time value is only picked up when `maven-publish` applies
 * after this plugin; when it applies earlier (as in this repo, where the testkit plugin pre-applies
 * it to every project), the root publication already exists by the time this plugin applies, and
 * [removeKgpMultiplatformPublication] removes it. A build that must prevent the creation outright
 * (this repo does, so that the artifacts validator does not capture the publication before it is
 * removed) sets the property in the settings phase, before any build script plugin can apply.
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
 */
internal fun Project.removeKgpMultiplatformPublication() {
    plugins.withId("maven-publish") {
        val publications = the<PublishingExtension>().publications
        val rootPublication = publications.findByName("kotlinMultiplatform") ?: return@withId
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
