package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion

class VersionDiscoveryTest {
    private fun resource(name: String) = KnownVersions.resourceText(name)

    // A response of the JetBrains release service: nested members the discovery has to skip.
    private val ideaJson =
        """
        {
          "IIU": [
            {"version": "2026.3.1", "build": "263.8311.190", "type": "release",
             "downloads": {"linux": {"link": "https://www.jetbrains.com", "size": 1234567890}},
             "licenseRequired": true, "majorVersion": "2026.3"},
            {"version": "2026.3.1", "build": "263.8311.100", "type": "rc"},
            {"version": "2026.3.1", "build": "263.8311.30", "type": "eap"},
            {"version": "999.4.1", "build": "264.30000.3", "type": "release"},
            {"version": "2024.1", "build": "241.14494.240", "type": "release"}
          ]
        }
        """
            .trimIndent()

    // A response of the Android Studio release list, at its real capitalization.
    private val studioJson =
        """
        {"content": {"item": [
          {"name": "Android Studio X | 999.1 Canary 2", "version": "999.1.2",
           "build": "AI-264.10000.1.2641.20000", "platformBuild": "264.10000.1",
           "channel": "canary", "date": "December 3, 2026"},
          {"name": "Android Studio X | 999.1 Canary 1", "version": "999.1.1",
           "build": "AI-264.10000.1.2641.10000", "platformBuild": "264.10000.1",
           "channel": "Canary", "date": "November 26, 2026"},
          {"name": "Android Studio X | 999.2 Patch 1", "version": "999.2.1",
           "build": "AI-264.20000.2.2642.1", "platformBuild": "264.20000.2",
           "channel": "Patch", "date": "December 7, 2026"},
          {"name": "Android Studio Flamingo", "version": "2022.2.1.18",
           "build": "AI-223.8836.35.2231.10106250", "platformBuild": "223.8836.35",
           "channel": "Release", "date": "May 24, 2023"}
        ]}}
        """
            .trimIndent()

    private fun ideTracksOf(responses: Map<String, String>): Map<IdeTrack, IdeBuildNumber> =
        KnownVersions.parseIdeTracks(
            ideVersionsText { url ->
                responses[url] ?: error("unexpected discovery request: $url")
            },
        )

    @Test
    fun `discovers the Kotlin releases the repositories offer`() {
        val fileText = "# the checked-in list\n2.0.0-Beta1\n2.1.0\n2.2.0\n"

        // The candidates of a repository listing, newest first. Releases below the checked-in
        // floor, and everything that isn't of the published-release shape - dev builds, IDE
        // builds, RC builds with build numbers, junk - are left out.
        val candidates =
            listOf(
                "1.9.24",
                "2.0.0-Beta1",
                "2.1.0",
                "2.2.0",
                "2.2.20-dev-123",
                "2.3.0-ij251-9",
                "2.3.0-RC",
                "2.3.10-RC2-459",
                "2.x",
            )

        assertEquals(
            "2.0.0-Beta1\n2.1.0\n2.2.0\n2.3.0-RC",
            kotlinVersionsText(fileText, candidates),
        )
    }

    @Test
    fun `falls back to the checked-in Kotlin releases without a listing that measures up`() {
        val fileText = resource("kotlin-versions.txt")
        val fileVersions = KnownVersions.parseKotlinVersions(fileText)

        // No repository, no listing, no discovery.
        assertEquals(fileText, kotlinVersionsText(fileText, emptyList()))
        // A repository that lacks a checked-in version - a partial mirror, or a walk a network
        // failure cut short - narrows nothing, whatever newer versions it offers.
        assertEquals(
            fileText,
            kotlinVersionsText(
                fileText,
                fileVersions.drop(1).map(KotlinToolingVersion::toString) + "2.9.99",
            ),
        )
    }

    @Test
    fun `discovers the checked-in releases verbatim when the repositories offer them`() {
        val fileText = resource("kotlin-versions.txt")
        val fileVersions =
            KnownVersions.parseKotlinVersions(fileText).map(KotlinToolingVersion::toString)

        assertEquals(
            KnownVersions.parseKotlinVersions(fileText),
            KnownVersions.parseKotlinVersions(
                kotlinVersionsText(fileText, fileVersions.asReversed()),
            ),
        )
    }

    @Test
    fun `discovers IDE releases over the checked-in ones`() {
        val tracks =
            ideTracksOf(
                mapOf(
                    IDEA_RELEASES to ideaJson,
                    STUDIO_RELEASES to studioJson,
                ),
            )
        val fallbackTracks = KnownVersions.parseIdeTracks(resource("ide-versions.txt"))

        // The fetched data that the checked-in file also records changes nothing.
        assertEquals(
            IdeBuildNumber("263.8311.190"),
            tracks[IdeTrack("idea-stable", "2026.3.1", IdeStability.STABLE)],
        )
        assertEquals(
            IdeBuildNumber("263.8311.100"),
            tracks[IdeTrack("idea-rc", "2026.3.1", IdeStability.RC)],
        )
        assertEquals(
            IdeBuildNumber("263.8311.30"),
            tracks[IdeTrack("idea-eap", "2026.3.1", IdeStability.EAP)],
        )
        assertTrue(fallbackTracks.all { (track, build) -> tracks[track] == build })

        // A release the checked-in file doesn't know yet is added.
        assertEquals(
            IdeBuildNumber("264.30000.3"),
            tracks[IdeTrack("idea-stable", "999.4.1", IdeStability.STABLE)],
        )

        // Studio releases sharing a platform build keep only the newest of them, keyed on the
        // platform build, whatever their channel capitalization.
        assertEquals(
            IdeBuildNumber("264.10000.1"),
            tracks[IdeTrack("studio-canary", "999.1.2", IdeStability.EAP)],
        )
        assertNull(tracks[IdeTrack("studio-canary", "999.1.1", IdeStability.EAP)])
        assertEquals(
            IdeBuildNumber("264.20000.2"),
            tracks[IdeTrack("studio-stable", "999.2.1", IdeStability.STABLE)],
        )

        // 251 is the lowest recorded platform.
        assertTrue(tracks.values.all { it.baselineVersion >= 251 })
    }

    @Test
    fun `a release service that fails leaves the other's entries in`() {
        val tracks = ideTracksOf(mapOf(IDEA_RELEASES to ideaJson))

        assertEquals(
            IdeBuildNumber("264.30000.3"),
            tracks[IdeTrack("idea-stable", "999.4.1", IdeStability.STABLE)],
        )
        assertEquals(
            KnownVersions.parseIdeTracks(resource("ide-versions.txt")).filterKeys {
                it.product == "studio"
            },
            tracks.filterKeys { it.product == "studio" },
        )
    }

    @Test
    fun `falls back to the checked-in IDE releases without a fetch that works`() {
        assertEquals(resource("ide-versions.txt"), ideVersionsText { error("offline") })
    }

    @Test
    fun `the checked-in fallbacks parse`() {
        val kotlinVersions = KnownVersions.parseKotlinVersions(resource("kotlin-versions.txt"))
        assertTrue(kotlinVersions.isNotEmpty())
        assertEquals(kotlinVersions.sorted(), kotlinVersions)

        val ideTracks = KnownVersions.parseIdeTracks(resource("ide-versions.txt"))
        assertTrue(ideTracks.isNotEmpty())
        assertTrue(ideTracks.values.all { it.baselineVersion >= 251 })
    }
}
