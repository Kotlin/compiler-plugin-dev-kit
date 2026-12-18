@file:Suppress("FINAL_UPPER_BOUND")
@file:OptIn(ExternalKotlinTargetApi::class)

package org.jetbrains.kotlin.compiler.plugin.devkit

import com.github.gmazzo.buildconfig.BuildConfigExtension
import java.io.File
import javax.inject.Inject
import org.gradle.api.DomainObjectSet
import org.gradle.api.NamedDomainObjectCollection
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.api.Task
import org.gradle.api.artifacts.Configuration
import org.gradle.api.artifacts.type.ArtifactTypeDefinition.JAR_TYPE
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.Category
import org.gradle.api.attributes.DocsType
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.Usage
import org.gradle.api.attributes.java.TargetJvmEnvironment
import org.gradle.api.component.SoftwareComponentFactory
import org.gradle.api.file.ArchiveOperations
import org.gradle.api.file.Directory
import org.gradle.api.file.DirectoryProperty
import org.gradle.api.file.DuplicatesStrategy
import org.gradle.api.file.FileCollection
import org.gradle.api.file.RelativePath
import org.gradle.api.java.archives.internal.DefaultManifest
import org.gradle.api.plugins.BasePlugin
import org.gradle.api.provider.ListProperty
import org.gradle.api.provider.Property
import org.gradle.api.provider.Provider
import org.gradle.api.tasks.PathSensitivity
import org.gradle.api.tasks.TaskProvider
import org.gradle.api.tasks.bundling.Jar
import org.gradle.api.tasks.testing.Test
import org.gradle.kotlin.dsl.attributes
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.exclude
import org.gradle.kotlin.dsl.extra
import org.gradle.kotlin.dsl.invoke
import org.gradle.kotlin.dsl.kotlin
import org.gradle.kotlin.dsl.listProperty
import org.gradle.kotlin.dsl.named
import org.gradle.kotlin.dsl.newInstance
import org.gradle.kotlin.dsl.property
import org.gradle.kotlin.dsl.register
import org.gradle.kotlin.dsl.the
import org.gradle.kotlin.dsl.withType
import org.gradle.plugins.ide.idea.model.IdeaModel
import org.gradle.plugins.ide.idea.model.IdeaModule
import org.gradle.process.CommandLineArgumentProvider
import org.jetbrains.kotlin.compiler.plugin.devkit.CompilerVersionAliases.ideBranchPoint
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.DEPENDENCIES_PATH
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.ENTRY_POINT_PATH
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.PLUGIN_PATH
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.VERSIONS_FILE
import org.jetbrains.kotlin.compiler.plugin.devkit.VersionResolution.VERSIONS_PATH
import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi
import org.jetbrains.kotlin.gradle.ExperimentalWasmDsl
import org.jetbrains.kotlin.gradle.ExternalKotlinTargetApi
import org.jetbrains.kotlin.gradle.dsl.KotlinMultiplatformExtension
import org.jetbrains.kotlin.gradle.plugin.KotlinPlatformType
import org.jetbrains.kotlin.gradle.plugin.KotlinSourceSetTree
import org.jetbrains.kotlin.gradle.plugin.mpp.KotlinUsages
import org.jetbrains.kotlin.gradle.plugin.mpp.external.includeSources
import org.jetbrains.kotlin.gradle.targets.wasm.d8.D8EnvSpec
import org.jetbrains.kotlin.gradle.targets.wasm.d8.D8Plugin
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.toKotlinVersion

