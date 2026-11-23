@file:OptIn(ExternalKotlinTargetApi::class, InternalKotlinGradlePluginApi::class)

package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.properties.Delegates
import org.gradle.api.Named
import org.gradle.api.NamedDomainObjectContainer
import org.gradle.api.NamedDomainObjectFactory
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.PublishArtifact
import org.gradle.api.artifacts.type.ArtifactTypeDefinition
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.JAR_TYPE
import org.gradle.api.file.FileCollection
import org.gradle.api.plugins.BasePlugin
import org.gradle.api.plugins.JavaBasePlugin
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.SourceSet
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.compile.JavaCompile
import org.gradle.internal.component.external.model.TestFixturesSupport
import org.gradle.kotlin.dsl.getByName
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.the
import org.gradle.language.base.plugins.LifecycleBasePlugin
import org.jetbrains.kotlin.gradle.ExternalKotlinTargetApi
import org.jetbrains.kotlin.gradle.InternalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.dsl.HasConfigurableKotlinCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinJvmCompilerOptions
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.AbstractKotlinTargetConfigurator
import org.jetbrains.kotlin.gradle.plugin.ClasspathTestRunSourceSupport
import org.jetbrains.kotlin.gradle.plugin.CompilationExecutionSource
import org.jetbrains.kotlin.gradle.plugin.HasProject
import org.jetbrains.kotlin.gradle.plugin.JvmClasspathTestRunSource
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation.Companion.MAIN_COMPILATION_NAME
import org.jetbrains.kotlin.gradle.plugin.KotlinCompilation.Companion.TEST_COMPILATION_NAME
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSet
import org.jetbrains.kotlin.gradle.plugin.KotlinTarget
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetComponent
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetWithTests
import org.jetbrains.kotlin.gradle.plugin.KotlinTargetWithTests.Companion.DEFAULT_TEST_RUN_NAME
import org.jetbrains.kotlin.gradle.plugin.ide.IdeMultiplatformImport
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinCompilationFactory
import org.jetbrains.kotlin.gradle.plugin.mpp.external.DecoratedExternalKotlinCompilation
import org.jetbrains.kotlin.gradle.plugin.mpp.external.DecoratedExternalKotlinTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.external.ExternalKotlinCompilationDescriptor
import org.jetbrains.kotlin.gradle.plugin.mpp.external.ExternalKotlinTargetDescriptor
import org.jetbrains.kotlin.gradle.plugin.mpp.external.createCompilation
import org.jetbrains.kotlin.gradle.plugin.mpp.external.createExternalKotlinTarget
import org.jetbrains.kotlin.gradle.plugin.mpp.external.publishSources
import org.jetbrains.kotlin.gradle.plugin.sources.AbstractKotlinSourceSet
import org.jetbrains.kotlin.gradle.targets.jvm.tasks.KotlinJvmTest
import org.jetbrains.kotlin.gradle.tasks.K2MultiplatformStructure
import org.jetbrains.kotlin.gradle.tasks.KotlinCompilationTask
import org.jetbrains.kotlin.gradle.tasks.KotlinCompile
import org.jetbrains.kotlin.gradle.testing.KotlinTaskTestRun
import org.jetbrains.kotlin.gradle.testing.internal.KotlinTestsRegistry
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

public const val TEST_FIXTURES_COMPILATION_NAME: String =
    TestFixturesSupport.TEST_FIXTURE_SOURCESET_NAME
public const val ENTRY_POINT_COMPILATION_NAME: String = "entryPoint"
public const val GENERATE_TESTS_COMPILATION_NAME: String = "generateTests"
public const val GENERATE_TESTS_IDE_SOURCE_SET_NAME: String = "generateTestsIde"

/** The source set shared by the `generateTestsCliNonJs` and `generateTestsJs` compilations. */
public const val GENERATE_TESTS_CLI_SOURCE_SET_NAME: String = "generateTestsCli"

/** The source set of the `generateTestsJs` compilation: the JS generator and its helpers. */
public const val GENERATE_TESTS_JS_SOURCE_SET_NAME: String = "generateTestsJs"

/** The source set of the `generateTestsCliNonJs` compilation. */
public const val GENERATE_TESTS_CLI_NON_JS_SOURCE_SET_NAME: String = "generateTestsCliNonJs"

