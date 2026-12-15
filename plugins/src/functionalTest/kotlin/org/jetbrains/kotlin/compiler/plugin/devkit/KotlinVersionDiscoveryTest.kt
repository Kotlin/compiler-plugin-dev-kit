package org.jetbrains.kotlin.compiler.plugin.devkit

import com.autonomousapps.kit.AbstractGradleProject
import com.autonomousapps.kit.GradleProject
import com.autonomousapps.kit.gradle.BuildScript
import com.autonomousapps.kit.gradle.BuildscriptBlock
import com.autonomousapps.kit.gradle.Dependency
import com.autonomousapps.kit.gradle.Imports
import com.autonomousapps.kit.gradle.Repository
import java.io.File
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import org.gradle.testkit.runner.GradleRunner

private const val DEVKIT_GROUP = "org.jetbrains.kotlin.compiler.plugin.devkit"

private const val VERSION_DISCOVERY_CLASS = "$DEVKIT_GROUP.VersionDiscoveryKt"

private const val PROBE_TASK = "probeKotlinVersions"

// A release no checked-in list records, to tell a discovered list from the checked-in fallback.
private const val UNLISTED_VERSION = "2.9.99-RC"

class KotlinVersionDiscoveryTest : AbstractGradleProject() {
    private val checkedInVersions: List<String> =
        File(
                "src/main/resources/META-INF/org/jetbrains/kotlin/compiler/plugin/devkit/kotlin-versions.txt",
            )
            .readLines()
            .map(String::trim)
            .filter { it.isNotEmpty() && !it.startsWith('#') }

    override fun newGradleProjectBuilder(dslKind: GradleProject.DslKind): GradleProject.Builder =
        GradleProject.Builder(rootDir.toFile(), dslKind)

    override fun newGradleProjectBuilder(): GradleProject.Builder =
        newGradleProjectBuilder(GradleProject.DslKind.KOTLIN)

    @Test
    fun `discovers the versions the build's repositories offer, on a reused cache entry too`() {
        val repo = rootDir.resolve("fixture-repo").toFile()
        val project =
            newGradleProjectBuilder()
                .withRootProject {
                    withSettingsScript { rootProjectName = "probe" }
                    buildScript =
                        probeBuildScript(
                            """
                            repositories { maven { setUrl("${repo.absolutePath}") } }
                            """,
                        )
                }
                .write()
        mavenRepositoryOffering(repo, checkedInVersions + UNLISTED_VERSION)

        val first = probeOutput(project.rootDir, "--configuration-cache")
        val second = probeOutput(project.rootDir, "--configuration-cache")
        assertEquals((checkedInVersions + UNLISTED_VERSION).toSet(), probeVersions(first).toSet())
        assertEquals(probeVersions(first), probeVersions(second))
        assertTrue(
            "Reusing configuration cache." in second,
            "expected a reused configuration cache entry:\n$second",
        )
    }

    @Test
    fun `discovers the versions settings repositories offer`() {
        val repo = rootDir.resolve("fixture-repo").toFile()
        val project =
            newGradleProjectBuilder()
                .withRootProject {
                    withSettingsScript {
                        rootProjectName = "probe"
                        additions =
                            """
                            |dependencyResolutionManagement {
                            |    repositoriesMode = org.gradle.api.initialization.resolve.RepositoriesMode.FAIL_ON_PROJECT_REPOS
                            |    repositories { maven { setUrl("${repo.absolutePath}") } }
                            |}
                            """
                                .trimMargin()
                    }
                    buildScript = probeBuildScript("")
                }
                .write()
        mavenRepositoryOffering(repo, checkedInVersions + UNLISTED_VERSION)

        assertEquals(
            (checkedInVersions + UNLISTED_VERSION).toSet(),
            probeVersions(probeOutput(project.rootDir)).toSet(),
        )
    }

