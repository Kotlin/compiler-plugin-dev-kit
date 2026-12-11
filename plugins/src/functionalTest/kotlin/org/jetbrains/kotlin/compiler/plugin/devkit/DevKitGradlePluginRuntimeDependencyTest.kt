package org.jetbrains.kotlin.compiler.plugin.devkit

import com.autonomousapps.kit.AbstractGradleProject
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.BuildScript
import com.autonomousapps.kit.gradle.BuildscriptBlock
import com.autonomousapps.kit.gradle.Dependency
import com.autonomousapps.kit.gradle.Repository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner

private const val DEVKIT_GROUP = "org.jetbrains.kotlin.compiler.plugin.devkit"
private const val RUNTIME_ARTIFACT = "gradle-plugin-runtime"

class DevKitGradlePluginRuntimeDependencyTest : AbstractGradleProject() {
    override fun newGradleProjectBuilder(dslKind: GradleProject.DslKind): GradleProject.Builder =
        GradleProject.Builder(rootDir.resolve("root").toFile(), dslKind)

    override fun newGradleProjectBuilder(): GradleProject.Builder =
        newGradleProjectBuilder(GradleProject.DslKind.KOTLIN)

    @Test
    fun `exposes gradle-plugin-runtime in apiElements and runtimeElements by default`() {
        val projectDir = buildPluginProject(addRuntimeDependency = true)

        val moduleMetadata =
            projectDir.resolve("build/publications/pluginMaven/module.json").readText()
        val pom = projectDir.resolve("build/publications/pluginMaven/pom-default.xml").readText()

        val apiElements = variantBlock(moduleMetadata, "apiElements")
        val runtimeElements = variantBlock(moduleMetadata, "runtimeElements")

        assertTrue(
            apiElements.contains("\"module\": \"$RUNTIME_ARTIFACT\""),
            "Expected $RUNTIME_ARTIFACT in apiElements variant:\n$apiElements",
        )
        assertTrue(
            runtimeElements.contains("\"module\": \"$RUNTIME_ARTIFACT\""),
            "Expected $RUNTIME_ARTIFACT in runtimeElements variant:\n$runtimeElements",
        )
        assertTrue(
            pomDependencyBlock(pom, RUNTIME_ARTIFACT).contains("<scope>compile</scope>"),
            "Expected compile scope for $RUNTIME_ARTIFACT in POM:\n$pom",
        )
        assertFalse(
            apiElements.contains("\"module\": \"kotlin-gradle-plugin-api\""),
            "Expected kotlin-gradle-plugin-api to remain compileOnly, not in apiElements:\n$apiElements",
        )
        assertFalse(
            runtimeElements.contains("\"module\": \"kotlin-gradle-plugin-api\""),
            "Expected kotlin-gradle-plugin-api to remain compileOnly, not in runtimeElements:\n$runtimeElements",
        )
    }

    @Test
    fun `omits gradle-plugin-runtime when addRuntimeDependency is false`() {
        val projectDir = buildPluginProject(addRuntimeDependency = false)

        val moduleMetadata =
            projectDir.resolve("build/publications/pluginMaven/module.json").readText()
        val pom = projectDir.resolve("build/publications/pluginMaven/pom-default.xml").readText()

        assertFalse(
            moduleMetadata.contains("\"module\": \"$RUNTIME_ARTIFACT\""),
            "Expected $RUNTIME_ARTIFACT to be absent from module metadata:\n$moduleMetadata",
        )
        assertFalse(
            pom.contains("<artifactId>$RUNTIME_ARTIFACT</artifactId>"),
            "Expected $RUNTIME_ARTIFACT to be absent from POM:\n$pom",
        )
    }

