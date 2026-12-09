package org.jetbrains.kotlin.compiler.plugin.devkit

import com.google.common.truth.Truth.assertThat
import org.jetbrains.kotlin.tooling.core.KotlinToolingVersion
import org.junit.Test

class PackedResolutionTest {
    private val plugin = "META-INF/kotlin/plugin/my.plugin"
    private val library = "$plugin/dependencies/zip_1"
    private val multiVersionLibrary = "$plugin/dependencies/zip_2"

    private val entries =
        mapOf(
                "$plugin/versions/2.3.0/Plugin.class" to "plugin 2.3.0",
                "$plugin/versions/2.4.0/Plugin.class" to "plugin 2.4.0",
                "$plugin/entryPoint/EntryPoint.class" to "entry point",
                "$library/Library.class" to "library",
                "$library/Shared.class" to "shared, from the first dependency",
                "$multiVersionLibrary/META-INF/MANIFEST.MF" to
                    "Manifest-Version: 1.0\nKotlin-Compiler-Plugin-Multi-Release: true\n",
                "$multiVersionLibrary/Shared.class" to "shared",
                "$multiVersionLibrary/META-INF/kotlin/plugin/lib/versions/2.3.0/Compat.class" to
                    "compat 2.3.0",
                "$multiVersionLibrary/META-INF/kotlin/plugin/lib/versions/2.4.0/Compat.class" to
                    "compat 2.4.0",
            )
            .mapValues { it.value.toByteArray() }

    private fun resolve(version: String, id: String = "my.plugin"): Map<String, String>? =
        VersionResolution.resolvePacked(entries, id, KotlinToolingVersion(version))?.mapValues {
            it.value.decodeToString()
        }

    @Test
    fun `takes the resolved version of the plugin and of each dependency`() {
        val classpath = resolve("2.3.20")!!

        assertThat(classpath)
            .containsAtLeast(
                "Plugin.class",
                "plugin 2.3.0",
                "Library.class",
                "library",
                "Shared.class",
                "shared, from the first dependency",
                "Compat.class",
                "compat 2.3.0",
            )
        assertThat(resolve("2.4.0")!!)
            .containsAtLeast("Plugin.class", "plugin 2.4.0", "Compat.class", "compat 2.4.0")
    }

    @Test
    fun `leaves out the plugin directory of every root`() {
        assertThat(resolve("2.4.0")!!.keys.filter { it.startsWith("META-INF/kotlin/plugin/") })
            .isEmpty()
        assertThat(resolve("2.4.0")).doesNotContainKey("EntryPoint.class")
    }

    @Test
    fun `returns null when no version is compatible or the ID is unknown`() {
        assertThat(resolve("2.2.0")).isNull()
        assertThat(resolve("2.4.0", id = "other.plugin")).isNull()
    }
}
