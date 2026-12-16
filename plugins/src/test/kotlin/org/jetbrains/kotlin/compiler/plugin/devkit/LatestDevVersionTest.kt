package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class LatestDevVersionTest {
    private fun metadata(vararg versions: String) =
        versions.joinToString("\n") { "  <version>$it</version>" }

    @Test
    fun `keeps only the builds of the newest base version`() {
        assertEquals(
            listOf("2.6.0-dev-103", "2.6.0-dev-100"),
            latestDevVersions(
                metadata(
                    "2.6.0-dev-100",
                    "2.5.20-dev-9999",
                    "2.6.0",
                    "2.6.0-dev-103",
                    "2.6.0-Beta1",
                ),
                10,
            ),
        )
    }

    @Test
    fun `sorts the builds of a base version newest first, numerically`() {
        assertEquals(
            listOf("2.6.0-dev-100", "2.6.0-dev-45", "2.6.0-dev-9"),
            latestDevVersions(metadata("2.6.0-dev-9", "2.6.0-dev-100", "2.6.0-dev-45"), 3),
        )
    }

    @Test
    fun `keeps only the newest count builds`() {
        assertEquals(
            listOf("2.6.0-dev-103", "2.6.0-dev-100"),
            latestDevVersions(metadata("2.6.0-dev-100", "2.6.0-dev-45", "2.6.0-dev-103"), 2),
        )
    }

    @Test
    fun `keeps every build when there are fewer than count`() {
        assertEquals(
            listOf("2.6.0-dev-103", "2.6.0-dev-100"),
            latestDevVersions(metadata("2.6.0-dev-100", "2.6.0-dev-103"), 5),
        )
    }

    @Test
    fun `returns the single newest build when count is 1`() {
        assertEquals(
            listOf("2.6.0-dev-103"),
            latestDevVersions(metadata("2.6.0-dev-100", "2.5.20-dev-9999", "2.6.0-dev-103"), 1),
        )
    }

    @Test
    fun `returns nothing for metadata without dev builds`() {
        assertTrue(latestDevVersions(metadata("2.6.0", "2.6.0-Beta2", "2.6.0-RC1"), 3).isEmpty())
        assertTrue(latestDevVersions("", 3).isEmpty())
    }
}