@OptIn(ExperimentalWasmDsl::class)
public open class DevKitCompilerConfigExtension
internal constructor(project: Project, private val isPlugin: Boolean) :
    DevKitPropertiesDsl<DevKitTarget>(project, DevKitTarget::class) {
    private val buildConfig: BuildConfigExtension = project.the()
    private val kotlinExtension: KotlinMultiplatformExtension = project.the()
    private val idea: IdeaModel = project.the()
    private val d8EnvSpec: D8EnvSpec = project.the()

    internal open class Injected
    @Inject
    constructor(
        val archiveOperations: ArchiveOperations,
        val softwareComponentFactory: SoftwareComponentFactory,
    )

    internal val archiveOperations: ArchiveOperations =
        objects.newInstance<Injected>().archiveOperations

    internal val softwareComponentFactory: SoftwareComponentFactory =
        objects.newInstance<Injected>().softwareComponentFactory

    private var simplifiedSourceSetLayout = false

    private val commonMain = kotlinExtension.run { sourceSets.commonMain.get() }
    private val commonTestFixtures = kotlinExtension.sourceSets.create("commonTestFixtures")
    private val commonGenerateTests = kotlinExtension.sourceSets.create("generateTests")

    private val commonGenerateTestsCli =
        kotlinExtension.sourceSets.create(GENERATE_TESTS_CLI_SOURCE_SET_NAME)

    /** The fq-name of the class that implements `DevKitComponentRegistrar` */
    public val componentRegistrar: Property<String> =
        objects.property(
            provider {
                if (isPlugin) error("componentRegistrar must be set") else null
            },
        )

    /** The fq-name of the class that implements `DevKitCommandLineProcessor` */
    public val commandLineProcessor: Property<String> =
        objects.property(
            provider {
                if (isPlugin) error("commandLineProcessor must be set") else null
            },
        )

    /**
     * The name of the class that the `generateTests*` tasks run. The default is
     * `<generatedClassesPackage>.GenerateTestsKt`
     */
    public val generateTestsClass: Property<String> =
        objects.property(generatedClassesPackage.map { "$it.GenerateTestsKt" })

    /** The directory where generated tests are placed. Defaults to build/test-gen */
    public val generatedTestsDir: DirectoryProperty =
        objects.directoryProperty().convention(layout.buildDirectory.dir("test-gen"))

    /**
     * Whether to add dependencies on the dev DevKit's modules: `compiler-plugin-runtime`,
     * `compiler-plugin-test`, and `compiler-plugin-test-generator`. Defaults to true.
     */
    public val addRuntimeDependency: Property<Boolean> = objects.property(true)

    /**
     * Whether to generate tests. Defaults to true for compiler plugins and false for compiler
     * libraries.
     */
    public val generateTestsEnabled: Property<Boolean> = objects.property(isPlugin)

    /**
     * Versions that this plugin should be tested against. By default, it includes the Kotlin
     * version applied to this build and everything listed in [TEST_AGAINST_PROPERTY].
     */
    public override val testAgainst: NamedDomainObjectCollection<DevKitTarget> =
        kotlinExtension.targets.withType<DevKitTarget>()

    /**
     * Controls which version the IDE should prefer for shared source sets. This has no impact on
     * compilation whatsoever. This only impacts the dependencies the IDE sees for shared source
     * sets. If no version matches, the IDE will use the highest version available.
     */
    public val preferredVersionForSharedSourceSetsInIde: Property<KotlinToolingVersion> =
        objects.property()

    /**
     * The Kotlin versions to classify dumps with. By default, [CLASSIFIED_DUMP_VERSIONS_PROPERTY]
     * if set, or the [testAgainst] versions.
     */
    public val classifiedDumpVersions: ListProperty<KotlinToolingVersion> =
        objects
            .listProperty<KotlinToolingVersion>()
            .convention(provider { testAgainst.map { it.version } })

    init {
        val versions = listFromGradleProperty(CLASSIFIED_DUMP_VERSIONS_PROPERTY)
        if (versions.isNotEmpty())
            classifiedDumpVersions.convention(versions.map(::KotlinToolingVersion))
    }

    /**
     * The directory inside `META-INF/kotlin/plugin/` that holds this plugin's code, dependencies,
     * and entry point runtime, for classloader isolation. Only the generated entry point classes
     * read it. Defaults to [pluginId].
     */
    public val classLoaderId: Property<String> = objects.property<String>(pluginId)

    private val genServicesDir =
        layout.buildDirectory.dir("compiler-plugin-devkit/generated-resources")
    private val generateServices =
        tasks.register<GenerateServices>("generateServices") {
            generatedServicesDir.set(genServicesDir)
            services.putAll(
                provider {
                    buildMap {
                        if (componentRegistrar.isPresent)
                            put(
                                "org.jetbrains.kotlin.compiler.plugin.CompilerPluginRegistrar",
                                "${generatedClassesPackage.get()}.DevKitRegistrar",
                            )
                        if (commandLineProcessor.isPresent)
                            put(
                                "org.jetbrains.kotlin.compiler.plugin.CommandLineProcessor",
                                "${generatedClassesPackage.get()}.DevKitProcessor",
                            )
                    }
                },
            )
        }

    private val collectTestData: TaskProvider<CollectTestDataTask> =
        tasks.register<CollectTestDataTask>("collectTestData") {
            rootDirPath.set(rootDir.absolutePath)
            targetFile.set(layout.buildDirectory.file("testDataInfo/testDataFilesList.txt"))
            filePatterns.set(listOf("**/*.kt", "**/*.kts", "**/*.kt.can-freeze-ide"))
            testAgainst.configureEach {
                test {
                    testDataFiles.from(provider { allResourceDirectories })
                }
            }
        }
    private val generateTestsCliNonJs: TaskProvider<GenerateTestsTask> =
        registerGenerateTestsTask(
            "generateTestsCliNonJs",
            targets = { it.isCliButNotJs },
        ) {
            description =
                "Generate compiler plugin tests for CLI versions before JS tests were introduced (i.e. below 2.3)"
        }

    private val generateTestsJs: TaskProvider<GenerateTestsTask> =
        registerGenerateTestsTask(
            "generateTestsJs",
            targets = { it.supportsJsTestInfrastructure },
        ) {
            description = "Generate compiler plugin tests for JS"
        }

    private val generateTestsIde: TaskProvider<GenerateTestsTask> =
        registerGenerateTestsTask("generateTestsIde", targets = { it.forIde }) {
            description = "Generate compiler plugin tests for IDE"
        }

    /**
     * Generates tests using [generateTestsClass], given the relevant test data directory, and
     * outputs them to [generatedTestsDir]
     */
    public val generateTests: TaskProvider<Task> =
        tasks.register("generateTests") {
            description = "Generate compiler plugin tests"
            enabled = false
            dependsOn(generateTestsCliNonJs, generateTestsJs, generateTestsIde)
        }

    private val writeMultiVersionSourceSets: TaskProvider<WriteMultiVersionSourceSets> =
        tasks.register<WriteMultiVersionSourceSets>("writeMultiVersionSourceSets") {
            outputDir.set(layout.buildDirectory.dir("multiVersionSourceSets"))
        }

    private val writeJarIndex: TaskProvider<WriteJarIndex> =
        tasks.register<WriteJarIndex>("writeJarIndex") {
            outputDir.set(layout.buildDirectory.dir("jarIndex"))
        }

    private val writeSourcesJarIndex: TaskProvider<WriteJarIndex> =
        tasks.register<WriteJarIndex>("writeSourcesJarIndex") {
            outputDir.set(layout.buildDirectory.dir("sourcesJarIndex"))
        }

    private val ideSourceSetsConfiguration =
        configurations.resolvable("devkitIdeSourceSetsClasspath") {
            // Standard JVM attributes
            attributes {
                attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment.STANDARD_JVM),
                )
                // Dependency resolution matches the producers' variants by this configuration's
                // own attributes, and only this usage selects their `devkitIdeSourceSets`
                // configurations: an artifact view's attribute override filters file-level
                // variants of the already selected variant instead.
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(IDE_SOURCE_SETS_USAGE))
                attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements.JAR),
                )
            }
            // We use source sets' declared dependencies instead of compilation classpaths because
            // compilation classpaths
            // also carry file dependencies on associated compilations' outputs, which would make
            // IDE import depend on those compilations.
            // That causes IDE sync to be very slow, and to break when there's compilation errors
            kotlinExtension.sourceSets.configureEach {
                for (configName in
                    listOf(
                        apiConfigurationName,
                        implementationConfigurationName,
                        compileOnlyConfigurationName,
                    )) extendsFrom(configurations.named(configName))
            }
        }

    private lateinit var firstTarget: DevKitTarget

    init {
        registerSupportedVersions()
    }

    private val entryPointCompilation =
        firstTarget.compilations.create(ENTRY_POINT_COMPILATION_NAME) {
            defaultSourceSet.kotlin.setSrcDirs(emptyList<Any>())
            defaultSourceSet.resources.setSrcDirs(listOf(genServicesDir.get()))
            tasks.named(processResourcesTaskName) { dependsOn(generateServices) }
            forceKotlinVersion(KnownVersions.kotlinVersions.last(), forIde = false)
        }

    private fun DevKitTarget.createGenerateTestsCompilation(): DevKitCompilation =
        compilations.create(GENERATE_TESTS_COMPILATION_NAME) {
            val forIde = this@createGenerateTestsCompilation.forIde
            val supportsJsTestInfrastructure =
                this@createGenerateTestsCompilation.supportsJsTestInfrastructure
            associateWith(this@createGenerateTestsCompilation.testFixturesCompilation)
            defaultSourceSet {
                val sourceSetName =
                    when {
                        forIde -> GENERATE_TESTS_IDE_SOURCE_SET_NAME
                        supportsJsTestInfrastructure -> GENERATE_TESTS_JS_SOURCE_SET_NAME
                        else -> GENERATE_TESTS_CLI_NON_JS_SOURCE_SET_NAME
                    }
                kotlin.setSrcDirs(
                    listOf(
                        if (simplifiedSourceSetLayout) sourceSetName
                        else "src/$sourceSetName/kotlin",
                    ),
                )
                resources.setSrcDirs(
                    listOf(
                        if (simplifiedSourceSetLayout) "$sourceSetName/Resources"
                        else "src/$sourceSetName/resources",
                    ),
                )
            }
            // Uses latest EAP, so it never has to deal with kotlin-compiler-tests-for-ide
            forceKotlinVersion(KnownVersions.kotlinVersions.last(), forIde = false)
            val task =
                when {
                    forIde -> generateTestsIde
                    supportsJsTestInfrastructure -> generateTestsJs
                    else -> generateTestsCliNonJs
                }
            task {
                classpath(runtimeDependencyFiles, output.allOutputs)
                enabled = true
            }
        }

    private var generateTestsIdeCompilation: DevKitCompilation? = null
    private var generateTestsCliNonJsCompilation: DevKitCompilation? = null
    private var generateTestsJsCompilation: DevKitCompilation? = null

    /** The multi-version jar consumed in-project and published: the entry point at the root. */
    private val mainJar: TaskProvider<Jar> =
        tasks.register<Jar>("jar") {
            description = "Assembles the multi-version jar of the plugin."
            group = BasePlugin.BUILD_GROUP
            isPreserveFileTimestamps = false
            isReproducibleFileOrder = true
            from(entryPointCompilation.output.allOutputs)
        }

    private val mainSourcesJar: TaskProvider<Jar> =
        tasks.register<Jar>("mainSourcesJar") {
            description = "Assembles a jar archive containing the sources of every version."
            group = BasePlugin.BUILD_GROUP
            isPreserveFileTimestamps = false
            isReproducibleFileOrder = true
            archiveClassifier.set("sources")
            // The entry point classes sit at the root of the classes jar, at their package
            // paths, so their sources sit at the root of the sources jar the same way.
            from(entryPointCompilation.defaultSourceSet.kotlin.sourceDirectories)
            includeSources(firstTarget.mainCompilation)
        }

    private val apiElements =
        configurations.consumable("apiElements") {
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_API))
                attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements.JAR),
                )
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment.STANDARD_JVM),
                )
                attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
            }
        }

    private val runtimeElements =
        configurations.consumable("runtimeElements") {
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
                attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements.JAR),
                )
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment.STANDARD_JVM),
                )
                attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
            }
        }

    private val sourcesElements =
        configurations.consumable("sourcesElements") {
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
                attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.DOCUMENTATION))
                attribute(DocsType.DOCS_TYPE_ATTRIBUTE, objects.named(DocsType.SOURCES))
                attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements.JAR),
                )
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment.STANDARD_JVM),
                )
                attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
            }
        }

    init {
        createPublishArtifact(mainJar, JAR_TYPE, apiElements.get(), runtimeElements.get())
        sourcesElements.get().outgoing.artifact(mainSourcesJar) { classifier = "sources" }
        if (!isPlugin) {
            apiElements
                .get()
                .extendsFrom(
                    configurations.named(firstTarget.mainCompilation.apiConfigurationName),
                )
            runtimeElements
                .get()
                .extendsFrom(
                    configurations.named(
                        firstTarget.mainCompilation.implementationConfigurationName,
                    ),
                    configurations.named(firstTarget.mainCompilation.runtimeOnlyConfigurationName),
                )
        }
        // Publish the source-set DAG locally as its own configuration.
        // This is used by IDE import to directly depend on local project's source sets.
        // It cannot be a child variant of [apiElements]: child variants of a published
        // configuration leak into the Gradle Module Metadata, and it is selected only through
        // the consumer configuration's own usage attribute (see [ideSourceSetsConfiguration]) —
        // dependency resolution matches variants by the consumer's attributes, and an artifact
        // view's attribute override filters file-level variants only.
        configurations.consumable("devkitIdeSourceSets") {
            isVisible = false
            attributes {
                attribute(Usage.USAGE_ATTRIBUTE, objects.named(IDE_SOURCE_SETS_USAGE))
                attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
                attribute(
                    LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE,
                    objects.named(LibraryElements.JAR),
                )
                attribute(
                    TargetJvmEnvironment.TARGET_JVM_ENVIRONMENT_ATTRIBUTE,
                    objects.named(TargetJvmEnvironment.STANDARD_JVM),
                )
                attribute(KotlinPlatformType.attribute, KotlinPlatformType.jvm)
            }
            if (!isPlugin) {
                // Mirror [apiElements]: without the api dependencies, the resolution of this
                // configuration stops at its direct dependencies and never reaches transitive
                // DevKit projects.
                extendsFrom(
                    configurations.named(firstTarget.mainCompilation.apiConfigurationName),
                )
            }
            outgoing.artifact(writeMultiVersionSourceSets.flatMap { it.outputDir })
        }
        createDevKitMavenPublication(
            softwareComponentFactory,
            apiElements.get(),
            runtimeElements.get(),
            sourcesElements.get(),
        )
    }

    /** Creates a JS Repl for use by the testing framework */
    public val createJsRepl: TaskProvider<JsReplGeneratorTask> =
        tasks.register("createJsRepl", JsReplGeneratorTask::class) {
            description = "Creates a JS Repl for use by the testing framework"
            defaultRepl.convention(javaClass.classLoader.getResource("repl.js")?.readText())
            outputFile.set(layout.buildDirectory.file("js-test-repl/repl.js"))
        }

    private fun registerGenerateTestsTask(
        name: String,
        targets: (DevKitTarget) -> Boolean,
        action: GenerateTestsTask.() -> Unit,
    ): TaskProvider<GenerateTestsTask> {
        val generateTestsEnabled = this.generateTestsEnabled
        return tasks.register<GenerateTestsTask>(name) {
            mainClass.set(generateTestsClass)
            workingDir = rootDir
            val rootArgs = objects.listProperty<CommandLineArgumentProvider>()
            +NestedSystemPropertyArgumentProvider(
                "$DEV_KIT_PROPERTY_PREFIX.roots",
                rootArgs,
                delimiter = ";",
            )
            inputs
                .file(collectTestData.map { it.targetFile })
                .withPropertyName("testDataFilesList")
                .withPathSensitivity(PathSensitivity.RELATIVE)

            testAgainst.configureEach {
                if (!targets(this)) return@configureEach
                test {
                    val outputDir = generatedTestsDir.dir(targetName)
                    generatedTestsDirs.add(outputDir)
                    val inputFiles = files(provider { allResourceDirectories })

                    rootArgs.add(filesCommandLineArgumentProvider(inputFiles, outputDir))
                }
            }
            // createGenerateTestsCompilation enables the task later, so the property has to gate
            // it at execution time for late DSL overrides to work.
            onlyIf { generateTestsEnabled.get() }
            enabled = false
            action()
        }
    }

    init {
        testAgainst.configureEach {
            testCompilation.compileJavaTaskProvider { dependsOn(generateTests) }
            tasks.named(testCompilation.compileKotlinTaskName) { dependsOn(generateTests) }
        }
    }

    /**
     * The JS artifacts of every registered [testDataLibraries] entry, a klib for each library that
     * has a JS variant. [companionLibrariesKotlinVersion] reads the compiler version out of them.
     */
    private val klibs = objects.fileCollection()

    private val testArtifacts =
        configurations.dependencyScope("testArtifacts").also {
            dependencies {
                it(kotlin("stdlib"))
                it(kotlin("stdlib-jdk8"))
                it(kotlin("reflect"))
                it(kotlin("test"))
                it(kotlin("script-runtime"))
                it(kotlin("annotations-jvm"))
                it(kotlin("stdlib-js"))
                it(kotlin("test-js"))
            }
        }

    private val testArtifactsWasm =
        configurations.dependencyScope("testArtifactsWasm").also {
            dependencies {
                it(kotlin("stdlib-wasm-js"))
                it(kotlin("stdlib-wasm-wasi"))
                it(kotlin("test-wasm-js"))
                it(kotlin("test-wasm-wasi"))
            }
        }

    /** Libraries that all test data files can use, including [COMPANION_LIBRARIES_PROPERTY]'s */
    public val testDataLibraries: DevKitTestDataLibraries =
        objects.newInstance<DevKitTestDataLibrariesImpl>(this).also {
            register(it, "defaultTestDataLibraries", addToBuildConfig = false)
        }

    init {
        registerCompanionLibraries()
    }

    override fun companionLibrary(dependencyNotationOrSiblingName: String) {
        testDataLibraries {
            when {
                dependencyNotationOrSiblingName.isDependencyNotation ->
                    common(dependencyNotationOrSiblingName)
                else -> common(siblingDependency(dependencyNotationOrSiblingName))
            }
        }
    }

    override fun companionLibrary(project: Project, group: Any?, version: Any?) {
        testDataLibraries { common(project(project.path)) }
    }

    override val companionLibrariesKotlinVersion: Property<KotlinToolingVersion> =
        objects.property(
            provider {
                klibs.files.mapNotNull(::klibCompilerVersion).maxOrNull()
                    ?: testAgainst.minOf { it.version }
            },
        )

    /** Configure libraries that test data files can use */
    public fun testDataLibraries(block: DevKitTestDataLibraries.() -> Unit) {
        testDataLibraries.block()
    }

    internal fun register(
        library: DevKitTestDataLibrary,
        name: String,
        isTransitive: Boolean = true,
        addToBuildConfig: Boolean = true,
    ) {
        val jvmClasspath = "$name.jvm.classpath"
        val jsClasspath = "$name.js.classpath"
        val configuration =
            configurations.dependencyScope(name) {
                this.isTransitive = isTransitive
                fromDependencyCollector(library.common)
                excludeTestArtifacts()
            }
        val jvmConfiguration =
            configurations.resolvable("${name}Jvm") {
                extendsFrom(configuration)
                this.isTransitive = isTransitive
                fromDependencyCollector(library.jvm)
                excludeTestArtifacts()
            }
        val jsConfiguration =
            configurations.resolvable("${name}Js") {
                extendsFrom(configuration)
                this.isTransitive = isTransitive
                fromDependencyCollector(library.js)
                excludeTestArtifacts()
                attributes {
                    attribute(
                        Usage.USAGE_ATTRIBUTE,
                        objects.named(KotlinUsages.KOTLIN_RUNTIME),
                    )
                    attribute(KotlinPlatformType.attribute, KotlinPlatformType.js)
                }
            }
        klibs.from(jsConfiguration)
        testAgainst.configureEach {
            testTask {
                setClasspathProperty(jvmClasspath, jvmConfiguration)
                setClasspathProperty(jsClasspath, jsConfiguration)
            }
        }
        buildConfig.sourceSets.named(commonTestFixtures.name) {
            if (!addToBuildConfig) return@named
            forClass("TestDataLibraries") {
                packageName.set(generatedClassesPackage)
                buildConfigField(
                    "org.jetbrains.kotlin.compiler.plugin.devkit.services.TestDataLibrary",
                    name,
                    """TestDataLibrary("$jvmClasspath", "$jsClasspath")""",
                )
            }
        }
    }

    /**
     * A test data library must not add its own copies of [testArtifacts].
     *
     * This reads declared dependencies only, so nothing resolves.
     */
    private fun Configuration.excludeTestArtifacts() {
        for (dependency in
            listOf(testArtifacts, testArtifactsWasm).flatMap { it.get().incoming.dependencies }) {
            val group = dependency.group ?: continue
            exclude(mapOf("group" to group, "module" to dependency.name))
        }
    }

    override fun testAgainst(
        version: KotlinToolingVersion,
        forIde: Boolean,
        action: DevKitTarget.() -> Unit,
    ): DevKitTarget {
        val target =
            testAgainst.findByName(version.versionName)
                ?: kotlinExtension
                    .createDevKitTarget(
                        version,
                        forIde = forIde,
                        isFirstTarget = !::firstTarget.isInitialized,
                        preferredVersionForIdeImport = preferredVersionForSharedSourceSetsInIde,
                        ideSourceSetsConfiguration = ideSourceSetsConfiguration,
                    )
                    .also {
                        if (!::firstTarget.isInitialized) firstTarget = it
                        if (generateTestsCliNonJsCompilation == null && it.isCliButNotJs)
                            generateTestsCliNonJsCompilation =
                                it.createGenerateTestsCompilation().apply {
                                    defaultSourceSet.dependsOn(commonGenerateTestsCli)
                                }
                        if (generateTestsJsCompilation == null && it.supportsJsTestInfrastructure)
                            generateTestsJsCompilation =
                                it.createGenerateTestsCompilation().apply {
                                    defaultSourceSet.dependsOn(commonGenerateTestsCli)
                                }
                        if (generateTestsIdeCompilation == null && it.forIde)
                            generateTestsIdeCompilation =
                                it.createGenerateTestsCompilation().apply {
                                    defaultSourceSet.dependsOn(commonGenerateTests)
                                }
                    }
        return target.apply(action)
    }

    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    public fun versionHierarchy(template: DevKitHierarchyBuilder.() -> Unit) {
        kotlinExtension.applyHierarchyTemplate {
            withSourceSetTree(
                KotlinSourceSetTree.main,
                KotlinSourceSetTree(TEST_FIXTURES_COMPILATION_NAME),
                KotlinSourceSetTree.test,
            )

            common {
                withCompilations { true }
                group("ide") { withCompilations { (it.target as? DevKitTarget)?.forIde == true } }
                group("cli") { withCompilations { (it.target as? DevKitTarget)?.forIde == false } }
                val builder =
                    object : DevKitHierarchyBuilder {
                        override fun groupVersions(
                            name: String,
                            condition: (KotlinToolingVersion) -> Boolean,
                        ) {
                            group(name) {
                                withCompilations {
                                    val target = it.target
                                    // TODO expose IDE version somehow
                                    target is DevKitTarget &&
                                        condition(target.version.ideBranchPoint ?: target.version)
                                }
                            }
                        }

                        override fun groupVersionsCli(
                            name: String,
                            condition: (KotlinToolingVersion) -> Boolean,
                        ) {
                            group("cli") {
                                group(name) {
                                    withCompilations {
                                        val target = it.target
                                        target is DevKitTarget &&
                                            !target.forIde &&
                                            condition(target.version)
                                    }
                                }
                            }
                        }
                    }
                with(builder) {
                    /*
                    The JS test infra is 2.3.0+ and CLI-only. The group covers only the testFixtures
                    and test compilations, so it creates no `jsMain`.
                     */
                    groupVersionsCli("js") {
                        it.toKotlinVersion() >= MIN_JS_TEST_INFRASTRUCTURE_VERSION
                    }
                    group("cli") {
                        group("js") {
                            excludeCompilations {
                                it.name != TEST_FIXTURES_COMPILATION_NAME &&
                                    it.name != KotlinSourceSetTree.test.name
                            }
                        }
                    }

                    template()
                }
            }
        }
    }

    /**
     * Opts this project into a flattened source-set layout: `commonMain` moves to `main/`,
     * `commonTest` to `test/`, `commonTestFixtures` to `testFixtures/`, and every other source set
     * to a directory of its own name. Test data moves with it, from `src/<name>/data` to
     * `<directory>Data`, e.g. `testData/` or `jsTestData/`.
     *
     * This operation is idempotent.
     */
    public fun useSimplifiedSourceSetLayout() {
        simplifiedSourceSetLayout = true
        kotlinExtension.sourceSets.configureEach {
            simplifiedKotlinSrcDirs(kotlin.srcDirs, name, project.projectDir)
                ?.let(kotlin::setSrcDirs)
            simplifiedResourceSrcDirs(resources.srcDirs, name, project.projectDir)
                ?.let(resources::setSrcDirs)
        }
    }

    internal fun configure() {
        configurePlugins()
        configureTestTasks()
        configureMultiVersionJars()
        configureSourceSets()
        configureDependencies()
    }

    internal fun configurePlugins() {
        kotlinExtension.compilerOptions {
            optIn.add("org.jetbrains.kotlin.compiler.plugin.ExperimentalCompilerApi")
            optIn.add("org.jetbrains.kotlin.ir.symbols.UnsafeDuringIrConstructionAPI")
        }
        tasks.register<DefaultTestTask>("defaultTest") {
            enabled = false
            dependsOn(defaultTestTarget.map { it.testTask })
        }
        // Disable k2xxJar being added as friend path because it forces the task to run
        // This forces all versions to get compiled
        project.extra["kotlin.build.archivesTaskOutputAsFriendModule"] = false
        buildConfig.sourceSets {
            testAgainst.configureEach {
                for (sourceSet in listOf(main, testFixtures, test)) named(sourceSet.name) {
                    generateTask {
                        enabled = false
                        outputDir.unset()
                    }
                }
            }
            named(entryPointCompilation.defaultSourceSet.name) {
                generateTask {
                    enabled = false
                    outputDir.unset()
                }
            }
        }
        if (!isPlugin) return

        val generateEntryPointSource =
            tasks.register<GenerateEntryPointSource>("generateEntryPointSource") {
                outputDir.set(
                    layout.buildDirectory.dir("compiler-plugin-devkit/generated-entrypoint"),
                )
                packageName.set(generatedClassesPackage)
                pluginId.set(this@DevKitCompilerConfigExtension.pluginId)
                classLoaderId.set(this@DevKitCompilerConfigExtension.classLoaderId)
                registrarClass.set(componentRegistrar)
                processorClass.set(commandLineProcessor)
            }
        entryPointCompilation.defaultSourceSet.kotlin.srcDir(
            generateEntryPointSource.flatMap { it.outputDir },
        )
        // Adapted from
        // https://github.com/infix-de/testBalloon/blob/main/testBalloon-compiler-plugin/build.gradle.kts

        val includedDependencies =
            project.configurations.resolvable("includedDependencies") {
                val from =
                    project.configurations.getByName(
                        firstTarget.mainCompilation.runtimeDependencyConfigurationName,
                    )
                extendsFrom(from)
                attributes.addAllLater(from.attributes)

                // ensure it sees the pre-transformed artifacts
                attributes {
                    attribute(
                        KotlinCompilerVersion.attribute,
                        KotlinCompilerVersion.noVersion,
                    )
                }
                exclude(module = "kotlin-stdlib")
            }
        val includedEntryPoint =
            project.configurations.create("includedEntryPoint") {
                isCanBeConsumed = false
                val from =
                    project.configurations.getByName(
                        firstTarget.mainCompilation.runtimeDependencyConfigurationName,
                    )
                attributes.addAllLater(from.attributes)

                // ensure it sees the pre-transformed artifacts
                attributes {
                    attribute(
                        KotlinCompilerVersion.attribute,
                        KotlinCompilerVersion.noVersion,
                    )
                }
                exclude(module = "kotlin-stdlib")
            }
        dependencies {
            includedEntryPoint("$DEV_KIT_GROUP:compiler-plugin-runtime:$DEV_KIT_VERSION")
        }

        val dependencyTrees = provider {
            includedDependencies().elements().map {
                archiveOperations.zipTree(it.asFile)
            }
        }
        mainJar {
            into(classLoaderId.map { "$PLUGIN_PATH/$it/$DEPENDENCIES_PATH" }) {
                from(dependencyTrees) {
                    eachFile {
                        // find the "expandedDir" that the fileTree uses (of the form zip-<hash>)
                        // and prepend it to the relative path so that each jar gets its own
                        // directory
                        var expandedDir = file
                        for (segment in this.relativeSourcePath.segments.asList().asReversed()) {
                            check(expandedDir.name == segment) {
                                "Expected $expandedDir to have name $segment from $relativeSourcePath"
                            }
                            expandedDir = expandedDir.parentFile
                        }
                        // relativePath is of the form someDestinationDir/relativeSourcePath/file
                        var destinationPath = relativePath
                        for (segment in this.relativeSourcePath.segments.asList().asReversed()) {
                            check(destinationPath.lastName == segment) {
                                "Expected $destinationPath to have name $segment from $relativeSourcePath"
                            }
                            destinationPath = destinationPath.parent!!
                        }
                        relativePath =
                            destinationPath
                                .append(false, expandedDir.name)
                                .append(relativeSourcePath)
                    }
                }
            }
            // The entry point runtime hides in the plugin's entryPoint directory, next to versions
            // and dependencies, so its classes are not on the normal classpath. The generated
            // DevKitEntryPoint class loads them from there.
            into(classLoaderId.map { "$PLUGIN_PATH/$it/$ENTRY_POINT_PATH" }) {
                from(
                    provider {
                        includedEntryPoint.elements().map { archiveOperations.zipTree(it.asFile) }
                    },
                ) {
                    exclude("$PLUGIN_PATH/")
                    exclude("META-INF/MANIFEST.MF")
                }
            }
        }

        writeJarIndex {
            dependencies.putAll(
                dependencyTrees.map { dependencyTrees ->
                    buildMap {
                        for (tree in dependencyTrees) {
                            tree.visit {
                                // find the "expandedDir" that the fileTree uses (of the form
                                // zip-<hash>)
                                // and prepend it to the relative path so that each jar gets its own
                                // directory
                                var expandedDir = file
                                val segments = this.relativePath.segments.asList()
                                for (segment in segments.asReversed()) {
                                    check(expandedDir.name == segment) {
                                        "Expected $expandedDir to have name $segment from $relativePath"
                                    }
                                    expandedDir = expandedDir.parentFile
                                }
                                // Detect multi-versioned dependencies and store their ID
                                if (relativePath.lastName != VERSIONS_FILE) {
                                    if (expandedDir.name !in this@buildMap)
                                        put(expandedDir.name, "")
                                } else {
                                    val parentPath = relativePath.parent
                                    if (
                                        parentPath?.parent == RelativePath.parse(false, PLUGIN_PATH)
                                    )
                                        put(expandedDir.name, parentPath.lastName)
                                    // otherwise, it's a random unrelated versions.txt file
                                }
                            }
                        }
                    }
                },
            )
        }
    }

    internal fun configureTestTasks() {
        testAgainst.configureEach {
            testTask {
                val testArtifacts = testArtifacts.withKotlinVersion(version, forIde)
                val testArtifactsWasm =
                    testArtifactsWasm.withKotlinVersion(version, forIde) {
                        isTransitive = false
                        attributes {
                            attribute(
                                KotlinPlatformType.attribute,
                                KotlinPlatformType.wasm,
                            )
                        }
                    }

                dependsOn(createJsRepl)

                useJUnitPlatform()
                workingDir = rootDir

                setLibraryProperty(
                    "kotlin-stdlib-jdk8",
                    testArtifacts,
                    "kotlin.full.stdlib.path",
                )
                setLibraryProperty("kotlin-reflect", testArtifacts, "kotlin.reflect.jar.path")
                setLibraryProperty("kotlin-test", testArtifacts)
                setLibraryProperty("kotlin-script-runtime", testArtifacts)
                setLibraryProperty(
                    "kotlin-annotations-jvm",
                    testArtifacts,
                    "kotlin.mockJDK.annotations.path",
                )
                setLibraryProperty(
                    "kotlin-stdlib",
                    testArtifacts,
                    "org.jetbrains.kotlin.test.kotlin-common-stdlib",
                )

                systemProperty("idea.ignore.disabled.plugins", "true")
                systemProperty("idea.home.path", rootDir)

                // Properties required to run JS tests from the internal test framework.
                with(d8EnvSpec) { dependsOn(project.d8SetupTaskProvider) }

                setLibraryProperty("kotlin-stdlib-js", testArtifacts)
                setLibraryProperty("kotlin-test-js", testArtifacts)
                setLibraryProperty("kotlin-stdlib-wasm-js", testArtifactsWasm)
                setLibraryProperty("kotlin-stdlib-wasm-wasi", testArtifactsWasm)
                setLibraryProperty("kotlin-test-wasm-js", testArtifactsWasm)
                setLibraryProperty("kotlin-test-wasm-wasi", testArtifactsWasm)

                +StringSystemPropertyArgumentProvider(
                    "javascript.engine.path.V8",
                    d8EnvSpec.executable,
                )
                +FileSystemPropertyArgumentProvider(
                    "javascript.engine.path.repl",
                    createJsRepl.map { it.outputFile.get().asFile },
                )
                +FileSystemPropertyArgumentProvider(
                    "kotlin.js.test.root.out.dir",
                    layout.buildDirectory.dir("js-test-output").map { it.asFile },
                )

                // Regenerate golden files: ./gradlew :compiler-plugin:test -PupdateTestData=true
                +StringSystemPropertyArgumentProvider(
                    "kotlin.test.update.test.data",
                    provider { gradleProperty("updateTestData").isPresent.toString() },
                )
                +StringSystemPropertyArgumentProvider(
                    "$DEV_KIT_PROPERTY_PREFIX.versions",
                    classifiedDumpVersions.map { it.joinToString(",") },
                )
                systemProperty("$DEV_KIT_PROPERTY_PREFIX.test.kotlin-version", version)
                +StringSystemPropertyArgumentProvider(
                    "$DEV_KIT_PROPERTY_PREFIX.build.kotlin-version",
                    companionLibrariesKotlinVersion.map { it.toString() },
                )
            }
        }
    }

    internal fun configureMultiVersionJars() {
        tasks.withType<Jar> {
            manifest {
                attributes(
                    "Kotlin-Compiler-Plugin-Multi-Release" to true,
                    "Kotlin-Compiler-Plugin-Since-Build" to ideaSinceBuild.asString,
                    "Kotlin-Compiler-Plugin-Until-Build" to ideaUntilBuild.asString { "$it.*" },
                )
                // TODO DefaultManifest is internal
                from(DefaultManifest(null)) {
                    eachEntry {
                        if (
                            (key == "Kotlin-Compiler-Plugin-Since-Build" ||
                                key == "Kotlin-Compiler-Plugin-Until-Build") && value == "null"
                        )
                            exclude()
                    }
                }
            }
        }
        testAgainst.configureEach {
            writeMultiVersionSourceSets {
                sourceSets.put(
                    "$version",
                    provider {
                        mainCompilation.allKotlinSourceSets.map { it.name }.sorted()
                    },
                )
            }
            mainJar {
                into(classLoaderId.map { "$PLUGIN_PATH/$it/$VERSIONS_PATH/$version" }) {
                    from(mainCompilation.output.allOutputs)
                }
            }
            mainSourcesJar {
                into(classLoaderId.map { "$PLUGIN_PATH/$it/$VERSIONS_PATH/$version" }) {
                    // The sources of this version, by package path like the classes nested next to
                    // them, so a resolved version's sources match the classes resolved with it.
                    // The source sets are read lazily, because the version hierarchy adds branch
                    // source sets while the build script runs, after this.
                    from(
                        provider {
                            mainCompilation.allKotlinSourceSets
                                .flatMap { sourceSet -> sourceSet.kotlin.srcDirs.toList() }
                                .sorted()
                        },
                    ) {
                        // Within one version, only an expect and its actual can share a path; the
                        // first one wins, deterministically by the sorted directory order.
                        duplicatesStrategy = DuplicatesStrategy.EXCLUDE
                    }
                }
            }
        }
        writeJarIndex {
            versions.addAll(provider { testAgainst.map { "${it.version}" } })
        }
        mainJar {
            into(classLoaderId.map { "$PLUGIN_PATH/$it" }) {
                from(writeJarIndex)
            }
        }
        // The sources jar carries no dependency sources: every dependency publishes its own.
        // The index still writes `dependencies.txt` empty, because the transform reads the file
        // even for the sources jar.
        writeSourcesJarIndex {
            versions.addAll(provider { testAgainst.map { "${it.version}" } })
        }
        mainSourcesJar {
            into(classLoaderId.map { "$PLUGIN_PATH/$it" }) {
                from(writeSourcesJarIndex)
            }
        }
    }

    internal fun configureSourceSets() {
        versionHierarchy {}
        // TODO find a less ad-hoc way to identify test source sets
        kotlinExtension.sourceSets
            .named { it.endsWith("Test") }
            .configureEach {
                // 2 causal orderings are possible here for leaf source sets:
                // - targets existed first, with their source sets, then `configureSourceSets` was
                // called
                // - `configureSourceSets` was called first, then targets were registered
                // in the latter case, DevKitCompilationFactory clears the directories aptly
                // in the former case, resources.srcDirs.isEmpty(), so we leave it as is
                if (resources.srcDirs.isNotEmpty()) resources.setSrcDirs(listOf("src/$name/data"))
            }
        testAgainst.configureEach {
            testCompilation.apply {
                java.apply {
                    val directory = generatedTestsDir.dir(this@configureEach.targetName)
                    srcDir(directory)
                    // This is needed until IDEA fixes IDEA-339729.
                    idea.module
                        .getOrCreateLazyGeneratedSourcesDirs()
                        .addLater(directory.map(Directory::getAsFile))
                }
            }
        }
        commonGenerateTestsCli.dependsOn(commonGenerateTests)
    }

    internal fun configureDependencies() {
        testAgainst.configureEach target@{
            compilations.configureEach {
                if (
                    this != entryPointCompilation &&
                        this != generateTestsCliNonJsCompilation &&
                        this != generateTestsJsCompilation &&
                        this != generateTestsIdeCompilation
                )
                    forceKotlinVersion(this@target.version, this@target.forIde)
            }
        }
        dependencies {
            setupCompilerVersionAttribute()
            testAgainst.configureEach { registerMultiReleasePluginTransform(version) }
            // for generateTests* compilations
            registerMultiReleasePluginTransform(KnownVersions.kotlinVersions.last())
        }

        commonMain.dependencies {
            compileOnly(kotlin("compiler"))
            implementation(
                addRuntimeDependency.ifTrue {
                    "$DEV_KIT_GROUP:compiler-plugin-runtime:$DEV_KIT_VERSION"
                },
            )
        }
        commonTestFixtures.dependencies {
            api(kotlin("stdlib"))
            api(kotlin("test-junit5"))
            // kotlin-test-junit5 pins junit-jupiter-api 5.10.1. The test framework of Kotlin
            // 2.4.0 and later calls AssertionsKt.fail_nonNullableLambda, which junit-jupiter 5.12
            // added. Because the test tasks run with useJUnitPlatform(), the BOM also aligns the
            // engine and the launcher.
            api(dependencies.platform("org.junit:junit-bom:5.14.4"))
            api(kotlin("compiler-internal-test-framework"))
            // TODO only add it for versions in "2.5.0-dev-9992"..<"2.5.20-dev-1201", i.e. b2c5e0d
            // until 4125732
            runtimeOnly(kotlin("scripting-jvm"))
            api(kotlin("compiler"))
            runtimeOnly("junit:junit:4.13.2")

            api(
                addRuntimeDependency.ifTrue {
                    "$DEV_KIT_GROUP:compiler-plugin-runtime:$DEV_KIT_VERSION"
                },
            )
            api(
                addRuntimeDependency.ifTrue {
                    "$DEV_KIT_GROUP:compiler-plugin-test:$DEV_KIT_VERSION"
                },
            )
        }

        commonGenerateTests.dependencies {
            api(
                addRuntimeDependency.ifTrue {
                    "$DEV_KIT_GROUP:compiler-plugin-test-generator:$DEV_KIT_VERSION"
                },
            )
        }

        entryPointCompilation.defaultSourceSet.dependencies {
            compileOnly(kotlin("compiler"))
            compileOnly(
                addRuntimeDependency.ifTrue {
                    "$DEV_KIT_GROUP:compiler-plugin-runtime:$DEV_KIT_VERSION"
                },
            )
        }
        dependencies.components.withModule("org.jetbrains.kotlin:kotlin-compiler-tests-for-ide") {
            allVariants {
                withDependencies {
                    removeAll { it.name in UNPUBLISHED_TEST_FRAMEWORK_DEPENDENCIES }
                }
            }
        }
    }
}

