// Copyright (C) 2025 Zac Sweers
// SPDX-License-Identifier: Apache-2.0
// Adapted from
// https://github.com/ZacSweers/metro/blob/d2c9a920a0632e7ce8f9678f8d9cb7b898a019b6/compiler-compat/src/main/kotlin/dev/zacsweers/metro/compiler/compat/CompatContext.kt#L125
package org.jetbrains.kotlin.compiler.plugin.devkit

import java.nio.file.FileSystems.newFileSystem
import java.nio.file.Path
import java.util.jar.Manifest
import kotlin.io.path.div
import kotlin.io.path.exists
import kotlin.io.path.extension
import kotlin.io.path.forEachDirectoryEntry
import kotlin.io.path.inputStream
import kotlin.io.path.isDirectory
import kotlin.io.path.listDirectoryEntries
import kotlin.io.path.name
import org.jetbrains.kotlin.compiler.plugin.devkit.CompilerVersionAliases.ideBranchPoint
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.jetbrains.kotlin.tooling.core.isDev

public object VersionResolution {
    public const val PLUGIN_PATH: String = "META-INF/kotlin/plugin"
    public const val VERSIONS_PATH: String = "versions"
    public const val DEPENDENCIES_PATH: String = "dependencies"
    public const val ENTRY_POINT_PATH: String = "entryPoint"

    /** The name of the packed payload, in the plugin directory of a packed jar. */
    public const val PACKED_PAYLOAD_NAME: String = "packed.lzma"

    /**
     * Pick the highest compatible version.
     *
     * `dev` track versions are special-cased to avoid issues with divergent release tracks.
     *
     * When the current version is a dev build:
     * 1. First, look for dev track versions with the same base version (the same trunk lineage) and
     *    compare by build number
     * 2. If none match, cross base versions: lower-base dev versions and non-dev versions compete,
     *    highest minVersion wins
     *
     * An IDE build like 2.4.0-ij261-64 takes the newest build of its own IDE branch that is not
     * ahead of it: `ij261` names the branch the IDE's compiler was cut on, so a version carrying it
     * describes that compiler exactly. When the plugin holds no build of that branch, resolution
     * runs again from the branch point of the IDE branch. When that gives nothing either, it falls
     * back to the earliest same-base version, because an IntelliJ build number and a Kotlin dev
     * build number say nothing about each other.
     *
     * This ensures that a dev build like 2.3.20-dev-7791 doesn't incorrectly match 2.3.20-Beta1
     * just because beta > dev in maturity ordering.
     */
    public fun resolveVersion(
        currentVersion: KotlinToolingVersion,
        versions: List<KotlinToolingVersion>,
    ): KotlinToolingVersion? {
        if (currentVersion.isIdeBuild) {
            findHighestSameIdeBranchVersion(currentVersion, versions)?.let {
                return it
            }
            val branchPoint =
                currentVersion.classifier!!
                    .removePrefix("ij")
                    .take(3)
                    .toIntOrNull()
                    ?.let { IdeBuildNumber("$it.${Int.MAX_VALUE}") }
                    ?.ideBranchPoint
            if (branchPoint != null) {
                resolveVersion(branchPoint, versions.filter { !it.isIdeBuild })?.let {
                    return it
                }
            }
            findLowestSameBaseVersion(currentVersion, versions)?.let {
                return it
            }
        }

        // If current version is DEV, try same-base DEV track versions first. Only same-base dev
        // versions share the current version's trunk lineage; a dev version for an older base
        // version is just an older snapshot of trunk and shouldn't outrank a newer stable version.
        if (currentVersion.isDev) {
            val sameBaseDevVersions = versions.filter {
                it.isDev && it.hasSameBaseVersionAs(currentVersion)
            }

            findHighestCompatibleKotlinToolingVersion(currentVersion, sameBaseDevVersions)?.let {
                return it
            }

            // Crossing base versions: lower-base dev versions and non-dev versions compete,
            // highest minVersion wins (e.g. 2.4.0 stable outranks 2.4.0-dev-2124, and
            // 2.4.10-dev would outrank both).
            // Non-dev versions are compared against the base version (dev classifier stripped),
            // because 2.2.20-dev-5812 is a dev build OF 2.2.20 and should match 2.2.20,
            // but KotlinToolingVersion ordering puts DEV < STABLE so the comparison would
            // otherwise exclude it.
            val baseVersion =
                KotlinToolingVersion(
                    currentVersion.major,
                    currentVersion.minor,
                    currentVersion.patch,
                    null,
                )
            return versions
                .filter { if (it.isDev) currentVersion >= it else baseVersion >= it }
                .maxOrNull()
        }

        // For non-DEV versions, only consider non-DEV versions
        val nonDevVersions = versions.filter { !it.isDev }
        return findHighestCompatibleKotlinToolingVersion(currentVersion, nonDevVersions)
    }

    private fun findHighestCompatibleKotlinToolingVersion(
        currentVersion: KotlinToolingVersion,
        versions: List<KotlinToolingVersion>,
    ) = versions.filter { currentVersion >= it }.maxOrNull()

    private fun findLowestSameBaseVersion(
        currentVersion: KotlinToolingVersion,
        versions: List<KotlinToolingVersion>,
    ) = versions.filter { it.hasSameBaseVersionAs(currentVersion) }.minOrNull()

    private fun findHighestSameIdeBranchVersion(
        currentVersion: KotlinToolingVersion,
        versions: List<KotlinToolingVersion>,
    ) =
        versions
            .filter { it.idePlatform == currentVersion.idePlatform && currentVersion >= it }
            .maxOrNull()

