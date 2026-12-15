package org.jetbrains.kotlin.compiler.plugin.devkit

import java.net.HttpURLConnection
import java.net.URI
import java.util.concurrent.TimeUnit
import org.gradle.api.Project
import org.gradle.api.artifacts.repositories.MavenArtifactRepository
import org.gradle.api.provider.ValueSource
import org.gradle.api.provider.ValueSourceParameters
import org.gradle.kotlin.dsl.withType
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

// The service that fetch-all-ide-versions.py reads.
internal const val IDEA_RELEASES =
    "https://data.services.jetbrains.com/products/releases?code=IIU&type=release,rc,eap"
internal const val STUDIO_RELEASES = "https://jb.gg/android-studio-releases-list.json"

// The artifact whose publications define an existing version, the one fetch-all-kotlin-versions.py
// reads the metadata of.
internal const val KOTLIN_COMPILER_EMBEDDABLE = "org.jetbrains.kotlin:kotlin-compiler-embeddable"

// 251 (2025.1) is the lowest platform the dev kit supports, and every older one only slows
// discovery down.
private const val MIN_IDEA_PLATFORM = 251

// The channels of `ide-versions.txt`: `idea-`/`studio-` plus one of these, in this order.
private val IDEA_CHANNELS = mapOf("release" to "stable", "rc" to "rc", "eap" to "eap")

// A `Patch` is a stable release, and the handful of ancient `Preview`s are canaries.
private val STUDIO_CHANNELS =
    mapOf(
        "release" to "stable",
        "patch" to "stable",
        "rc" to "rc",
        "beta" to "beta",
        "canary" to "canary",
        "preview" to "canary",
    )

private val IDE_SECTION_ORDER =
    listOf(
        "idea-stable",
        "idea-rc",
        "idea-eap",
        "studio-stable",
        "studio-rc",
        "studio-beta",
        "studio-canary",
    )

// One discovery pass per window and per JVM: every project's plugin asks for the same lists during
// a build, and every configuration-cache check re-runs the IDE discovery's [ValueSource.obtain],
// so without this each ask would fetch again. The window bounds how long a Gradle daemon serves
// the lists without looking again.
private val discoveryWindowNanos = TimeUnit.MINUTES.toNanos(10)
private val discoveredTexts = mutableMapOf<String, Pair<Long, String>>()
private val discoveryLock = Any()

private fun discoverOncePerWindow(key: String, discover: () -> String): String =
    synchronized(discoveryLock) {
        val now = System.nanoTime()
        discoveredTexts[key]
            ?.takeIf { now < it.first }
            ?.second
            ?.let {
                return it
            }
        discover().also { discoveredTexts[key] = now + discoveryWindowNanos to it }
    }

/**
 * The `ide-versions.txt` content, discovered live from the JetBrains release services.
 *
 * A [ValueSource] rather than a plain read, so that the configuration cache re-checks the list on
 * every build instead of pinning whatever it was when the entry was stored: a newly published
 * release invalidates the entry, and the next build registers it. [obtain] never throws - when no
 * fetch can be used, the checked-in `ide-versions.txt` stands in.
 */
internal abstract class IdeVersionsDiscovery : ValueSource<String, ValueSourceParameters.None> {
    override fun obtain(): String = discoverOncePerWindow("ide-versions") { ideVersionsText() }
}

/**
 * The `kotlin-versions.txt` content: every Kotlin release the build's Maven repositories offer, one
 * per line, worked out through Gradle's own dependency resolution.
 *
 * A detached configuration resolves [KOTLIN_COMPILER_EMBEDDABLE] with a dynamic version range, so
 * that Gradle reads the repositories' version listings and offers every listed version to a
 * component selection rule, newest first. The rule records each candidate and rejects them all -
 * the rejections are what make Gradle offer the whole listing instead of settling on the newest -
 * and the resolution failure that follows is expected and discarded. That buys the services of real
 * resolution: the repositories the build configured, with their authentication, proxies, offline
 * handling and metadata caching, in place of a fetch of one hardcoded URL.
 */
internal fun kotlinVersionsText(project: Project): String {
    val repositories = project.repositories.withType<MavenArtifactRepository>().toList()
    // The repositories are part of the window key: projects of one build can see different
    // repositories, and discover different lists.
    return discoverOncePerWindow(
        "kotlin-versions:${repositories.joinToString("|") { it.url.toString() }}",
    ) {
        val fallback = KnownVersions.resourceText("kotlin-versions.txt")
        kotlinVersionsText(fallback, kotlinCompilerVersionCandidates(project, fallback))
    }
}

