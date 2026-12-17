package org.jetbrains.kotlin.compiler.plugin.devkit

import java.io.File

internal fun simplifiedSourceSetDirName(sourceSetName: String): String =
    when (sourceSetName) {
        "commonMain" -> "main"
        "commonTest" -> "test"
        "commonTestFixtures" -> "testFixtures"
        else -> sourceSetName
    }

internal fun simplifiedSourceSetDataDirName(sourceSetName: String): String =
    simplifiedSourceSetDirName(sourceSetName) + "Data"

internal fun simplifiedSourceSetResourcesDirName(sourceSetName: String): String =
    simplifiedSourceSetDirName(sourceSetName) + "Resources"

// TODO yuck! We should introduce properly-named source sets for generate tests so this nonsense is
//  no longer necessary

internal fun simplifiedKotlinSrcDirs(
    srcDirs: Set<File>,
    sourceSetName: String,
    projectDir: File,
): List<File>? =
    (listOf(sourceSetName) + generateTestsSourceSetNames).firstNotNullOfOrNull { name ->
        val conventionalKotlinDir = File(projectDir, "src/$name/kotlin").canonicalFile
        if (srcDirs.map { it.canonicalFile }.toSet() == setOf(conventionalKotlinDir))
            listOf(File(projectDir, simplifiedSourceSetDirName(name)))
        else null
    }

internal fun simplifiedResourceSrcDirs(
    srcDirs: Set<File>,
    sourceSetName: String,
    projectDir: File,
): List<File>? {
    val replacements =
        mapOf(
            File(projectDir, "src/$sourceSetName/data").canonicalFile to
                File(projectDir, simplifiedSourceSetDataDirName(sourceSetName)),
        ) +
            (listOf(sourceSetName) + generateTestsSourceSetNames).associate { name ->
                File(projectDir, "src/$name/resources").canonicalFile to
                    File(projectDir, simplifiedSourceSetResourcesDirName(name))
            }
    if (srcDirs.none { it.canonicalFile in replacements }) return null
    return srcDirs.map { replacements[it.canonicalFile] ?: it }
}

/**
 * The source set names that the per-target `generateTests` compilations use as the root of their
 * source directories, e.g. `src/generateTestsJs/kotlin`.
 */
private val generateTestsSourceSetNames =
    listOf(
        GENERATE_TESTS_IDE_SOURCE_SET_NAME,
        GENERATE_TESTS_JS_SOURCE_SET_NAME,
        GENERATE_TESTS_CLI_NON_JS_SOURCE_SET_NAME,
    )