/** The POM of `kotlin-compiler-tests-for-ide` lists these, but no repository publishes them */
private val UNPUBLISHED_TEST_FRAMEWORK_DEPENDENCIES =
    setOf(
        "tests-spec",
        "tests-compiler-utils",
        "test-infrastructure-utils.common",
        "test-infrastructure-utils",
        "test-infrastructure",
        "tests-common-new",
    )

private fun IdeaModule.getOrCreateLazyGeneratedSourcesDirs(): DomainObjectSet<File> =
    generatedSourceDirs as? DomainObjectSet
        ?: project.objects
            .domainObjectSet(File::class.java)
            .apply {
                val oldGeneratedDirs = generatedSourceDirs
                addAllLater(project.provider { oldGeneratedDirs })
            }
            .also { generatedSourceDirs = it }

private fun Test.setLibraryProperty(
    jarName: String,
    testArtifacts: Provider<out FileCollection>,
    vararg extraPropNames: String,
) {
    +LibraryPathArgumentProvider(
        listOf("org.jetbrains.kotlin.test.$jarName") + extraPropNames,
        jarName,
        testArtifacts,
    )
}

@OptIn(ExperimentalWasmDsl::class)
private fun Project.applyNeededPlugins() {
    pluginManager.apply {
        apply("org.jetbrains.kotlin.multiplatform")
        apply("com.github.gmazzo.buildconfig")
        apply("com.github.node-gradle.node")
        apply("idea")
        apply("$DEV_KIT_GROUP.functional-test-publishing")
        apply(D8Plugin::class.java)
    }
}

public class DevKitCompilerPlugin : Plugin<Project> {
    override fun apply(project: Project) {
        project.suppressKgpDefaultMultiplatformPublications()
        project.removeKgpMultiplatformPublication()
        project.applyNeededPlugins()
        val pluginDevKit =
            project.extensions.create<DevKitCompilerConfigExtension>("pluginDevKit", project, true)
        pluginDevKit.configure()
    }
}

public class DevKitCompilerLibrary : Plugin<Project> {
    override fun apply(project: Project) {
        project.suppressKgpDefaultMultiplatformPublications()
        project.removeKgpMultiplatformPublication()
        project.applyNeededPlugins()
        val pluginDevKit =
            project.extensions.create<DevKitCompilerConfigExtension>("pluginDevKit", project, false)
        pluginDevKit.configure()
    }
}