/** Every version the build's repositories offer for [KOTLIN_COMPILER_EMBEDDABLE], newest first. */
private fun kotlinCompilerVersionCandidates(
    project: Project,
    fallbackText: String,
): List<String> {
    val floor = KnownVersions.parseKotlinVersions(fallbackText).first()
    val candidates = mutableListOf<String>()
    val tour =
        project.configurations
            .detachedConfiguration(
                project.dependencies.create("$KOTLIN_COMPILER_EMBEDDABLE:[${floor},)"),
            )
            .apply {
                isTransitive = false
                // As fresh as the fetch this replaces was: Gradle's default would let a newly
                // published release go unnoticed for a day. This TTL is also what expires the
                // configuration cache entry, so the next build after it discovers again.
                resolutionStrategy.cacheDynamicVersionsFor(10, "minutes")
                resolutionStrategy.componentSelection.all {
                    candidates.add(candidate.version)
                    reject("discovery records every candidate instead of selecting one")
                }
            }
    // Rejecting every candidate makes the resolution fail, which `resolutionResult` only reports
    // instead of throwing; the recording, not the resolution, is the result.
    runCatching { tour.incoming.resolutionResult.root }
    return candidates
}

// The shapes of the releases `kotlin-versions.txt` catalogues: a dotted triple with an optional
// Beta or RC qualifier, like `2.4.20` or `2.5.0-Beta1`. A build's repositories can list much
// more - the `-dev-NNNN` builds of Kotlin's `dev` and `bootstrap` repositories, RC builds with
// build numbers like `2.3.10-RC2-459`, the `-ij` builds of `intellij-dependencies` - which are
// author-supplied or pruned, and never part of the published catalogue.
private val PUBLISHED_RELEASE = Regex("""\d+\.\d+\.\d+(-(Beta|RC)\d*)?""")

/**
 * The versions of `candidates` that count as published CLI releases, with the checked-in
 * `kotlin-versions.txt` of [fileText] as the floor, and as what stands in when they don't measure
 * up.
 *
 * Only versions of the published-release shape count, as `fetch-all-kotlin-versions.py` records
 * only those. A discovery that is missing a checked-in version - a repository that serves fewer
 * than that, or a walk that a network failure cut short - narrows nothing either: the checked-in
 * list stands in, so discovery only ever adds releases, never drops them.
 */
internal fun kotlinVersionsText(fileText: String, candidates: List<String>): String {
    val fileVersions = KnownVersions.parseKotlinVersions(fileText)
    val floor = fileVersions.first()
    val versions =
        candidates
            .asSequence()
            .filter { PUBLISHED_RELEASE.matches(it) }
            .mapNotNull { runCatching { KotlinToolingVersion(it) }.getOrNull() }
            .filter { it >= floor }
            .toSortedSet()
    return if (versions.containsAll(fileVersions)) versions.joinToString("\n") else fileText
}

internal fun ideVersionsText(fetch: (String) -> String = ::httpGet): String = runCatching {
    val idea = runCatching { ideaReleases(fetch(IDEA_RELEASES)) }.getOrElse { emptyList() }
    val studio = runCatching { studioReleases(fetch(STUDIO_RELEASES)) }.getOrElse { emptyList() }
    if (idea.isEmpty() && studio.isEmpty()) {
        return@runCatching KnownVersions.resourceText("ide-versions.txt")
    }

    // Neither vendor promises to keep serving a build forever, so the discovered releases are
    // merged over the checked-in file instead of replacing it: an entry is only ever added or
    // updated, never dropped.
    val sections = parseIdeSections(KnownVersions.resourceText("ide-versions.txt"))
    for (release in newestByPlatformBuild(idea + studio)) {
        sections.getOrPut(release.section) { LinkedHashMap() }[release.platformBuild] =
            release.version
    }
    serializeIdeSections(sections)
}
    .getOrElse { KnownVersions.resourceText("ide-versions.txt") }

/** One IDE release of one channel: one line of one section of `ide-versions.txt`. */
private data class IdeRelease(
    val section: String,
    val platformBuild: String,
    val version: String,
    // Orders the releases that share a platform build; for IDEA it *is* the platform build,
    // because IDEA build numbers are unique per release.
    val orderingBuild: String,
)

