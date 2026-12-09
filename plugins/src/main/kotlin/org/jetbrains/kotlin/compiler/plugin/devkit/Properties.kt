package org.jetbrains.kotlin.compiler.plugin.devkit

/**
 * Gradle property listing the Kotlin versions to test against, separated by commas or whitespace.
 * Versions declared in the `pluginDevKit { }` block are registered on top of these, so a version
 * that needs an overlay or any other customization can still be named there.
 */
public const val TEST_AGAINST_PROPERTY: String = "kotlin.compiler.plugin.devkit.testAgainst"

/** @see DevKitPropertiesDsl.cliVersions */
public const val MIN_CLI_VERSION_PROPERTY: String = "kotlin.compiler.plugin.devkit.minCliVersion"

/** @see DevKitPropertiesDsl.cliVersions */
public const val MAX_CLI_VERSION_PROPERTY: String = "kotlin.compiler.plugin.devkit.maxCliVersion"

/** @see DevKitPropertiesDsl.cliVersions */
public const val INCLUDE_BETA_AND_RC_PROPERTY: String =
    "kotlin.compiler.plugin.devkit.includeBetaAndRc"

/**
 * The IDE builds this plugin supports. They decide both the compiler versions it is built against
 * and the IDEs its IDE tests run in.
 *
 * @see DevKitPropertiesDsl.ideaVersions
 */
public const val MIN_IDEA_VERSION_PROPERTY: String = "kotlin.compiler.plugin.devkit.minIdeaVersion"

/** @see MIN_IDEA_VERSION_PROPERTY */
public const val MAX_IDEA_VERSION_PROPERTY: String = "kotlin.compiler.plugin.devkit.maxIdeaVersion"

/** @see MIN_IDEA_VERSION_PROPERTY */
public const val INCLUDE_IDEA_RC_PROPERTY: String = "kotlin.compiler.plugin.devkit.includeIdeaRc"

/** @see MIN_IDEA_VERSION_PROPERTY */
public const val INCLUDE_IDEA_EAP_PROPERTY: String = "kotlin.compiler.plugin.devkit.includeIdeaEap"

/** @see DevKitPropertiesDsl.useLatestDev */
public const val USE_LATEST_DEV_PROPERTY: String = "kotlin.compiler.plugin.devkit.useLatestDev"

/** @see DevKitPropertiesDsl.useLatestBootstrap */
public const val USE_LATEST_BOOTSTRAP_PROPERTY: String =
    "kotlin.compiler.plugin.devkit.useLatestBootstrap"

/**
 * Gradle property holding the version that the generic `test`/`functionalTest` task delegates to.
 * The version is registered if [TEST_AGAINST_PROPERTY] didn't already list it.
 */
public const val DEFAULT_TEST_VERSION_PROPERTY: String =
    "kotlin.compiler.plugin.devkit.defaultTestVersion"

/** @see DevKitCompilerConfigExtension.classifiedDumpVersions */
public const val CLASSIFIED_DUMP_VERSIONS_PROPERTY: String =
    "kotlin.compiler.plugin.devkit.classifiedDumpVersions"

/**
 * **Deprecated**: Gradle property holding the plugin package, and with it the plugin ID. Please use
 * [PLUGIN_ID_PROPERTY] instead.
 *
 * @see DevKitPropertiesDsl.pluginPackage
 */
public const val PLUGIN_PACKAGE_PROPERTY: String = "kotlin.compiler.plugin.devkit.pluginPackage"

/**
 * Gradle property holding the plugin ID
 *
 * @see DevKitPropertiesDsl.pluginId
 */
public const val PLUGIN_ID_PROPERTY: String = "kotlin.compiler.plugin.devkit.pluginId"

/** @see DevKitPropertiesDsl.generatedClassesPackage */
public const val GENERATED_CLASSES_PACKAGE_PROPERTY: String =
    "kotlin.compiler.plugin.devkit.generatedClassesPackage"

/**
 * Gradle property that turns off the deduplicated form of the published jar when it is `false`. A
 * deduplicated jar holds a file that many versions share only one time. Default is `true`.
 */
public const val DEDUPLICATE_JAR_PROPERTY: String = "kotlin.compiler.plugin.devkit.deduplicateJar"

/** Gradle property holding the path of the compiler-plugin project a Gradle plugin applies. */
public const val COMPILER_PLUGIN_PROPERTY: String = "kotlin.compiler.plugin.devkit.compilerPlugin"

/**
 * Gradle property listing the libraries a plugin ships for its users, separated by commas or
 * whitespace. An entry starting with `:` is a project path in this build, published under that
 * project's `name` with this project's `group` and `version`; anything else is used as-is as a
 * `group:artifact:version` coordinate.
 */
public const val COMPANION_LIBRARIES_PROPERTY: String =
    "kotlin.compiler.plugin.devkit.companionLibraries"

/** Property that's passed to each `functionalTest` to specify which KMP target to run against. */
public const val KMP_TARGET_PROPERTY: String = "kotlin.compiler.plugin.devkit.gradle.test.kmpTarget"