    @Test
    fun `a repository that lacks a checked-in version falls back to the checked-in list`() {
        val repo = rootDir.resolve("fixture-repo").toFile()
        val project =
            newGradleProjectBuilder()
                .withRootProject {
                    withSettingsScript { rootProjectName = "probe" }
                    buildScript =
                        probeBuildScript(
                            """
                            repositories { maven { setUrl("${repo.absolutePath}") } }
                            """,
                        )
                }
                .write()
        mavenRepositoryOffering(repo, checkedInVersions.dropLast(1) + UNLISTED_VERSION)

        assertEquals(checkedInVersions.toSet(), probeVersions(probeOutput(project.rootDir)).toSet())
    }

    @Test
    fun `live discovery agrees with the checked-in fallbacks`() {
        val project =
            newGradleProjectBuilder()
                .withRootProject {
                    withSettingsScript { rootProjectName = "probe" }
                    buildScript =
                        probeBuildScript(
                            """
                            repositories { mavenCentral() }
                            """,
                        )
                }
                .write()

        // Passes without a network, because then discovery falls back to the checked-in file; it
        // fails only once a release is out that the file doesn't list, which `fetch-all.sh`
        // regenerating it fixes.
        assertEquals(checkedInVersions.toSet(), probeVersions(probeOutput(project.rootDir)).toSet())
    }

    // A Maven repository that lists and serves exactly `versions` of kotlin-compiler-embeddable.
    private fun mavenRepositoryOffering(repoDir: File, versions: List<String>) {
        val artifactDir = repoDir.resolve("org/jetbrains/kotlin/kotlin-compiler-embeddable")
        for (version in versions) {
            val versionDir = artifactDir.resolve(version)
            versionDir.mkdirs()
            versionDir
                .resolve("kotlin-compiler-embeddable-$version.pom")
                .writeText(
                    """
                <project xmlns="http://maven.apache.org/POM/4.0.0">
                  <modelVersion>4.0.0</modelVersion>
                  <groupId>org.jetbrains.kotlin</groupId>
                  <artifactId>kotlin-compiler-embeddable</artifactId>
                  <version>$version</version>
                </project>
                """,
                )
        }
        artifactDir
            .resolve("maven-metadata.xml")
            .writeText(
                """
            <metadata>
              <groupId>org.jetbrains.kotlin</groupId>
              <artifactId>kotlin-compiler-embeddable</artifactId>
              <versioning>
                <versions>
                ${versions.joinToString("") { "  <version>$it</version>\n" }}
                </versions>
              </versioning>
            </metadata>
            """,
            )
    }

    private fun probeBuildScript(projectRepositories: String): BuildScript =
        BuildScript.Builder()
            .apply {
                imports = Imports.of("org.gradle.api.Project")
                buildscript =
                    BuildscriptBlock(
                        (Repository.FUNC_TEST_INCLUDED_BUILDS + Repository.DEFAULT_PLUGINS)
                            .toMutableList(),
                        mutableListOf(
                            Dependency(
                                "classpath",
                                "$DEVKIT_GROUP:plugins:$PLUGIN_UNDER_TEST_VERSION",
                            ),
                        ),
                    )
                withKotlin(
                    """
                    $projectRepositories

                    val discoveredKotlinVersions =
                        Class.forName("$VERSION_DISCOVERY_CLASS")
                            .getDeclaredMethod("kotlinVersionsText", Project::class.java)
                            .invoke(null, project) as String

                    tasks.register("$PROBE_TASK") {
                        // Copied into the task while it is configured, so that the action holds
                        // only the string and no build script object; the configuration cache
                        // refuses to store those.
                        val versions = discoveredKotlinVersions.lineSequence().toList()
                        doLast {
                            for (version in versions) {
                                println("probe-kotlin-version " + version)
                            }
                        }
                    }
                    """,
                )
            }
            .build()

    private fun probeOutput(projectDir: File, vararg arguments: String): String =
        GradleRunner.create()
            .withProjectDir(projectDir)
            .withArguments(PROBE_TASK, *arguments)
            .build()
            .output

    // The probe prints one line per version of the discovered text, which falls back to the
    // checked-in file's raw form, comments included; the comments don't count as versions.
    private fun probeVersions(output: String): List<String> =
        output
            .lineSequence()
            .filter { it.startsWith("probe-kotlin-version ") }
            .map { it.removePrefix("probe-kotlin-version ") }
            .filter { it.isNotEmpty() && !it.startsWith('#') }
            .toList()
}