public class DevKitTarget(
    delegate: Delegate,
    override val version: KotlinToolingVersion,
    private val isSurrogate: Boolean,
    public val forIde: Boolean,
) :
    DecoratedExternalKotlinTarget(delegate),
    HasConfigurableKotlinCompilerOptions<KotlinJvmCompilerOptions>,
    Named,
    KotlinTargetWithTests<JvmClasspathTestRunSource, DevKitTestRun>,
    DevKitTestTarget {

    @Suppress("UNCHECKED_CAST")
    override val compilations: NamedDomainObjectContainer<DevKitCompilation> =
        objects.domainObjectContainer(DevKitCompilation::class.java, DevKitCompilationFactory(this))

    public val mainCompilation: DevKitCompilation = compilations.create(MAIN_COMPILATION_NAME)
    public val testFixturesCompilation: DevKitCompilation =
        compilations.create(TEST_FIXTURES_COMPILATION_NAME) {
            associateWith(this@DevKitTarget.mainCompilation)
        }
    public val testCompilation: DevKitCompilation =
        compilations.create(TEST_COMPILATION_NAME) {
            associateWith(this@DevKitTarget.testFixturesCompilation)
        }

    public val main: KotlinSourceSet
        get() = mainCompilation.defaultSourceSet

    public fun main(action: KotlinSourceSet.() -> Unit) {
        main.action()
    }

    public val testFixtures: KotlinSourceSet
        get() = testFixturesCompilation.defaultSourceSet

    public fun testFixtures(action: KotlinSourceSet.() -> Unit) {
        testFixtures.action()
    }

    public val test: KotlinSourceSet
        get() = testCompilation.defaultSourceSet

    public fun test(action: KotlinSourceSet.() -> Unit) {
        test.action()
    }

    override val testRuns: NamedDomainObjectContainer<DevKitTestRun> =
        project.objects.domainObjectContainer(
            DevKitTestRun::class.java,
            DevKitTestRunFactory(this),
        )

    init {
        testRuns.create(DEFAULT_TEST_RUN_NAME)
        // ensure task is of type org.gradle.api.tasks.bundling.Jar
        project.locateOrRegisterTask<Jar>(lowerCamelCaseName(targetName, "jar")) {}
    }

    public val testTask: TaskProvider<KotlinJvmTest> =
        testRuns.getByName(DEFAULT_TEST_RUN_NAME).executionTask

    override val compilerOptions: KotlinJvmCompilerOptions
        get() = super.compilerOptions as KotlinJvmCompilerOptions

    override val publishable: Boolean
        get() = isSurrogate

    override fun equals(other: Any?): Boolean = other is DevKitTarget && other.version == version

    override fun hashCode(): Int = version.hashCode()

    init {
        configureArtifactsTask()
        if (isSurrogate) publishSources(mainCompilation)
    }

    override val kotlinComponents: Set<KotlinTargetComponent>
        get() = if (isSurrogate) super.kotlinComponents else emptySet()
}

internal fun KotlinMultiplatformExtension.createDevKitTarget(
    version: KotlinToolingVersion,
    areDependenciesEmbedded: Boolean,
    forIde: Boolean,
    isSurrogate: Boolean = false,
    preferredVersionForIdeImport: Provider<out KotlinToolingVersion>,
    ideSourceSetsConfiguration: Provider<out Configuration>,
) = createExternalKotlinTarget {
    if (version.toKotlinVersion() < MIN_SUPPORTED_VERSION)
        error(
            "Unsupported Kotlin version: $version. Please use a version >= $MIN_SUPPORTED_VERSION",
        )
    targetName = version.versionName
    platformType = KotlinPlatformType.jvm
    targetFactory = ExternalKotlinTargetDescriptor.TargetFactory {
        DevKitTarget(it, version, isSurrogate, forIde)
    }

    if (!isSurrogate)
        // Deprioritize them compared to the main jar
        for (configurable in
            listOf(
                apiElements,
                runtimeElements,
                sourcesElements,
                apiElementsPublished,
                runtimeElementsPublished,
                sourcesElementsPublished,
            )) {
            configurable.configure { _, configuration ->
                // TODO find way to disable these configurations instead
                configuration.attributes.attribute(
                    FakeKotlinCompilerVersion.attribute,
                    FakeKotlinCompilerVersion(version),
                )
            }
        }
    if (!areDependenciesEmbedded) {
        listOf(apiElements, apiElementsPublished).forEach {
            it.configure { target, configuration ->
                configuration.extendsFrom(
                    configurations.named(target.mainCompilation.apiConfigurationName),
                )
            }
        }
        listOf(runtimeElements, runtimeElementsPublished).forEach {
            it.configure { target, configuration ->
                configuration.extendsFrom(
                    configurations.named(target.mainCompilation.implementationConfigurationName),
                    configurations.named(target.mainCompilation.runtimeOnlyConfigurationName),
                )
            }
        }
    }
    if (isSurrogate)
        configureIdeImport {
            registerDependencyResolver(
                resolver =
                    IdeMultiVersionCompilationBinaryDependencyResolver(
                        preferredVersionForIdeImport,
                    ),
                constraint = KotlinSourceSet::isDevKitSourceSet,
                phase = IdeMultiplatformImport.DependencyResolutionPhase.BinaryDependencyResolution,
                priority = IdeMultiplatformImport.Priority.high,
            )
            registerDependencyResolver(
                resolver =
                    IdeMultiVersionCompilationProjectDependencyResolver(
                        preferredVersionForIdeImport,
                        ideSourceSetsConfiguration,
                    ),
                constraint = KotlinSourceSet::isDevKitSourceSet,
                phase = IdeMultiplatformImport.DependencyResolutionPhase.BinaryDependencyResolution,
                priority = IdeMultiplatformImport.Priority.high,
            )
        }
}