    private fun buildPluginProject(addRuntimeDependency: Boolean): File {
        val project =
            newGradleProjectBuilder()
                .withRootProject {
                    withSettingsScript { rootProjectName = "sample-gradle-plugin" }
                    buildScript =
                        BuildScript.Builder()
                            .apply {
                                buildscript =
                                    BuildscriptBlock(
                                        (Repository.FUNC_TEST_INCLUDED_BUILDS +
                                                Repository.DEFAULT_PLUGINS)
                                            .toMutableList(),
                                        mutableListOf(
                                            Dependency(
                                                "classpath",
                                                "$DEVKIT_GROUP:plugins:$PLUGIN_UNDER_TEST_VERSION",
                                            ),
                                            Dependency(
                                                "classpath",
                                                "org.jetbrains.kotlin:kotlin-gradle-plugin:${kotlinPluginVersion()}",
                                            ),
                                        ),
                                    )
                                withKotlin(
                                    """
                                    |apply(plugin = "maven-publish")
                                    |apply(plugin = "$DEVKIT_GROUP.gradle-plugin")
                                    |
                                    |group = "com.example"
                                    |version = "1.0.0"
                                    |
                                    |extensions.configure<org.jetbrains.kotlin.compiler.plugin.devkit.GradlePluginConfigExtension>("pluginDevKit") {
                                    |    pluginId.set("com.example.plugin")
                                    |    compilerPlugin("com.example:compiler-plugin:1.0.0")
                                    |    addRuntimeDependency.set($addRuntimeDependency)
                                    |}
                                    """
                                        .trimMargin()
                                )
                            }
                            .build()
                }
                .write()

        writeFunctionalTestPublishingStub(project.rootDir)

        GradleRunner.create()
            .withProjectDir(project.rootDir)
            .withArguments(
                "generateMetadataFileForPluginMavenPublication",
                "generatePomFileForPluginMavenPublication",
                "-x",
                "compileKotlin",
            )
            .build()

        return project.rootDir
    }

    private fun writeFunctionalTestPublishingStub(projectDir: File) {
        val buildSrc = projectDir.resolve("buildSrc")
        buildSrc.resolve("build.gradle.kts").apply {
            parentFile.mkdirs()
            writeText("plugins { `java-gradle-plugin` }\n")
        }
        buildSrc.resolve("src/main/java/stub/FunctionalTestPublishingStubPlugin.java").apply {
            parentFile.mkdirs()
            writeText(
                """
                |package stub;
                |import org.gradle.api.Plugin;
                |import org.gradle.api.Project;
                |public class FunctionalTestPublishingStubPlugin implements Plugin<Project> {
                |    @Override
                |    public void apply(Project project) {
                |        project.getPluginManager().apply("com.autonomousapps.testkit");
                |    }
                |}
                """
                    .trimMargin()
            )
        }
        buildSrc
            .resolve(
                "src/main/resources/META-INF/gradle-plugins/$DEVKIT_GROUP.functional-test-publishing.properties"
            )
            .apply {
                parentFile.mkdirs()
                writeText("implementation-class=stub.FunctionalTestPublishingStubPlugin\n")
            }
    }

    private fun variantBlock(moduleMetadata: String, variantName: String): String {
        val marker = "\"name\": \"$variantName\""
        val start = moduleMetadata.indexOf(marker)
        assertTrue(start >= 0, "Variant $variantName not found in:\n$moduleMetadata")
        val nextVariant = moduleMetadata.indexOf("\"name\": \"", start + marker.length)
        return if (nextVariant >= 0) {
            moduleMetadata.substring(start, nextVariant)
        } else {
            moduleMetadata.substring(start)
        }
    }

    private fun kotlinPluginVersion(): String {
        val catalog = File("../gradle/libs.versions.toml")
        if (!catalog.isFile) return "2.4.10"
        return Regex("""^kotlin\s*=\s*"([^"]+)"""", RegexOption.MULTILINE)
            .find(catalog.readText())
            ?.groupValues
            ?.get(1) ?: "2.4.10"
    }

    private fun pomDependencyBlock(pom: String, artifactId: String): String {
        val matches =
            Regex("<dependency>.*?</dependency>", RegexOption.DOT_MATCHES_ALL)
                .findAll(pom)
                .map { it.value }
                .filter { it.contains("<artifactId>$artifactId</artifactId>") }
                .toList()
        assertTrue(matches.size == 1, "Expected 1 POM dependency for $artifactId in:\n$pom")
        return matches.single()
    }
}