    public fun MutableList<in Path>.addOverlayAndDependencies(
        id: String?,
        path: Path,
        currentVersion: KotlinToolingVersion,
    ): KotlinToolingVersion? {
        path.openDirectory { root ->
            // find ID as the unique directory here
            val id =
                id
                    ?: (root / PLUGIN_PATH)
                        .takeIf { it.isDirectory() }
                        ?.listDirectoryEntries()
                        ?.singleOrNull()
                        ?.name
                    ?: return@openDirectory
            return findVersion(root, id, currentVersion)?.also {
                val dependenciesDir = root / PLUGIN_PATH / id / DEPENDENCIES_PATH
                if (dependenciesDir.isDirectory()) {
                    dependenciesDir.forEachDirectoryEntry {
                        addOverlayAndDependencies(null, it, currentVersion)
                    }
                }

                add(root / PLUGIN_PATH / id / VERSIONS_PATH / it.toString())
                add(path)
            }
        }
        // we ignore entryPoint and other dependencies from irrelevant jars
        // importantly, id == null means this is a dependency, so
        // for dependencies, we'll add them to the classpath
        if (id == null) add(path)
        return null
    }

    private fun findVersion(
        inputRoot: Path,
        id: String,
        version: KotlinToolingVersion,
    ): KotlinToolingVersion? {
        val manifestPath = inputRoot / "META-INF" / "MANIFEST.MF"
        if (!manifestPath.exists()) return null

        val manifest = manifestPath.inputStream().use(::Manifest)
        if (manifest.mainAttributes.getValue("Kotlin-Compiler-Plugin-Multi-Release") != "true")
            return null

        val versionsDir = inputRoot / PLUGIN_PATH / id / VERSIONS_PATH
        if (!versionsDir.isDirectory()) return null

        return resolveVersion(
            version,
            versionsDir.listDirectoryEntries().map { KotlinToolingVersion(it.name) },
        )
    }

    /**
     * Does the work of [addOverlayAndDependencies] for a packed jar.
     *
     * @param entries the decoded payload of the jar: jar path to content.
     * @return the files of the resolved classpath, by their path in a classpath root. The first
     *   root that has a path wins. Null when the payload has no version to select.
     */
    public fun resolvePacked(
        entries: Map<String, ByteArray>,
        id: String,
        currentVersion: KotlinToolingVersion,
    ): Map<String, ByteArray>? {
        val roots = mutableListOf<String>()
        roots.addPackedOverlayAndDependencies(entries, "", id, currentVersion) ?: return null
        val classpath = HashMap<String, ByteArray>()
        for (root in roots) {
            for ((path, content) in entries) {
                if (!path.startsWith(root)) continue
                val name = path.substring(root.length)
                if (!name.startsWith("$PLUGIN_PATH/")) classpath.putIfAbsent(name, content)
            }
        }
        return classpath
    }

    private fun MutableList<String>.addPackedOverlayAndDependencies(
        entries: Map<String, ByteArray>,
        root: String,
        id: String?,
        currentVersion: KotlinToolingVersion,
    ): KotlinToolingVersion? {
        val pluginDir = "$root$PLUGIN_PATH/"
        val resolvedId = id ?: entries.directoriesIn(pluginDir).singleOrNull()
        val version = resolvedId?.let { findPackedVersion(entries, root, it, currentVersion) }
        if (version == null) {
            if (id == null) add(root)
            return null
        }
        val dependenciesDir = "$pluginDir$resolvedId/$DEPENDENCIES_PATH/"
        for (dependency in entries.directoriesIn(dependenciesDir)) {
            addPackedOverlayAndDependencies(
                entries,
                "$dependenciesDir$dependency/",
                null,
                currentVersion,
            )
        }
        add("$pluginDir$resolvedId/$VERSIONS_PATH/$version/")
        // The payload of the jar holds nothing outside the plugin directory.
        if (root.isNotEmpty()) add(root)
        return version
    }

    private fun findPackedVersion(
        entries: Map<String, ByteArray>,
        root: String,
        id: String,
        version: KotlinToolingVersion,
    ): KotlinToolingVersion? {
        // Only a multi-release jar has a payload, and its manifest is a plain entry of the jar.
        if (root.isNotEmpty()) {
            val manifest =
                entries["${root}META-INF/MANIFEST.MF"]?.inputStream()?.use(::Manifest)
                    ?: return null
            if (manifest.mainAttributes.getValue("Kotlin-Compiler-Plugin-Multi-Release") != "true")
                return null
        }
        val versions = entries.directoriesIn("$root$PLUGIN_PATH/$id/$VERSIONS_PATH/")
        return resolveVersion(version, versions.map(::KotlinToolingVersion))
    }

    private fun Map<String, ByteArray>.directoriesIn(directory: String): Set<String> =
        keys.mapNotNullTo(sortedSetOf()) { path ->
            val end = if (path.startsWith(directory)) path.indexOf('/', directory.length) else -1
            if (end < 0) null else path.substring(directory.length, end)
        }

    public inline fun Path.openDirectory(block: (Path) -> Unit): Boolean =
        when {
            !exists() -> false
            extension == "jar" ->
                newFileSystem(this, null as ClassLoader?).use {
                    block(it.rootDirectories.single())
                    true
                }

            isDirectory() -> {
                block(this)
                true
            }
            else -> false
        }
}