private fun KotlinSourceSet.isDevKitSourceSet() =
    this is AbstractKotlinSourceSet && compilations.any { it.target is DevKitTarget }

public class DevKitCompilation(delegate: Delegate, public val javaSourceSet: SourceSet) :
    DecoratedExternalKotlinCompilation(delegate) {
    override val target: DevKitTarget = super.target as DevKitTarget

    @Suppress("UNCHECKED_CAST")
    override val compileTaskProvider:
        TaskProvider<out KotlinCompilationTask<KotlinJvmCompilerOptions>>
        get() =
            super.compileTaskProvider
                as TaskProvider<KotlinCompilationTask<KotlinJvmCompilerOptions>>

    public val compileJavaTaskProvider: TaskProvider<out JavaCompile>
        get() = target.project.tasks.named<JavaCompile>(javaSourceSet.compileJavaTaskName)

    override val processResourcesTaskName: String
        get() = super.processResourcesTaskName ?: error("Missing 'processResourcesTaskName'")

    override val runtimeDependencyConfigurationName: String
        get() =
            super.runtimeDependencyConfigurationName
                ?: error("$this: Missing 'runtimeDependencyConfigurationName'")

    override val runtimeDependencyFiles: FileCollection
        get() = super.runtimeDependencyFiles ?: error("$this: Missing 'runtimeDependencyFiles'")
}

internal class DevKitCompilationFactory(override val target: DevKitTarget) :
    KotlinCompilationFactory<DevKitCompilation>, HasProject {
    private val kotlinExtension = project.the<KotlinMultiplatformExtension>()
    private val javaSourceSets = project.the<JavaPluginExtension>().sourceSets
    override val itemClass: Class<DevKitCompilation>
        get() = DevKitCompilation::class.java

    override fun create(name: String): DevKitCompilation {
        // TODO we wish to name GENERATE_TESTS_COMPILATION_NAME's source set to
        //  be GENERATE_TESTS_*_SOURCE_SET_NAME, but IDE doesn't like it
        //  in combination with expect/actual. It seems to assume defaultSourceSetName
        // there's only a single entry point, so name its source set the same
        val sourceSetName =
            if (name == ENTRY_POINT_COMPILATION_NAME) name else defaultSourceSetName(name)

        val javaSourceSet = javaSourceSets.maybeCreate(sourceSetName)

        val compilation = target.createCompilation {
            compilationName = name
            defaultSourceSet =
                kotlinExtension.sourceSets.create(sourceSetName).apply {
                    kotlin.setSrcDirs(emptyList<Any?>())
                    resources.setSrcDirs(emptyList<Any?>())
                }
            compilationFactory = ExternalKotlinCompilationDescriptor.CompilationFactory {
                DevKitCompilation(it, javaSourceSet)
            }
            configure(::createResourcesTask)
            configure(::wireJavaSources)
        }
        forceFragmentClasspaths(compilation)
        return compilation
    }
}

