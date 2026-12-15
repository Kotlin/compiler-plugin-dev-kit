package org.jetbrains.kotlin.compiler.plugin.devkit

import org.jetbrains.kotlin.gradle.plugin.HasProject
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

/**
 * How stable an IDE release was, normalized across the two vendors: Google's `beta` channel is
 * where Android Studio's RCs ship, and its `canary` channel is the counterpart of an IntelliJ EAP.
 */
internal enum class IdeStability {
    STABLE,
    RC,
    EAP,
}

/**
 * One IDE release line in one channel: the `idea-eap` section's `2026.2`, which its users would
 * call "IntelliJ IDEA 2026.2 (eap)".
 *
 * A line publishes build after build over its life - a 2026.2 EAP roughly every week - and each
 * build that bundles a different compiler would become a target of its own. Grouping by line is
 * what lets only the newest of them count.
 */
internal data class IdeTrack(
    val channel: String,
    val version: String,
    val stability: IdeStability,
) {
    /** The vendor half of [channel]: `idea` or `studio`. */
    val product: String
        get() = channel.substringBeforeLast('-')
}

/**
 * Every Kotlin release, IDE build and Kotlin module the dev kit knows of.
 *
 * The Kotlin releases are worked out through Gradle's dependency resolution, from the versions the
 * build's own repositories offer; the IDE builds are fetched from the same JetBrains services that
 * `fetch-all-ide-versions.py` reads. The resources are the fallback: when nothing can be
 * discovered - no network, no repository that serves the releases, or a response that doesn't
 * parse - the lists are read out of this jar instead.
 *
 * The version lists are only a catalogue of what exists; which of it a build actually tests against
 * is decided by the `minCliVersion`/`minIdeaVersion` family of properties.
 */
internal object KnownVersions {
    private const val RESOURCE_DIR = "META-INF/org/jetbrains/kotlin/compiler/plugin/devkit"

    private val stabilityByChannel =
        mapOf(
            "stable" to IdeStability.STABLE,
            "rc" to IdeStability.RC,
            "beta" to IdeStability.RC,
            "eap" to IdeStability.EAP,
            "canary" to IdeStability.EAP,
        )

    /** Every Kotlin release the build's repositories offer, ascending. */
    context(_: HasProject)
    val kotlinVersions: List<KotlinToolingVersion>
        get() = parseKotlinVersions(kotlinVersionsText(project))

    /**
     * The newest platform build of every recorded IDE release line - one Android Studio platform
     * build is reused across its stable, RC and canary lines, so the same build can be the newest
     * of several.
     *
     * Superseded builds of a line are dropped: nobody is expected to stay on last week's EAP, and
     * each one bundling a different compiler would otherwise cost a target of its own.
     */
    context(_: HasProject)
    val ideTracks: Map<IdeTrack, IdeBuildNumber>
        get() = parseIdeTracks(providers.of(IdeVersionsDiscovery::class.java) {}.get())

    /**
     * The [ideTracks] the `minIdeaVersion` family of settings selects, which is what both the
     * compiler versions a plugin is built against and the IDEs its IDE tests run in are worked out
     * from.
     *
     * @param max upper bound on the platform baseline, infinite if null
     */
    context(_: HasProject)
    fun ideTracksInRange(
        min: IdeBuildNumber,
        max: Int? = null,
        includeRc: Boolean = false,
        includeEap: Boolean = false,
    ): Map<IdeTrack, IdeBuildNumber> {
        val stabilities = buildSet {
            add(IdeStability.STABLE)
            if (includeRc) add(IdeStability.RC)
            if (includeEap) add(IdeStability.EAP)
        }
        return ideTracks
            .filterKeys { it.stability in stabilities }
            .filterValues {
                it >= min && (max == null || it.baselineVersion <= max)
            }
    }

    val kotlinModuleMappings: Map<String, String> =
        readLines("kotlin-modules.txt").associate { line ->
            require('=' in line) { "kotlin-modules.txt has a line that is not a mapping: $line" }
            line.substringBefore('=').trim() to line.substringAfter('=').trim()
        }

    internal fun parseKotlinVersions(text: String): List<KotlinToolingVersion> =
        textLines(text).map(::KotlinToolingVersion).sorted()

    internal fun parseIdeTracks(text: String): Map<IdeTrack, IdeBuildNumber> = buildMap {
        var channel = ""
        var stability: IdeStability? = null
        for (line in textLines(text)) {
            if (line.startsWith('[') && line.endsWith(']')) {
                channel = line.trim('[', ']')
                stability = stabilityByChannel[channel.substringAfterLast('-')]
            } else if (stability != null) {
                merge(
                    IdeTrack(channel, line.substringAfter('='), stability),
                    IdeBuildNumber(line.substringBefore('=')),
                    ::maxOf,
                )
            }
        }
    }

    internal fun resourceText(name: String): String {
        val path = "$RESOURCE_DIR/$name"
        return requireNotNull(
            javaClass.classLoader.getResourceAsStream(path)?.use { it.reader().readText() },
        ) {
            "$path is missing from the dev kit's own jar"
        }
    }

    private fun readLines(name: String): List<String> = textLines(resourceText(name))

    private fun textLines(text: String): List<String> =
        text.lines().map(String::trim).filter { it.isNotEmpty() && !it.startsWith('#') }
}
