package org.jetbrains.kotlin.compiler.plugin.devkit

import kotlin.test.Test
import kotlin.test.assertEquals

class LiveDiscoveryTest {
    // The live services and the checked-in fallbacks must agree, like `fetch-all.sh` enforces for
    // the files themselves. The assertion also passes without a network, because then discovery
    // falls back to the checked-in file; it fails only once a release is out that the file doesn't
    // list, which `fetch-all.sh` regenerating it fixes. The Kotlin counterpart lives in
    // `KotlinVersionDiscoveryTest`, which resolves through a Gradle project's repositories.
    @Test
    fun `live IDE discovery agrees with the checked-in fallbacks`() {
        assertEquals(
            KnownVersions.parseIdeTracks(KnownVersions.resourceText("ide-versions.txt")),
            KnownVersions.parseIdeTracks(ideVersionsText()),
        )
    }
}