private fun ideaReleases(json: String): List<IdeRelease> = buildList {
    for (item in parseJson(json)["IIU"].asArrayOrNull().orEmpty()) {
        val build = item["build"].asStringOrNull() ?: continue
        val version = item["version"].asStringOrNull() ?: continue
        val channel = IDEA_CHANNELS[item["type"].asStringOrNull() ?: "release"] ?: continue
        add(IdeRelease("idea-$channel", build, version, build))
    }
}

private fun studioReleases(json: String): List<IdeRelease> = buildList {
    for (item in parseJson(json)["content"]["item"].asArrayOrNull().orEmpty()) {
        val platformBuild = item["platformBuild"].asStringOrNull() ?: continue
        val version = item["version"].asStringOrNull() ?: continue
        val channel = STUDIO_CHANNELS[item["channel"].asStringOrNull()?.lowercase()] ?: continue
        // Several Studio releases share one platform build, and their own build numbers say
        // which of them is newest.
        add(
            IdeRelease(
                "studio-$channel",
                platformBuild,
                version,
                item["build"].asStringOrNull()?.removePrefix("AI-").orEmpty(),
            ),
        )
    }
}

// One entry per section and platform build, the newest release on that build winning.
private fun newestByPlatformBuild(releases: List<IdeRelease>): Collection<IdeRelease> {
    val newest = LinkedHashMap<Pair<String, String>, IdeRelease>()
    for (release in releases) {
        if (platformBaseline(release.platformBuild) < MIN_IDEA_PLATFORM) continue
        // A platform build that isn't a build number would fail the reader downstream.
        if (runCatching { IdeBuildNumber(release.platformBuild) }.isFailure) continue
        val key = release.section to release.platformBuild
        val previous = newest[key]
        if (previous == null || compareBuilds(previous.orderingBuild, release.orderingBuild) < 0) {
            newest[key] = release
        }
    }
    return newest.values
}

private fun serializeIdeSections(
    sections: LinkedHashMap<String, LinkedHashMap<String, String>>,
): String = buildString {
    append("# IntelliJ IDEA and Android Studio releases, grouped by release channel\n")
    append("# Generated by live version discovery, over the fetch-all-ide-versions.py fallback\n")
    append("# Format: [<product>-<channel>] sections of <platform-build>=<IDE version>\n#\n")
    for (section in
        IDE_SECTION_ORDER.filter { it in sections } +
            sections.keys.filterNot { it in IDE_SECTION_ORDER }) {
        append("\n[$section]\n")
        for ((build, version) in
            sections.getValue(section).entries.sortedWith { a, b -> compareBuilds(a.key, b.key) }) {
            append(build)
            append('=')
            appendLine(version)
        }
    }
}

// The `ide-versions.txt` format: `[<product>-<channel>]` sections of
// `<platform-build>=<IDE version>`.
private fun parseIdeSections(text: String): LinkedHashMap<String, LinkedHashMap<String, String>> {
    val sections = LinkedHashMap<String, LinkedHashMap<String, String>>()
    var section: LinkedHashMap<String, String>? = null
    for (line in text.lines().map(String::trim)) {
        when {
            line.isEmpty() || line.startsWith('#') -> {}
            line.startsWith('[') && line.endsWith(']') ->
                section = sections.getOrPut(line.trim('[', ']')) { LinkedHashMap() }
            section != null && '=' in line -> {
                val (build, version) = line.split('=', limit = 2)
                section[build] = version
            }
        }
    }
    return sections
}

// A dotted build number like '253.29346.138', or a Studio build like '262.10968.63.2623.17128235',
// as comparable numbers.
private fun buildKey(build: String): List<Int> = build.split('.').map { it.toIntOrNull() ?: 0 }

private fun platformBaseline(build: String): Int = buildKey(build).first()

private fun compareBuilds(a: String, b: String): Int {
    val aKey = buildKey(a)
    val bKey = buildKey(b)
    for (i in 0 until minOf(aKey.size, bKey.size)) {
        val part = aKey[i].compareTo(bKey[i])
        if (part != 0) return part
    }
    return aKey.size - bKey.size
}

// The release services are plain HTTPS, so HttpURLConnection's proxy support and same-protocol
// redirect following are enough.
private fun httpGet(url: String): String {
    val connection = URI(url).toURL().openConnection() as HttpURLConnection
    connection.connectTimeout = 10_000
    connection.readTimeout = 30_000
    connection.setRequestProperty("User-Agent", "kotlin-compiler-plugin-devkit")
    return connection.inputStream.use { it.readBytes().toString(Charsets.UTF_8) }
}