/**
 * `kotlin.kmp.separateCompilation` compiles every source set of a compilation in its own compiler
 * session, and the classpath of that session comes from the *source set's* dependency declarations,
 * which KGP resolves once per source set. That can never carry the DevKit's forced versions: one
 * shared source set belongs to many targets, each of which forces a different Kotlin version, and
 * only the compilation's own classpath has the right one. So the DevKit replaces the fragment
 * dependencies itself: every *root* fragment (one that refines nothing) gets the compilation's
 * classpath, and the other fragments see it through the fragments they refine, the way the scheme
 * already shares dependencies of common source sets. The leaf fragment keeps getting the
 * compilation's classpath directly, so every library appears exactly once on each side of a refines
 * edge, which actualization requires.
 *
 * This is the DevKit's Gradle-side half of separate compilation support. The compiler-side half is
 * that a dependency the fragments read as JVM class files - `kotlin-compiler` itself, for this
 * project - is actualized against the leaf's own reading of the same jar, and the compiler's member
 * matching cannot unify the two deserialized copies (KT-77546, 25-8691174). The
 * `separate-comp-proto` included build supplies the missing half: its compiler plugin makes every
 * fragment session's class lookups return the leaf's own symbols, so there is only one reading to
 * actualize. That plugin is applied to the `-runtime` and `-test` modules and needs KGP >=
 * 2.5.0-RC, whose compiler is the first that can read JVM jars in fragment sessions at all. This
 * Gradle-side wiring is inert while the scheme is off.
 */
context(_: HasProject)
private fun forceFragmentClasspaths(compilation: DevKitCompilation) {
    if (project.findProperty("kotlin.kmp.separateCompilation")?.toString()?.toBoolean() != true)
        return

    tasks.named(compilation.compileKotlinTaskName) task@{
        val compileTask = this as? KotlinCompile ?: return@task
        val structure = compileTask.multiplatformStructure
        val friends = compilation.associatedCompilations.map { it.output.classesDirs }
        structure.fragments.set(
            project.provider {
                val sourceSets = compilation.allKotlinSourceSets
                sourceSets
                    .groupBy { it.name }
                    .map { (name, sets) ->
                        val refinesNothing = sets.all { sourceSet ->
                            sourceSet.dependsOn.none { it in sourceSets }
                        }
                        K2MultiplatformStructure.Fragment(
                            name,
                            project.files(sets.map { it.kotlin }),
                            // Nested inputs may not share values, so every fragment gets its own
                            // collection.
                            if (refinesNothing) project.files(compilation.compileDependencyFiles)
                            else project.files(),
                            project.files(friends),
                        )
                    }
            },
        )
    }
}

internal class DevKitClasspathOnlyTestRunSource(
    override val classpath: FileCollection,
    override val testClassesDirs: FileCollection,
) : JvmClasspathTestRunSource

internal open class DevKitCompilationsTestRunSource(
    val classpathCompilations: Iterable<DevKitCompilation>,
    val testCompilations: Iterable<DevKitCompilation>,
) : JvmClasspathTestRunSource, HasProject {
    override val project
        get() = testCompilations.first().target.project

    override val testClassesDirs: FileCollection
        get() = files(testCompilations.map { it.output.classesDirs })

    override val classpath: FileCollection
        get() =
            files(
                (testCompilations + classpathCompilations).distinct().map {
                    it.output.allOutputs + it.runtimeDependencyFiles
                },
            )
}

internal class SingleDevKitCompilationTestRunSource(override val compilation: DevKitCompilation) :
    DevKitCompilationsTestRunSource(listOf(compilation), listOf(compilation)),
    CompilationExecutionSource<DevKitCompilation>

public class DevKitTestRun(
    testRunName: String,
    override val target: DevKitTarget,
    override var executionTask: TaskProvider<KotlinJvmTest>,
) :
    KotlinTaskTestRun<JvmClasspathTestRunSource, KotlinJvmTest>(testRunName, target),
    ClasspathTestRunSourceSupport {
    override fun setExecutionSourceFrom(
        classpath: FileCollection,
        testClassesDirs: FileCollection,
    ) {
        executionSource = DevKitClasspathOnlyTestRunSource(classpath, testClassesDirs)
    }

    public fun setExecutionSourceFrom(
        classpathCompilations: Iterable<DevKitCompilation>,
        testClassesCompilations: Iterable<DevKitCompilation>,
    ) {
        classpathCompilations.forEach { requireCompilationOfTarget(it, target) }
        executionSource =
            DevKitCompilationsTestRunSource(classpathCompilations, testClassesCompilations)
    }

    public fun setExecutionSourceFrom(compilation: DevKitCompilation) {
        executionSource = SingleDevKitCompilationTestRunSource(compilation)
    }

    private var _executionSource: JvmClasspathTestRunSource by Delegates.notNull()

    override var executionSource: JvmClasspathTestRunSource
        get() = _executionSource
        private set(value) {
            setTestTaskClasspathAndClassesDirs(value.classpath, value.testClassesDirs)
            _executionSource = value
        }

    private fun setTestTaskClasspathAndClassesDirs(
        classpath: FileCollection,
        testClassesDirs: FileCollection,
    ) {
        executionTask.configure {
            this.classpath = classpath
            this.testClassesDirs = testClassesDirs
        }
    }
}

internal class DevKitTestRunFactory(private val target: DevKitTarget) :
    NamedDomainObjectFactory<DevKitTestRun> {
    override fun create(name: String): DevKitTestRun {
        val testTaskName =
            lowerCamelCaseName(
                target.disambiguationClassifier,
                name.takeIf { it != DEFAULT_TEST_RUN_NAME }?.removeSuffix("Test"),
                AbstractKotlinTargetConfigurator.testTaskNameSuffix,
            )
        val testTaskOrProvider =
            target.project.registerTask<KotlinJvmTest>(testTaskName) { testTask ->
                // CHANGED: use version instead of k2XX
                testTask.targetName = "${target.version}"
                testTask.description = "Runs tests against Kotlin ${target.version}"
                testTask.group = JavaBasePlugin.VERIFICATION_GROUP
            }
        return DevKitTestRun(name, target, testTaskOrProvider).apply {
            setExecutionSourceFrom(target.testCompilation)

            target.project.extensions
                .getByName<KotlinTestsRegistry>(KotlinTestsRegistry.PROJECT_EXTENSION_NAME)
                .registerTestTask(testTaskOrProvider)
        }
    }
}

private fun requireCompilationOfTarget(compilation: KotlinCompilation<*>, target: KotlinTarget) {
    require(compilation.target === target) {
        "Expected a compilation of target ${target.name}, " +
            "got the compilation ${compilation.name} of target ${compilation.target.name}"
    }
}

internal fun DevKitTarget.configureArtifactsTask() {
    createArtifact(
        artifactsTaskName,
        disambiguationClassifier,
        apiElementsConfiguration,
        runtimeElementsConfiguration,
        apiElementsPublishedConfiguration,
        runtimeElementsPublishedConfiguration,
    )
}

context(_: HasProject)
internal fun createArtifact(
    artifactsTaskName: String,
    disambiguationClassifier: String?,
    vararg elementsConfiguration: Configuration,
) {
    createPublishArtifact(
        createArtifactsTask(artifactsTaskName, disambiguationClassifier),
        JAR_TYPE,
        *elementsConfiguration,
    )
}

context(_: HasProject)
internal fun createArtifactsTask(
    artifactsTaskName: String,
    disambiguationClassifier: String?,
    configure: (Jar) -> Unit = {},
): TaskProvider<Jar> =
    tasks.named<Jar>(artifactsTaskName) {
        description = "Assembles an archive containing the main classes."
        group = BasePlugin.BUILD_GROUP
        isPreserveFileTimestamps = false
        isReproducibleFileOrder = true

        disambiguationClassifier?.toLowerCaseAsciiOnly()?.let(archiveAppendix::set)

        configure(this)
    }

private fun String.toLowerCaseAsciiOnly(): String {
    val builder = StringBuilder(length)
    for (c in this) {
        builder.append(if (c in 'A'..'Z') c.lowercaseChar() else c)
    }
    return builder.toString()
}

/**
 * Configures the project's 'assemble' task to depend on the provided [task].
 *
 * This ensures that when `./gradlew assemble` is run, the provided [task] will execute as part of
 * the build lifecycle.
 *
 * @param task The provider of the task to be added to the assemble lifecycle.
 */
context(_: HasProject)
internal fun addToAssemble(task: TaskProvider<*>) {
    tasks.named(LifecycleBasePlugin.ASSEMBLE_TASK_NAME).configure { dependsOn(task) }
}

context(_: HasProject)
internal fun createPublishArtifact(
    artifactTask: TaskProvider<*>,
    artifactType: String,
    vararg elementsConfiguration: Configuration,
): PublishArtifact {
    addToAssemble(artifactTask)

    val primaryConfig =
        elementsConfiguration.firstOrNull() ?: project.configurations.detachedConfiguration()

    val artifact =
        project.artifacts.add(primaryConfig.name, artifactTask) {
            builtBy(artifactTask)
            type = artifactType
        }

    elementsConfiguration.forEach { configuration ->
        configuration.outgoing.artifacts.add(artifact)
        configuration.outgoing.attributes.attribute(
            ArtifactTypeDefinition.ARTIFACT_TYPE_ATTRIBUTE,
            artifactType,
        )
    }

    return artifact
}
